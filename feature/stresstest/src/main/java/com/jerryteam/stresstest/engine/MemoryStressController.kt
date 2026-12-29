package com.jerryteam.stresstest.engine

import android.app.ActivityManager
import android.content.Context

data class MemorySnapshot(
    val systemAvailBytes: Long = 0L,
    val systemTotalBytes: Long = 0L,
    val systemLowMemory: Boolean = false,
    val systemThresholdBytes: Long = 0L,
    val heapUsedBytes: Long = 0L,
    val heapCommittedBytes: Long = 0L,
    val heapMaxBytes: Long = 0L,
    val simulatorChunkCount: Int = 0,
    val simulatorHeldBytes: Long = 0L
) {
    val systemUsedBytes: Long
        get() = (systemTotalBytes - systemAvailBytes).coerceAtLeast(0L)
}

sealed interface MemoryAllocationResult {
    data class Success(val allocatedMb: Int) : MemoryAllocationResult
    data class OutOfMemory(val requestedMb: Int) : MemoryAllocationResult
    data object Discarded : MemoryAllocationResult
}

/**
 * Thread-safe controller for controllable ByteArray memory pressure allocations.
 * Catches OutOfMemoryError safely and guarantees cleanup on releaseAll().
 */
class MemoryStressController {

    private val lock = Any()
    private val chunks = mutableListOf<ByteArray>()
    private var totalHeldBytes: Long = 0L
    private var generation: Long = 0L

    fun readSnapshot(context: Context): MemorySnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val runtime = Runtime.getRuntime()
        val heapCommitted = runtime.totalMemory()
        val heapFree = runtime.freeMemory()
        val heapUsed = (heapCommitted - heapFree).coerceAtLeast(0L)
        val heapMax = runtime.maxMemory()

        val (chunkCount, heldBytes) = synchronized(lock) {
            chunks.size to totalHeldBytes
        }

        return MemorySnapshot(
            systemAvailBytes = memInfo.availMem,
            systemTotalBytes = memInfo.totalMem,
            systemLowMemory = memInfo.lowMemory,
            systemThresholdBytes = memInfo.threshold,
            heapUsedBytes = heapUsed,
            heapCommittedBytes = heapCommitted,
            heapMaxBytes = heapMax,
            simulatorChunkCount = chunkCount,
            simulatorHeldBytes = heldBytes
        )
    }

    fun allocateMb(megabytes: Int): MemoryAllocationResult {
        if (megabytes <= 0) return MemoryAllocationResult.Success(0)
        val sizeBytes = megabytes.toLong() * StressTestFormatters.BYTES_PER_MB
        if (sizeBytes > Int.MAX_VALUE) {
            return MemoryAllocationResult.OutOfMemory(megabytes)
        }

        val startGen = synchronized(lock) { generation }

        return try {
            val buffer = ByteArray(sizeBytes.toInt())
            // Touch one byte per 4 KB page so physical pages are actually committed
            var offset = 0
            while (offset < buffer.size) {
                buffer[offset] = 0x5A
                offset += PAGE_STRIDE_BYTES
            }
            val committed = synchronized(lock) {
                if (generation != startGen) {
                    false
                } else {
                    chunks.add(buffer)
                    totalHeldBytes += buffer.size.toLong()
                    true
                }
            }
            if (committed) {
                MemoryAllocationResult.Success(megabytes)
            } else {
                MemoryAllocationResult.Discarded
            }
        } catch (_: OutOfMemoryError) {
            System.gc()
            MemoryAllocationResult.OutOfMemory(megabytes)
        }
    }

    fun releaseLast(): Long {
        return synchronized(lock) {
            if (chunks.isEmpty()) {
                0L
            } else {
                val removed = chunks.removeAt(chunks.lastIndex)
                val size = removed.size.toLong()
                totalHeldBytes = (totalHeldBytes - size).coerceAtLeast(0L)
                size
            }
        }
    }

    fun releaseAll(): Long {
        return synchronized(lock) {
            generation++
            val amount = totalHeldBytes
            chunks.clear()
            totalHeldBytes = 0L
            amount
        }
    }

    companion object {
        private const val PAGE_STRIDE_BYTES = 4096
    }
}
