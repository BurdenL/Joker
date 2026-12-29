package com.jerryteam.stresstest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jerryteam.stresstest.engine.MemoryStressController
import com.jerryteam.stresstest.ui.StressTestScreen
import com.jerryteam.stresstest.ui.theme.StressTestTheme

class MainActivity : ComponentActivity() {

    private val memoryController = MemoryStressController()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StressTestTheme {
                StressTestScreen(memoryController = memoryController)
            }
        }
    }

    override fun onDestroy() {
        memoryController.releaseAll()
        super.onDestroy()
    }
}
