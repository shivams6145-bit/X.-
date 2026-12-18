package com.extremegamebooster.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.extremegamebooster.app.model.BoosterPreferencesState
import com.extremegamebooster.app.model.DisplayModeInfo
import com.extremegamebooster.app.model.PermissionChecklist
import com.extremegamebooster.app.ui.theme.AccentLime
import com.extremegamebooster.app.ui.theme.BorderHairline
import com.extremegamebooster.app.ui.theme.OledBlack
import com.extremegamebooster.app.ui.theme.SurfaceObsidian
import com.extremegamebooster.app.ui.theme.TextPrimary
import com.extremegamebooster.app.ui.theme.TextSecondary

@Composable
fun DisplayAndTuningScreen(
    prefs: BoosterPreferencesState,
    displayModes: List<DisplayModeInfo>,
    permissions: PermissionChecklist,
    onToggleAutoGameMode: (Boolean) -> Unit,
    onToggleSuppressNotifications: (Boolean) -> Unit,
    onToggleLowLatencyWifi: (Boolean) -> Unit,
    onToggleFpsOverlay: (Boolean) -> Unit,
    onSelectDisplayMode: (DisplayModeInfo) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Display & Tuning", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Text(
                    "Configure legitimate Android 13–16 system hooks and peak supported refresh rates.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Optimization switches
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceObsidian, RoundedCornerShape(16.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ToggleRow(
                    title = "Automatic Gaming Mode",
                    subtitle = "Starts GameMonitorService to detect foreground game launches",
                    checked = prefs.autoGameModeEnabled,
                    onCheckedChange = onToggleAutoGameMode
                )
                HorizontalDivider(color = BorderHairline)
                ToggleRow(
                    title = "Suppress Notifications (DND)",
                    subtitle = "Switches to Priority Only during gaming sessions",
                    checked = prefs.suppressNotifications,
                    onCheckedChange = onToggleSuppressNotifications
                )
                HorizontalDivider(color = BorderHairline)
                ToggleRow(
                    title = "Low-Latency Wi-Fi Lock",
                    subtitle = "Acquires WIFI_MODE_FULL_LOW_LATENCY while gaming",
                    checked = prefs.preferLowLatencyWifi,
                    onCheckedChange = onToggleLowLatencyWifi
                )
                HorizontalDivider(color = BorderHairline)
                ToggleRow(
                    title = "FPS & Temp Overlay",
                    subtitle = "Shows Choreographer frame pacing and battery temperature",
                    checked = prefs.showFpsOverlay,
                    onCheckedChange = onToggleFpsOverlay
                )
            }
        }

        // Supported Display.Modes
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceObsidian, RoundedCornerShape(16.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Supported Refresh Modes", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    TextButton(onClick = onOpenDisplaySettings) {
                        Text("System Display", color = AccentLime)
                    }
                }
                displayModes.forEach { mode ->
                    val selected = prefs.preferredDisplayModeId == mode.modeId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (selected) AccentLime else BorderHairline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectDisplayMode(mode) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        Text(
                            text = if (selected) "Selected" else "Use",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) AccentLime else TextSecondary
                        )
                    }
                }
            }
        }

        // System settings permissions checklist
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceObsidian, RoundedCornerShape(16.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Android System Access", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                PermissionRow("Usage Access (auto-detect games)", permissions.usageAccessGranted, onOpenUsageAccess)
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f))
                PermissionRow("Do Not Disturb Policy", permissions.dndPolicyGranted, onOpenDndSettings)
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f))
                PermissionRow("Display Over Other Apps (FPS overlay)", permissions.overlayGranted, onOpenOverlaySettings)
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f))
                PermissionRow("Unrestricted Battery Settings", false, onOpenBatterySettings, buttonLabel = "Open")
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f))
                PermissionRow("Wi-Fi & Private DNS Settings", false, onOpenWifiSettings, buttonLabel = "Open")
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = OledBlack, checkedTrackColor = AccentLime)
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onOpen: () -> Unit,
    buttonLabel: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        TextButton(onClick = onOpen) {
            Text(
                text = buttonLabel ?: if (granted) "Granted" else "Grant",
                color = if (granted) AccentLime else TextSecondary
            )
        }
    }
}
