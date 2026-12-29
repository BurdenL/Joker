package com.jerryteam.joker

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.jerryteam.joker.settings.JokerPreferences
import com.jerryteam.joker.settings.ThemeMode
import com.jerryteam.joker.ui.JokerApp
import com.jerryteam.joker.ui.theme.JokerTheme
import com.jerryteam.lanbridge.engine.LanBridgeRuntime
import com.jerryteam.stresstest.engine.MemoryStressController

class MainActivity : ComponentActivity() {

    private val memoryController = MemoryStressController()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(JokerPreferences.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JokerPreferences.ensureLoaded(this)
        enableEdgeToEdge()
        setContent {
            val settings by JokerPreferences.state.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            JokerTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor
            ) {
                JokerApp(
                    memoryController = memoryController,
                    lifecycleOwner = this
                )
            }
        }
    }

    override fun onDestroy() {
        memoryController.releaseAll()
        if (isFinishing) {
            LanBridgeRuntime.stopIfRunning()
        }
        super.onDestroy()
    }
}
