package com.example.service

import android.content.Context
import android.content.SharedPreferences
import com.example.adb.AnimationScales
import com.example.adb.FocusSessionSnapshot
import com.example.adb.GameDownscalePreset
import com.example.adb.GameHardwareProfile
import com.example.adb.GameModeTarget
import com.example.adb.GraphicsDriverPipeline
import com.example.adb.OrientationLock
import com.example.adb.ResolutionPreset
import com.example.model.AppLanguage
import com.example.model.CpuFocusMode
import com.example.model.GameBoostPreset
import com.example.model.GameSensitivityPreset
import com.example.model.LauncherPreferences
import com.example.model.LibraryViewMode
import com.example.ui.theme.NeonThemeId
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Minimal SharedPreferences persistence for xCHAMi GameSpace:
 * - Blue Neon theme / custom accent, Lite Glass Mode, Keep Screen On, Orientation Lock
 * - Selected, Favorite, Last-Played, and Per-Game Boost Presets
 * - Original Animation Scales & FocusSessionSnapshot for Auto-Restore & Reboot-Recovery Guard
 */
class LauncherStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadPreferences(): LauncherPreferences {
        val hasAccent = prefs.contains(KEY_CUSTOM_ACCENT)
        return LauncherPreferences(
            themeId = NeonThemeId.fromId(prefs.getString(KEY_THEME_ID, "blue_neon_jelly") ?: "blue_neon_jelly"),
            customAccentHex = if (hasAccent) prefs.getLong(KEY_CUSTOM_ACCENT, 0xFF00D2FF) else null,
            isLiteGlassMode = prefs.getBoolean(KEY_LITE_GLASS, false),
            adaptiveGlassEnabled = prefs.getBoolean(KEY_ADAPTIVE_GLASS, true),
            language = AppLanguage.fromId(prefs.getString(KEY_APP_LANGUAGE, "en") ?: "en"),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, false),
            orientationLock = OrientationLock.entries.firstOrNull { it.id == prefs.getString(KEY_ORIENTATION, "auto") }
                ?: OrientationLock.AUTO,
            thermalCapCelsius = prefs.getInt(KEY_THERMAL_CAP_C, 42).coerceIn(38, 46),
            audioFocusDuckEnabled = prefs.getBoolean(KEY_AUDIO_DUCK, false),
            cpuFocusMode = CpuFocusMode.fromId(prefs.getString(KEY_CPU_FOCUS_MODE, "balanced") ?: "balanced"),
            autoDisableBlurOnLaunch = prefs.getBoolean(KEY_AUTO_DROP_BLUR, true),
            preferredRefreshRateHz = prefs.getInt(KEY_PREFERRED_HZ, 0).takeIf { it > 0 },
            tactileHaptics = prefs.getBoolean(KEY_HAPTICS, true),
            softClickSounds = prefs.getBoolean(KEY_SFX, true),
            preserveShaderCache = prefs.getBoolean(KEY_PRESERVE_SHADER_CACHE, true),
            thermalStepdownEnabled = prefs.getBoolean(KEY_THERMAL_STEPDOWN_ON, true),
            thermalStepdownTargetC = prefs.getInt(KEY_THERMAL_STEPDOWN_C, 40).coerceIn(40, 42),
        )
    }

    fun savePreferences(p: LauncherPreferences) {
        prefs.edit().apply {
            putString(KEY_THEME_ID, p.themeId.id)
            if (p.customAccentHex != null) putLong(KEY_CUSTOM_ACCENT, p.customAccentHex) else remove(KEY_CUSTOM_ACCENT)
            putBoolean(KEY_LITE_GLASS, p.isLiteGlassMode)
            putBoolean(KEY_ADAPTIVE_GLASS, p.adaptiveGlassEnabled)
            putString(KEY_APP_LANGUAGE, p.language.id)
            putBoolean(KEY_KEEP_SCREEN_ON, p.keepScreenOn)
            putString(KEY_ORIENTATION, p.orientationLock.id)
            putInt(KEY_THERMAL_CAP_C, p.thermalCapCelsius)
            putBoolean(KEY_AUDIO_DUCK, p.audioFocusDuckEnabled)
            putString(KEY_CPU_FOCUS_MODE, p.cpuFocusMode.id)
            putBoolean(KEY_AUTO_DROP_BLUR, p.autoDisableBlurOnLaunch)
            if (p.preferredRefreshRateHz != null) putInt(KEY_PREFERRED_HZ, p.preferredRefreshRateHz) else remove(KEY_PREFERRED_HZ)
            putBoolean(KEY_HAPTICS, p.tactileHaptics)
            putBoolean(KEY_SFX, p.softClickSounds)
            putBoolean(KEY_PRESERVE_SHADER_CACHE, p.preserveShaderCache)
            putBoolean(KEY_THERMAL_STEPDOWN_ON, p.thermalStepdownEnabled)
            putInt(KEY_THERMAL_STEPDOWN_C, p.thermalStepdownTargetC.coerceIn(40, 42))
        }.apply()
    }

    fun loadSelectedPackages(): Set<String> =
        prefs.getStringSet(KEY_SELECTED_GAMES, null)?.toSet() ?: DEFAULT_SEEDED_PACKAGES

    fun saveSelectedPackages(pkgs: Set<String>) {
        prefs.edit().putStringSet(KEY_SELECTED_GAMES, pkgs).apply()
    }

    fun loadFavoritePackages(): Set<String> =
        prefs.getStringSet(KEY_FAV_GAMES, null)?.toSet() ?: DEFAULT_FAV_PACKAGES

    fun saveFavoritePackages(pkgs: Set<String>) {
        prefs.edit().putStringSet(KEY_FAV_GAMES, pkgs).apply()
    }

    fun loadLastPlayedPackage(): String? = prefs.getString(KEY_LAST_PLAYED, "com.dts.freefireth")

    fun saveLastPlayedPackage(pkg: String) {
        prefs.edit().putString(KEY_LAST_PLAYED, pkg).apply()
    }

    fun loadGamePresets(): Map<String, GameBoostPreset> {
        val raw = prefs.getString(KEY_GAME_PRESETS, null) ?: return defaultPresets()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, GameBoostPreset.fromId(obj.optString(k))) }
            }
        }.getOrElse { defaultPresets() }
    }

    fun saveGamePresets(map: Map<String, GameBoostPreset>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.id) }
        prefs.edit().putString(KEY_GAME_PRESETS, obj.toString()).apply()
    }

    fun loadSensitivityPresets(): Map<String, GameSensitivityPreset> {
        val raw = prefs.getString(KEY_SENSITIVITY_JSON, null) ?: return defaultSensitivityPresets()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { pkg ->
                    val o = root.optJSONObject(pkg) ?: return@forEach
                    put(
                        pkg,
                        GameSensitivityPreset(
                            general = o.optInt("general", 95).coerceIn(0, 200),
                            redDot = o.optInt("redDot", 85).coerceIn(0, 200),
                            scope = o.optInt("scope", 70).coerceIn(0, 200),
                            note = o.optString("note", ""),
                        ),
                    )
                }
            }
        }.getOrElse { defaultSensitivityPresets() }
    }

    fun saveSensitivityPresets(map: Map<String, GameSensitivityPreset>) {
        val root = JSONObject()
        map.forEach { (pkg, preset) ->
            val o = JSONObject()
            o.put("general", preset.general)
            o.put("redDot", preset.redDot)
            o.put("scope", preset.scope)
            o.put("note", preset.note)
            root.put(pkg, o)
        }
        prefs.edit().putString(KEY_SENSITIVITY_JSON, root.toString()).apply()
    }

    private fun defaultSensitivityPresets(): Map<String, GameSensitivityPreset> = mapOf(
        "com.dts.freefireth" to GameSensitivityPreset(general = 100, redDot = 92, scope = 78, note = "Crisp drag-headshot tuning"),
        "com.mojang.minecraftpe" to GameSensitivityPreset(general = 85, redDot = 80, scope = 70, note = "Balanced touch camera"),
    )

    fun loadRecentRamDeltas(): List<Int> {
        val raw = prefs.getString(KEY_RAM_DELTAS, null) ?: return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.takeLast(5)
    }

    fun saveRecentRamDeltas(list: List<Int>) {
        prefs.edit().putString(KEY_RAM_DELTAS, list.takeLast(5).joinToString(",")).apply()
    }

    fun loadGameThermalCeilings(): Map<String, Int> {
        val raw = prefs.getString(KEY_GAME_THERMAL_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optInt(k, 42).coerceIn(38, 44)) }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveGameThermalCeilings(map: Map<String, Int>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v.coerceIn(38, 44)) }
        prefs.edit().putString(KEY_GAME_THERMAL_JSON, obj.toString()).apply()
    }

    fun loadHardwareProfiles(): Map<String, GameHardwareProfile> {
        val raw = prefs.getString(KEY_HARDWARE_PROFILES_JSON, null) ?: return defaultHardwareProfiles()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                root.keys().forEach { pkg ->
                    val o = root.optJSONObject(pkg) ?: return@forEach
                    val scaleVal = o.optDouble("animScale", 0.5).toFloat().coerceIn(0f, 1f)
                    put(
                        pkg,
                        GameHardwareProfile(
                            gameMode = GameModeTarget.fromId(o.optString("gameMode", "standard")),
                            downscale = GameDownscalePreset.fromId(o.optString("downscale", "native")),
                            driver = GraphicsDriverPipeline.fromId(o.optString("driver", "default")),
                            animScales = AnimationScales(scaleVal, scaleVal, scaleVal),
                            whitelistPreset = o.optString("whitelistPreset", "None").ifBlank { "None" },
                        ),
                    )
                }
            }
        }.getOrElse { defaultHardwareProfiles() }
    }

    fun saveHardwareProfiles(map: Map<String, GameHardwareProfile>) {
        val root = JSONObject()
        map.forEach { (pkg, p) ->
            val o = JSONObject()
            o.put("gameMode", p.gameMode.id)
            o.put("downscale", p.downscale.id)
            o.put("driver", p.driver.id)
            o.put("animScale", p.animScales.windowScale.toDouble())
            o.put("whitelistPreset", p.whitelistPreset)
            root.put(pkg, o)
        }
        prefs.edit().putString(KEY_HARDWARE_PROFILES_JSON, root.toString()).apply()
    }

    private fun defaultHardwareProfiles(): Map<String, GameHardwareProfile> = mapOf(
        "com.dts.freefireth" to GameHardwareProfile(
            gameMode = GameModeTarget.PERFORMANCE,
            downscale = GameDownscalePreset.R85,
            driver = GraphicsDriverPipeline.GAME_DRIVER,
            animScales = AnimationScales(0f, 0f, 0f),
            whitelistPreset = "Social",
        ),
        "com.mojang.minecraftpe" to GameHardwareProfile(
            gameMode = GameModeTarget.STANDARD,
            downscale = GameDownscalePreset.NATIVE,
            driver = GraphicsDriverPipeline.DEFAULT,
            animScales = AnimationScales(0.5f, 0.5f, 0.5f),
            whitelistPreset = "None",
        ),
    )

    fun loadLibraryViewMode(): LibraryViewMode =
        LibraryViewMode.fromId(prefs.getString(KEY_LIBRARY_VIEW_MODE, "list") ?: "list")

    fun saveLibraryViewMode(mode: LibraryViewMode) {
        prefs.edit().putString(KEY_LIBRARY_VIEW_MODE, mode.id).apply()
    }

    fun loadCustomCovers(): Map<String, String> {
        val raw = prefs.getString(KEY_CUSTOM_COVERS_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k ->
                    val path = obj.optString(k, "")
                    if (path.isNotBlank()) put(k, path)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveCustomCovers(map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_CUSTOM_COVERS_JSON, obj.toString()).apply()
    }

    fun loadHiddenPackages(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN_GAMES, emptySet())?.toSet() ?: emptySet()

    fun saveHiddenPackages(pkgs: Set<String>) {
        prefs.edit().putStringSet(KEY_HIDDEN_GAMES, pkgs).apply()
    }

    fun hasVaultPin(): Boolean = !prefs.getString(KEY_VAULT_PIN_HASH, null).isNullOrBlank()

    fun setVaultPin(pin: String) {
        val clean = pin.filter(Char::isDigit).take(6)
        if (clean.length < 4) return
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val hashHex = sha256Hex(saltHex + clean)
        prefs.edit()
            .putString(KEY_VAULT_PIN_SALT, saltHex)
            .putString(KEY_VAULT_PIN_HASH, hashHex)
            .apply()
    }

    fun verifyVaultPin(pin: String): Boolean {
        val saltHex = prefs.getString(KEY_VAULT_PIN_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_VAULT_PIN_HASH, null) ?: return false
        val candidateHash = sha256Hex(saltHex + pin.filter(Char::isDigit))
        return MessageDigest.isEqual(savedHash.toByteArray(), candidateHash.toByteArray())
    }

    fun clearVaultPin() {
        prefs.edit()
            .remove(KEY_VAULT_PIN_SALT)
            .remove(KEY_VAULT_PIN_HASH)
            .apply()
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun exportBackupJson(): String {
        val p = loadPreferences()
        val root = JSONObject().apply {
            put("schema", 1)
            put("app", "xCHAMi GameSpace")
            put("preferences", JSONObject().apply {
                put("themeId", p.themeId.id)
                if (p.customAccentHex != null) put("customAccentHex", p.customAccentHex)
                put("isLiteGlassMode", p.isLiteGlassMode)
                put("keepScreenOn", p.keepScreenOn)
                put("orientationLock", p.orientationLock.id)
                put("thermalCapCelsius", p.thermalCapCelsius)
                put("audioFocusDuckEnabled", p.audioFocusDuckEnabled)
                put("cpuFocusMode", p.cpuFocusMode.id)
                put("autoDisableBlurOnLaunch", p.autoDisableBlurOnLaunch)
                if (p.preferredRefreshRateHz != null) put("preferredRefreshRateHz", p.preferredRefreshRateHz)
                put("tactileHaptics", p.tactileHaptics)
                put("softClickSounds", p.softClickSounds)
            })
            put("libraryViewMode", loadLibraryViewMode().id)
            put("selectedPackages", JSONArray(loadSelectedPackages().toList()))
            put("favoritePackages", JSONArray(loadFavoritePackages().toList()))
            put("hiddenPackages", JSONArray(loadHiddenPackages().toList()))
            put("gamePresets", JSONObject().apply { loadGamePresets().forEach { (k, v) -> put(k, v.id) } })
            put("thermalCeilings", JSONObject().apply { loadGameThermalCeilings().forEach { (k, v) -> put(k, v) } })
            put("sensitivity", JSONObject().apply {
                loadSensitivityPresets().forEach { (pkg, s) ->
                    put(pkg, JSONObject().apply {
                        put("general", s.general)
                        put("redDot", s.redDot)
                        put("scope", s.scope)
                        put("note", s.note)
                    })
                }
            })
            put("hardwareProfiles", JSONObject().apply {
                loadHardwareProfiles().forEach { (pkg, hp) ->
                    put(pkg, JSONObject().apply {
                        put("gameMode", hp.gameMode.id)
                        put("downscale", hp.downscale.id)
                        put("driver", hp.driver.id)
                        put("animScale", hp.animScales.windowScale.toDouble())
                        put("whitelistPreset", hp.whitelistPreset)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun importBackupJson(raw: String): Boolean = runCatching {
        val root = JSONObject(raw)
        if (root.optString("app") != "xCHAMi GameSpace") return false
        root.optJSONObject("preferences")?.let { o ->
            val current = loadPreferences()
            val accent = if (o.has("customAccentHex")) o.optLong("customAccentHex") else null
            savePreferences(
                current.copy(
                    themeId = NeonThemeId.fromId(o.optString("themeId", current.themeId.id)),
                    customAccentHex = accent,
                    isLiteGlassMode = o.optBoolean("isLiteGlassMode", current.isLiteGlassMode),
                    keepScreenOn = o.optBoolean("keepScreenOn", current.keepScreenOn),
                    orientationLock = OrientationLock.entries.firstOrNull { it.id == o.optString("orientationLock") } ?: current.orientationLock,
                    thermalCapCelsius = o.optInt("thermalCapCelsius", current.thermalCapCelsius).coerceIn(38, 46),
                    audioFocusDuckEnabled = o.optBoolean("audioFocusDuckEnabled", current.audioFocusDuckEnabled),
                    cpuFocusMode = CpuFocusMode.fromId(o.optString("cpuFocusMode", current.cpuFocusMode.id)),
                    autoDisableBlurOnLaunch = o.optBoolean("autoDisableBlurOnLaunch", current.autoDisableBlurOnLaunch),
                    preferredRefreshRateHz = o.optInt("preferredRefreshRateHz", 0).takeIf { it > 0 },
                    tactileHaptics = o.optBoolean("tactileHaptics", current.tactileHaptics),
                    softClickSounds = o.optBoolean("softClickSounds", current.softClickSounds),
                ),
            )
        }
        root.optString("libraryViewMode", "").takeIf { it.isNotBlank() }?.let {
            saveLibraryViewMode(LibraryViewMode.fromId(it))
        }
        root.optJSONArray("selectedPackages")?.let { arr ->
            val set = buildSet {
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
            if (set.isNotEmpty()) saveSelectedPackages(set)
        }
        root.optJSONArray("favoritePackages")?.let { arr ->
            val set = buildSet {
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
            saveFavoritePackages(set)
        }
        root.optJSONArray("hiddenPackages")?.let { arr ->
            val set = buildSet {
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
            }
            saveHiddenPackages(set)
        }
        root.optJSONObject("gamePresets")?.let { o ->
            saveGamePresets(buildMap { o.keys().forEach { k -> put(k, GameBoostPreset.fromId(o.optString(k))) } })
        }
        root.optJSONObject("thermalCeilings")?.let { o ->
            saveGameThermalCeilings(buildMap { o.keys().forEach { k -> put(k, o.optInt(k, 42).coerceIn(38, 44)) } })
        }
        root.optJSONObject("sensitivity")?.let { o ->
            saveSensitivityPresets(
                buildMap {
                    o.keys().forEach { pkg ->
                        val s = o.optJSONObject(pkg) ?: return@forEach
                        put(
                            pkg,
                            GameSensitivityPreset(
                                general = s.optInt("general", 95).coerceIn(0, 200),
                                redDot = s.optInt("redDot", 85).coerceIn(0, 200),
                                scope = s.optInt("scope", 70).coerceIn(0, 200),
                                note = s.optString("note", "").take(60),
                            ),
                        )
                    }
                },
            )
        }
        root.optJSONObject("hardwareProfiles")?.let { o ->
            saveHardwareProfiles(
                buildMap {
                    o.keys().forEach { pkg ->
                        val hp = o.optJSONObject(pkg) ?: return@forEach
                        val sc = hp.optDouble("animScale", 0.5).toFloat().coerceIn(0f, 1f)
                        put(
                            pkg,
                            GameHardwareProfile(
                                gameMode = GameModeTarget.fromId(hp.optString("gameMode", "standard")),
                                downscale = GameDownscalePreset.fromId(hp.optString("downscale", "native")),
                                driver = GraphicsDriverPipeline.fromId(hp.optString("driver", "default")),
                                animScales = AnimationScales(sc, sc, sc),
                                whitelistPreset = hp.optString("whitelistPreset", "None").ifBlank { "None" },
                            ),
                        )
                    }
                },
            )
        }
        true
    }.getOrDefault(false)

    fun loadAnimationSnapshot(): AnimationScales? {
        if (!prefs.getBoolean(KEY_HAS_ANIM_SNAP, false)) return null
        return AnimationScales(
            windowScale = prefs.getFloat(KEY_SNAP_WIN, 1.0f),
            transitionScale = prefs.getFloat(KEY_SNAP_TRANS, 1.0f),
            animatorScale = prefs.getFloat(KEY_SNAP_ANIM, 1.0f),
        )
    }

    fun saveAnimationSnapshot(snapshot: AnimationScales?) {
        prefs.edit().apply {
            if (snapshot == null) putBoolean(KEY_HAS_ANIM_SNAP, false)
            else {
                putBoolean(KEY_HAS_ANIM_SNAP, true)
                putFloat(KEY_SNAP_WIN, snapshot.windowScale)
                putFloat(KEY_SNAP_TRANS, snapshot.transitionScale)
                putFloat(KEY_SNAP_ANIM, snapshot.animatorScale)
            }
        }.apply()
    }

    fun loadFocusSessionSnapshot(): FocusSessionSnapshot? {
        val pkg = prefs.getString(KEY_FOCUS_PKG, null) ?: return null
        return FocusSessionSnapshot(
            activeForPackage = pkg,
            savedAtUptimeMillis = prefs.getLong(KEY_FOCUS_UPTIME, 0L),
            originalScales = AnimationScales(
                windowScale = prefs.getFloat(KEY_FOCUS_WIN, 1f),
                transitionScale = prefs.getFloat(KEY_FOCUS_TRANS, 1f),
                animatorScale = prefs.getFloat(KEY_FOCUS_ANIM, 1f),
            ),
            originalResolution = ResolutionPreset.entries.firstOrNull { it.id == prefs.getString(KEY_FOCUS_RES, "native") }
                ?: ResolutionPreset.NATIVE,
            originalOrientation = OrientationLock.entries.firstOrNull { it.id == prefs.getString(KEY_FOCUS_ORIENT, "auto") }
                ?: OrientationLock.AUTO,
            preBoostRamUsedMb = prefs.getInt(KEY_FOCUS_RAM_MB, 0),
            preBoostTempC = prefs.getFloat(KEY_FOCUS_TEMP_C, 32f),
            originalSyncEnabled = prefs.getBoolean(KEY_FOCUS_SYNC, true),
            originalDensityDpi = prefs.getInt(KEY_FOCUS_DPI, 0).takeIf { it > 0 },
            originalNetPolicyRestricted = prefs.getBoolean(KEY_FOCUS_NETPOLICY, false),
            originalDriverPipeline = GraphicsDriverPipeline.fromId(prefs.getString(KEY_FOCUS_DRIVER, "default") ?: "default"),
            originalDownscaleApplied = prefs.getBoolean(KEY_FOCUS_DOWNSCALE_APPLIED, false),
        )
    }

    fun saveFocusSessionSnapshot(snap: FocusSessionSnapshot?) {
        prefs.edit().apply {
            if (snap == null) remove(KEY_FOCUS_PKG)
            else {
                putString(KEY_FOCUS_PKG, snap.activeForPackage)
                putLong(KEY_FOCUS_UPTIME, snap.savedAtUptimeMillis)
                putFloat(KEY_FOCUS_WIN, snap.originalScales.windowScale)
                putFloat(KEY_FOCUS_TRANS, snap.originalScales.transitionScale)
                putFloat(KEY_FOCUS_ANIM, snap.originalScales.animatorScale)
                putString(KEY_FOCUS_RES, snap.originalResolution.id)
                putString(KEY_FOCUS_ORIENT, snap.originalOrientation.id)
                putInt(KEY_FOCUS_RAM_MB, snap.preBoostRamUsedMb)
                putFloat(KEY_FOCUS_TEMP_C, snap.preBoostTempC)
                putBoolean(KEY_FOCUS_SYNC, snap.originalSyncEnabled)
                if (snap.originalDensityDpi != null) putInt(KEY_FOCUS_DPI, snap.originalDensityDpi) else remove(KEY_FOCUS_DPI)
                putBoolean(KEY_FOCUS_NETPOLICY, snap.originalNetPolicyRestricted)
                putString(KEY_FOCUS_DRIVER, snap.originalDriverPipeline.id)
                putBoolean(KEY_FOCUS_DOWNSCALE_APPLIED, snap.originalDownscaleApplied)
            }
        }.apply()
    }

    private fun defaultPresets(): Map<String, GameBoostPreset> = mapOf(
        "com.dts.freefireth" to GameBoostPreset.MAX_FOCUS,
        "com.mojang.minecraftpe" to GameBoostPreset.BALANCED,
        "com.tgc.sky.android" to GameBoostPreset.BALANCED,
        "com.noodlecake.altosodyssey" to GameBoostPreset.BATTERY,
    )

    companion object {
        private const val PREFS_NAME = "xchami_gamespace_core_prefs"
        private const val KEY_THEME_ID = "theme_id"
        private const val KEY_CUSTOM_ACCENT = "custom_accent_hex"
        private const val KEY_LITE_GLASS = "lite_glass_mode"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_ORIENTATION = "orientation_lock"
        private const val KEY_HAPTICS = "tactile_haptics"
        private const val KEY_SFX = "soft_click_sfx"
        private const val KEY_SELECTED_GAMES = "selected_games"
        private const val KEY_FAV_GAMES = "favorite_games"
        private const val KEY_LAST_PLAYED = "last_played_pkg"
        private const val KEY_GAME_PRESETS = "game_presets_json"
        private const val KEY_HAS_ANIM_SNAP = "has_anim_snapshot"
        private const val KEY_SNAP_WIN = "snap_win_scale"
        private const val KEY_SNAP_TRANS = "snap_trans_scale"
        private const val KEY_SNAP_ANIM = "snap_anim_scale"
        private const val KEY_FOCUS_PKG = "focus_pkg"
        private const val KEY_FOCUS_UPTIME = "focus_uptime"
        private const val KEY_FOCUS_WIN = "focus_win"
        private const val KEY_FOCUS_TRANS = "focus_trans"
        private const val KEY_FOCUS_ANIM = "focus_anim"
        private const val KEY_FOCUS_RES = "focus_res"
        private const val KEY_FOCUS_ORIENT = "focus_orient"
        private const val KEY_FOCUS_RAM_MB = "focus_ram_mb"
        private const val KEY_FOCUS_TEMP_C = "focus_temp_c"
        private const val KEY_FOCUS_SYNC = "focus_sync_enabled"
        private const val KEY_THERMAL_CAP_C = "thermal_cap_celsius"
        private const val KEY_AUDIO_DUCK = "audio_focus_duck_enabled"
        private const val KEY_CPU_FOCUS_MODE = "cpu_focus_mode"
        private const val KEY_AUTO_DROP_BLUR = "auto_drop_blur_on_launch"
        private const val KEY_PREFERRED_HZ = "preferred_refresh_rate_hz"
        private const val KEY_SENSITIVITY_JSON = "game_sensitivity_json"
        private const val KEY_RAM_DELTAS = "recent_ram_deltas_csv"
        private const val KEY_GAME_THERMAL_JSON = "game_thermal_ceilings_json"
        private const val KEY_FOCUS_DPI = "focus_original_dpi"
        private const val KEY_LIBRARY_VIEW_MODE = "library_view_mode"
        private const val KEY_CUSTOM_COVERS_JSON = "custom_covers_json"
        private const val KEY_HIDDEN_GAMES = "hidden_games"
        private const val KEY_VAULT_PIN_SALT = "vault_pin_salt"
        private const val KEY_VAULT_PIN_HASH = "vault_pin_hash"
        private const val KEY_HARDWARE_PROFILES_JSON = "hardware_profiles_json"
        private const val KEY_FOCUS_NETPOLICY = "focus_netpolicy"
        private const val KEY_FOCUS_DRIVER = "focus_driver"
        private const val KEY_FOCUS_DOWNSCALE_APPLIED = "focus_downscale_applied"
        private const val KEY_ADAPTIVE_GLASS = "adaptive_glass_enabled"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_PRESERVE_SHADER_CACHE = "preserve_shader_cache"
        private const val KEY_THERMAL_STEPDOWN_ON = "thermal_stepdown_enabled"
        private const val KEY_THERMAL_STEPDOWN_C = "thermal_stepdown_target_c"

        val DEFAULT_SEEDED_PACKAGES = setOf(
            "com.dts.freefireth",
            "com.mojang.minecraftpe",
            "com.tgc.sky.android",
            "com.noodlecake.altosodyssey",
        )
        val DEFAULT_FAV_PACKAGES = setOf(
            "com.dts.freefireth",
            "com.mojang.minecraftpe",
        )
    }
}
