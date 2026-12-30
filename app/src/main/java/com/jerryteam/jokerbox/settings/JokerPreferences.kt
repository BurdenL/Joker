package com.jerryteam.jokerbox.settings

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.jerryteam.jokerbox.R
import com.jerryteam.jokerbox.ui.JokerTool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

object JokerPreferences {

    private const val PREFS_NAME = "joker_app_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_DASHBOARD_LAYOUT = "dashboard_layout"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val KEY_RECENT_TOOLS = "recent_tools"

    private val _state = MutableStateFlow(JokerSettingsState())
    val state: StateFlow<JokerSettingsState> = _state.asStateFlow()

    @Volatile
    private var initialized = false

    fun ensureLoaded(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lang = readCurrentLanguage(context, prefs)
        if (!initialized) {
            _state.value = JokerSettingsState(
                themeMode = ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)),
                dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false),
                dashboardLayout = DashboardLayout.fromStorage(prefs.getString(KEY_DASHBOARD_LAYOUT, null)),
                appLanguage = lang,
                recentToolIds = JokerRecentTools.parse(prefs.getString(KEY_RECENT_TOOLS, null))
            )
            initialized = true
        } else if (_state.value.appLanguage != lang) {
            // Re-sync if per-app language was changed in Android 13+ system settings
            _state.value = _state.value.copy(appLanguage = lang)
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setDynamicColor(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _state.value = _state.value.copy(dynamicColor = enabled)
    }

    fun setDashboardLayout(context: Context, layout: DashboardLayout) {
        prefs(context).edit().putString(KEY_DASHBOARD_LAYOUT, layout.storageValue).apply()
        _state.value = _state.value.copy(dashboardLayout = layout)
    }

    fun recordToolUsed(context: Context, toolId: String) {
        val updated = JokerRecentTools.record(_state.value.recentToolIds, toolId)
        if (updated == _state.value.recentToolIds) return
        prefs(context).edit().putString(KEY_RECENT_TOOLS, JokerRecentTools.serialize(updated)).apply()
        _state.value = _state.value.copy(recentToolIds = updated)
    }

    fun setAppLanguage(context: Context, language: AppLanguage) {
        prefs(context).edit().putString(KEY_APP_LANGUAGE, language.tag).apply()
        _state.value = _state.value.copy(appLanguage = language)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = if (language == AppLanguage.SYSTEM) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(language.tag)
            }
        } else {
            applyApplicationLocale(context.applicationContext)
            findActivity(context)?.recreate()
        }
    }

    fun wrapBaseContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val language = AppLanguage.fromTag(prefs.getString(KEY_APP_LANGUAGE, null))
        val targetLocale = resolveTargetLocale(language)
        Locale.setDefault(targetLocale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(targetLocale))
        return base.createConfigurationContext(config)
    }

    @Suppress("DEPRECATION")
    fun applyApplicationLocale(appContext: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val language = AppLanguage.fromTag(prefs.getString(KEY_APP_LANGUAGE, null))
        val targetLocale = resolveTargetLocale(language)
        Locale.setDefault(targetLocale)
        val res = appContext.resources
        val config = Configuration(res.configuration)
        config.setLocales(LocaleList(targetLocale))
        res.updateConfiguration(config, res.displayMetrics)
    }

    private fun resolveTargetLocale(language: AppLanguage): Locale {
        if (language != AppLanguage.SYSTEM) {
            return Locale.forLanguageTag(language.tag)
        }
        val sysLocales = Resources.getSystem().configuration.locales
        return if (!sysLocales.isEmpty) sysLocales[0] else Locale.getDefault()
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    private fun readCurrentLanguage(
        context: Context,
        prefs: android.content.SharedPreferences
    ): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val appLocales = localeManager?.applicationLocales
            if (appLocales != null && !appLocales.isEmpty) {
                return AppLanguage.fromTag(appLocales[0]?.toLanguageTag())
            }
            return AppLanguage.SYSTEM
        }
        return AppLanguage.fromTag(prefs.getString(KEY_APP_LANGUAGE, null))
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

object JokerAppInfoProvider {

    const val REPOSITORY_URL = "https://github.com/BurdenL/Joker"

    suspend fun loadAppInfo(context: Context): JokerAppInfo = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val pkgName = context.packageName
        val unknown = context.getString(R.string.joker_unknown)

        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    pkgName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull()

        val versionCode = if (pkgInfo != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
        } else {
            0L
        }

        val appInfo = pkgInfo?.applicationInfo
        val sha256 = extractSigningSha256(pkgInfo) ?: unknown

        JokerAppInfo(
            packageName = pkgName,
            versionName = pkgInfo?.versionName ?: unknown,
            versionCode = versionCode,
            targetSdk = appInfo?.targetSdkVersion ?: 0,
            minSdk = appInfo?.minSdkVersion ?: 24,
            moduleCount = JokerTool.entries.size,
            signingSha256 = sha256,
            firstInstallTimeMillis = pkgInfo?.firstInstallTime ?: 0L,
            lastUpdateTimeMillis = pkgInfo?.lastUpdateTime ?: 0L
        )
    }

    suspend fun calculateCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        dirSize(context.cacheDir) + (context.externalCacheDir?.let { dirSize(it) } ?: 0L)
    }

    suspend fun clearAppCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = dirSize(context.cacheDir) + (context.externalCacheDir?.let { dirSize(it) } ?: 0L)
        deleteChildren(context.cacheDir)
        context.externalCacheDir?.let { deleteChildren(it) }
        val after = dirSize(context.cacheDir) + (context.externalCacheDir?.let { dirSize(it) } ?: 0L)
        (before - after).coerceAtLeast(0L)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists()) return
        dir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    private fun extractSigningSha256(pkgInfo: android.content.pm.PackageInfo?): String? {
        if (pkgInfo == null) return null
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo ?: return null
            val signers = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
            signers?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        } ?: return null

        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            JokerSettingsFormatters.formatColonHex(digest)
        }.getOrNull()
    }
}
