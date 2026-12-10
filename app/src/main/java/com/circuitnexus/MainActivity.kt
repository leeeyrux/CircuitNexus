package com.circuitnexus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.circuitnexus.core.ui.theme.CircuitNexusTheme
import com.circuitnexus.ui.DemoScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CircuitNexusTheme {
                DemoScreen()
            }
        }
    }
}
