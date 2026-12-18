package com.extremegamebooster.app.core

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import android.os.Process
import android.util.Log
import kotlin.math.roundToLong

/**
 * Integrates the official Android Dynamic Performance Framework (ADPF) via
 * PerformanceHintManager (API 31–36).
 *
 * Unlike fake "CPU booster" apps, ADPF legitimately notifies the Linux/Android
 * power scheduler about real-time frame deadline budgets so the SoC governor
 * allocates maximum safe CPU/GPU headroom without bypassing thermal safety.
 */
class PerformanceHintController(context: Context) {

    private val hintManager: PerformanceHintManager? =
        context.getSystemService(PerformanceHintManager::class.java)

    private var activeSession: PerformanceHintManager.Session? = null
    private var currentTargetNs: Long = 16_666_666L

    fun isSupported(): Boolean = hintManager != null

    fun startOrUpdateSession(targetRefreshHz: Float): String {
        val manager = hintManager
            ?: return "ADPF PerformanceHintManager unavailable on this SoC/ROM"

        val clampedHz = targetRefreshHz.coerceIn(30f, 240f)
        val targetDurationNs = (1_000_000_000.0 / clampedHz.toDouble()).roundToLong()
        currentTargetNs = targetDurationNs

        return runCatching {
            val existing = activeSession
            if (existing != null) {
                existing.updateTargetWorkDuration(targetDurationNs)
            } else {
                activeSession = manager.createHintSession(
                    intArrayOf(Process.myTid()),
                    targetDurationNs
                )
            }
            // Prime scheduler with slightly elevated work hint within safe thermal bounds
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activeSession?.reportActualWorkDuration(targetDurationNs)
            }
            val ms = String.format("%.2f", targetDurationNs / 1_000_000.0)
            "Active ADPF session · Target ${ms} ms/frame (${clampedHz.toInt()} Hz deadline)"
        }.getOrElse { error ->
            Log.w(TAG, "ADPF session rejected by vendor HAL", error)
            "Vendor HAL declined ADPF session: ${error.javaClass.simpleName}"
        }
    }

    fun reportFrameDuration(actualDurationNs: Long) {
        if (actualDurationNs <= 0L) return
        runCatching {
            activeSession?.reportActualWorkDuration(actualDurationNs)
        }
    }

    fun preferredUpdateRateNs(): Long = hintManager?.preferredUpdateRateNanos ?: 0L

    fun release() {
        runCatching { activeSession?.close() }
        activeSession = null
    }

    companion object {
        private const val TAG = "PerformanceHintCtrl"
    }
}
