package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class ShadeAction(val intentAction: String, val label: String) {
    RECORD_TOGGLE("com.example.shade.RECORD_TOGGLE", "Record"),
    SCREENSHOT("com.example.shade.SCREENSHOT", "Screenshot"),
    RAM_TRIM("com.example.shade.RAM_TRIM", "RAM Trim"),
    BG_KILLER("com.example.shade.BG_KILLER", "Stop BG Apps"),
    FPS_READOUT("com.example.shade.FPS_READOUT", "FPS Check"),
    COOLDOWN_5M("com.example.shade.COOLDOWN_5M", "Cooldown 5m"),
    DND_TOGGLE("com.example.shade.DND_TOGGLE", "DND"),
    BRIGHTNESS_LOCK("com.example.shade.BRIGHTNESS_LOCK", "Brightness"),
    ORIENTATION_TOGGLE("com.example.shade.ORIENTATION_TOGGLE", "Orient Lock"),
    PING_CLOUDFLARE("com.example.shade.PING_CLOUDFLARE", "Ping 1.1.1.1"),
    ANIM_FLIP("com.example.shade.ANIM_FLIP", "Anim 0x/1x"),
    PANIC_RESTORE("com.example.shade.PANIC_RESTORE", "Panic Restore"),
}

data class GameShadeSnapshot(
    val isActive: Boolean = false,
    val gameTitle: String = "GameSpace",
    val packageName: String = "",
    val tempC: Float = 0f,
    val pingMs: Int? = null,
    val ramFreedText: String? = null,
    val fpsSummary: String = "gfxinfo ready",
    val isRecording: Boolean = false,
    val recordStartedRealtimeMs: Long = 0L,
    val isDndOn: Boolean = false,
    val orientationLabel: String = "Auto",
    val animScaleLabel: String = "0.5x",
    val cooldownActive: Boolean = false,
    val statusLine: String = "Tap actions or open shade panel for all 12 tools",
)

object GameShadeBus {
    private val _actions = MutableSharedFlow<ShadeAction>(extraBufferCapacity = 16)
    val actions: SharedFlow<ShadeAction> = _actions.asSharedFlow()

    private val _snapshot = MutableStateFlow(GameShadeSnapshot())
    val snapshot: StateFlow<GameShadeSnapshot> = _snapshot.asStateFlow()

    fun emit(action: ShadeAction) {
        _actions.tryEmit(action)
    }

    fun update(transform: (GameShadeSnapshot) -> GameShadeSnapshot) {
        _snapshot.update(transform)
    }
}

/**
 * Low-overhead persistent Ongoing Notification Control Shade for xCHAMi GameSpace.
 * - Strictly Blue Neon / Cyan (#00D2FF) accent metadata, zero ads, no heavy Compose rendering in shade.
 * - Uses Android 14+ compliant `specialUse` foreground service type (never starts `mediaProjection`
 *   without explicit user consent from MediaProjectionManager).
 * - Exposes all 12 in-game actions via immutable PendingIntents and deep-link to the Shade Panel.
 */
class GameShadeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_GAME_TITLE) ?: "Active Game"
                val pkg = intent.getStringExtra(EXTRA_GAME_PKG) ?: ""
                val tempC = intent.getFloatExtra(EXTRA_TEMP_C, 0f)
                val ping = intent.getIntExtra(EXTRA_PING_MS, -1).takeIf { it >= 0 }
                GameShadeBus.update {
                    it.copy(
                        isActive = true,
                        gameTitle = title,
                        packageName = pkg,
                        tempC = tempC,
                        pingMs = ping,
                        statusLine = "In-game shade active • Blue Neon Guard",
                    )
                }
                startForegroundCompat(buildNotification(GameShadeBus.snapshot.value))
            }
            ACTION_UPDATE -> {
                if (GameShadeBus.snapshot.value.isActive) {
                    notifyUpdated(GameShadeBus.snapshot.value)
                }
            }
            ACTION_STOP -> {
                stopShadeAndDismiss()
                return START_NOT_STICKY
            }
            else -> {
                val matched = ShadeAction.entries.firstOrNull { it.intentAction == action }
                if (matched != null) {
                    if (matched == ShadeAction.RECORD_TOGGLE) {
                        GameShadeBus.update { s ->
                            val nextRec = !s.isRecording
                            s.copy(
                                isRecording = nextRec,
                                recordStartedRealtimeMs = if (nextRec) SystemClock.elapsedRealtime() else 0L,
                                statusLine = if (nextRec) "Recording timer started (grant MediaProjection prompt)" else "Recording stopped",
                            )
                        }
                    }
                    if (matched == ShadeAction.PANIC_RESTORE) {
                        GameShadeBus.emit(ShadeAction.PANIC_RESTORE)
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(EXTRA_OPEN_SHADE_PANEL, false)
                        }
                        runCatching { startActivity(openIntent) }
                        stopShadeAndDismiss()
                        return START_NOT_STICKY
                    }
                    GameShadeBus.emit(matched)
                    if (GameShadeBus.snapshot.value.isActive) {
                        notifyUpdated(GameShadeBus.snapshot.value)
                    }
                } else {
                    startForegroundCompat(buildNotification(GameShadeBus.snapshot.value))
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        GameShadeBus.update { it.copy(isActive = false, isRecording = false, recordStartedRealtimeMs = 0L) }
        super.onDestroy()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun notifyUpdated(snap: GameShadeSnapshot) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(snap))
    }

    private fun stopShadeAndDismiss() {
        GameShadeBus.update { it.copy(isActive = false, isRecording = false, recordStartedRealtimeMs = 0L) }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "In-Game Control Shade",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Persistent low-overhead game tools inside the notification shade."
                enableLights(true)
                lightColor = Color.parseColor("#00D2FF")
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(snap: GameShadeSnapshot): Notification {
        val thermalFlag = if (snap.tempC >= 42f) " • ⚠ ${String.format(Locale.US, "%.1f°C", snap.tempC)}" else if (snap.tempC > 0f) " • ${String.format(Locale.US, "%.1f°C", snap.tempC)}" else ""
        val pingFlag = snap.pingMs?.let { " • ${it}ms" } ?: ""
        val recPrefix = if (snap.isRecording) "● REC • " else ""
        val title = "${recPrefix}xCHAMi GameSpace — ${snap.gameTitle}"
        val contentLine = buildString {
            append(snap.statusLine)
            snap.ramFreedText?.let { append(" • $it") }
            append(thermalFlag)
            append(pingFlag)
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_SHADE_PANEL, true)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val style = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)
            .addLine("1. Rec: ${if (snap.isRecording) "Active" else "Off"} • 2. Screenshot • 3. RAM: ${snap.ramFreedText ?: "Tap Trim"}")
            .addLine("4. BG Killer • 5. FPS: ${snap.fpsSummary}")
            .addLine("6. Thermal: ${if (snap.tempC >= 42f) "ALERT ≥42°C" else "OK"}${if (snap.cooldownActive) " (5m timer)" else ""} • 7. DND: ${if (snap.isDndOn) "On" else "Off"}")
            .addLine("8. Brightness • 9. Orient: ${snap.orientationLabel} • 10. Ping 1.1.1.1${pingFlag}")
            .addLine("11. Anim: ${snap.animScaleLabel} • 12. Panic Restore & Exit")

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shade_gamepad)
            .setColor(Color.parseColor("#00D2FF"))
            .setContentTitle(title)
            .setContentText(contentLine)
            .setStyle(style)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPending)
            .apply {
                if (snap.isRecording && snap.recordStartedRealtimeMs > 0L) {
                    setUsesChronometer(true)
                    setWhen(System.currentTimeMillis() - (SystemClock.elapsedRealtime() - snap.recordStartedRealtimeMs))
                }
            }
            // Android allows up to 3 direct action buttons per notification shade card
            .addAction(0, "RAM Trim", actionPendingIntent(ShadeAction.RAM_TRIM, 201))
            .addAction(0, if (snap.isRecording) "Stop Rec" else "Record", actionPendingIntent(ShadeAction.RECORD_TOGGLE, 202))
            .addAction(0, "Panic Reset", actionPendingIntent(ShadeAction.PANIC_RESTORE, 203))
            .build()
    }

    private fun actionPendingIntent(action: ShadeAction, reqCode: Int): PendingIntent {
        val intent = Intent(this, GameShadeService::class.java).setAction(action.intentAction)
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ID = "xchami_game_shade_channel"
        const val NOTIF_ID = 7401
        const val ACTION_START = "com.example.shade.START"
        const val ACTION_UPDATE = "com.example.shade.UPDATE"
        const val ACTION_STOP = "com.example.shade.STOP"
        const val EXTRA_GAME_TITLE = "extra_game_title"
        const val EXTRA_GAME_PKG = "extra_game_pkg"
        const val EXTRA_TEMP_C = "extra_temp_c"
        const val EXTRA_PING_MS = "extra_ping_ms"
        const val EXTRA_OPEN_SHADE_PANEL = "extra_open_shade_panel"

        fun start(context: Context, gameTitle: String, packageName: String, tempC: Float, pingMs: Int?) {
            val intent = Intent(context, GameShadeService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GAME_TITLE, gameTitle)
                putExtra(EXTRA_GAME_PKG, packageName)
                putExtra(EXTRA_TEMP_C, tempC)
                if (pingMs != null) putExtra(EXTRA_PING_MS, pingMs)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun refresh(context: Context) {
            if (!GameShadeBus.snapshot.value.isActive) return
            val intent = Intent(context, GameShadeService::class.java).setAction(ACTION_UPDATE)
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, GameShadeService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }
    }
}
