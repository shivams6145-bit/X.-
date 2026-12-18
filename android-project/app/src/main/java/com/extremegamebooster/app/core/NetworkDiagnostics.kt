package com.extremegamebooster.app.core

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.sqrt

data class NetworkDiagnosticReport(
    val host: String,
    val port: Int,
    val samplesMs: List<Int>,
    val avgRttMs: Int?,
    val minRttMs: Int?,
    val maxRttMs: Int?,
    val jitterMs: Int?,
    val packetLossPercent: Int
)

/**
 * Runs genuine multi-sample TCP socket probes to compute real latency,
 * jitter (standard deviation), and packet loss — zero simulated ping values.
 */
object NetworkDiagnostics {

    suspend fun runProbe(
        host: String = "1.1.1.1",
        port: Int = 443,
        attempts: Int = 4,
        timeoutMs: Int = 1500
    ): NetworkDiagnosticReport = withContext(Dispatchers.IO) {
        val successes = mutableListOf<Int>()
        repeat(attempts) {
            try {
                Socket().use { socket ->
                    val start = SystemClock.elapsedRealtime()
                    socket.connect(InetSocketAddress(host, port), timeoutMs)
                    val elapsed = (SystemClock.elapsedRealtime() - start).toInt()
                    successes.add(elapsed)
                }
            } catch (_: Throwable) {
                // Counted as packet loss
            }
        }
        val lossPct = (((attempts - successes.size).toDouble() / attempts.toDouble()) * 100.0).toInt()
        val avg = if (successes.isNotEmpty()) successes.average().toInt() else null
        val jitter = if (successes.size >= 2) {
            val mean = successes.average()
            val variance = successes.map { (it - mean) * (it - mean) }.average()
            sqrt(variance).toInt()
        } else null

        NetworkDiagnosticReport(
            host = host,
            port = port,
            samplesMs = successes,
            avgRttMs = avg,
            minRttMs = successes.minOrNull(),
            maxRttMs = successes.maxOrNull(),
            jitterMs = jitter,
            packetLossPercent = lossPct
        )
    }
}
