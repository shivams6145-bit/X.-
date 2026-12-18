package com.extremegamebooster.app.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.extremegamebooster.app.core.GameDetector
import com.extremegamebooster.app.core.GameOptimizerEngine
import com.extremegamebooster.app.core.RealTelemetryMonitor
import com.extremegamebooster.app.data.BoosterPreferences
import com.extremegamebooster.app.model.BoostSessionReport
import com.extremegamebooster.app.model.BoosterPreferencesState
import com.extremegamebooster.app.model.DisplayModeInfo
import com.extremegamebooster.app.model.GameAppInfo
import com.extremegamebooster.app.model.PermissionChecklist
import com.extremegamebooster.app.model.PowerProfile
import com.extremegamebooster.app.model.SystemTelemetry
import com.extremegamebooster.app.service.GameMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class BoosterViewModel(application: Application) : AndroidViewModel(application) {

    private val telemetryMonitor = RealTelemetryMonitor(application)
    val optimizerEngine = GameOptimizerEngine(application, telemetryMonitor)
    private val gameDetector = GameDetector(application)
    private val preferences = BoosterPreferences(application)

    private val _telemetry = MutableStateFlow<SystemTelemetry?>(null)
    val telemetry: StateFlow<SystemTelemetry?> = _telemetry.asStateFlow()

    private val _prefs = MutableStateFlow(BoosterPreferencesState())
    val prefs: StateFlow<BoosterPreferencesState> = _prefs.asStateFlow()

    private val _games = MutableStateFlow<List<GameAppInfo>>(emptyList())
    val games: StateFlow<List<GameAppInfo>> = _games.asStateFlow()

    private val _launchableApps = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val launchableApps: StateFlow<List<Pair<String, String>>> = _launchableApps.asStateFlow()

    private val _displayModes = MutableStateFlow<List<DisplayModeInfo>>(emptyList())
    val displayModes: StateFlow<List<DisplayModeInfo>> = _displayModes.asStateFlow()

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionChecklist> = _permissions.asStateFlow()

    private val _isBoosting = MutableStateFlow(false)
    val isBoosting: StateFlow<Boolean> = _isBoosting.asStateFlow()

    private val _lastReport = MutableStateFlow<BoostSessionReport?>(null)
    val lastReport: StateFlow<BoostSessionReport?> = _lastReport.asStateFlow()

    init {
        telemetryMonitor.startFrameMonitoring()
        _displayModes.value = telemetryMonitor.getSupportedDisplayModes()

        viewModelScope.launch {
            preferences.state.collectLatest { state ->
                _prefs.value = state
                refreshGames(state)
            }
        }

        viewModelScope.launch {
            var tick = 0
            while (true) {
                val includePing = (tick % 3 == 0)
                _telemetry.value = telemetryMonitor.sample(
                    pingHost = _prefs.value.pingHost,
                    includePing = includePing
                )
                _permissions.value = readPermissions()
                tick++
                delay(2_000L)
            }
        }
    }

    fun triggerExtremeBoost(activity: Activity?) {
        if (_isBoosting.value) return
        viewModelScope.launch {
            _isBoosting.value = true
            val report = optimizerEngine.runExtremeBoost(
                activity = activity,
                prefs = _prefs.value
            )
            _lastReport.value = report
            _telemetry.value = telemetryMonitor.sample(includePing = true)
            _isBoosting.value = false
        }
    }

    fun clearReport() {
        _lastReport.value = null
    }

    fun setAutoGameMode(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoGameMode(enabled)
            val app = getApplication<Application>()
            if (enabled) GameMonitorService.start(app) else GameMonitorService.stop(app)
        }
    }

    fun setSuppressNotifications(enabled: Boolean) {
        viewModelScope.launch { preferences.setSuppressNotifications(enabled) }
    }

    fun setLowLatencyWifi(enabled: Boolean) {
        viewModelScope.launch { preferences.setLowLatencyWifi(enabled) }
    }

    fun setShowFpsOverlay(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowFpsOverlay(enabled)
            if (enabled) GameMonitorService.start(getApplication())
        }
    }

    fun setPowerProfile(profile: PowerProfile) {
        viewModelScope.launch {
            preferences.setPowerProfile(profile)
        }
    }

    fun selectDisplayMode(activity: Activity?, mode: DisplayModeInfo) {
        viewModelScope.launch {
            preferences.setPreferredDisplayModeId(mode.modeId)
            activity?.let { optimizerEngine.applyDisplayModeToActivity(it, mode.modeId, mode.refreshRateHz) }
            _telemetry.value = telemetryMonitor.sample(includePing = false)
        }
    }

    fun toggleGameAutoBoost(packageName: String, enabled: Boolean) {
        viewModelScope.launch { preferences.toggleGameAutoBoost(packageName, enabled) }
    }

    fun addCustomGame(packageName: String) {
        viewModelScope.launch { preferences.addCustomGame(packageName) }
    }

    fun removeCustomGame(packageName: String) {
        viewModelScope.launch { preferences.removeCustomGame(packageName) }
    }

    fun launchGameWithBoost(activity: Activity?, packageName: String) {
        viewModelScope.launch {
            _isBoosting.value = true
            _lastReport.value = optimizerEngine.runExtremeBoost(
                activity = activity,
                prefs = _prefs.value,
                activeGamePackage = packageName
            )
            _isBoosting.value = false
            gameDetector.launchApp(packageName)
        }
    }

    fun refreshPermissionsAndGames() {
        _permissions.value = readPermissions()
        refreshGames(_prefs.value)
    }

    private fun refreshGames(state: BoosterPreferencesState) {
        val discovered = gameDetector.discoverGames(state.customGamePackages, state.disabledGamePackages)
        _games.value = discovered
        _launchableApps.value = gameDetector.listLaunchableApps(
            excludePackages = discovered.map { it.packageName }.toSet()
        )
    }

    private fun readPermissions(): PermissionChecklist {
        val app = getApplication<Application>()
        val nm = app.getSystemService(NotificationManager::class.java)
        val notifGranted = ContextCompat.checkSelfPermission(
            app, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        return PermissionChecklist(
            usageAccessGranted = gameDetector.hasUsageAccess(),
            dndPolicyGranted = nm?.isNotificationPolicyAccessGranted == true,
            overlayGranted = Settings.canDrawOverlays(app),
            notificationsGranted = notifGranted
        )
    }

    override fun onCleared() {
        telemetryMonitor.stopFrameMonitoring()
        super.onCleared()
    }
}
