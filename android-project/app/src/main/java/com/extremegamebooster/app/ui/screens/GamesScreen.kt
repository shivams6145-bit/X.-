package com.extremegamebooster.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.extremegamebooster.app.model.GameAppInfo
import com.extremegamebooster.app.ui.theme.AccentLime
import com.extremegamebooster.app.ui.theme.BorderHairline
import com.extremegamebooster.app.ui.theme.OledBlack
import com.extremegamebooster.app.ui.theme.SignalAmber
import com.extremegamebooster.app.ui.theme.SurfaceObsidian
import com.extremegamebooster.app.ui.theme.TextPrimary
import com.extremegamebooster.app.ui.theme.TextSecondary

@Composable
fun GamesScreen(
    games: List<GameAppInfo>,
    launchableApps: List<Pair<String, String>>,
    usageAccessGranted: Boolean,
    onGrantUsageAccess: () -> Unit,
    onToggleAutoBoost: (String, Boolean) -> Unit,
    onLaunchGame: (String) -> Unit,
    onAddCustomGame: (String) -> Unit,
    onRemoveCustomGame: (String) -> Unit
) {
    var showAddPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Installed Games", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text(
                        "${games.size} detected via ApplicationInfo.CATEGORY_GAME",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                TextButton(onClick = { showAddPicker = !showAddPicker }) {
                    Text(if (showAddPicker) "Close" else "Add App", color = AccentLime)
                }
            }
        }

        if (!usageAccessGranted) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, SignalAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Usage Access required for auto-detection",
                        style = MaterialTheme.typography.titleMedium,
                        color = SignalAmber
                    )
                    Text(
                        "Grant Usage Access so GameMonitorService can detect when a supported game enters the foreground.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onGrantUsageAccess,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = OledBlack)
                    ) {
                        Text("Open Usage Access Settings")
                    }
                }
            }
        }

        if (showAddPicker) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Add custom app to Gaming Mode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    launchableApps.take(15).forEach { (pkg, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text(pkg, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            TextButton(onClick = { onAddCustomGame(pkg) }) {
                                Text("Add", color = AccentLime)
                            }
                        }
                        HorizontalDivider(color = BorderHairline.copy(alpha = 0.5f))
                    }
                }
            }
        }

        if (games.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No games tagged by the OS yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Tap Add App to include any installed game or emulator that does not declare android:appCategory=\"game\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(games, key = { it.packageName }) { game ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(game.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "${game.packageName} · ${if (game.isSystemTaggedGame) "OS Game" else "Custom"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = game.autoBoostEnabled,
                            onCheckedChange = { onToggleAutoBoost(game.packageName, it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = OledBlack, checkedTrackColor = AccentLime)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onLaunchGame(game.packageName) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = OledBlack)
                        ) {
                            Text("Boost & Launch")
                        }
                        if (!game.isSystemTaggedGame) {
                            TextButton(onClick = { onRemoveCustomGame(game.packageName) }) {
                                Text("Remove", color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
