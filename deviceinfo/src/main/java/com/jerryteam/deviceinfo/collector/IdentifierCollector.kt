package com.jerryteam.deviceinfo.collector

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.google.android.gms.ads.identifier.AdvertisingIdClient
import com.google.android.gms.common.GooglePlayServicesNotAvailableException
import com.google.android.gms.common.GooglePlayServicesRepairableException
import com.jerryteam.deviceinfo.R
import com.jerryteam.deviceinfo.model.DeviceInfoItem
import com.jerryteam.deviceinfo.model.DeviceInfoSection
import java.io.IOException

object IdentifierCollector {

    private const val GMS_PACKAGE = "com.google.android.gms"

    fun collect(context: Context): DeviceInfoSection {
        val androidId = readAndroidId(context)
        val (gaid, limitAdTracking) = readGaid(context)
        val gmsStatus = readGmsVersion(context)

        return DeviceInfoSection(
            id = "identifiers",
            title = context.getString(R.string.section_identifiers),
            items = listOf(
                DeviceInfoItem(context.getString(R.string.label_android_id), androidId),
                DeviceInfoItem(context.getString(R.string.label_gaid), gaid),
                DeviceInfoItem(context.getString(R.string.label_limit_ad_tracking), limitAdTracking),
                DeviceInfoItem(context.getString(R.string.label_gms), gmsStatus)
            )
        )
    }

    @SuppressLint("HardwareIds")
    private fun readAndroidId(context: Context): String {
        return runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.value_unavailable)
        }.getOrElse {
            context.getString(R.string.value_fetch_failed_format, it.message ?: "")
        }
    }

    private fun readGaid(context: Context): Pair<String, String> {
        val unavailable = context.getString(R.string.value_unavailable)
        return try {
            val info = AdvertisingIdClient.getAdvertisingIdInfo(context)
            val id = info.id?.takeIf { it.isNotBlank() } ?: context.getString(R.string.gaid_empty)
            val lat = context.getString(
                if (info.isLimitAdTrackingEnabled) R.string.gaid_lat_enabled else R.string.gaid_lat_disabled
            )
            id to lat
        } catch (_: GooglePlayServicesNotAvailableException) {
            context.getString(R.string.gaid_gms_not_available) to unavailable
        } catch (_: GooglePlayServicesRepairableException) {
            context.getString(R.string.gaid_gms_repairable) to unavailable
        } catch (e: IOException) {
            val detail = e.message ?: context.getString(R.string.gaid_io_error)
            context.getString(R.string.value_fetch_failed_format, detail) to unavailable
        } catch (e: IllegalStateException) {
            val detail = e.message ?: context.getString(R.string.gaid_state_error)
            context.getString(R.string.value_fetch_failed_format, detail) to unavailable
        } catch (e: SecurityException) {
            val detail = e.message ?: "SecurityException"
            context.getString(R.string.gaid_no_permission, detail) to unavailable
        }
    }

    private fun readGmsVersion(context: Context): String {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(GMS_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(GMS_PACKAGE, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            val versionName = pkgInfo.versionName ?: context.getString(R.string.deviceinfo_value_unknown)
            context.getString(R.string.gms_installed, versionName, versionCode)
        } catch (_: PackageManager.NameNotFoundException) {
            context.getString(R.string.gms_not_installed)
        } catch (e: Exception) {
            context.getString(R.string.gms_check_failed, e.message ?: "")
        }
    }
}
