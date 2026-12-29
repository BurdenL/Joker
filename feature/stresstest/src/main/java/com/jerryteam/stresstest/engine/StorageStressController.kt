package com.jerryteam.stresstest.engine

import android.content.Context
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

data class TempStressFileInfo(
    val name: String,
    val sizeBytes: Long
)

data class StorageSnapshot(
    val availableBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val maxSafeAllocatableBytes: Long = 0L,
    val tempFiles: List<TempStressFileInfo> = emptyList(),
    val tempTotalBytes: Long = 0L
) {
    val usedBytes: Long
        get() = (totalBytes - availableBytes).coerceAtLeast(0L)
}

enum class StorageErrorKind {
    CREATE_DIR_FAILED,
    IO_FAILURE
}

sealed interface StorageWriteResult {
    data class Created(val fileName: String, val sizeBytes: Long) : StorageWriteResult
    data class BlockedBySafetyCap(val requestedMb: Int, val maxSafeBytes: Long) : StorageWriteResult
    data object Cancelled : StorageWriteResult
    data class Failed(val kind: StorageErrorKind, val detail: String? = null) : StorageWriteResult
}

data class StorageCleanResult(
    val deletedCount: Int,
    val freedBytes: Long
)

/**
 * Manages temporary zero-filled files under app-private cacheDir/stress_files/
 * while strictly enforcing a 100 MB device free-space safety floor.
 */
class StorageStressController(context: Context) {

    private val appContext = context.applicationContext
    private val stressDir: File
        get() = File(appContext.cacheDir, STRESS_DIR_NAME)

    fun readSnapshot(): StorageSnapshot {
        val dir = stressDir
        val statPath = if (dir.exists()) dir.path else appContext.cacheDir.path
        val stat = StatFs(statPath)
        val avail = stat.availableBytes
        val total = stat.totalBytes

        val files = dir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { TempStressFileInfo(name = it.name, sizeBytes = it.length()) }
            .orEmpty()
        val tempTotal = files.sumOf { it.sizeBytes }

        return StorageSnapshot(
            availableBytes = avail,
            totalBytes = total,
            maxSafeAllocatableBytes = StressTestFormatters.maxAllocatableBytes(avail),
            tempFiles = files,
            tempTotalBytes = tempTotal
        )
    }

    suspend fun createTempFileMb(
        megabytes: Int,
        onProgress: suspend (Float) -> Unit
    ): StorageWriteResult {
        val requestedBytes = megabytes.toLong() * StressTestFormatters.BYTES_PER_MB
        val initialSnap = readSnapshot()
        if (!StressTestFormatters.canAllocateStorage(requestedBytes, initialSnap.availableBytes)) {
            return StorageWriteResult.BlockedBySafetyCap(
                requestedMb = megabytes,
                maxSafeBytes = initialSnap.maxSafeAllocatableBytes
            )
        }

        val dir = stressDir
        if (!dir.exists() && !dir.mkdirs()) {
            return StorageWriteResult.Failed(StorageErrorKind.CREATE_DIR_FAILED)
        }

        val fileName = String.format(
            Locale.US,
            "stress_%dmb_%d.bin",
            megabytes,
            System.currentTimeMillis()
        )
        val targetFile = File(dir, fileName)
        val zeroBuffer = ByteArray(WRITE_BUFFER_BYTES)

        return try {
            FileOutputStream(targetFile).use { fos ->
                var writtenBytes = 0L
                while (writtenBytes < requestedBytes) {
                    currentCoroutineContext().ensureActive()

                    // Re-check safety floor dynamically during large writes
                    val currentAvail = StatFs(dir.path).availableBytes
                    val remainingToWrite = requestedBytes - writtenBytes
                    val chunkSize = minOf(WRITE_BUFFER_BYTES.toLong(), remainingToWrite).toInt()
                    if (currentAvail - chunkSize < StressTestFormatters.SAFETY_RESERVE_BYTES) {
                        fos.flush()
                        targetFile.delete()
                        return StorageWriteResult.BlockedBySafetyCap(
                            requestedMb = megabytes,
                            maxSafeBytes = StressTestFormatters.maxAllocatableBytes(currentAvail)
                        )
                    }

                    fos.write(zeroBuffer, 0, chunkSize)
                    writtenBytes += chunkSize
                    onProgress((writtenBytes.toFloat() / requestedBytes.toFloat()).coerceIn(0f, 1f))
                }
                fos.flush()
            }
            StorageWriteResult.Created(fileName = fileName, sizeBytes = requestedBytes)
        } catch (ce: CancellationException) {
            targetFile.delete()
            throw ce
        } catch (io: IOException) {
            targetFile.delete()
            StorageWriteResult.Failed(StorageErrorKind.IO_FAILURE, io.message)
        }
    }

    fun deleteFile(fileName: String): Long {
        val file = File(stressDir, fileName)
        if (!file.exists() || !file.isFile) return 0L
        val len = file.length()
        return if (file.delete()) len else 0L
    }

    fun cleanAll(): StorageCleanResult {
        val dir = stressDir
        if (!dir.exists()) return StorageCleanResult(0, 0L)
        var deletedCount = 0
        var freedBytes = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                val len = file.length()
                if (file.delete()) {
                    deletedCount++
                    freedBytes += len
                }
            }
        }
        return StorageCleanResult(deletedCount = deletedCount, freedBytes = freedBytes)
    }

    companion object {
        private const val STRESS_DIR_NAME = "stress_files"
        private const val WRITE_BUFFER_BYTES = 1024 * 1024 // 1 MB zero buffer
    }
}
