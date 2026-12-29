package com.jerryteam.sensorlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.sensorlab.ui.SensorLabScreen
import com.jerryteam.sensorlab.ui.theme.SensorLabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SensorLabTheme {
                SensorLabScreen()
            }
        }
    }
}
