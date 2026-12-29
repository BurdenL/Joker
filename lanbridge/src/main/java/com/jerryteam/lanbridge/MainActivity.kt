package com.jerryteam.lanbridge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.lanbridge.engine.LanBridgeRuntime
import com.jerryteam.lanbridge.ui.LanBridgeScreen
import com.jerryteam.lanbridge.ui.theme.LanBridgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LanBridgeTheme {
                LanBridgeScreen()
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            LanBridgeRuntime.stopIfRunning()
        }
        super.onDestroy()
    }
}
