package com.jerryteam.appinspector.inspector

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.jerryteam.appinspector.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object AppInspectorRepository {

    private fun computeTotalApkSizeBytes(appInfo: ApplicationInfo, fallback: Long = 0L): Long {
        var total = 0L
        val baseDir = appInfo.sourceDir.orEmpty()
        if (baseDir.isNotBlank()) {
            total += runCatching { File(baseDir).length() }.getOrDefault(0L)
        }
        appInfo.splitSourceDirs?.forEach { splitPath ->
            if (!splitPath.isNullOrBlank()) {
                total += runCatching { File(splitPath).length() }.getOrDefault(0L)
            }
        }
        return if (total > 0L) total else fallback
    }

    suspend fun loadInstalledApps(context: Context): List<AppSummary> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = getInstalledPackagesCompat(pm)
        packages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val appName = runCatching { pm.getApplicationLabel(appInfo).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: pkgInfo.packageName
            val sourceDir = appInfo.sourceDir.orEmpty()
            val apkSize = computeTotalApkSizeBytes(appInfo)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            AppSummary(
                packageName = pkgInfo.packageName,
                appName = appName,
                versionName = pkgInfo.versionName.orEmpty(),
                versionCode = getVersionCodeCompat(pkgInfo),
                isSystemApp = isSystem,
                apkSizeBytes = apkSize,
                lastUpdateTime = pkgInfo.lastUpdateTime,
                minSdk = appInfo.minSdkVersion,
                targetSdk = appInfo.targetSdkVersion,
                sourceDir = sourceDir
            )
        }.sortedWith(
            compareBy<AppSummary> { it.appName.lowercase(Locale.getDefault()) }
                .thenBy { it.packageName }
        )
    }

    suspend fun loadAppDetail(context: Context, summary: AppSummary): AppDetail? =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val pkgName = summary.packageName

            val baseInfo = getPackageInfoSafe(pm, pkgName, 0) ?: return@withContext null
            val signatures = extractSignatures(pm, pkgName)
            val permInfo = getPackageInfoSafe(pm, pkgName, PackageManager.GET_PERMISSIONS)
            val activitiesInfo = getPackageInfoSafe(pm, pkgName, PackageManager.GET_ACTIVITIES)
            val servicesInfo = getPackageInfoSafe(pm, pkgName, PackageManager.GET_SERVICES)
            val receiversInfo = getPackageInfoSafe(pm, pkgName, PackageManager.GET_RECEIVERS)
            val providersInfo = getPackageInfoSafe(pm, pkgName, PackageManager.GET_PROVIDERS)

            val declaredPermissions = permInfo?.permissions
                ?.mapNotNull { it?.name }
                ?.distinct()
                ?.sorted()
                ?: emptyList()

            val requestedPermissions = permInfo?.requestedPermissions
                ?.filterNotNull()
                ?.distinct()
                ?.sorted()
                ?: emptyList()

            val exportedComponents = ExportedComponents(
                activities = activitiesInfo?.activities
                    ?.filter { it.exported }
                    ?.map { it.name }
                    ?.distinct()
                    ?.sorted()
                    ?: emptyList(),
                services = servicesInfo?.services
                    ?.filter { it.exported }
                    ?.map { it.name }
                    ?.distinct()
                    ?.sorted()
                    ?: emptyList(),
                receivers = receiversInfo?.receivers
                    ?.filter { it.exported }
                    ?.map { it.name }
                    ?.distinct()
                    ?.sorted()
                    ?: emptyList(),
                providers = providersInfo?.providers
                    ?.filter { it.exported }
                    ?.map { it.name }
                    ?.distinct()
                    ?.sorted()
                    ?: emptyList()
            )

            val appInfo = baseInfo.applicationInfo
            val refreshedSummary = if (appInfo != null) {
                val sourceDir = appInfo.sourceDir.orEmpty()
                val apkSize = computeTotalApkSizeBytes(appInfo, fallback = summary.apkSizeBytes)
                summary.copy(
                    versionName = baseInfo.versionName.orEmpty(),
                    versionCode = getVersionCodeCompat(baseInfo),
                    isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                    apkSizeBytes = apkSize,
                    lastUpdateTime = baseInfo.lastUpdateTime,
                    minSdk = appInfo.minSdkVersion,
                    targetSdk = appInfo.targetSdkVersion,
                    sourceDir = sourceDir
                )
            } else {
                summary
            }

            val canLaunch = runCatching { pm.getLaunchIntentForPackage(pkgName) != null }
                .getOrDefault(false)

            AppDetail(
                summary = refreshedSummary,
                firstInstallTime = baseInfo.firstInstallTime,
                signatures = signatures,
                declaredPermissions = declaredPermissions,
                requestedPermissions = requestedPermissions,
                exportedComponents = exportedComponents,
                canLaunch = canLaunch
            )
        }

    suspend fun prepareApkForSharing(context: Context, summary: AppSummary): Uri? =
        withContext(Dispatchers.IO) {
            val sourcePath = summary.sourceDir
            if (sourcePath.isBlank()) return@withContext null
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists() || !sourceFile.canRead()) return@withContext null

            var targetFile: File? = null
            try {
                val shareDir = File(context.cacheDir, "shared_apks")
                if (!shareDir.exists()) {
                    shareDir.mkdirs()
                }
                shareDir.listFiles()?.forEach { oldFile ->
                    if (oldFile.isFile) oldFile.delete()
                }
                val safePkg = AppInspectorFormatters.sanitizeFileNameSegment(summary.packageName)
                val safeVer = AppInspectorFormatters.sanitizeFileNameSegment(
                    summary.versionName.ifBlank { summary.versionCode.toString() }
                )
                val outFile = File(shareDir, "$safePkg-v$safeVer.apk")
                targetFile = outFile

                val buffer = ByteArray(64 * 1024)
                sourceFile.inputStream().use { input ->
                    outFile.outputStream().use { output ->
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
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
            } catch (ce: CancellationException) {
                targetFile?.delete()
                throw ce
            } catch (_: Exception) {
                targetFile?.delete()
                null
            }
        }

    fun buildFullReport(context: Context, detail: AppDetail): String {
        val summary = detail.summary
        val unknown = context.getString(R.string.appinspector_value_unknown)
        val appType = if (summary.isSystemApp) {
            context.getString(R.string.value_app_type_system)
        } else {
            context.getString(R.string.value_app_type_user)
        }
        val installTime = AppInspectorFormatters.formatTimestamp(detail.firstInstallTime)
            .ifEmpty { unknown }
        val updateTime = AppInspectorFormatters.formatTimestamp(summary.lastUpdateTime)
            .ifEmpty { unknown }

        return buildString {
            appendLine(context.getString(R.string.appinspector_report_header))
            appendLine("${context.getString(R.string.label_app_name)}: ${summary.appName}")
            appendLine("${context.getString(R.string.label_package_name)}: ${summary.packageName}")
            appendLine(
                "${context.getString(R.string.label_version_name)}: ${summary.versionName.ifBlank { unknown }}"
            )
            appendLine("${context.getString(R.string.label_version_code)}: ${summary.versionCode}")
            appendLine(
                "${context.getString(R.string.label_min_sdk)}: ${context.getString(R.string.value_api_level, summary.minSdk)}"
            )
            appendLine(
                "${context.getString(R.string.label_target_sdk)}: ${context.getString(R.string.value_api_level, summary.targetSdk)}"
            )
            appendLine(
                "${context.getString(R.string.label_apk_size)}: ${AppInspectorFormatters.formatApkSize(summary.apkSizeBytes)}"
            )
            appendLine("${context.getString(R.string.label_app_type)}: $appType")
            appendLine("${context.getString(R.string.label_first_install_time)}: $installTime")
            appendLine("${context.getString(R.string.label_last_update_time)}: $updateTime")
            appendLine(
                "${context.getString(R.string.label_source_dir)}: ${summary.sourceDir.ifBlank { unknown }}"
            )

            appendLine()
            appendLine(context.getString(R.string.report_signatures_header))
            if (detail.signatures.isEmpty()) {
                appendLine(context.getString(R.string.signatures_empty))
            } else {
                detail.signatures.forEach { sig ->
                    appendLine(context.getString(R.string.signature_cert_title, sig.index))
                    appendLine("  ${context.getString(R.string.signature_md5)}: ${sig.md5}")
                    appendLine("  ${context.getString(R.string.signature_sha1)}: ${sig.sha1}")
                    appendLine("  ${context.getString(R.string.signature_sha256)}: ${sig.sha256}")
                }
            }

            appendLine()
            appendLine(context.getString(R.string.report_exported_header))
            val exported = detail.exportedComponents
            if (exported.totalCount == 0) {
                appendLine(context.getString(R.string.components_none))
            } else {
                appendComponentGroup(
                    context.getString(R.string.component_activities, exported.activities.size),
                    exported.activities
                )
                appendComponentGroup(
                    context.getString(R.string.component_services, exported.services.size),
                    exported.services
                )
                appendComponentGroup(
                    context.getString(R.string.component_receivers, exported.receivers.size),
                    exported.receivers
                )
                appendComponentGroup(
                    context.getString(R.string.component_providers, exported.providers.size),
                    exported.providers
                )
            }

            appendLine()
            appendLine(context.getString(R.string.report_declared_permissions_header))
            if (detail.declaredPermissions.isEmpty()) {
                appendLine(context.getString(R.string.permissions_none))
            } else {
                detail.declaredPermissions.forEach { appendLine("  - $it") }
            }

            appendLine()
            appendLine(context.getString(R.string.report_requested_permissions_header))
            if (detail.requestedPermissions.isEmpty()) {
                appendLine(context.getString(R.string.permissions_none))
            } else {
                detail.requestedPermissions.forEach { appendLine("  - $it") }
            }
        }.trimEnd()
    }

    private fun StringBuilder.appendComponentGroup(header: String, items: List<String>) {
        if (items.isEmpty()) return
        appendLine(header)
        items.forEach { appendLine("  - $it") }
    }

    private fun extractSignatures(pm: PackageManager, packageName: String): List<SignatureFingerprint> {
        val rawSignatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = getPackageInfoSafe(pm, packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info?.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners ?: emptyArray()
                else -> signingInfo.signingCertificateHistory ?: emptyArray()
            }
        } else {
            @Suppress("DEPRECATION")
            val info = getPackageInfoSafe(pm, packageName, PackageManager.GET_SIGNATURES)
            @Suppress("DEPRECATION")
            info?.signatures ?: emptyArray()
        }

        return rawSignatures.mapIndexed { idx, signature ->
            val certBytes = signature.toByteArray()
            SignatureFingerprint(
                index = idx + 1,
                md5 = AppInspectorFormatters.computeDigestHex(certBytes, "MD5"),
                sha1 = AppInspectorFormatters.computeDigestHex(certBytes, "SHA-1"),
                sha256 = AppInspectorFormatters.computeDigestHex(certBytes, "SHA-256")
            )
        }
    }

    private fun getInstalledPackagesCompat(pm: PackageManager): List<PackageInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        }.getOrDefault(emptyList())
    }

    private fun getPackageInfoSafe(pm: PackageManager, packageName: String, flags: Int): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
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
