package com.extremegamebooster.app.core

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import android.view.WindowManager
import com.extremegamebooster.app.model.CpuSnapshot
import com.extremegamebooster.app.model.DisplayModeInfo
import com.extremegamebooster.app.model.FpsSnapshot
import com.extremegamebooster.app.model.MemorySnapshot
import com.extremegamebooster.app.model.NetworkSnapshot
import com.extremegamebooster.app.model.SystemTelemetry
import com.extremegamebooster.app.model.ThermalSeverity
import com.extremegamebooster.app.model.ThermalSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

/**
 * Reads only genuine, unprivileged Android system telemetry.
 * Any metric restricted by Android SELinux or lacking a public API is returned
 * as null with an explicit explanation — never fabricated or simulated.
 */
class RealTelemetryMonitor(private val context: Context) {

    private val activityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val powerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    private var prevCpuTotal: Long? = null
    private var prevCpuIdle: Long? = null

    @Volatile
    private var latestFps: FpsSnapshot = FpsSnapshot(
        fps = null,
        frameTimeMs = null,
        droppedFrames = 0,
        sourceLabel = "Choreographer idle"
    )

    private var choreographerActive = false
    private var lastFrameNs = 0L
    private var frameCount = 0
    private var windowStartNs = 0L
    private var droppedInWindow = 0

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerActive) return
            if (lastFrameNs != 0L) {
                val deltaMs = (frameTimeNanos - lastFrameNs) / 1_000_000.0f
                val targetFrameMs = currentRefreshRateHz()?.let { 1000f / it } ?: 16.67f
                if (deltaMs > targetFrameMs * 1.5f) {
                    droppedInWindow++
                }
                if (windowStartNs == 0L) {
                    windowStartNs = frameTimeNanos
                }
                frameCount++
                val elapsedNs = frameTimeNanos - windowStartNs
                if (elapsedNs >= 1_000_000_000L) {
                    val fps = (frameCount * 1_000_000_000f) / elapsedNs
                    val avgFrameMs = 1000f / fps.coerceAtLeast(1f)
                    latestFps = FpsSnapshot(
                        fps = (fps * 10f).roundToInt() / 10f,
                        frameTimeMs = (avgFrameMs * 10f).roundToInt() / 10f,
                        droppedFrames = droppedInWindow,
                        sourceLabel = "Window Choreographer"
                    )
                    windowStartNs = frameTimeNanos
                    frameCount = 0
                    droppedInWindow = 0
                }
            }
            lastFrameNs = frameTimeNanos
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startFrameMonitoring() {
        if (choreographerActive) return
        choreographerActive = true
        lastFrameNs = 0L
        windowStartNs = 0L
        frameCount = 0
        droppedInWindow = 0
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopFrameMonitoring() {
        choreographerActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    private val gpuInfo: GpuHardwareInfo by lazy { GpuInfoReader.query() }

    suspend fun sample(pingHost: String = "1.1.1.1", includePing: Boolean = true): SystemTelemetry =
        withContext(Dispatchers.IO) {
            SystemTelemetry(
                cpu = readCpu(),
                memory = readMemory(),
                thermal = readThermal(),
                network = readNetwork(pingHost, includePing),
                fps = latestFps,
                activeDisplayMode = getCurrentDisplayMode(),
                gpuNote = "${gpuInfo.renderer} (${gpuInfo.vendor}) · ${gpuInfo.glVersion}. ${gpuInfo.utilizationNote}"
            )
        }

    fun readMemory(): MemorySnapshot {
        val info = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(info)
        val total = info.totalMem
        val avail = info.availMem
        return MemorySnapshot(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = (total - avail).coerceAtLeast(0L),
            thresholdBytes = info.threshold,
            lowMemory = info.lowMemory
        )
    }

    private fun readCpu(): CpuSnapshot {
        val cores = Runtime.getRuntime().availableProcessors()
        val usage = readProcStatUsage()
        val (avgMhz, maxMhz) = readCpuFrequencies(cores)

        val note = when {
            usage != null && avgMhz != null -> "Live from /proc/stat & cpufreq"
            usage == null && avgMhz != null -> "Usage % restricted by Android SELinux; showing live cpufreq"
            usage != null && avgMhz == null -> "Live from /proc/stat; cpufreq restricted"
            else -> "CPU load & freq restricted by Android 13–16 SELinux policy"
        }

        return CpuSnapshot(
            logicalCores = cores,
            usagePercent = usage,
            avgCurrentFreqMhz = avgMhz,
            maxFreqMhz = maxMhz,
            note = note
        )
    }

    private fun readProcStatUsage(): Int? {
        return try {
            val file = File("/proc/stat")
            if (!file.canRead()) return null
            val firstLine = file.useLines { it.firstOrNull() } ?: return null
            val parts = firstLine.trim().split(Regex("\\s+"))
            if (parts.size < 5 || parts[0] != "cpu") return null
            val user = parts[1].toLong()
            val nice = parts[2].toLong()
            val system = parts[3].toLong()
            val idle = parts[4].toLong()
            val iowait = parts.getOrNull(5)?.toLongOrNull() ?: 0L
            val irq = parts.getOrNull(6)?.toLongOrNull() ?: 0L
            val softirq = parts.getOrNull(7)?.toLongOrNull() ?: 0L

            val total = user + nice + system + idle + iowait + irq + softirq
            val idleTotal = idle + iowait

            val prevT = prevCpuTotal
            val prevI = prevCpuIdle
            prevCpuTotal = total
            prevCpuIdle = idleTotal

            if (prevT == null || prevI == null) return null
            val diffTotal = total - prevT
            val diffIdle = idleTotal - prevI
            if (diffTotal <= 0L) return null
            (((diffTotal - diffIdle).toDouble() / diffTotal.toDouble()) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } catch (_: Throwable) {
            null
        }
    }

    private fun readCpuFrequencies(cores: Int): Pair<Int?, Int?> {
        val currentKhz = mutableListOf<Long>()
        val maxKhz = mutableListOf<Long>()
        for (i in 0 until cores) {
            runCatching {
                val cur = File("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
                if (cur.canRead()) {
                    cur.readText().trim().toLongOrNull()?.let { currentKhz.add(it) }
                }
            }
            runCatching {
                val max = File("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
                if (max.canRead()) {
                    max.readText().trim().toLongOrNull()?.let { maxKhz.add(it) }
                }
            }
        }
        val avgMhz = if (currentKhz.isNotEmpty()) (currentKhz.average() / 1000.0).roundToInt() else null
        val peakMhz = if (maxKhz.isNotEmpty()) (maxKhz.max() / 1000L).toInt() else null
        return avgMhz to peakMhz
    }

    private fun readThermal(): ThermalSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val rawTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (rawTemp != null && rawTemp != Int.MIN_VALUE) rawTemp / 10f else null

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else -1

        val severity = when (powerManager.currentThermalStatus) {
            PowerManager.THERMAL_STATUS_NONE -> ThermalSeverity.NONE
            PowerManager.THERMAL_STATUS_LIGHT -> ThermalSeverity.LIGHT
            PowerManager.THERMAL_STATUS_MODERATE -> ThermalSeverity.MODERATE
            PowerManager.THERMAL_STATUS_SEVERE -> ThermalSeverity.SEVERE
            PowerManager.THERMAL_STATUS_CRITICAL -> ThermalSeverity.CRITICAL
            PowerManager.THERMAL_STATUS_EMERGENCY -> ThermalSeverity.EMERGENCY
            PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalSeverity.SHUTDOWN
            else -> ThermalSeverity.UNKNOWN
        }

        val headroom = runCatching {
            val value = powerManager.getThermalHeadroom(10)
            if (value.isNaN()) null else (value * 100f).roundToInt() / 100f
        }.getOrNull()

        return ThermalSnapshot(
            batteryTempCelsius = tempC,
            severity = severity,
            headroomForecast10s = headroom,
            isCharging = isCharging,
            batteryPercent = batteryPct
        )
    }

    private fun readNetwork(pingHost: String, includePing: Boolean): NetworkSnapshot {
        val active = connectivityManager.activeNetwork
        val caps = active?.let { connectivityManager.getNetworkCapabilities(it) }
        if (caps == null) {
            return NetworkSnapshot(
                connected = false,
                transportLabel = "Offline",
                downstreamKbps = null,
                upstreamKbps = null,
                wifiRssiDbm = null,
                wifiLinkSpeedMbps = null,
                rttMs = null,
                isMetered = false
            )
        }

        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }

        val wifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            caps.transportInfo as? WifiInfo
        } else {
            @Suppress("DEPRECATION")
            wifiManager?.connectionInfo
        }

        val rssi = wifiInfo?.rssi?.takeIf { it != -127 }
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }
        val rtt = if (includePing) measureTcpRttMs(pingHost, 443, 1200) else null

        return NetworkSnapshot(
            connected = true,
            transportLabel = transport,
            downstreamKbps = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 },
            upstreamKbps = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 },
            wifiRssiDbm = rssi,
            wifiLinkSpeedMbps = linkSpeed,
            rttMs = rtt,
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        )
    }

    private fun measureTcpRttMs(host: String, port: Int, timeoutMs: Int): Int? {
        return try {
            Socket().use { socket ->
                val start = SystemClock.elapsedRealtime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                (SystemClock.elapsedRealtime() - start).toInt()
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun getSupportedDisplayModes(): List<DisplayModeInfo> {
        val display = getActiveDisplay() ?: return emptyList()
        return display.supportedModes
            .map { mode ->
                DisplayModeInfo(
                    modeId = mode.modeId,
                    widthPx = mode.physicalWidth,
                    heightPx = mode.physicalHeight,
                    refreshRateHz = mode.refreshRate
                )
            }
            .sortedWith(
                compareByDescending<DisplayModeInfo> { it.widthPx * it.heightPx }
                    .thenByDescending { it.refreshRateHz }
            )
    }

    fun getCurrentDisplayMode(): DisplayModeInfo? {
        val mode = getActiveDisplay()?.mode ?: return null
        return DisplayModeInfo(
            modeId = mode.modeId,
            widthPx = mode.physicalWidth,
            heightPx = mode.physicalHeight,
            refreshRateHz = mode.refreshRate
        )
    }

    private fun currentRefreshRateHz(): Float? = getActiveDisplay()?.mode?.refreshRate

    private fun getActiveDisplay(): Display? {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { context.display }.getOrNull() ?: @Suppress("DEPRECATION") wm.defaultDisplay
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay
        }
    }
}
