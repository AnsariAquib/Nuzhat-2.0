package com.Nuzhat.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.Nuzhat.assistant.data.NovaAppState
import com.Nuzhat.assistant.ui.NovaApp
import com.Nuzhat.assistant.ui.theme.NovaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val appState = remember { NovaAppState(context) }
            NovaTheme(mode = appState.themeMode, reducedMotion = appState.reducedMotion) {
                NovaApp(appState)
            }
        }
    }
}
