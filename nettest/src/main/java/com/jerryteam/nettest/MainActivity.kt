package com.jerryteam.nettest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.nettest.ui.NetTestScreen
import com.jerryteam.nettest.ui.theme.NetTestTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NetTestTheme {
                NetTestScreen()
            }
        }
    }
}
