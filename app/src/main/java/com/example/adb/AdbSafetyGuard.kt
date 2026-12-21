package com.example.adb

/**
 * Safety guardrails enforced BEFORE any command reaches the ADB/Binder worker.
 * - Blocks all system-critical, telephony, launcher, and input packages from `am force-stop`.
 * - Rejects destructive commands (`pm uninstall`, `pm clear`, `rm`, `reboot`, `su`, `setenforce`, etc.).
 * - Allows strictly reversible global animation scale tuning, safe bounded `wm size`,
 *   whitelisted force-stop, and read-only diagnostic queries.
 */
object AdbSafetyGuard {

    private val BLOCKED_PREFIXES = listOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.server",
        "com.android.settings",
        "com.android.providers.",
        "com.android.shell",
        "com.android.keychain",
        "com.android.networkstack",
        "com.android.bluetooth",
        "com.android.nfc",
        "com.android.inputmethod",
        "com.android.stk",
        "com.android.carrierdefaultapp",
        "com.android.carrierconfig",
        "com.android.cellbroadcastreceiver",
        "com.android.telecom",
        "com.android.telephony",
        "com.android.ims",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.webview",
        "com.google.android.inputmethod",
        "com.google.android.dialer",
        "com.google.android.ims",
        "com.samsung.android.honeyboard",
        "com.touchtype.swiftkey",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oppo.launcher",
        "com.coloros.launcher",
        "com.vivo.launcher",
    )

    private val LOCKED_KEYWORDS = listOf(
        "inputmethod", "keyboard", "honeyboard", "swiftkey", "gboard",
        "telephony", "carrier", "telecom", "cellbroadcast", "simapp", "stk",
    )

    private val FORBIDDEN_SUBSTRINGS = listOf(
        "pm uninstall",
        "pm disable",
        "pm clear",
        "rm ",
        "rm -",
        "reboot",
        "setenforce",
        "chmod",
        "chown",
        "dd ",
        "mkfs",
        "su ",
        "sh -c",
        ";",
        "&&",
        "||",
        "|",
        ">",
        "<",
        "`",
        "$(",
    )

    private val SAFE_SCALE_KEYS = setOf(
        "window_animation_scale",
        "transition_animation_scale",
        "animator_duration_scale",
    )

    private val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val WM_SIZE_REGEX = Regex("^wm size (\\d{3,4})x(\\d{3,4})$")
    private val WM_DENSITY_REGEX = Regex("^wm density (\\d{3})$")

    private val SAFE_DRIVER_KEYS = setOf(
        "updatable_driver_production_opt_in_apps",
        "updatable_driver_production_opt_out_apps",
        "angle_gl_driver_selection_pkgs",
        "angle_gl_driver_selection_values",
    )

    private val SAFE_DOWNSCALE_RATIOS = setOf("0.7", "0.8", "0.85", "0.9", "disable")
    private val GFXINFO_REGEX = Regex("^dumpsys gfxinfo ([a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+) framestats$")

    fun isBlockedSystemPackage(packageName: String, selfPackageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        if (pkg.isBlank() || pkg == selfPackageName.lowercase()) return true
        if (BLOCKED_PREFIXES.any { prefix ->
                if (prefix.endsWith(".")) pkg.startsWith(prefix) else pkg == prefix || pkg.startsWith("$prefix.")
            }
        ) return true
        return LOCKED_KEYWORDS.any { pkg.contains(it) }
    }

    sealed class ValidationResult {
        data object Allowed : ValidationResult()
        data class Blocked(val reason: String) : ValidationResult()
    }

    fun validateCommand(rawCommand: String, selfPackageName: String): ValidationResult {
        val cmd = rawCommand.trim()
        if (cmd.isEmpty()) return ValidationResult.Blocked("Empty command")

        val lower = cmd.lowercase()
        FORBIDDEN_SUBSTRINGS.forEach { bad ->
            if (lower.contains(bad)) {
                return ValidationResult.Blocked("Rejected unsafe token: '$bad'")
            }
        }

        // 1. Read-only diagnostics
        if (
            cmd == "wm size" ||
            cmd == "getprop ro.build.version.release" ||
            cmd.startsWith("dumpsys thermalservice") ||
            cmd == "dumpsys package dexopt" ||
            cmd == "cmd netpolicy get restrict-background"
        ) {
            return ValidationResult.Allowed
        }
        GFXINFO_REGEX.matchEntire(cmd)?.let { match ->
            val pkg = match.groupValues[1]
            return if (PACKAGE_REGEX.matches(pkg)) ValidationResult.Allowed
            else ValidationResult.Blocked("Invalid package name '$pkg'")
        }

        // 2. Safe ART/Dexopt speed-profile compilation check (non-critical packages only)
        if (cmd.startsWith("cmd package compile -m speed-profile ")) {
            val pkg = cmd.removePrefix("cmd package compile -m speed-profile ").trim()
            if (!PACKAGE_REGEX.matches(pkg)) return ValidationResult.Blocked("Invalid package name '$pkg'")
            if (isBlockedSystemPackage(pkg, selfPackageName)) {
                return ValidationResult.Blocked("System package '$pkg' excluded from dexopt profile helper")
            }
            return ValidationResult.Allowed
        }

        // 3. Safe Android GameManager mode & downscale engine (non-critical packages only)
        if (cmd.startsWith("cmd game mode ")) {
            val parts = cmd.removePrefix("cmd game mode ").trim().split(Regex("\\s+"))
            if (parts.size != 2) return ValidationResult.Blocked("Invalid cmd game syntax")
            val mode = parts[0]
            val pkg = parts[1]
            if (mode !in setOf("standard", "performance", "battery", "reset")) {
                return ValidationResult.Blocked("Unsupported game mode '$mode'")
            }
            if (!PACKAGE_REGEX.matches(pkg) || isBlockedSystemPackage(pkg, selfPackageName)) {
                return ValidationResult.Blocked("Invalid or protected package '$pkg'")
            }
            return ValidationResult.Allowed
        }
        if (cmd.startsWith("cmd game downscale ")) {
            val parts = cmd.removePrefix("cmd game downscale ").trim().split(Regex("\\s+"))
            if (parts.size != 2) return ValidationResult.Blocked("Invalid cmd game downscale syntax")
            val ratio = parts[0]
            val pkg = parts[1]
            if (ratio !in SAFE_DOWNSCALE_RATIOS) {
                return ValidationResult.Blocked("Unsupported downscale ratio '$ratio'")
            }
            if (!PACKAGE_REGEX.matches(pkg) || isBlockedSystemPackage(pkg, selfPackageName)) {
                return ValidationResult.Blocked("Invalid or protected package '$pkg'")
            }
            return ValidationResult.Allowed
        }

        // 3b. Safe background-data isolation via cmd netpolicy
        if (cmd == "cmd netpolicy set restrict-background true" || cmd == "cmd netpolicy set restrict-background false") {
            return ValidationResult.Allowed
        }

        // 4. Safe bounded adaptive resolution & opt-in DPI/density downscale / reset
        if (cmd == "wm size reset" || cmd == "wm density" || cmd == "wm density reset") return ValidationResult.Allowed
        WM_DENSITY_REGEX.matchEntire(cmd)?.let { match ->
            val dpi = match.groupValues[1].toIntOrNull() ?: return ValidationResult.Blocked("Invalid density")
            return if (dpi in 240..640) ValidationResult.Allowed
            else ValidationResult.Blocked("Density $dpi dpi outside safe range (240–640)")
        }
        WM_SIZE_REGEX.matchEntire(cmd)?.let { match ->
            val w = match.groupValues[1].toIntOrNull() ?: return ValidationResult.Blocked("Invalid width")
            val h = match.groupValues[2].toIntOrNull() ?: return ValidationResult.Blocked("Invalid height")
            val validPortrait = w in 540..2560 && h in 960..4096
            val validLandscape = h in 540..2560 && w in 960..4096
            return if (validPortrait || validLandscape) ValidationResult.Allowed
            else ValidationResult.Blocked("Resolution ${w}x${h} outside safe bounds")
        }

        // 5. Animation scale & updatable game driver / ANGLE settings get/put (reversible global keys only)
        if (cmd.startsWith("settings get global ")) {
            val key = cmd.removePrefix("settings get global ").trim()
            return if (key in SAFE_SCALE_KEYS || key in SAFE_DRIVER_KEYS) ValidationResult.Allowed
            else ValidationResult.Blocked("Key '$key' is outside safe global allowlist")
        }
        if (cmd.startsWith("settings put global ")) {
            val parts = cmd.removePrefix("settings put global ").trim().split(Regex("\\s+"), limit = 2)
            if (parts.size != 2) return ValidationResult.Blocked("Invalid settings put syntax")
            val key = parts[0]
            val rawVal = parts[1].trim()
            if (key in SAFE_DRIVER_KEYS) {
                if (rawVal.isEmpty() || rawVal == "\"\"" || rawVal == "null") return ValidationResult.Allowed
                val tokens = rawVal.split(",").map { it.trim() }
                val valid = if (key == "angle_gl_driver_selection_values") {
                    tokens.all { it in setOf("default", "angle", "native") }
                } else {
                    tokens.all { PACKAGE_REGEX.matches(it) && !isBlockedSystemPackage(it, selfPackageName) }
                }
                return if (valid) ValidationResult.Allowed
                else ValidationResult.Blocked("Invalid driver preference value '$rawVal'")
            }
            val value = rawVal.toFloatOrNull() ?: return ValidationResult.Blocked("Non-numeric scale value")
            if (key !in SAFE_SCALE_KEYS) return ValidationResult.Blocked("Key '$key' is not allowlisted")
            if (value < 0f || value > 2f) return ValidationResult.Blocked("Scale $value out of safe range (0.0–2.0)")
            return ValidationResult.Allowed
        }

        // 6. Whitelisted non-critical background app force-stop
        if (cmd.startsWith("am force-stop ")) {
            val pkg = cmd.removePrefix("am force-stop ").trim()
            if (!PACKAGE_REGEX.matches(pkg)) return ValidationResult.Blocked("Invalid package name '$pkg'")
            if (isBlockedSystemPackage(pkg, selfPackageName)) {
                return ValidationResult.Blocked("System-critical package '$pkg' is protected")
            }
            return ValidationResult.Allowed
        }

        return ValidationResult.Blocked("Command is not in the safe allowlist")
    }
}
