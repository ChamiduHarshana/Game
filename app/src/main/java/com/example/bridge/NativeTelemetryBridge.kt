package com.example.bridge

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.adb.DisplayGraphicsProfile
import com.example.adb.PingJitterResult
import com.example.model.DeviceIdentity
import com.example.model.DriverInfo
import com.example.model.TelemetrySnapshot
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext

/**
 * Native Android Telemetry & Graphics Driver Bridge for xCHAMi GameSpace.
 * Equivalent of a Flutter MethodChannel host (`com.xchami.gamespace/telemetry`) running
 * directly in Kotlin so RAM/CPU overhead stays minimal on entry-level phones.
 *
 * Exact on unrooted Android:
 *  - Device model, Android version, API level, CPU core count
 *  - RAM used/total (ActivityManager.MemoryInfo)
 *  - Storage free/total (StatFs)
 *  - Battery %, charging state, temperature °C (BatteryManager)
 *  - Network transport Wi-Fi / 4G / 5G (ConnectivityManager)
 *  - Display refresh rate Hz (Display.refreshRate)
 *  - Private DNS setting (Settings.Global, when readable)
 *  - OpenGL ES renderer/vendor/version (1x1 offscreen EGL pbuffer probe, cached once)
 *  - Vulkan hardware feature level (PackageManager)
 *
 * Best-effort / OEM-restricted on unrooted stock Android:
 *  - SoC name: exact on API 31+ (Build.SOC_MODEL), hardware/board fallback below
 *  - CPU usage %: /proc/stat delta is blocked by SELinux on Android 8+; shows clock or "OS Restricted"
 *  - GPU usage %: no public unrooted Android API; honestly reports "N/A on stock Android"
 */
class NativeTelemetryBridge(private val context: Context) {

    private var cachedIdentity: DeviceIdentity? = null
    private var cachedDrivers: DriverInfo? = null
    private var prevCpuTotal: Long = 0L
    private var prevCpuIdle: Long = 0L

    fun readDeviceIdentity(): DeviceIdentity {
        cachedIdentity?.let { return it }

        val socExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
        } else null

        val socFallback = socExact
            ?: Build.HARDWARE.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: Build.BOARD.takeIf { it.isNotBlank() }
            ?: "System SoC"

