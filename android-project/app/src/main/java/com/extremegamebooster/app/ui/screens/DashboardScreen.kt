package com.extremegamebooster.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.extremegamebooster.app.model.ActionStatus
import com.extremegamebooster.app.model.BoostSessionReport
import com.extremegamebooster.app.model.PowerProfile
import com.extremegamebooster.app.model.SystemTelemetry
import com.extremegamebooster.app.ui.theme.AccentLime
import com.extremegamebooster.app.ui.theme.BorderHairline
import com.extremegamebooster.app.ui.theme.OledBlack
import com.extremegamebooster.app.ui.theme.SignalAmber
import com.extremegamebooster.app.ui.theme.SignalRed
import com.extremegamebooster.app.ui.theme.SurfaceObsidian
import com.extremegamebooster.app.ui.theme.TextPrimary
import com.extremegamebooster.app.ui.theme.TextSecondary

@Composable
fun DashboardScreen(
    telemetry: SystemTelemetry?,
    isBoosting: Boolean,
    lastReport: BoostSessionReport?,
    selectedProfile: PowerProfile,
    onSelectProfile: (PowerProfile) -> Unit,
    onBoostClick: () -> Unit,
    onDismissReport: () -> Unit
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
                Text(
                    text = "EXTREME GAME BOOSTER",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = telemetry?.androidVersionLabel ?: "Reading Android system APIs...",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        // Power Profile selector (ADPF + Wake Lock + Peak Hz)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PowerProfile.entries.forEach { profile ->
                        val active = profile == selectedProfile
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) AccentLime else OledBlack)
                                .clickable { onSelectProfile(profile) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) OledBlack else TextSecondary
                            )
                        }
                    }
                }
                Text(
                    text = selectedProfile.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        // One-tap Extreme Boost hero actuator
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceObsidian, RoundedCornerShape(20.dp))
                    .border(1.dp, BorderHairline, RoundedCornerShape(20.dp))
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                ExtremeBoostActuator(
                    isBoosting = isBoosting,
                    onClick = onBoostClick
                )
            }
        }

        // Thermal protection warning banner (safety limits never disabled)
        if (telemetry?.thermal?.severity?.isElevated == true) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(14.dp))
                        .border(1.dp, SignalAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Thermal protection active · ${telemetry.thermal.severity.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SignalAmber
                    )
                    Text(
                        text = "Hardware throttling limits are preserved to protect battery and SoC safety.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        // Real hardware telemetry 2x2 grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryTile(
                        title = "RAM Available",
                        value = telemetry?.memory?.let {
                            String.format("%.2f GB", it.availableBytes / 1_073_741_824.0)
                        } ?: "--",
                        detail = telemetry?.memory?.let {
                            "${it.usedPercent}% used · ${String.format("%.1f GB", it.totalBytes / 1_073_741_824.0)} total"
                        } ?: "ActivityManager.MemoryInfo",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Battery Temp",
                        value = telemetry?.thermal?.batteryTempCelsius?.let {
                            String.format("%.1f °C", it)
                        } ?: "Unavailable",
                        detail = telemetry?.thermal?.let {
                            val headroom = it.headroomForecast10s?.let { h -> " · Headroom $h" } ?: ""
                            "${it.severity.label}$headroom"
                        } ?: "PowerManager thermal API",
                        valueColor = if (telemetry?.thermal?.severity?.isElevated == true) SignalAmber else TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryTile(
                        title = "CPU",
                        value = telemetry?.cpu?.let { cpu ->
                            when {
                                cpu.usagePercent != null -> "${cpu.usagePercent}%"
                                cpu.avgCurrentFreqMhz != null -> "${cpu.avgCurrentFreqMhz} MHz"
                                else -> "Restricted"
                            }
                        } ?: "--",
                        detail = telemetry?.cpu?.let { "${it.logicalCores} cores · ${it.note}" }
                            ?: "Checking /proc/stat",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Display FPS",
                        value = telemetry?.fps?.fps?.let { "${it.toInt()} FPS" } ?: "--",
                        detail = telemetry?.let {
                            val hz = it.activeDisplayMode?.let { m -> "${m.refreshRateHz.toInt()} Hz panel" } ?: ""
                            val drops = if (it.fps.droppedFrames > 0) " · ${it.fps.droppedFrames} drops" else ""
                            "${it.fps.sourceLabel}${if (hz.isNotEmpty()) " · $hz" else ""}$drops"
                        } ?: "Window Choreographer",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryTile(
                        title = "Network RTT",
                        value = telemetry?.network?.let {
                            when {
                                !it.connected -> "Offline"
                                it.rttMs != null -> "${it.rttMs} ms"
                                else -> "Connected"
                            }
                        } ?: "--",
                        detail = telemetry?.network?.let {
                            val speed = it.wifiLinkSpeedMbps?.let { s -> " · $s Mbps link" } ?: ""
                            val rssi = it.wifiRssiDbm?.let { r -> " · $r dBm" } ?: ""
                            "${it.transportLabel}$speed$rssi"
                        } ?: "TCP socket timing",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "GPU Metrics",
                        value = "OS Restricted",
                        detail = "Stock Android omits global GPU load API",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Honest post-boost execution report
        if (lastReport != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceObsidian, RoundedCornerShape(16.dp))
                        .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Last Boost Audit",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Measured RAM delta: ${if (lastReport.ramDeltaMb >= 0) "+${lastReport.ramDeltaMb}" else "${lastReport.ramDeltaMb}"} MB",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (lastReport.ramDeltaMb > 0) AccentLime else TextSecondary
                            )
                        }
                        TextButton(onClick = onDismissReport) {
                            Text("Clear", color = TextSecondary)
                        }
                    }

                    HorizontalDivider(color = BorderHairline)

                    lastReport.actions.forEachIndexed { index, action ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                val statusColor = when (action.status) {
                                    ActionStatus.EXECUTED -> AccentLime
                                    ActionStatus.PARTIAL -> SignalAmber
                                    ActionStatus.PERMISSION_REQUIRED -> SignalAmber
                                    ActionStatus.SAFETY_HELD -> SignalRed
                                    ActionStatus.OS_RESTRICTED -> TextSecondary
                                }
                                Text(
                                    text = action.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }
                            Text(
                                text = action.apiUsed,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = action.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        if (index < lastReport.actions.lastIndex) {
                            HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtremeBoostActuator(
    isBoosting: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "boostRing")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    val idleArc by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(168.dp)
                .clip(CircleShape)
                .clickable(enabled = !isBoosting, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.dp.toPx()
                val diameter = size.minDimension - stroke * 2
                val topLeft = Offset(stroke, stroke)
                drawArc(
                    color = BorderHairline,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke)
                )
                drawArc(
                    color = AccentLime.copy(alpha = if (isBoosting) 1f else idleArc),
                    startAngle = if (isBoosting) sweepAngle else -90f,
                    sweepAngle = if (isBoosting) 110f else 280f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke * 1.4f, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isBoosting) "OPTIMIZING" else "ONE-TAP",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentLime
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isBoosting) "..." else "EXTREME BOOST",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
            }
        }
        Text(
            text = "Runs safe Android APIs only · Reports exact measured results",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary
) {
    Column(
        modifier = modifier
            .background(SurfaceObsidian, RoundedCornerShape(14.dp))
            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 2
        )
    }
}
