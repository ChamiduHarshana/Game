package com.example.bridge

import com.example.adb.GfxFrameStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

/**
 * True Android `dumpsys gfxinfo <pkg> framestats` parser.
 * Computes real FPS, 1% Low FPS, Janky Frame %, and normalized frame times (ms).
 * Never fabricates fake FPS numbers when UID 2000 ADB output is unavailable.
 */
object GfxInfoParser {

    private val totalFramesRegex = Regex("Total frames rendered:\\s*(\\d+)")
    private val jankyFramesRegex = Regex("Janky frames:\\s*(\\d+)\\s*\\(([0-9.]+)%\\)")
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun parse(packageName: String, rawOutput: String, isLiveAdb: Boolean): GfxFrameStats {
        val now = timeFmt.format(Date())
        if (!isLiveAdb || rawOutput.isBlank() || rawOutput.startsWith("[PREVIEW]") || rawOutput.startsWith("[ERROR]") || rawOutput.startsWith("[TIMEOUT]") || rawOutput.startsWith("[BLOCKED]")) {
            return GfxFrameStats(
                packageName = packageName,
                sampledAtLabel = now,
                avgFps = null,
                low1PercentFps = null,
                jankyPercent = null,
                totalFrames = 0,
                jankyFrames = 0,
                frameTimesMs = emptyList(),
                isLiveAdb = false,
                statusNote = "UID 2000 ADB binder required for live gfxinfo framestats",
            )
        }

        val totalFrames = totalFramesRegex.find(rawOutput)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val jankMatch = jankyFramesRegex.find(rawOutput)
        val jankyFrames = jankMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val parsedJankPct = jankMatch?.groupValues?.get(2)?.toFloatOrNull()

        val frameTimes = extractFrameTimesMs(rawOutput)
        val avgFps = if (frameTimes.isNotEmpty()) {
            val avgMs = frameTimes.average().toFloat().coerceAtLeast(1f)
            (1000f / avgMs).coerceIn(1f, 240f)
        } else null

        val low1Fps = if (frameTimes.size >= 5) {
            val sortedDesc = frameTimes.sortedDescending()
            val idx = ceil(sortedDesc.size * 0.01).toInt().coerceIn(1, sortedDesc.size) - 1
            val p99Ms = sortedDesc[idx].coerceAtLeast(1f)
            (1000f / p99Ms).coerceIn(1f, 240f)
        } else null

        val jankyPct = parsedJankPct ?: if (totalFrames > 0) {
            (jankyFrames.toFloat() / totalFrames.toFloat()) * 100f
        } else null

        val sparkline = downsample(frameTimes, maxPoints = 24)

        return GfxFrameStats(
            packageName = packageName,
            sampledAtLabel = now,
            avgFps = avgFps,
            low1PercentFps = low1Fps,
            jankyPercent = jankyPct,
            totalFrames = totalFrames,
            jankyFrames = jankyFrames,
            frameTimesMs = sparkline,
            isLiveAdb = true,
            statusNote = if (frameTimes.isNotEmpty()) {
                "Parsed ${frameTimes.size} framestats samples"
            } else {
                "Summary parsed (open game to populate framestats)"
            },
        )
    }

    private fun extractFrameTimesMs(raw: String): List<Float> {
        val start = raw.indexOf("---PROFILEDATA---")
        if (start < 0) return emptyList()
        val end = raw.indexOf("---PROFILEDATA---", start + 17)
        val block = if (end > start) raw.substring(start, end) else raw.substring(start)

        val durations = mutableListOf<Float>()
        block.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("Flags") || trimmed.startsWith("---")) return@forEach
            val cols = trimmed.split(",")
            if (cols.size < 14) return@forEach
            val flags = cols[0].toLongOrNull() ?: return@forEach
            if (flags != 0L) return@forEach // skip non-drawn / outlier frames
            val intendedVsyncNs = cols[1].toLongOrNull() ?: return@forEach
            val frameCompletedNs = cols[13].toLongOrNull() ?: return@forEach
            if (intendedVsyncNs <= 0L || frameCompletedNs <= intendedVsyncNs) return@forEach
            val ms = (frameCompletedNs - intendedVsyncNs) / 1_000_000f
            if (ms in 1f..250f) durations.add(ms)
        }
        return durations
    }

    private fun downsample(values: List<Float>, maxPoints: Int): List<Float> {
        if (values.size <= maxPoints) return values
        val step = values.size.toFloat() / maxPoints.toFloat()
        return List(maxPoints) { i ->
            values[(i * step).toInt().coerceIn(0, values.lastIndex)]
        }
    }
}
