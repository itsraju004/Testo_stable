package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.ui.screens.AppNavigation
import com.example.ui.theme.TestoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences = remember {
                getSharedPreferences("testo_appearance", MODE_PRIVATE)
            }
            var themeMode by remember {
                mutableStateOf(preferences.getString("theme_mode", null) ?: "dark")
            }
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            fun saveThemeMode(mode: String) {
                themeMode = mode
                preferences.edit().putString("theme_mode", mode).apply()
            }
            TestoTheme(
                darkTheme = darkTheme,
                onDarkThemeChange = { saveThemeMode(if (it) "dark" else "light") },
                themeMode = themeMode,
                onThemeModeChange = ::saveThemeMode,
            ) {
                AppNavigation()
            }
        }
    }
}
