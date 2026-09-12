package com.duomotion.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxSize

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF8B7CF6),
                    background = Color(0xFFE6E4DF),
                    surface = Color(0xFFFFFFFF),
                    onBackground = Color(0xFF13213C),
                    onSurface = Color(0xFF13213C),
                ),
            ) {
                MusicPlayerScreen(Modifier.fillMaxSize())
            }
        }
    }
}
