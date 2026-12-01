package com.ascii.livewallpaper.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ascii.livewallpaper.data.SourceType
import com.ascii.livewallpaper.engine.AsciiPreviewSurface
import com.ascii.livewallpaper.ui.components.AsciiSettingsBottomSheet
import com.ascii.livewallpaper.ui.components.FloatingAsciiToolbar
import com.ascii.livewallpaper.ui.components.LiveTelemetryPill
import com.ascii.livewallpaper.ui.strings.LocalAppStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: AsciiViewModel,
    onSetWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalAppStrings.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    // Sync active Material You dynamic palette into DataStore for WallpaperService
    val dynamicFg = MaterialTheme.colorScheme.primary.toArgb()
    val dynamicBg = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()
    LaunchedEffect(dynamicFg, dynamicBg) {
        viewModel.syncMaterialYouPalette(dynamicFg, dynamicBg)
    }

    val previewSurface = remember { AsciiPreviewSurface(context) }

    DisposableEffect(lifecycleOwner, previewSurface) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> previewSurface.onResume()
                Lifecycle.Event.ON_PAUSE -> previewSurface.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            previewSurface.release()
        }
    }

    LaunchedEffect(settings) {
        previewSurface.applySettings(settings)
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onMediaPicked(uri)
        }
    }

    val launchPicker = {
        mediaPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Fullscreen live OpenGL ES 3.0 ASCII preview
        AndroidView(
            factory = { previewSurface },
            modifier = Modifier.fillMaxSize(),
        )

        // Top live telemetry pill
        val sourceTag = when (settings.sourceType) {
            SourceType.DEMO -> settings.demoPreset.tag
            SourceType.IMAGE -> strings.photoTag
            SourceType.VIDEO -> strings.videoTag
        }
        LiveTelemetryPill(
            sourceTag = sourceTag,
            columns = settings.columns,
            fps = settings.targetFps,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp, start = 16.dp, end = 16.dp),
        )

        // MD3 Expressive Floating Toolbar + Morphing Set Wallpaper button
        FloatingAsciiToolbar(
            onPickMedia = launchPicker,
            onCycleDemo = viewModel::cycleDemoPreset,
            onOpenSettings = { showSettingsSheet = true },
            onApplyWallpaper = onSetWallpaper,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 22.dp, start = 16.dp, end = 16.dp),
        )

        if (showSettingsSheet) {
            val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
            AsciiSettingsBottomSheet(
                settings = settings,
                sheetState = sheetState,
                onDismiss = { showSettingsSheet = false },
                onPickMedia = launchPicker,
                onUpdate = viewModel::updateSettings,
            )
        }
    }
}
