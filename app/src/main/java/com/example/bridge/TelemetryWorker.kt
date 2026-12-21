package com.example.bridge

import com.example.adb.DisplayGraphicsProfile
import com.example.model.TelemetrySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zero-jank lifecycle-bound Kotlin worker executing telemetry reads & parsing strictly on
 * [Dispatchers.IO]. Cancels and terminates its active job immediately on game launch (`onPause`)
 * so zero CPU cycles are stolen from the active game.
 */
class TelemetryWorker(
    private val bridge: NativeTelemetryBridge,
    private val onSample: (TelemetrySnapshot, DisplayGraphicsProfile) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    private val _workerStatus = MutableStateFlow("Idle")
    val workerStatus: StateFlow<String> = _workerStatus.asStateFlow()

    fun start(
        intervalMs: Long = 3500L,
        pingProvider: () -> Triple<Int?, Int?, Boolean>,
        isPingingProvider: () -> Boolean,
    ) {
        if (pollingJob?.isActive == true) return
        _workerStatus.value = "Active (IO)"
        pollingJob = scope.launch {
            while (isActive) {
                val (ping, jitter, spike) = pingProvider()
                val snap = bridge.readSnapshot(ping, isPingingProvider(), jitter, spike)
                val display = bridge.readDisplayGraphicsProfile()
                onSample(snap, display)
                delay(intervalMs)
            }
        }
    }

    fun pauseAndTerminate() {
        val wasRunning = pollingJob?.isActive == true
        pollingJob?.cancel()
        pollingJob = null
        _workerStatus.value = if (wasRunning) "Terminated (onPause)" else "Idle"
    }

    fun destroy() {
        pauseAndTerminate()
        scope.cancel()
    }
}
