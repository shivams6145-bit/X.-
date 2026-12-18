package com.extremegamebooster.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.extremegamebooster.app.service.GameMonitorService
import com.extremegamebooster.app.ui.BoosterViewModel
import com.extremegamebooster.app.ui.screens.ApiTransparencyScreen
import com.extremegamebooster.app.ui.screens.DashboardScreen
import com.extremegamebooster.app.ui.screens.DisplayAndTuningScreen
import com.extremegamebooster.app.ui.screens.GamesScreen
import com.extremegamebooster.app.ui.theme.AccentLime
import com.extremegamebooster.app.ui.theme.ExtremeGameBoosterTheme
import com.extremegamebooster.app.ui.theme.OledBlack
import com.extremegamebooster.app.ui.theme.SurfaceObsidian
import com.extremegamebooster.app.ui.theme.TextSecondary

private data class NavDestination(val label: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {

    private val viewModel: BoosterViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { viewModel.refreshPermissionsAndGames() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Request peak supported display refresh rate for the utility window
        val modes = viewModel.displayModes.value
        modes.firstOrNull()?.let { peak ->
            viewModel.optimizerEngine.applyDisplayModeToActivity(this, peak.modeId, peak.refreshRateHz)
        }

        GameMonitorService.start(this)

        setContent {
            ExtremeGameBoosterTheme {
                val telemetry by viewModel.telemetry.collectAsState()
                val prefs by viewModel.prefs.collectAsState()
                val games by viewModel.games.collectAsState()
                val launchableApps by viewModel.launchableApps.collectAsState()
                val displayModes by viewModel.displayModes.collectAsState()
                val permissions by viewModel.permissions.collectAsState()
                val isBoosting by viewModel.isBoosting.collectAsState()
                val lastReport by viewModel.lastReport.collectAsState()

                var selectedTab by rememberSaveable { mutableIntStateOf(0) }
                val destinations = listOf(
                    NavDestination("Boost", Icons.Outlined.Speed),
                    NavDestination("Games", Icons.Outlined.SportsEsports),
                    NavDestination("Tuning", Icons.Outlined.Tune),
                    NavDestination("APIs", Icons.Outlined.Info)
                )

                Scaffold(
                    containerColor = OledBlack,
                    bottomBar = {
                        NavigationBar(containerColor = SurfaceObsidian) {
                            destinations.forEachIndexed { index, dest ->
                                NavigationBarItem(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = OledBlack,
                                        selectedTextColor = AccentLime,
                                        indicatorColor = AccentLime,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> DashboardScreen(
                                telemetry = telemetry,
                                isBoosting = isBoosting,
                                lastReport = lastReport,
                                selectedProfile = prefs.powerProfile,
                                onSelectProfile = { viewModel.setPowerProfile(it) },
                                onBoostClick = { viewModel.triggerExtremeBoost(this@MainActivity) },
                                onDismissReport = { viewModel.clearReport() }
                            )
                            1 -> GamesScreen(
                                games = games,
                                launchableApps = launchableApps,
                                usageAccessGranted = permissions.usageAccessGranted,
                                onGrantUsageAccess = { viewModel.optimizerEngine.openUsageAccessSettings() },
                                onToggleAutoBoost = { pkg, enabled -> viewModel.toggleGameAutoBoost(pkg, enabled) },
                                onLaunchGame = { pkg -> viewModel.launchGameWithBoost(this@MainActivity, pkg) },
                                onAddCustomGame = { pkg -> viewModel.addCustomGame(pkg) },
                                onRemoveCustomGame = { pkg -> viewModel.removeCustomGame(pkg) }
                            )
                            2 -> DisplayAndTuningScreen(
                                prefs = prefs,
                                displayModes = displayModes,
                                permissions = permissions,
                                onToggleAutoGameMode = { viewModel.setAutoGameMode(it) },
                                onToggleSuppressNotifications = { viewModel.setSuppressNotifications(it) },
                                onToggleLowLatencyWifi = { viewModel.setLowLatencyWifi(it) },
                                onToggleFpsOverlay = { viewModel.setShowFpsOverlay(it) },
                                onSelectDisplayMode = { mode -> viewModel.selectDisplayMode(this@MainActivity, mode) },
                                onOpenUsageAccess = { viewModel.optimizerEngine.openUsageAccessSettings() },
                                onOpenDndSettings = { viewModel.optimizerEngine.openDndPolicySettings() },
                                onOpenOverlaySettings = { viewModel.optimizerEngine.openOverlaySettings() },
                                onOpenDisplaySettings = { viewModel.optimizerEngine.openDisplaySettings() },
                                onOpenBatterySettings = { viewModel.optimizerEngine.openBatteryOptimizationSettings() },
                                onOpenWifiSettings = { viewModel.optimizerEngine.openWifiSettings() }
                            )
                            else -> ApiTransparencyScreen()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissionsAndGames()
    }
}
