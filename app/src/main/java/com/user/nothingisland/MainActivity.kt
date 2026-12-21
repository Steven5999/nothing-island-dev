package com.user.nothingisland

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.migrate(this)
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.supportedModes.maxOfOrNull { it.refreshRate }?.let { hz ->
            window.attributes = window.attributes.apply { preferredRefreshRate = hz }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            NTheme {
                // Animation de démarrage : l'appli n'est composée qu'au moment où elle se dévoile, pour que ses propres entrées s'animent
                var splash by rememberSaveable { mutableStateOf(true) }
                var reveal by rememberSaveable { mutableStateOf(false) }
                Box(Modifier.fillMaxSize().background(NBlack)) {
                    if (reveal || !splash) App()
                    if (splash) SplashScreen(onReveal = { reveal = true }, onDone = { splash = false })
                }
            }
        }
    }
}
