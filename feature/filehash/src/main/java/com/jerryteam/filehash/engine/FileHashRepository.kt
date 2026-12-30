package com.jerryteam.filehash.engine

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

data class SelectedFileMeta(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long?,
    val mimeType: String?,
    val lastModifiedMillis: Long?
)

data class ApkCertificateFingerprint(
    val index: Int,
    val md5: String,
    val sha1: String,
    val sha256: String
)

data class UninstalledApkInfo(
    val packageName: String,
    val appLabel: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int?,
    val targetSdk: Int?,
    val requestedPermissions: List<String>,
    val signatures: List<ApkCertificateFingerprint>
)

data class FileContentPreview(
    val textPreview: String,
    val hexDump: String,
    val previewBytesRead: Int,
    val truncatedForText: Boolean,
    val truncatedForHex: Boolean
)

object FileHashRepository {

    suspend fun queryFileMeta(context: Context, uri: Uri): SelectedFileMeta =
        withContext(Dispatchers.IO) {
            var displayName: String? = null
            var sizeBytes: Long? = null
            var lastModifiedMillis: Long? = null
            var mimeType: String? = runCatching { context.contentResolver.getType(uri) }.getOrNull()

            val fullProjection = arrayOf(
                OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )

            val queriedFull = runCatching {
                context.contentResolver.query(uri, fullProjection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).takeIf { it >= 0L }
                        }
                        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                        if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                            lastModifiedMillis = cursor.getLong(modIdx).takeIf { it > 0L }
                        }
                        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                            val queriedMime = cursor.getString(mimeIdx)
                            if (!queriedMime.isNullOrBlank()) {
                                mimeType = queriedMime
                            }
                        }
                    }
                }
            }.isSuccess

            if (!queriedFull) {
                runCatching {
                    val basicProjection = arrayOf(
                        OpenableColumns.DISPLAY_NAME,
                        OpenableColumns.SIZE
                    )
                    context.contentResolver.query(uri, basicProjection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                displayName = cursor.getString(nameIdx)
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                sizeBytes = cursor.getLong(sizeIdx).takeIf { it >= 0L }
                            }
                        }
                    }
                }
            }

            SelectedFileMeta(
                uri = uri,
                displayName = displayName?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: uri.toString(),
                sizeBytes = sizeBytes,
                mimeType = mimeType?.takeIf { it.isNotBlank() },
                lastModifiedMillis = lastModifiedMillis
            )
        }

    suspend fun computeFileHashes(
        context: Context,
        uri: Uri,
        knownSizeBytes: Long?,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): MultiHashResult = withContext(Dispatchers.IO) {
        val total = knownSizeBytes ?: -1L
        var lastEmitMillis = 0L
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open selected file stream")

        stream.use { input ->
            FileHashUtils.computeStreamingHashes(
                input = input,
                totalBytes = total,
                bufferSize = FileHashUtils.DEFAULT_BUFFER_SIZE,
                onProgress = { read, known ->
                    val now = System.currentTimeMillis()
                    if (now - lastEmitMillis >= 40L || (known > 0L && read >= known)) {
                        lastEmitMillis = now
                        onProgress(read, known)
                    }
                },
                checkCancelled = { coroutineContext.ensureActive() }
            )
        }
    }

    suspend fun readContentPreview(context: Context, uri: Uri): FileContentPreview =
        withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Unable to open selected file for preview")

            val maxToRead = FileHashUtils.TEXT_PREVIEW_MAX_BYTES + 1
            val out = ByteArrayOutputStream(minOf(maxToRead, 16 * 1024))
            val buf = ByteArray(8 * 1024)

            stream.use { input ->
                var totalRead = 0
                while (totalRead < maxToRead) {
                    coroutineContext.ensureActive()
                    val remaining = maxToRead - totalRead
                    val read = input.read(buf, 0, minOf(buf.size, remaining))
                    if (read <= 0) break
                    out.write(buf, 0, read)
                    totalRead += read
                }
            }

            val allRead = out.toByteArray()
            val truncatedForText = allRead.size > FileHashUtils.TEXT_PREVIEW_MAX_BYTES
            val truncatedForHex = allRead.size > FileHashUtils.HEX_DUMP_MAX_BYTES
            val textSliceSize = minOf(allRead.size, FileHashUtils.TEXT_PREVIEW_MAX_BYTES)
            val hexSliceSize = minOf(allRead.size, FileHashUtils.HEX_DUMP_MAX_BYTES)

            FileContentPreview(
                textPreview = FileHashUtils.decodeUtf8Preview(allRead, textSliceSize),
                hexDump = FileHashUtils.formatHexDump(allRead, hexSliceSize),
                previewBytesRead = textSliceSize,
                truncatedForText = truncatedForText,
                truncatedForHex = truncatedForHex
            )
        }

    suspend fun inspectUninstalledApk(context: Context, uri: Uri): UninstalledApkInfo? =
        withContext(Dispatchers.IO) {
            sweepStaleApkTempFiles(context)
            val tempFile = File.createTempFile("filehash_apk_", ".apk", context.cacheDir)
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext null

                val buffer = ByteArray(FileHashUtils.DEFAULT_BUFFER_SIZE)
                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }

                coroutineContext.ensureActive()

                val pm = context.packageManager
                val archivePath = tempFile.absolutePath
                val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    PackageManager.GET_SIGNING_CERTIFICATES
                } else {
                    @Suppress("DEPRECATION")
                    PackageManager.GET_SIGNATURES
                }
                val primaryFlags = PackageManager.GET_PERMISSIONS or sigFlag

                val pkgInfo = getPackageArchiveInfoCompat(pm, archivePath, primaryFlags)
                    ?: getPackageArchiveInfoCompat(pm, archivePath, PackageManager.GET_PERMISSIONS)
                    ?: getPackageArchiveInfoCompat(pm, archivePath, 0)
                    ?: return@withContext null

                val appInfo = pkgInfo.applicationInfo
                if (appInfo != null) {
                    appInfo.sourceDir = archivePath
                    appInfo.publicSourceDir = archivePath
                }

                val appLabel = if (appInfo != null) {
                    runCatching { pm.getApplicationLabel(appInfo).toString() }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: pkgInfo.packageName
                } else {
                    pkgInfo.packageName
                }

                val signatures = extractArchiveSignatures(pm, archivePath, pkgInfo)
                val permissions = pkgInfo.requestedPermissions
                    ?.filterNotNull()
                    ?.distinct()
                    ?.sorted()
                    ?: emptyList()

                UninstalledApkInfo(
                    packageName = pkgInfo.packageName,
                    appLabel = appLabel,
                    versionName = pkgInfo.versionName.orEmpty(),
                    versionCode = getVersionCodeCompat(pkgInfo),
                    minSdk = appInfo?.minSdkVersion,
                    targetSdk = appInfo?.targetSdkVersion,
                    requestedPermissions = permissions,
                    signatures = signatures
                )
            } finally {
                runCatching { tempFile.delete() }
            }
        }

    private fun sweepStaleApkTempFiles(context: Context) {
        runCatching {
            context.cacheDir.listFiles { file ->
                file.isFile && file.name.startsWith("filehash_apk_") && file.name.endsWith(".apk")
            }?.forEach { stale ->
                runCatching { stale.delete() }
            }
        }
    }

    private fun extractArchiveSignatures(
        pm: PackageManager,
        archivePath: String,
        primaryInfo: PackageInfo
    ): List<ApkCertificateFingerprint> {
        var rawSignatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = primaryInfo.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners ?: emptyArray()
                else -> signingInfo.signingCertificateHistory ?: emptyArray()
            }
        } else {
            @Suppress("DEPRECATION")
            primaryInfo.signatures ?: emptyArray()
        }

        // Fallback for API 28+ when an archive only exposes legacy v1 signatures
        if (rawSignatures.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            val legacyInfo = getPackageArchiveInfoCompat(pm, archivePath, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            rawSignatures = legacyInfo?.signatures ?: emptyArray()
        }

        return rawSignatures.mapIndexed { idx, signature ->
            val certBytes = signature.toByteArray()
            ApkCertificateFingerprint(
                index = idx + 1,
                md5 = FileHashUtils.computeCertDigest(certBytes, "MD5"),
                sha1 = FileHashUtils.computeCertDigest(certBytes, "SHA-1"),
                sha256 = FileHashUtils.computeCertDigest(certBytes, "SHA-256")
            )
        }
    }

    private fun getPackageArchiveInfoCompat(
        pm: PackageManager,
        archiveFilePath: String,
        flags: Int
    ): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    archiveFilePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(archiveFilePath, flags)
            }
        }.getOrNull()
    }

    private fun getVersionCodeCompat(packageInfo: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
    }
}
