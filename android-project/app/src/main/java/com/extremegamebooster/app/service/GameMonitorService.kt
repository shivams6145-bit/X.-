package com.extremegamebooster.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.extremegamebooster.app.ExtremeBoosterApp
import com.extremegamebooster.app.MainActivity
import com.extremegamebooster.app.R
import com.extremegamebooster.app.core.GameDetector
import com.extremegamebooster.app.core.GameOptimizerEngine
import com.extremegamebooster.app.core.RealTelemetryMonitor
import com.extremegamebooster.app.data.BoosterPreferences
import com.extremegamebooster.app.model.BoosterPreferencesState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Android 13–16 foreground service that detects supported game launches via
 * UsageStatsManager, activates user-configured optimizations automatically,
 * restores previous DND/Wi-Fi lock on exit, and optionally displays a minimal
 * real-time Choreographer frame-pacing + temperature overlay.
 */
class GameMonitorService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var telemetryMonitor: RealTelemetryMonitor
    private lateinit var optimizerEngine: GameOptimizerEngine
    private lateinit var gameDetector: GameDetector
    private lateinit var preferences: BoosterPreferences

    private var activeGamePkg: String? = null
    private var overlayView: TextView? = null
    private var windowManager: WindowManager? = null
    private var lastThermalAlertMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        telemetryMonitor = RealTelemetryMonitor(this)
        optimizerEngine = GameOptimizerEngine(this, telemetryMonitor)
        gameDetector = GameDetector(this)
        preferences = BoosterPreferences(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val notification = buildNotification("Monitoring for game launches")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startMonitoringLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_MANUAL_BOOST -> {
                scope.launch {
                    val prefs = preferences.state.first()
                    val report = optimizerEngine.runExtremeBoost(
                        activity = null,
                        prefs = prefs,
                        activeGamePackage = activeGamePkg
                    )
                    val delta = if (report.ramDeltaMb >= 0) "+${report.ramDeltaMb}" else "${report.ramDeltaMb}"
                    updateNotification("Boost complete ($delta MB RAM delta)")
                }
            }
        }
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        scope.launch {
            while (true) {
                val prefs = preferences.state.first()
                val telemetry = telemetryMonitor.sample(includePing = false)

                if (telemetry.thermal.severity.isElevated ||
                    (telemetry.thermal.batteryTempCelsius ?: 0f) >= prefs.thermalAdvisoryCelsius
                ) {
                    maybePostThermalAdvisory(
                        telemetry.thermal.batteryTempCelsius,
                        telemetry.thermal.severity.label
                    )
                }

                val ramFreeGb = String.format("%.1f GB", telemetry.memory.availableBytes / 1_073_741_824.0)
                val tempText = telemetry.thermal.batteryTempCelsius?.let { String.format("%.1f°C", it) } ?: "--°C"

                if (prefs.autoGameModeEnabled && gameDetector.hasUsageAccess()) {
                    val fg = gameDetector.getForegroundPackage()
                    val games = gameDetector
                        .discoverGames(prefs.customGamePackages, prefs.disabledGamePackages)
                        .filter { it.autoBoostEnabled }
                        .associateBy { it.packageName }

                    if (fg != null && fg in games && fg != activeGamePkg) {
                        activeGamePkg = fg
                        val gameLabel = games[fg]?.label ?: fg
                        optimizerEngine.runExtremeBoost(activity = null, prefs = prefs, activeGamePackage = fg)
                        updateNotification("Game Mode ON · $gameLabel · $ramFreeGb free · $tempText")
                        if (prefs.showFpsOverlay) {
                            launchOverlay(telemetry.fps.fps, telemetry.thermal.batteryTempCelsius)
                        }
                    } else if (fg != null && fg != applicationContext.packageName && fg !in games && activeGamePkg != null) {
                        // Game closed -> cleanly deactivate Game Mode and restore system state
                        activeGamePkg = null
                        optimizerEngine.restoreSessionState()
                        removeOverlay()
                        updateNotification("Standby · $ramFreeGb free · $tempText · ${telemetry.thermal.severity.label}")
                    } else if (activeGamePkg != null) {
                        val gameLabel = games[activeGamePkg]?.label ?: activeGamePkg
                        updateNotification("Game Mode ON · $gameLabel · $ramFreeGb free · $tempText")
                    } else {
                        updateNotification("Standby · $ramFreeGb free · $tempText · ${telemetry.thermal.severity.label}")
                    }
                } else {
                    updateNotification("Standby · $ramFreeGb free · $tempText (Grant Usage Access for auto-detect)")
                }

                if (prefs.showFpsOverlay && Settings.canDrawOverlays(this@GameMonitorService)) {
                    telemetryMonitor.startFrameMonitoring()
                    launchOverlay(telemetry.fps.fps, telemetry.thermal.batteryTempCelsius)
                } else {
                    telemetryMonitor.stopFrameMonitoring()
                    removeOverlay()
                }

                delay(2_500L)
            }
        }
    }

    private fun launchOverlay(fps: Float?, tempC: Float?) {
        scope.launch(Dispatchers.Main) {
            if (!Settings.canDrawOverlays(this@GameMonitorService)) return@launch
            if (overlayView == null) {
                val view = TextView(this@GameMonitorService).apply {
                    setBackgroundColor(Color.argb(210, 8, 10, 14))
                    setTextColor(Color.parseColor("#B6FF2E"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    setPadding(20, 10, 20, 10)
                    typeface = android.graphics.Typeface.MONOSPACE
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = 24
                    y = 96
                }
                runCatching {
                    windowManager?.addView(view, params)
                    overlayView = view
                }
            }
            val fpsText = fps?.let { "${it.toInt()} FPS" } ?: "-- FPS"
            val tempText = tempC?.let { String.format("%.1f°C", it) } ?: "--°C"
            overlayView?.text = "$fpsText · $tempText"
        }
    }

    private fun removeOverlay() {
        scope.launch(Dispatchers.Main) {
            overlayView?.let { runCatching { windowManager?.removeView(it) } }
            overlayView = null
        }
    }

    private fun maybePostThermalAdvisory(tempC: Float?, severity: String) {
        val now = System.currentTimeMillis()
        if (now - lastThermalAlertMs < 120_000L) return
        lastThermalAlertMs = now
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val tempLabel = tempC?.let { String.format("%.1f°C", it) } ?: severity
        val notification = NotificationCompat.Builder(this, ExtremeBoosterApp.CHANNEL_THERMAL_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Thermal safety limit active")
            .setContentText("Device thermal status: $severity ($tempLabel). Hardware protection remains active.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(THERMAL_NOTIFICATION_ID, notification)
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, GameMonitorService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val boostIntent = PendingIntent.getService(
            this, 2,
            Intent(this, GameMonitorService::class.java).apply { action = ACTION_MANUAL_BOOST },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, ExtremeBoosterApp.CHANNEL_GAME_MONITOR)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("EXTREME GAME BOOSTER")
            .setContentText(text)
            .setContentIntent(openIntent)
            .addAction(0, "Boost Now", boostIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        telemetryMonitor.stopFrameMonitoring()
        optimizerEngine.restoreSessionState()
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val NOTIFICATION_ID = 4010
        const val THERMAL_NOTIFICATION_ID = 4011
        const val ACTION_STOP = "com.extremegamebooster.app.STOP_MONITOR"
        const val ACTION_MANUAL_BOOST = "com.extremegamebooster.app.MANUAL_BOOST"

        fun start(context: Context) {
            val intent = Intent(context, GameMonitorService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GameMonitorService::class.java))
        }
    }
}