        val id = DeviceIdentity(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            apiLevel = Build.VERSION.SDK_INT,
            socName = socFallback,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            isSocExact = socExact != null,
        )
        cachedIdentity = id
        return id
    }

    /**
     * Queries OpenGL ES renderer/vendor/version ONCE via a lightweight 1x1 offscreen EGL pbuffer
     * and checks Vulkan hardware feature level. Never polled in loops.
     */
    suspend fun readDriverInfo(forceRefresh: Boolean = false): DriverInfo = withContext(Dispatchers.IO) {
        if (!forceRefresh) cachedDrivers?.let { return@withContext it }

        val timeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        val vulkanLabel = readVulkanVersionLabel()
        val glResult = queryOffscreenGlInfo()
        val info = if (glResult != null) {
            val (renderer, vendor, version) = glResult
            val family = when {
                renderer.contains("Adreno", ignoreCase = true) -> "Qualcomm Adreno"
                renderer.contains("Mali", ignoreCase = true) -> "ARM Mali"
                renderer.contains("ANGLE", ignoreCase = true) -> "ANGLE"
                renderer.contains("PowerVR", ignoreCase = true) -> "PowerVR"
                renderer.contains("Xclipse", ignoreCase = true) -> "Samsung Xclipse"
                renderer.contains("SwiftShader", ignoreCase = true) -> "SwiftShader (Emu)"
                else -> "System Driver"
            }
            DriverInfo(
                glRenderer = renderer,
                glVendor = vendor,
                glVersion = version,
                vulkanLabel = vulkanLabel,
                driverFamily = family,
                isDriverBlocked = false,
                cachedAtLabel = timeLabel,
            )
        } else {
            DriverInfo(
                glRenderer = "OEM Driver (Blocked)",
                glVendor = "System",
                glVersion = "OpenGL ES",
                vulkanLabel = vulkanLabel,
                driverFamily = "System",
                isDriverBlocked = true,
                cachedAtLabel = timeLabel,
            )
        }
        cachedDrivers = info
        info
    }

    fun readSnapshot(
        currentPingMs: Int? = null,
        isPinging: Boolean = false,
        jitterMs: Int? = null,
        hasLagSpike: Boolean = false,
    ): TelemetrySnapshot {
        val identity = readDeviceIdentity()
        val drivers = cachedDrivers ?: DriverInfo()

        val (ramUsed, ramTotal) = readRamGb()
        val (storageFree, storageTotal) = readStorageGb()
        val (cpuPct, cpuNote) = sampleCpuUsageBestEffort()
        val cpuMhz = readCurrentCpuFreqMhz()

        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 82) ?: 82
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.takeIf { it > 0 } ?: 100
        val batteryPct = ((level / scale.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempC = ((batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 315) ?: 315) / 10f).coerceIn(15f, 65f)
        val thermalLabel = when {
            tempC < 34f -> "Cool"
            tempC < 39f -> "Warm"
            else -> "Hot"
        }

        val (netLabel, isOnline) = readNetworkLabel()
        val (dnsLabel, isCloudflare) = readPrivateDnsStatus()
        val hz = readRefreshRateHz()
        val dndActive = runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)

        val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD)
            ?: BatteryManager.BATTERY_HEALTH_GOOD
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-Volt"
            else -> "Normal"
        }
        val batteryOptIgnored = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
        val dataSaver = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        }.getOrDefault(false)
        val autoSync = runCatching { ContentResolver.getMasterSyncAutomatically() }.getOrDefault(true)
        val a11yList = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                ?.split(':')?.filter { it.isNotBlank() }.orEmpty()
        }.getOrDefault(emptyList())
        val overlaySelf = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
        val btAudio = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val outs = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            outs.any {
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
        }.getOrDefault(false)
        val audioHint = if (btAudio) "Bluetooth Audio (higher latency)" else "Speaker / Wired (Low Latency)"
        val timeoutMs = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 60_000)
        }.getOrDefault(60_000)
        val autoBrightness = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        }.getOrDefault(true)
        val controllerName = runCatching {
            val im = context.getSystemService(Context.INPUT_SERVICE) as android.hardware.input.InputManager
            var found: String? = null
            for (id in im.inputDeviceIds) {
                val dev = im.getInputDevice(id) ?: continue
                val src = dev.sources
                val isPad = (src and android.view.InputDevice.SOURCE_GAMEPAD) == android.view.InputDevice.SOURCE_GAMEPAD ||
                    (src and android.view.InputDevice.SOURCE_JOYSTICK) == android.view.InputDevice.SOURCE_JOYSTICK
                if (isPad && !dev.isVirtual) { found = dev.name; break }
            }
            found
        }.getOrNull()

        val pressureLabel = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val availPct = ((mi.availMem / mi.totalMem.toFloat().coerceAtLeast(1f)) * 100f)
            when {
                mi.lowMemory || availPct < 18f -> "High"
                availPct < 36f -> "Moderate"
                else -> "Low"
            }
        }.getOrDefault("Low")
        val wakeHint = when {
            !charging && tempC >= 37f -> "Elevated idle heat — check background apps"
            autoSync && a11yList.size >= 2 -> "Sync + ${a11yList.size} a11y services active"
            autoSync && !batteryOptIgnored -> "Auto-Sync active (may wake during play)"
            else -> null
        }

        return TelemetrySnapshot(
            identity = identity,
            drivers = drivers,
            ramUsedGb = ramUsed,
            ramTotalGb = ramTotal,
            cpuUsagePercent = cpuPct,
            cpuFreqMhz = cpuMhz,
            cpuStatusNote = cpuNote,
            gpuUsagePercent = null,
            gpuStatusNote = "N/A on stock Android",
            storageFreeGb = storageFree,
            storageTotalGb = storageTotal,
            batteryPercent = batteryPct,
            isCharging = charging,
            temperatureCelsius = tempC,
            thermalLabel = thermalLabel,
            networkLabel = netLabel,
            isOnline = isOnline,
            pingMs = currentPingMs,
            jitterMs = jitterMs,
            hasLagSpike = hasLagSpike,
            isPinging = isPinging,
            dnsLabel = dnsLabel,
            isCloudflareDns = isCloudflare,
            refreshRateHz = hz,
            isDndActive = dndActive,
            batteryHealthLabel = healthLabel,
            batteryOptIgnored = batteryOptIgnored,
            dataSaverActive = dataSaver,
            autoSyncEnabled = autoSync,
            activeAccessibilityCount = a11yList.size,
            hasOverlayConflictRisk = overlaySelf || a11yList.size >= 2,
            isBluetoothAudio = btAudio,
            audioLatencyHint = audioHint,
            screenTimeoutSeconds = (timeoutMs / 1000).coerceAtLeast(15),
            isAutoBrightnessEnabled = autoBrightness,
            connectedController = controllerName,
            cachedAppPressureLabel = pressureLabel,
            wakeLockHint = wakeHint,
            isSampledFromDevice = true,
        )
    }

    /** Feature #16: 4-sample TCP ping & jitter burst to Cloudflare 1.1.1.1:443. */
    suspend fun measurePingAndJitter(): PingJitterResult = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Int>()
        repeat(4) {
            val start = SystemClock.elapsedRealtime()
            val ms = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("1.1.1.1", 443), 1400)
                }
                (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
            }.getOrNull()
            if (ms != null) samples.add(ms)
        }
        if (samples.isEmpty()) return@withContext PingJitterResult(packetLossPercent = 100, sampleCount = 0, hasLagSpike = true)
        val lossPct = (((4 - samples.size).coerceAtLeast(0)) * 25)
        val avg = samples.average().toInt()
        val min = samples.minOrNull() ?: avg
        val max = samples.maxOrNull() ?: avg
        val jitter = if (samples.size >= 2) {
            val diffs = samples.zipWithNext { a, b -> abs(b - a) }
            diffs.average().toInt()
        } else 0
        PingJitterResult(
            avgMs = avg,
            minMs = min,
            maxMs = max,
            jitterMs = jitter,
            packetLossPercent = lossPct,
            sampleCount = samples.size,
            hasLagSpike = jitter >= 25 || max >= 150 || lossPct > 0,
        )
    }

    /**
     * Read-only Graphics & Display profile helper (refresh rate, supported modes,
     * pixel resolution, thermal throttle status API 29+, and cached GPU renderer).
     */
    fun readDisplayGraphicsProfile(): DisplayGraphicsProfile {
        val drivers = cachedDrivers ?: DriverInfo()
        val hz = readRefreshRateHz()
        val supportedHz = readSupportedRefreshRates()
        val resolution = runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                "${bounds.width()} × ${bounds.height()} px"
            } else {
                val dm = DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay?.getRealMetrics(dm)
                "${dm.widthPixels} × ${dm.heightPixels} px"
            }
        }.getOrDefault("Unknown")

        val (thermalLabel, thermalSeverity) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                when (pm.currentThermalStatus) {
                    PowerManager.THERMAL_STATUS_NONE -> "None (Cool)" to 0
                    PowerManager.THERMAL_STATUS_LIGHT -> "Light" to 1
                    PowerManager.THERMAL_STATUS_MODERATE -> "Moderate" to 2
                    PowerManager.THERMAL_STATUS_SEVERE -> "Severe" to 3
                    PowerManager.THERMAL_STATUS_CRITICAL -> "Critical" to 3
                    PowerManager.THERMAL_STATUS_EMERGENCY,
                    PowerManager.THERMAL_STATUS_SHUTDOWN,
                    -> "Throttling!" to 3
                    else -> "Normal" to 0
                }
            }.getOrDefault("Normal" to 0)
        } else {
            "API 29+ req." to 0
        }

        return DisplayGraphicsProfile(
            refreshRateHz = hz,
            supportedRefreshRates = supportedHz,
            resolutionLabel = resolution,
            thermalStatusLabel = thermalLabel,
            thermalSeverity = thermalSeverity,
            gpuRenderer = drivers.glRenderer,
            vulkanLabel = drivers.vulkanLabel,
            driverFamily = drivers.driverFamily,
        )
    }

    private fun readSupportedRefreshRates(): List<Int> = runCatching {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        val modes = wm.defaultDisplay?.supportedModes ?: return listOf(readRefreshRateHz())
        modes.map { it.refreshRate.toInt() }.filter { it in 30..240 }.distinct().sorted()
            .ifEmpty { listOf(readRefreshRateHz()) }
    }.getOrDefault(listOf(60))

    fun openDndSettings() = safeOpenSettings(
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
        Intent(Settings.ACTION_SOUND_SETTINGS),
    )

    fun openDnsSettings() = safeOpenSettings(
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openDisplaySettings() = safeOpenSettings(
        Intent(Settings.ACTION_DISPLAY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openBatteryOptSettings() = safeOpenSettings(
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        },
    )

    fun openDataSaverSettings() = safeOpenSettings(
        Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        },
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
    )

    fun openSyncSettings() = safeOpenSettings(
        Intent(Settings.ACTION_SYNC_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openStorageSettings() = safeOpenSettings(
        Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openAccessibilitySettings() = safeOpenSettings(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openOverlaySettings() = safeOpenSettings(
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.fromParts("package", context.packageName, null)
        },
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        },
    )

    /**
     * Opens the selected game's Android App Details / Battery settings so the user
     * can safely exempt that game from Doze without restricted permissions.
     * Falls back to the system Battery Optimization list if the package isn't installed.
     */
    fun openAppBatteryOptSettings(packageName: String?) {
        val installed = !packageName.isNullOrBlank() && runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
        if (installed && packageName != null) {
            safeOpenSettings(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            )
        } else {
            openBatteryOptSettings()
        }
    }

    /** Opens Android Input / Pointer Speed settings safely with fallback to System Settings. */
    fun openPointerSpeedSettings() = safeOpenSettings(
        Intent(Settings.ACTION_INPUT_METHOD_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    /** Opens Edge-Touch / System Gesture Navigation settings safely. */
    fun openGestureNavSettings() = safeOpenSettings(
        Intent("android.settings.SYSTEM_NAVIGATION_SETTINGS"),
        Intent(Settings.ACTION_DISPLAY_SETTINGS),
    )

    private var activeFocusRequest: android.media.AudioFocusRequest? = null

    fun requestAudioFocusDuck(enable: Boolean): Boolean = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (enable) {
                val req = android.media.AudioFocusRequest.Builder(
                    android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                )
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_GAME)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setOnAudioFocusChangeListener { }
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                activeFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                activeFocusRequest = null
                true
            }
        } else {
            @Suppress("DEPRECATION")
            if (enable) {
                am.requestAudioFocus(
                    null,
                    android.media.AudioManager.STREAM_MUSIC,
                    android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
                ) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                am.abandonAudioFocus(null) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }
    }.getOrDefault(false)

    private fun safeOpenSettings(primary: Intent, fallback: Intent) {
        runCatching {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(primary)
        }.onFailure {
            runCatching {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
            }
        }
    }

    private fun readRamGb(): Pair<Float, Float> = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val total = info.totalMem / (1024f * 1024f * 1024f)
        val avail = info.availMem / (1024f * 1024f * 1024f)
        (total - avail).coerceAtLeast(0.1f) to total.coerceAtLeast(0.5f)
    }.getOrDefault(2.4f to 4.0f)

    private fun readStorageGb(): Pair<Float, Float> = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes / (1024f * 1024f * 1024f)
        val free = stat.availableBytes / (1024f * 1024f * 1024f)
        free.coerceAtLeast(0.1f) to total.coerceAtLeast(1f)
    }.getOrDefault(34.0f to 64.0f)

    private fun sampleCpuUsageBestEffort(): Pair<Int?, String> {
        return runCatching {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() }
                ?: return null to "OS Restricted"
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 5) return null to "OS Restricted"
            val user = parts[1].toLong()
            val nice = parts[2].toLong()
            val system = parts[3].toLong()
            val idle = parts[4].toLong()
            val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
            val total = user + nice + system + idle + iowait
            val idleAll = idle + iowait

            if (prevCpuTotal == 0L) {
                prevCpuTotal = total
                prevCpuIdle = idleAll
                return null to "Sampling…"
            }
            val diffTotal = (total - prevCpuTotal).coerceAtLeast(1L)
            val diffIdle = (idleAll - prevCpuIdle).coerceAtLeast(0L)
            prevCpuTotal = total
            prevCpuIdle = idleAll
            val pct = (((diffTotal - diffIdle) * 100f) / diffTotal).toInt().coerceIn(0, 100)
            pct to "Live /proc"
        }.getOrElse {
            null to "OS Restricted"
        }
    }

    private fun readCurrentCpuFreqMhz(): Int? = runCatching {
        val khz = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq").readText().trim().toLong()
        (khz / 1000L).toInt().takeIf { it > 0 }
    }.getOrNull()

    private fun readNetworkLabel(): Pair<String, Boolean> = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return "Offline" to false
        val caps = cm.getNetworkCapabilities(net) ?: return "Offline" to false
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet" to true
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val downKbps = caps.linkDownstreamBandwidthKbps
                (if (downKbps >= 80_000) "5G" else "4G") to true
            }
            else -> "Offline" to false
        }
    }.getOrDefault("Offline" to false)

    private fun readPrivateDnsStatus(): Pair<String, Boolean> = runCatching {
        val mode = Settings.Global.getString(context.contentResolver, "private_dns_mode")
        val spec = Settings.Global.getString(context.contentResolver, "private_dns_specifier")
        when {
            mode == "hostname" && !spec.isNullOrBlank() -> {
                val isCf = spec.contains("1.1.1.1") || spec.contains("one.one.one.one") || spec.contains("cloudflare")
                (if (isCf) "1.1.1.1" else spec.take(14)) to isCf
            }
            mode == "off" -> "DNS Off" to false
            else -> "Auto DNS" to false
        }
    }.getOrDefault("Auto DNS" to false)

    private fun readRefreshRateHz(): Int = runCatching {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay?.refreshRate?.toInt()?.coerceIn(30, 240) ?: 60
    }.getOrDefault(60)

    private fun readVulkanVersionLabel(): String {
        val pm = context.packageManager
        val features = pm.systemAvailableFeatures ?: return "OpenGL Only"
        val vk = features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }
            ?: return if (pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)) "Vulkan Supported" else "OpenGL Only"
        val major = (vk.version shr 22) and 0x3FF
        val minor = (vk.version shr 12) and 0x3FF
        return if (major > 0) "Vulkan $major.$minor" else "Vulkan"
    }

    private fun queryOffscreenGlInfo(): Triple<String, String, String>? = runCatching {
        val egl = javax.microedition.khronos.egl.EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        if (!egl.eglInitialize(display, version)) return null

        val attribs = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
            EGL10.EGL_SURFACE_TYPE, EGL10.EGL_PBUFFER_BIT,
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        if (!egl.eglChooseConfig(display, attribs, configs, 1, numConfig) || numConfig[0] == null) {
            egl.eglTerminate(display)
            return null
        }

        val ctxAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE) // EGL_CONTEXT_CLIENT_VERSION = 2
        val contextObj: EGLContext = egl.eglCreateContext(display, configs[0], EGL10.EGL_NO_CONTEXT, ctxAttribs)
        val surfAttribs = intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE)
        val surface = egl.eglCreatePbufferSurface(display, configs[0], surfAttribs)

        egl.eglMakeCurrent(display, surface, surface, contextObj)
        val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: "Unknown GPU"
        val vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: "System"
        val glVersion = GLES20.glGetString(GLES20.GL_VERSION)?.takeIf { it.isNotBlank() } ?: "OpenGL ES"

        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, contextObj)
        egl.eglTerminate(display)

        Triple(renderer, vendor, glVersion)
    }.getOrNull()
}
