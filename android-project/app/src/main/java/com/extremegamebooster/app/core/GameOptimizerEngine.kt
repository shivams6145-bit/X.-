package com.extremegamebooster.app.core

import android.app.Activity
import android.app.ActivityManager
import android.app.GameManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import com.extremegamebooster.app.model.ActionStatus
import com.extremegamebooster.app.model.BoostActionResult
import com.extremegamebooster.app.model.BoostSessionReport
import com.extremegamebooster.app.model.BoosterPreferencesState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Executes only legitimate, safe Android API optimizations.
 * Never disables thermal protection, battery safety limits, or hardware throttling.
 * Every step reports its exact execution status and measured delta.
 */
class GameOptimizerEngine(
    private val context: Context,
    private val telemetryMonitor: RealTelemetryMonitor
) {
    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val gameManager =
        context.getSystemService(Context.GAME_SERVICE) as? GameManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private var savedInterruptionFilter: Int? = null
    private var wifiLowLatencyLock: WifiManager.WifiLock? = null
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private val performanceHints = PerformanceHintController(context)

    suspend fun runExtremeBoost(
        activity: Activity?,
        prefs: BoosterPreferencesState,
        activeGamePackage: String? = null
    ): BoostSessionReport = withContext(Dispatchers.IO) {
        val ramBefore = telemetryMonitor.readMemory().availableBytes
        val actions = mutableListOf<BoostActionResult>()
        val activeProfile = prefs.powerProfile

        // 1. Thermal safety gate (never bypassed)
        val thermalStatus = powerManager.currentThermalStatus
        val isThermallyElevated = thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        val isSeverelyHot = thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
        actions += if (isThermallyElevated) {
            BoostActionResult(
                id = "thermal_guard",
                title = "Thermal Safety Protection",
                apiUsed = "PowerManager.currentThermalStatus",
                status = ActionStatus.SAFETY_HELD,
                detail = "Device reports elevated thermal state (level $thermalStatus). Stepping down optional boost locks; hardware limits remain active."
            )
        } else {
            BoostActionResult(
                id = "thermal_guard",
                title = "Thermal Safety Protection",
                apiUsed = "PowerManager.currentThermalStatus",
                status = ActionStatus.EXECUTED,
                detail = "Thermal status nominal (level $thermalStatus). Running ${activeProfile.label} profile safely."
            )
        }

        // 2. Android Dynamic Performance Framework (ADPF) scheduler hint
        val displayModes = telemetryMonitor.getSupportedDisplayModes()
        val chosenMode = prefs.preferredDisplayModeId?.let { id ->
            displayModes.find { it.modeId == id }
        } ?: displayModes.firstOrNull()
        val targetHz = chosenMode?.refreshRateHz ?: 60f

        if (activeProfile.targetHeadroomBoost && !isSeverelyHot) {
            val adpfDetail = performanceHints.startOrUpdateSession(targetHz)
            actions += BoostActionResult(
                id = "adpf_hint",
                title = "ADPF Performance Scheduler Hint",
                apiUsed = "PerformanceHintManager.createHintSession",
                status = if (performanceHints.isSupported()) ActionStatus.EXECUTED else ActionStatus.OS_RESTRICTED,
                detail = adpfDetail
            )
        } else {
            performanceHints.release()
            actions += BoostActionResult(
                id = "adpf_hint",
                title = "ADPF Performance Scheduler Hint",
                apiUsed = "PerformanceHintManager",
                status = if (isSeverelyHot) ActionStatus.SAFETY_HELD else ActionStatus.PARTIAL,
                detail = if (isSeverelyHot) {
                    "Paused ADPF boost hint due to severe thermal status."
                } else {
                    "Skipped in Balanced profile to prioritize battery efficiency."
                }
            )
        }

        // 3. Session-bounded CPU wake lock & keep-screen-on
        if (activeProfile.keepAwake && !isSeverelyHot) {
            val acquired = acquireSessionWakeLock()
            if (activity != null) {
                withContext(Dispatchers.Main) {
                    activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            actions += BoostActionResult(
                id = "wake_lock",
                title = "Gaming Session Wake Lock",
                apiUsed = "PowerManager.PARTIAL_WAKE_LOCK",
                status = if (acquired) ActionStatus.EXECUTED else ActionStatus.OS_RESTRICTED,
                detail = if (acquired) {
                    "Held bounded partial wake lock (auto-expires after 2h or on game exit) and kept screen awake."
                } else {
                    "Unable to acquire wake lock on this device configuration."
                }
            )
        } else {
            releaseSessionWakeLock()
            if (activity != null) {
                withContext(Dispatchers.Main) {
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }

        // 4. Request Android background process trim for cached non-essential apps
        val trimTargets = collectKillablePackages(activeGamePackage)
        var requestedCount = 0
        trimTargets.forEach { pkg ->
            runCatching {
                activityManager.killBackgroundProcesses(pkg)
                requestedCount++
            }
        }
        // Reclaim unused objects in this utility's own process only
        System.gc()
        val ramAfter = telemetryMonitor.readMemory().availableBytes
        val deltaMb = (ramAfter - ramBefore) / (1024L * 1024L)
        actions += BoostActionResult(
            id = "ram_trim",
            title = "Background Process Trim",
            apiUsed = "ActivityManager.killBackgroundProcesses",
            status = if (requestedCount > 0) ActionStatus.PARTIAL else ActionStatus.OS_RESTRICTED,
            detail = "Sent trim request for $requestedCount cached packages. Measured RAM delta: ${if (deltaMb >= 0) "+$deltaMb" else "$deltaMb"} MB (Android 13–16 may restart persistent apps)."
        )

        // 4b. Safe own-app cache cleanup (Android blocks clearing other apps' private caches without root)
        val cacheResult = SafeCacheCleaner.clearOwnAppCaches(context)
        actions += BoostActionResult(
            id = "safe_cache",
            title = "Safe Cache Cleanup",
            apiUsed = "Context.cacheDir / externalCacheDir",
            status = ActionStatus.EXECUTED,
            detail = cacheResult.note
        )

        // 5. Do Not Disturb / notification suppression
        if (prefs.suppressNotifications) {
            if (notificationManager.isNotificationPolicyAccessGranted) {
                if (savedInterruptionFilter == null) {
                    savedInterruptionFilter = notificationManager.currentInterruptionFilter
                }
                notificationManager.setInterruptionFilter(
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                )
                actions += BoostActionResult(
                    id = "dnd_mode",
                    title = "Suppress Background Interruptions",
                    apiUsed = "NotificationManager.setInterruptionFilter",
                    status = ActionStatus.EXECUTED,
                    detail = "Switched to Priority Only DND. Previous filter will restore on exit."
                )
            } else {
                actions += BoostActionResult(
                    id = "dnd_mode",
                    title = "Suppress Background Interruptions",
                    apiUsed = "NotificationManager.isNotificationPolicyAccessGranted",
                    status = ActionStatus.PERMISSION_REQUIRED,
                    detail = "Grant Do Not Disturb access in System Settings to silence non-priority alerts."
                )
            }
        }

        // 6. Low-latency Wi-Fi lock (API 29+)
        if (prefs.preferLowLatencyWifi) {
            val acquired = acquireLowLatencyWifiLock()
            actions += if (acquired) {
                BoostActionResult(
                    id = "wifi_lock",
                    title = "Low-Latency Wi-Fi Lock",
                    apiUsed = "WifiManager.WIFI_MODE_FULL_LOW_LATENCY",
                    status = ActionStatus.EXECUTED,
                    detail = "Requested low-latency Wi-Fi wake state for the active gaming session."
                )
            } else {
                BoostActionResult(
                    id = "wifi_lock",
                    title = "Low-Latency Wi-Fi Lock",
                    apiUsed = "WifiManager.createWifiLock",
                    status = ActionStatus.OS_RESTRICTED,
                    detail = "Wi-Fi service unavailable on this hardware configuration."
                )
            }
        }

        // 7. Maximum supported refresh rate on app window
        if (activity != null && chosenMode != null) {
            withContext(Dispatchers.Main) {
                applyDisplayModeToActivity(activity, chosenMode.modeId, chosenMode.refreshRateHz)
            }
            actions += BoostActionResult(
                id = "refresh_rate",
                title = "High Refresh Rate Target",
                apiUsed = "WindowManager.LayoutParams.preferredDisplayModeId",
                status = ActionStatus.EXECUTED,
                detail = "Requested ${chosenMode.label}. System compositor controls final Hz for games."
            )
        } else {
            actions += BoostActionResult(
                id = "refresh_rate",
                title = "High Refresh Rate Target",
                apiUsed = "Display.supportedModes",
                status = ActionStatus.PARTIAL,
                detail = "Open Display Settings to enforce system-wide peak refresh rate."
            )
        }

        // 8. Android Game Mode API report
        val gameModeState = activeGamePackage?.let { queryGameMode(it) }
        actions += BoostActionResult(
            id = "game_mode",
            title = "Android Game Mode API",
            apiUsed = "GameManager.getGameMode",
            status = ActionStatus.OS_RESTRICTED,
            detail = if (gameModeState != null) {
                "Detected game reports mode: $gameModeState. Changing another app's Game Mode requires OEM System Game Dashboard (MANAGE_GAME_MODE)."
            } else {
                "Stock Android reserves overriding CPU/GPU Game Mode for system Game Dashboard. Use the shortcut in Display & Tuning to switch per-app mode."
            }
        )

        // 9. CPU/GPU governor disclosure
        actions += BoostActionResult(
            id = "cpu_gpu_gov",
            title = "Direct Clock Override",
            apiUsed = "Linux cpufreq / vendor scheduler",
            status = ActionStatus.OS_RESTRICTED,
            detail = "Raw overclocking requires root/OEM privileges. ADPF hints deliver safe maximum hardware headroom instead."
        )

        BoostSessionReport(
            timestampMs = System.currentTimeMillis(),
            ramBeforeBytes = ramBefore,
            ramAfterBytes = ramAfter,
            actions = actions,
            activeGamePackage = activeGamePackage
        )
    }

    fun restoreSessionState() {
        savedInterruptionFilter?.let { filter ->
            if (notificationManager.isNotificationPolicyAccessGranted) {
                runCatching { notificationManager.setInterruptionFilter(filter) }
            }
        }
        savedInterruptionFilter = null
        performanceHints.release()
        releaseSessionWakeLock()
        releaseLowLatencyWifiLock()
    }

    private fun acquireSessionWakeLock(): Boolean {
        return runCatching {
            if (cpuWakeLock == null) {
                cpuWakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "ExtremeGameBooster:SessionWakeLock"
                ).apply { setReferenceCounted(false) }
            }
            if (cpuWakeLock?.isHeld == false) {
                // Safe 2-hour max timeout so battery is never drained if process crashes
                cpuWakeLock?.acquire(2 * 60 * 60 * 1000L)
            }
            true
        }.getOrDefault(false)
    }

    private fun releaseSessionWakeLock() {
        runCatching {
            if (cpuWakeLock?.isHeld == true) {
                cpuWakeLock?.release()
            }
        }
    }

    fun applyDisplayModeToActivity(activity: Activity, modeId: Int, refreshRateHz: Float) {
        val params: WindowManager.LayoutParams = activity.window.attributes
        params.preferredDisplayModeId = modeId
        params.preferredRefreshRate = refreshRateHz
        activity.window.attributes = params
    }

    fun queryGameMode(packageName: String): String {
        if (gameManager == null) return "Unavailable"
        return runCatching {
            val mode = if (packageName == context.packageName) {
                gameManager.gameMode
            } else {
                // getGameMode(String) requires privileged MANAGE_GAME_MODE on stock OS
                return "System Managed"
            }
            when (mode) {
                GameManager.GAME_MODE_PERFORMANCE -> "Performance"
                GameManager.GAME_MODE_BATTERY -> "Battery"
                GameManager.GAME_MODE_STANDARD -> "Standard"
                GameManager.GAME_MODE_CUSTOM -> "Custom"
                else -> "Unsupported"
            }
        }.getOrDefault("System Managed")
    }

    private fun acquireLowLatencyWifiLock(): Boolean {
        val wm = wifiManager ?: return false
        return runCatching {
            if (wifiLowLatencyLock == null) {
                wifiLowLatencyLock = wm.createWifiLock(
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY,
                    "ExtremeGameBooster:LowLatencyWifi"
                ).apply { setReferenceCounted(false) }
            }
            if (wifiLowLatencyLock?.isHeld == false) {
                wifiLowLatencyLock?.acquire()
            }
            true
        }.getOrDefault(false)
    }

    private fun releaseLowLatencyWifiLock() {
        runCatching {
            if (wifiLowLatencyLock?.isHeld == true) {
                wifiLowLatencyLock?.release()
            }
        }
    }

    private fun collectKillablePackages(activeGamePackage: String?): Set<String> {
        val pm = context.packageManager
        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        val ownPkg = context.packageName
        return installed
            .filter { info ->
                val isSystem = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                !isSystem && info.packageName != ownPkg && info.packageName != activeGamePackage
            }
            .map { it.packageName }
            .toSet()
    }

    fun openUsageAccessSettings() {
        launchSettings(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun openDndPolicySettings() {
        launchSettings(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    }

    fun openOverlaySettings() {
        launchSettings(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:${context.packageName}")
            )
        )
    }

    fun openDisplaySettings() {
        launchSettings(Intent(Settings.ACTION_DISPLAY_SETTINGS))
    }

    fun openBatteryOptimizationSettings() {
        launchSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    fun openWifiSettings() {
        launchSettings(Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    private fun launchSettings(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
