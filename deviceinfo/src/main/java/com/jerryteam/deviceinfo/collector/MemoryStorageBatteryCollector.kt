package com.jerryteam.deviceinfo.collector

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.jerryteam.deviceinfo.R
import com.jerryteam.deviceinfo.model.DeviceInfoFormatter
import com.jerryteam.deviceinfo.model.DeviceInfoItem
import com.jerryteam.deviceinfo.model.DeviceInfoSection
import java.util.Locale

object MemoryStorageBatteryCollector {

    fun collect(context: Context): DeviceInfoSection {
        val items = buildList {
            addAll(collectMemory(context))
            addAll(collectStorage(context))
            addAll(collectBattery(context))
        }
        return DeviceInfoSection(
            id = "memory_storage_battery",
            title = context.getString(R.string.section_memory_storage_battery),
            items = items
        )
    }

    private fun collectMemory(context: Context): List<DeviceInfoItem> {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        val usedMem = (memoryInfo.totalMem - memoryInfo.availMem).coerceAtLeast(0L)
        val lowMemLabel = context.getString(
            if (memoryInfo.lowMemory) R.string.deviceinfo_value_yes else R.string.deviceinfo_value_no
        )
        return listOf(
            DeviceInfoItem(
                context.getString(R.string.label_ram),
                context.getString(
                    R.string.value_avail_total,
                    DeviceInfoFormatter.formatBytes(context, memoryInfo.availMem),
                    DeviceInfoFormatter.formatBytes(context, memoryInfo.totalMem)
                )
            ),
            DeviceInfoItem(
                context.getString(R.string.label_ram_used_low),
                context.getString(
                    R.string.value_ram_used_low,
                    DeviceInfoFormatter.formatBytes(context, usedMem),
                    lowMemLabel
                )
            )
        )
    }

    private fun collectStorage(context: Context): List<DeviceInfoItem> {
        return runCatching {
            val statFs = StatFs(Environment.getDataDirectory().path)
            val total = statFs.totalBytes
            val avail = statFs.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            listOf(
                DeviceInfoItem(
                    context.getString(R.string.label_internal_storage),
                    context.getString(
                        R.string.value_avail_total,
                        DeviceInfoFormatter.formatBytes(context, avail),
                        DeviceInfoFormatter.formatBytes(context, total)
                    )
                ),
                DeviceInfoItem(
                    context.getString(R.string.label_internal_storage_used),
                    DeviceInfoFormatter.formatBytes(context, used)
                )
            )
        }.getOrElse {
            listOf(
                DeviceInfoItem(
                    context.getString(R.string.label_internal_storage),
                    context.getString(R.string.value_read_failed)
                )
            )
        }
    }

    private fun collectBattery(context: Context): List<DeviceInfoItem> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return listOf(
                DeviceInfoItem(
                    context.getString(R.string.label_battery_info),
                    context.getString(R.string.value_unavailable)
                )
            )

        val unknown = context.getString(R.string.deviceinfo_value_unknown)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) "${(level * 100f / scale).toInt()}%" else unknown

        val status = context.getString(
            when (intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
                BatteryManager.BATTERY_STATUS_CHARGING -> R.string.battery_status_charging
                BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.battery_status_discharging
                BatteryManager.BATTERY_STATUS_FULL -> R.string.battery_status_full
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.battery_status_not_charging
                else -> R.string.deviceinfo_value_unknown
            }
        )

        val plugged = context.getString(
            when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
                BatteryManager.BATTERY_PLUGGED_AC -> R.string.battery_plugged_ac
                BatteryManager.BATTERY_PLUGGED_USB -> R.string.battery_plugged_usb
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.battery_plugged_wireless
                0 -> R.string.battery_plugged_none
                else -> R.string.battery_plugged_other
            }
        )

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempStr = if (tempTenths != Int.MIN_VALUE) {
            String.format(Locale.US, "%.1f °C", tempTenths / 10f)
        } else {
            unknown
        }

        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
        val voltageStr = if (voltageMv > 0) "$voltageMv mV" else unknown

        val health = context.getString(
            when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
                BatteryManager.BATTERY_HEALTH_GOOD -> R.string.battery_health_good
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.battery_health_overheat
                BatteryManager.BATTERY_HEALTH_DEAD -> R.string.battery_health_dead
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.battery_health_over_voltage
                BatteryManager.BATTERY_HEALTH_COLD -> R.string.battery_health_cold
                else -> R.string.deviceinfo_value_unknown
            }
        )

        return listOf(
            DeviceInfoItem(context.getString(R.string.label_battery_level), "$pct ($status)"),
            DeviceInfoItem(context.getString(R.string.label_battery_plugged), plugged),
            DeviceInfoItem(context.getString(R.string.label_battery_temp_voltage), "$tempStr / $voltageStr"),
            DeviceInfoItem(context.getString(R.string.label_battery_health), health)
        )
    }
}
