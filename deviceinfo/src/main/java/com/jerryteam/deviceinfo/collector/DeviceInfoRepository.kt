package com.jerryteam.deviceinfo.collector

import android.content.Context
import com.jerryteam.deviceinfo.model.DeviceInfoSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DeviceInfoRepository {

    suspend fun collectAll(context: Context): DeviceInfoSnapshot = withContext(Dispatchers.IO) {
        val sections = listOf(
            SystemHardwareCollector.collect(context),
            MemoryStorageBatteryCollector.collect(context),
            NetworkLocaleCollector.collect(context),
            IdentifierCollector.collect(context)
        )
        DeviceInfoSnapshot(
            sections = sections,
            collectedAtMillis = System.currentTimeMillis()
        )
    }
}
