package com.voltix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.voltix.app.ui.BatteryScreen
import com.voltix.app.ui.theme.VoltixTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoltixTheme {
                BatteryScreen()
            }
        }
    }
}
