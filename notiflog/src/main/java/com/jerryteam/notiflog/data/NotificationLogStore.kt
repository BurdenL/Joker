package com.jerryteam.notiflog.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object NotificationLogStore {
    private const val PREFS_NAME = "notiflog_store"
    private const val KEY_RECORDS_JSON = "records_json"

    private val lock = Any()
    @Volatile
    private var initialized = false

    private val _records = MutableStateFlow<List<NotificationRecord>>(emptyList())
    val records: StateFlow<List<NotificationRecord>> = _records.asStateFlow()

    fun initialize(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (!initialized) {
                val loaded = loadFromDisk(context.applicationContext)
                _records.value = loaded
                initialized = true
            }
        }
    }

    fun reload(context: Context): Int {
        synchronized(lock) {
            val loaded = loadFromDisk(context.applicationContext)
            _records.value = loaded
            initialized = true
            return loaded.size
        }
    }

    fun addRecord(context: Context, record: NotificationRecord) {
        val appContext = context.applicationContext
        synchronized(lock) {
            if (!initialized) {
                _records.value = loadFromDisk(appContext)
                initialized = true
            }
            val updated = NotificationLogProcessor.appendWithCap(
                existing = _records.value,
                incoming = record,
                maxSize = NotificationLogProcessor.MAX_RECORDS
            )
            _records.value = updated
            saveToDisk(appContext, updated)
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            _records.value = emptyList()
            initialized = true
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_RECORDS_JSON)
                .apply()
        }
    }

    private fun loadFromDisk(appContext: Context): List<NotificationRecord> {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = prefs.getString(KEY_RECORDS_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            val list = ArrayList<NotificationRecord>(minOf(array.length(), NotificationLogProcessor.MAX_RECORDS))
            val limit = minOf(array.length(), NotificationLogProcessor.MAX_RECORDS)
            for (i in 0 until limit) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    NotificationRecord(
                        id = obj.optString("id"),
                        packageName = obj.optString("packageName"),
                        appName = obj.optString("appName"),
                        title = obj.optString("title"),
                        text = obj.optString("text"),
                        subText = obj.optString("subText"),
                        channelId = obj.optString("channelId"),
                        postTime = obj.optLong("postTime", 0L),
                        isOngoing = obj.optBoolean("isOngoing", false),
                        category = obj.optString("category")
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun saveToDisk(appContext: Context, records: List<NotificationRecord>) {
        val array = JSONArray()
        for (record in records) {
            val obj = JSONObject().apply {
                put("id", record.id)
                put("packageName", record.packageName)
                put("appName", record.appName)
                put("title", record.title)
                put("text", record.text)
                put("subText", record.subText)
                put("channelId", record.channelId)
                put("postTime", record.postTime)
                put("isOngoing", record.isOngoing)
                put("category", record.category)
            }
            array.put(obj)
        }
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS_JSON, array.toString())
            .apply()
    }
}
