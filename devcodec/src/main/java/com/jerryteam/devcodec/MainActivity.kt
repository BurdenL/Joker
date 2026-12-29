package com.jerryteam.devcodec

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.devcodec.ui.DevCodecScreen
import com.jerryteam.devcodec.ui.theme.DevCodecTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DevCodecTheme {
                DevCodecScreen()
            }
        }
    }
}
