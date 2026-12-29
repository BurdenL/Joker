package com.jerryteam.jokerbox

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.jerryteam.jokerbox.settings.JokerPreferences
import com.jerryteam.jokerbox.settings.ThemeMode
import com.jerryteam.jokerbox.ui.JokerApp
import com.jerryteam.jokerbox.ui.theme.JokerTheme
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
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                            Color.argb(0x80, 0x1b, 0x1b, 0x1b)
                        )
                    }
                )
                onDispose {}
            }
            JokerTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor
            ) {
                JokerApp(memoryController = memoryController)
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
