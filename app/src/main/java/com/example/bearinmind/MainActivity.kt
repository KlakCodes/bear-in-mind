package com.example.bearinmind

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.bearinmind.data.AppSettings
import com.example.bearinmind.data.useDarkTheme
import com.example.bearinmind.data.useDynamicColor
import com.example.bearinmind.ui.BearInMindRoot
import com.example.bearinmind.ui.theme.BearInMindTheme
import com.example.bearinmind.ui.theme.supportsDynamicColor

class MainActivity : ComponentActivity() {

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* nothing to do */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val settingsFlow = Graph.settingsRepository.settings
        setContent {
            // Null until DataStore's first read (a few ms), so the wrong theme never flashes on launch
            val settings: AppSettings? by settingsFlow.collectAsState(initial = null)
            val current = settings ?: return@setContent
            BearInMindTheme(
                darkTheme = current.useDarkTheme(isSystemInDarkTheme()),
                dynamicColor = current.useDynamicColor(supportsDynamicColor),
            ) {
                BearInMindRoot()
            }
        }
    }
}
