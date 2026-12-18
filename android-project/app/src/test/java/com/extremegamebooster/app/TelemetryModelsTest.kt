package com.extremegamebooster.app

import com.extremegamebooster.app.model.MemorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class TelemetryModelsTest {

    @Test
    fun memoryUsedPercent_computesAccurateRatio() {
        val total = 8L * 1024L * 1024L * 1024L
        val available = 2L * 1024L * 1024L * 1024L
        val snapshot = MemorySnapshot(
            totalBytes = total,
            availableBytes = available,
            usedBytes = total - available,
            thresholdBytes = 512L * 1024L * 1024L,
            lowMemory = false
        )
        assertEquals(75, snapshot.usedPercent)
    }

    @Test
    fun memoryUsedPercent_zeroTotalReturnsZero() {
        val snapshot = MemorySnapshot(
            totalBytes = 0L,
            availableBytes = 0L,
            usedBytes = 0L,
            thresholdBytes = 0L,
            lowMemory = false
        )
        assertEquals(0, snapshot.usedPercent)
    }
}
