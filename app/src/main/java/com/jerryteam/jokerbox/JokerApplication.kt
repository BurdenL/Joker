package com.jerryteam.jokerbox

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import com.jerryteam.jokerbox.settings.JokerPreferences

class JokerApplication : Application() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(JokerPreferences.wrapBaseContext(base))
    }

    override fun onCreate() {
        super.onCreate()
        JokerPreferences.applyApplicationLocale(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        JokerPreferences.applyApplicationLocale(this)
    }
}
