package com.ascii.livewallpaper.ui.screens

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ascii.livewallpaper.ui.theme.AsciiLiveWallpaperTheme

/**
 * Activity launched when the user taps "Settings" on the system wallpaper picker screen.
 */
class WallpaperPreviewActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val viewModel: AsciiViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            AsciiLiveWallpaperTheme(
                dynamicColor = settings.dynamicTheme,
                language = settings.appLanguage,
            ) {
                MainScreen(
                    viewModel = viewModel,
                    onSetWallpaper = { finish() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
