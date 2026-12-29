package com.jerryteam.notiflog.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

object NotificationLogStore {
    private const val PREFS_NAME = "notiflog_store"
    private const val KEY_RECORDS_JSON = "records_json"
    private const val SAVE_DEBOUNCE_MS = 250L
    private const val ONGOING_DEDUPE_WINDOW_MS = 60_000L

    private val lock = Any()
    private val diskLock = Any()
    private val ioDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "notiflog-store-io").apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    @Volatile
    private var initialized = false

    @Volatile
    private var hasPendingSave = false

    private var saveJob: Job? = null

    private val _records = MutableStateFlow<List<NotificationRecord>>(emptyList())
    val records: StateFlow<List<NotificationRecord>> = _records.asStateFlow()

    fun initialize(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        ioScope.launch {
            ensureLoadedOnIo(appContext)
        }
    }

    fun reload(context: Context): Int {
        val appContext = context.applicationContext
        synchronized(diskLock) {
            if (hasPendingSave) {
                val snapshot = synchronized(lock) { _records.value }
                saveToDisk(appContext, snapshot)
                hasPendingSave = false
            }
            val loaded = loadFromDisk(appContext)
            synchronized(lock) {
                _records.value = loaded
                initialized = true
            }
            return loaded.size
        }
    }

    fun addRecord(
        context: Context,
        record: NotificationRecord,
        dedupeOngoingKey: String? = null
    ) {
        val appContext = context.applicationContext
        synchronized(lock) {
            val base = if (record.isOngoing && !dedupeOngoingKey.isNullOrBlank()) {
                val prefix = "${dedupeOngoingKey}_"
                val existing = _records.value
                val matchIdx = existing.indexOfFirst { item ->
                    item.isOngoing &&
                        item.id.startsWith(prefix) &&
                        (record.postTime - item.postTime) in -5_000L..ONGOING_DEDUPE_WINDOW_MS
                }
                if (matchIdx >= 0) {
                    existing.toMutableList().apply { removeAt(matchIdx) }
                } else {
                    existing
                }
            } else {
                _records.value
            }

            val updated = NotificationLogProcessor.appendWithCap(
                existing = base,
                incoming = record,
                maxSize = NotificationLogProcessor.MAX_RECORDS
            )
            _records.value = updated
            hasPendingSave = true
        }
        scheduleDebouncedSave(appContext)
    }

    fun deleteRecord(context: Context, recordId: String) {
        val appContext = context.applicationContext
        val changed = synchronized(lock) {
            val current = _records.value
            val updated = current.filterNot { it.id == recordId }
            if (updated.size != current.size) {
                _records.value = updated
                hasPendingSave = true
                true
            } else {
                false
            }
        }
        if (changed) {
            scheduleDebouncedSave(appContext)
        }
    }

    fun clearAll(context: Context) {
        val appContext = context.applicationContext
        synchronized(lock) {
            saveJob?.cancel()
            saveJob = null
            _records.value = emptyList()
            initialized = true
            hasPendingSave = false
        }
        ioScope.launch {
            synchronized(diskLock) {
                appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_RECORDS_JSON)
                    .apply()
            }
        }
    }

    private fun scheduleDebouncedSave(appContext: Context) {
        synchronized(lock) {
            saveJob?.cancel()
            saveJob = ioScope.launch {
                delay(SAVE_DEBOUNCE_MS)
                ensureLoadedOnIo(appContext)
                val snapshot = synchronized(lock) {
                    hasPendingSave = false
                    _records.value
                }
                synchronized(diskLock) {
                    saveToDisk(appContext, snapshot)
                }
            }
        }
    }

    private fun ensureLoadedOnIo(appContext: Context) {
        if (initialized) return
        val diskRecords = synchronized(diskLock) { loadFromDisk(appContext) }
        synchronized(lock) {
            if (!initialized) {
                val inMemory = _records.value
                if (inMemory.isEmpty()) {
                    _records.value = diskRecords
                } else {
                    val existingIds = inMemory.mapTo(HashSet()) { it.id }
                    val merged = ArrayList<NotificationRecord>(NotificationLogProcessor.MAX_RECORDS)
                    merged.addAll(inMemory)
                    for (item in diskRecords) {
                        if (merged.size >= NotificationLogProcessor.MAX_RECORDS) break
                        if (existingIds.add(item.id)) {
                            merged.add(item)
                        }
                    }
                    _records.value = merged
                }
                initialized = true
            }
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
