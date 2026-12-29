package com.jerryteam.intentlab.engine

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.util.UUID

sealed class LaunchOutcome {
    data class Success(val skippedInvalidKeys: List<String>) : LaunchOutcome()
    data object NotFound : LaunchOutcome()
    data class SecurityError(val message: String) : LaunchOutcome()
    data class GeneralError(val message: String) : LaunchOutcome()
}

data class BuiltIntentResult(
    val intent: Intent,
    val invalidExtraKeys: List<String>
)

object IntentLauncher {

    fun buildAndroidIntent(spec: IntentSpec): BuiltIntentResult {
        val intent = Intent()
        val action = spec.action.trim()
        if (action.isNotEmpty()) {
            intent.action = action
        }

        val dataUri = spec.dataUri.trim()
        val mimeType = spec.mimeType.trim()
        when {
            dataUri.isNotEmpty() && mimeType.isNotEmpty() -> {
                intent.setDataAndType(Uri.parse(dataUri), mimeType)
            }
            dataUri.isNotEmpty() -> {
                intent.data = Uri.parse(dataUri)
            }
            mimeType.isNotEmpty() -> {
                intent.type = mimeType
            }
        }

        val pkg = spec.packageName.trim()
        val cls = spec.className.trim()
        if (pkg.isNotEmpty() && cls.isNotEmpty()) {
            val fullClassName = IntentLabEngine.resolveFullClassName(pkg, cls)
            intent.component = ComponentName(pkg, fullClassName)
        } else if (pkg.isNotEmpty()) {
            intent.setPackage(pkg)
        }

        val invalidKeys = mutableListOf<String>()
        spec.extras.forEach { extra ->
            val key = extra.key.trim()
            if (key.isEmpty()) return@forEach
            when (val parsed = IntentLabEngine.parseExtraValue(extra)) {
                is ParsedExtraValue.StringVal -> intent.putExtra(key, parsed.value)
                is ParsedExtraValue.IntVal -> intent.putExtra(key, parsed.value)
                is ParsedExtraValue.BoolVal -> intent.putExtra(key, parsed.value)
                is ParsedExtraValue.Invalid -> invalidKeys.add(key)
            }
        }

        return BuiltIntentResult(intent = intent, invalidExtraKeys = invalidKeys)
    }

    fun queryMatchingActivities(context: Context, spec: IntentSpec): List<ResolvedActivityItem> {
        val pm = context.packageManager
        val intent = runCatching { buildAndroidIntent(spec).intent }.getOrNull() ?: return emptyList()
        val queryFlags = if (intent.component != null) 0 else PackageManager.MATCH_DEFAULT_ONLY
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(queryFlags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, queryFlags)
            }
        }.getOrDefault(emptyList())

        return resolveInfos.mapNotNull { info ->
            val activityInfo = info.activityInfo ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(pm).toString() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: activityInfo.packageName
            ResolvedActivityItem(
                appLabel = label,
                packageName = activityInfo.packageName,
                activityName = activityInfo.name
            )
        }.distinctBy { "${it.packageName}/${it.activityName}" }
    }

    fun launchIntent(context: Context, spec: IntentSpec): LaunchOutcome {
        return try {
            val built = buildAndroidIntent(spec)
            built.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(built.intent)
            LaunchOutcome.Success(built.invalidExtraKeys)
        } catch (_: ActivityNotFoundException) {
            LaunchOutcome.NotFound
        } catch (e: SecurityException) {
            LaunchOutcome.SecurityError(e.localizedMessage ?: e.javaClass.simpleName)
        } catch (e: Exception) {
            LaunchOutcome.GeneralError(e.localizedMessage ?: e.javaClass.simpleName)
        }
    }
}

object IntentHistoryStore {
    private const val PREFS_NAME = "intent_lab_prefs"
    private const val KEY_RECORDS_JSON = "saved_intent_records_json"
    private const val MAX_HISTORY_ITEMS = 50

    fun loadRecords(context: Context): List<SavedIntentRecord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECORDS_JSON, "") ?: ""
        return IntentRecordJsonCodec.deserialize(raw)
            .sortedByDescending { it.timestampMillis }
    }

    fun recordLaunch(
        context: Context,
        spec: IntentSpec,
        fallbackLabel: String
    ): List<SavedIntentRecord> {
        val existing = loadRecords(context).toMutableList()
        val now = System.currentTimeMillis()
        val topHistoryIdx = existing.indexOfFirst { !it.isFavorite }
        if (topHistoryIdx >= 0 && existing[topHistoryIdx].spec == spec) {
            existing[topHistoryIdx] = existing[topHistoryIdx].copy(timestampMillis = now)
        } else {
            val newEntry = SavedIntentRecord(
                id = UUID.randomUUID().toString(),
                label = IntentLabEngine.deriveRecordLabel(spec, fallbackLabel),
                spec = spec,
                timestampMillis = now,
                isFavorite = false
            )
            existing.add(0, newEntry)
        }
        val trimmed = pruneHistory(existing)
        saveRecords(context, trimmed)
        return trimmed
    }

    fun saveFavorite(
        context: Context,
        spec: IntentSpec,
        label: String,
        fallbackLabel: String
    ): List<SavedIntentRecord> {
        val existing = loadRecords(context).toMutableList()
        val resolvedLabel = label.trim().ifEmpty {
            IntentLabEngine.deriveRecordLabel(spec, fallbackLabel)
        }
        val newEntry = SavedIntentRecord(
            id = UUID.randomUUID().toString(),
            label = resolvedLabel,
            spec = spec,
            timestampMillis = System.currentTimeMillis(),
            isFavorite = true
        )
        existing.add(0, newEntry)
        val trimmed = pruneHistory(existing)
        saveRecords(context, trimmed)
        return trimmed
    }

    fun toggleFavorite(context: Context, recordId: String): List<SavedIntentRecord> {
        val updated = loadRecords(context).map { record ->
            if (record.id == recordId) record.copy(isFavorite = !record.isFavorite) else record
        }
        val trimmed = pruneHistory(updated)
        saveRecords(context, trimmed)
        return trimmed
    }

    fun deleteRecord(context: Context, recordId: String): List<SavedIntentRecord> {
        val updated = loadRecords(context).filterNot { it.id == recordId }
        saveRecords(context, updated)
        return updated
    }

    fun clearHistory(context: Context): List<SavedIntentRecord> {
        val favoritesOnly = loadRecords(context).filter { it.isFavorite }
        saveRecords(context, favoritesOnly)
        return favoritesOnly
    }

    private fun pruneHistory(records: List<SavedIntentRecord>): List<SavedIntentRecord> {
        val favorites = records.filter { it.isFavorite }
        val history = records.filterNot { it.isFavorite }.take(MAX_HISTORY_ITEMS)
        return (favorites + history).sortedByDescending { it.timestampMillis }
    }

    private fun saveRecords(context: Context, records: List<SavedIntentRecord>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_RECORDS_JSON, IntentRecordJsonCodec.serialize(records)).apply()
    }
}
