package com.jerryteam.deviceinfo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.deviceinfo.ui.DeviceInfoScreen
import com.jerryteam.deviceinfo.ui.theme.DeviceInfoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DeviceInfoTheme {
                DeviceInfoScreen()
            }
        }
    }
}
