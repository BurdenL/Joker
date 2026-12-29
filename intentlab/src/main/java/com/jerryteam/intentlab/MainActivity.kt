package com.jerryteam.intentlab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.intentlab.ui.IntentLabScreen
import com.jerryteam.intentlab.ui.theme.IntentLabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IntentLabTheme {
                IntentLabScreen()
            }
        }
    }
}
