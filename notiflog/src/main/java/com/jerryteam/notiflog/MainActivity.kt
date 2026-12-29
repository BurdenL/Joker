package com.jerryteam.notiflog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.notiflog.ui.NotifLogScreen
import com.jerryteam.notiflog.ui.theme.NotifLogTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotifLogTheme {
                NotifLogScreen(lifecycleOwner = this)
            }
        }
    }
}
