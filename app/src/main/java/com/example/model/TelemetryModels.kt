package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class DeviceIdentity(
    val manufacturer: String = "Android",
    val model: String = "Device",
    val androidVersion: String = "14",
    val apiLevel: Int = 34,
    val socName: String = "Unknown SoC",
    val cpuCores: Int = 8,
    val isSocExact: Boolean = false,
)

@Immutable
data class DriverInfo(
    val glRenderer: String = "Probing…",
    val glVendor: String = "System",
    val glVersion: String = "OpenGL ES",
    val vulkanLabel: String = "Checking…",
    val driverFamily: String = "System",
    val isDriverBlocked: Boolean = false,
    val cachedAtLabel: String = "Pending",
)

@Immutable
data class TelemetrySnapshot(
    val identity: DeviceIdentity = DeviceIdentity(),
    val drivers: DriverInfo = DriverInfo(),
    // Memory
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 4f,
    // CPU (best-effort; null when SELinux blocks /proc/stat on Android 8+)
    val cpuUsagePercent: Int? = null,
    val cpuFreqMhz: Int? = null,
    val cpuStatusNote: String = "Sampled",
    // GPU (stock unrooted Android does not expose GPU utilization)
    val gpuUsagePercent: Int? = null,
    val gpuStatusNote: String = "N/A on stock Android",
    // Storage
    val storageFreeGb: Float = 0f,
    val storageTotalGb: Float = 64f,
    // Battery & Thermal
    val batteryPercent: Int = 85,
    val isCharging: Boolean = false,
    val temperatureCelsius: Float = 32.0f,
    val thermalLabel: String = "Cool",
    // Network & DNS
    val networkLabel: String = "Wi-Fi",
    val isOnline: Boolean = true,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val hasLagSpike: Boolean = false,
    val isPinging: Boolean = false,
    val dnsLabel: String = "Auto",
    val isCloudflareDns: Boolean = false,
    // Display & System
    val refreshRateHz: Int = 60,
    val isDndActive: Boolean = false,
    val batteryHealthLabel: String = "Good",
    val batteryOptIgnored: Boolean = false,
    val dataSaverActive: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val activeAccessibilityCount: Int = 0,
    val hasOverlayConflictRisk: Boolean = false,
    val isBluetoothAudio: Boolean = false,
    val audioLatencyHint: String = "Speaker / Wired (Low Latency)",
    val screenTimeoutSeconds: Int = 60,
    val isAutoBrightnessEnabled: Boolean = true,
    val connectedController: String? = null,
    val cachedAppPressureLabel: String = "Low",
    val wakeLockHint: String? = null,
    val networkRouteChanged: Boolean = false,
    val previousNetworkLabel: String? = null,
    val isSampledFromDevice: Boolean = true,
) {
    val isChargingHeatRisk: Boolean
        get() = isCharging && temperatureCelsius >= 36.0f

    val isLowStoragePagingRisk: Boolean
        get() = storageFreeGb < 6.0f || (storageTotalGb > 0f && (storageFreeGb / storageTotalGb) < 0.10f)

    val ramFraction: Float
        get() = (ramUsedGb / ramTotalGb.coerceAtLeast(0.5f)).coerceIn(0f, 1f)

    val ramPercent: Int
        get() = (ramFraction * 100f).toInt().coerceIn(0, 100)

    val storageUsedGb: Float
        get() = (storageTotalGb - storageFreeGb).coerceAtLeast(0f)

    val storageFraction: Float
        get() = (storageUsedGb / storageTotalGb.coerceAtLeast(1f)).coerceIn(0f, 1f)
}

enum class QuickOrientation(val label: String) {
    AUTO("Auto"),
    LANDSCAPE("Land"),
    PORTRAIT("Port"),
}
