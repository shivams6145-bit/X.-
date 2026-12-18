package com.extremegamebooster.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class ExtremeBoosterApp : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val monitorChannel = NotificationChannel(
            CHANNEL_GAME_MONITOR,
            getString(R.string.channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.channel_monitor_desc)
            setShowBadge(false)
        }

        val thermalChannel = NotificationChannel(
            CHANNEL_THERMAL_ALERT,
            getString(R.string.channel_thermal_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_thermal_desc)
        }

        manager.createNotificationChannels(listOf(monitorChannel, thermalChannel))
    }

    companion object {
        const val CHANNEL_GAME_MONITOR = "game_monitor_channel"
        const val CHANNEL_THERMAL_ALERT = "thermal_safety_channel"
    }
}
