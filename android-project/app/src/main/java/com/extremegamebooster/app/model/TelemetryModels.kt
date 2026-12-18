package com.extremegamebooster.app.model

import android.os.Build

enum class ThermalSeverity(val label: String, val isElevated: Boolean) {
    NONE("Nominal", false),
    LIGHT("Light", false),
    MODERATE("Moderate", true),
    SEVERE("Severe", true),
    CRITICAL("Critical", true),
    EMERGENCY("Emergency", true),
    SHUTDOWN("Shutdown", true),
    UNKNOWN("Unavailable", false)
}

enum class ActionStatus(val label: String) {
    EXECUTED("Executed"),
    PARTIAL("Partial"),
    PERMISSION_REQUIRED("Permission Needed"),
    OS_RESTRICTED("OS Restricted"),
    SAFETY_HELD("Held for Safety")
}

enum class PowerProfile(
    val label: String,
    val description: String,
    val targetHeadroomBoost: Boolean,
    val keepAwake: Boolean
) {
    BALANCED(
        "Balanced",
        "Standard refresh & battery-friendly monitoring",
        targetHeadroomBoost = false,
        keepAwake = false
    ),
    PRO_TURBO(
        "Pro Turbo",
        "ADPF scheduler hint, low-latency Wi-Fi & DND",
        targetHeadroomBoost = true,
        keepAwake = true
    ),
    MAX_SAFE(
        "Max Safe",
        "Peak Hz, ADPF hint, wake lock & cached RAM trim (thermal limits preserved)",
        targetHeadroomBoost = true,
        keepAwake = true
    )
}

data class MemorySnapshot(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val thresholdBytes: Long,
    val lowMemory: Boolean
) {
    val usedPercent: Int
        get() = if (totalBytes > 0L) ((usedBytes.toDouble() / totalBytes) * 100.0).toInt().coerceIn(0, 100) else 0
}

data class CpuSnapshot(
    val logicalCores: Int,
    val usagePercent: Int?,
    val avgCurrentFreqMhz: Int?,
    val maxFreqMhz: Int?,
    val note: String
)

data class ThermalSnapshot(
    val batteryTempCelsius: Float?,
    val severity: ThermalSeverity,
    val headroomForecast10s: Float?,
    val isCharging: Boolean,
    val batteryPercent: Int
)

data class NetworkSnapshot(
    val connected: Boolean,
    val transportLabel: String,
    val downstreamKbps: Int?,
    val upstreamKbps: Int?,
    val wifiRssiDbm: Int?,
    val wifiLinkSpeedMbps: Int?,
    val rttMs: Int?,
    val isMetered: Boolean
)

data class DisplayModeInfo(
    val modeId: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshRateHz: Float
) {
    val label: String
        get() = "${widthPx}×${heightPx} · ${String.format("%.0f", refreshRateHz)} Hz"
}

data class FpsSnapshot(
    val fps: Float?,
    val frameTimeMs: Float?,
    val droppedFrames: Int,
    val sourceLabel: String
)

data class SystemTelemetry(
    val cpu: CpuSnapshot,
    val memory: MemorySnapshot,
    val thermal: ThermalSnapshot,
    val network: NetworkSnapshot,
    val fps: FpsSnapshot,
    val activeDisplayMode: DisplayModeInfo?,
    val gpuNote: String,
    val androidVersionLabel: String = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    val timestampMs: Long = System.currentTimeMillis()
)

data class GameAppInfo(
    val packageName: String,
    val label: String,
    val isSystemTaggedGame: Boolean,
    val autoBoostEnabled: Boolean,
    val gameModeName: String
)

data class BoostActionResult(
    val id: String,
    val title: String,
    val apiUsed: String,
    val status: ActionStatus,
    val detail: String
)

data class BoostSessionReport(
    val timestampMs: Long,
    val ramBeforeBytes: Long,
    val ramAfterBytes: Long,
    val actions: List<BoostActionResult>,
    val activeGamePackage: String?
) {
    val ramDeltaMb: Long
        get() = (ramAfterBytes - ramBeforeBytes) / (1024L * 1024L)
}

data class PermissionChecklist(
    val usageAccessGranted: Boolean,
    val dndPolicyGranted: Boolean,
    val overlayGranted: Boolean,
    val notificationsGranted: Boolean
)

data class BoosterPreferencesState(
    val autoGameModeEnabled: Boolean = true,
    val suppressNotifications: Boolean = true,
    val preferLowLatencyWifi: Boolean = true,
    val showFpsOverlay: Boolean = false,
    val preferredDisplayModeId: Int? = null,
    val thermalAdvisoryCelsius: Float = 42.0f,
    val customGamePackages: Set<String> = emptySet(),
    val disabledGamePackages: Set<String> = emptySet(),
    val pingHost: String = "1.1.1.1",
    val powerProfile: PowerProfile = PowerProfile.MAX_SAFE
)
