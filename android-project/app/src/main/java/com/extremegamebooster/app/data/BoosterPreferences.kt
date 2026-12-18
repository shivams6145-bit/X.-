package com.extremegamebooster.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.extremegamebooster.app.model.BoosterPreferencesState
import com.extremegamebooster.app.model.PowerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "extreme_booster_prefs")

class BoosterPreferences(private val context: Context) {

    private object Keys {
        val AUTO_GAME_MODE = booleanPreferencesKey("auto_game_mode")
        val SUPPRESS_NOTIFICATIONS = booleanPreferencesKey("suppress_notifications")
        val LOW_LATENCY_WIFI = booleanPreferencesKey("low_latency_wifi")
        val SHOW_FPS_OVERLAY = booleanPreferencesKey("show_fps_overlay")
        val PREFERRED_DISPLAY_MODE_ID = intPreferencesKey("preferred_display_mode_id")
        val THERMAL_ADVISORY_C = floatPreferencesKey("thermal_advisory_c")
        val CUSTOM_GAME_PACKAGES = stringSetPreferencesKey("custom_game_packages")
        val DISABLED_GAME_PACKAGES = stringSetPreferencesKey("disabled_game_packages")
        val PING_HOST = stringPreferencesKey("ping_host")
        val POWER_PROFILE = stringPreferencesKey("power_profile")
    }

    val state: Flow<BoosterPreferencesState> = context.dataStore.data.map { prefs ->
        val rawProfile = prefs[Keys.POWER_PROFILE]
        val profile = PowerProfile.entries.find { it.name == rawProfile } ?: PowerProfile.MAX_SAFE
        BoosterPreferencesState(
            autoGameModeEnabled = prefs[Keys.AUTO_GAME_MODE] ?: true,
            suppressNotifications = prefs[Keys.SUPPRESS_NOTIFICATIONS] ?: true,
            preferLowLatencyWifi = prefs[Keys.LOW_LATENCY_WIFI] ?: true,
            showFpsOverlay = prefs[Keys.SHOW_FPS_OVERLAY] ?: false,
            preferredDisplayModeId = prefs[Keys.PREFERRED_DISPLAY_MODE_ID],
            thermalAdvisoryCelsius = prefs[Keys.THERMAL_ADVISORY_C] ?: 42.0f,
            customGamePackages = prefs[Keys.CUSTOM_GAME_PACKAGES] ?: emptySet(),
            disabledGamePackages = prefs[Keys.DISABLED_GAME_PACKAGES] ?: emptySet(),
            pingHost = prefs[Keys.PING_HOST] ?: "1.1.1.1",
            powerProfile = profile
        )
    }

    suspend fun setPowerProfile(profile: PowerProfile) {
        context.dataStore.edit { it[Keys.POWER_PROFILE] = profile.name }
    }

    suspend fun setAutoGameMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_GAME_MODE] = enabled }
    }

    suspend fun setSuppressNotifications(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SUPPRESS_NOTIFICATIONS] = enabled }
    }

    suspend fun setLowLatencyWifi(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOW_LATENCY_WIFI] = enabled }
    }

    suspend fun setShowFpsOverlay(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_FPS_OVERLAY] = enabled }
    }

    suspend fun setPreferredDisplayModeId(modeId: Int?) {
        context.dataStore.edit { prefs ->
            if (modeId == null) prefs.remove(Keys.PREFERRED_DISPLAY_MODE_ID)
            else prefs[Keys.PREFERRED_DISPLAY_MODE_ID] = modeId
        }
    }

    suspend fun addCustomGame(packageName: String) {
        context.dataStore.edit { prefs ->
            val updated = (prefs[Keys.CUSTOM_GAME_PACKAGES] ?: emptySet()) + packageName
            prefs[Keys.CUSTOM_GAME_PACKAGES] = updated
        }
    }

    suspend fun removeCustomGame(packageName: String) {
        context.dataStore.edit { prefs ->
            val updated = (prefs[Keys.CUSTOM_GAME_PACKAGES] ?: emptySet()) - packageName
            prefs[Keys.CUSTOM_GAME_PACKAGES] = updated
        }
    }

    suspend fun toggleGameAutoBoost(packageName: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_GAME_PACKAGES] ?: emptySet()
            prefs[Keys.DISABLED_GAME_PACKAGES] = if (enabled) current - packageName else current + packageName
        }
    }
}
