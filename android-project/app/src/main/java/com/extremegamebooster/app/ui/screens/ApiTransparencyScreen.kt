package com.extremegamebooster.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.extremegamebooster.app.ui.theme.AccentLime
import com.extremegamebooster.app.ui.theme.BorderHairline
import com.extremegamebooster.app.ui.theme.OledBlack
import com.extremegamebooster.app.ui.theme.SignalAmber
import com.extremegamebooster.app.ui.theme.SurfaceObsidian
import com.extremegamebooster.app.ui.theme.TextPrimary
import com.extremegamebooster.app.ui.theme.TextSecondary

private data class ApiCapabilityItem(
    val feature: String,
    val api: String,
    val status: String,
    val explanation: String
)

private val apiCapabilities = listOf(
    ApiCapabilityItem(
        "RAM availability & pressure",
        "ActivityManager.getMemoryInfo",
        "Supported",
        "Reads live total, available, threshold, and low-memory flag directly from the Android kernel."
    ),
    ApiCapabilityItem(
        "Thermal status & headroom",
        "PowerManager.currentThermalStatus / getThermalHeadroom",
        "Supported",
        "Monitors thermal state and 10-second forecast. Thermal protection is never bypassed."
    ),
    ApiCapabilityItem(
        "Battery temperature",
        "Intent.ACTION_BATTERY_CHANGED",
        "Supported",
        "Reads real sensor temperature reported in tenths of a degree Celsius."
    ),
    ApiCapabilityItem(
        "Background process trim",
        "ActivityManager.killBackgroundProcesses",
        "Partial",
        "Requests Android to reclaim cached background apps. Persistent services may restart on Android 13–16."
    ),
    ApiCapabilityItem(
        "High refresh-rate target",
        "Display.supportedModes / preferredDisplayModeId",
        "Supported",
        "Enumerates real device resolution × Hz combinations and requests peak refresh for app windows."
    ),
    ApiCapabilityItem(
        "Automatic game detection",
        "UsageStatsManager + CATEGORY_GAME",
        "Supported",
        "Detects game launches in real time once the user grants Usage Access."
    ),
    ApiCapabilityItem(
        "Low-latency Wi-Fi",
        "WifiManager.WIFI_MODE_FULL_LOW_LATENCY",
        "Supported",
        "Reduces Wi-Fi power-save latency during active gaming sessions."
    ),
    ApiCapabilityItem(
        "CPU/GPU clock locking & thermal bypass",
        "cpufreq / vendor governor / ThermalEngine",
        "Restricted",
        "Blocked on stock unrooted Android for hardware safety. This app never fakes clocks or disables limits."
    ),
    ApiCapabilityItem(
        "Cross-app GPU utilization & FPS",
        "SurfaceFlinger / vendor GPU counters",
        "Restricted",
        "Third-party apps cannot read another game's private frame buffer without OEM privileges or ADB/Shizuku."
    )
)

@Composable
fun ApiTransparencyScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Android API Transparency", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Exact capabilities on stock, unrooted Android 13–16 devices. No simulated boosts or fabricated telemetry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
        items(apiCapabilities) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(item.feature, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                val color = when (item.status) {
                    "Supported" -> AccentLime
                    "Partial" -> SignalAmber
                    else -> TextSecondary
                }
                Text("${item.status} · ${item.api}", style = MaterialTheme.typography.labelSmall, color = color)
                Text(item.explanation, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
        }
    }
}
