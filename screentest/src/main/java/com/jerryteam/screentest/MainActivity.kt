package com.jerryteam.screentest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.screentest.ui.ScreenTestScreen
import com.jerryteam.screentest.ui.theme.ScreenTestTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScreenTestTheme {
                ScreenTestScreen()
            }
        }
    }
}
