package com.ascii.livewallpaper.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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
import androidx.compose.runtime.rememberUpdatedState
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
import com.ascii.livewallpaper.engine.AudioMonitorStatus
import com.ascii.livewallpaper.ui.components.AsciiSettingsBottomSheet
import com.ascii.livewallpaper.ui.components.FloatingAsciiToolbar
import com.ascii.livewallpaper.ui.components.LiveTelemetryPill
import com.ascii.livewallpaper.ui.strings.LocalAppStrings
import kotlinx.coroutines.delay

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
    val latestSettings by rememberUpdatedState(settings)
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var hasAudioPermission by remember { mutableStateOf(hasRecordAudioPermission(context)) }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }
    var previewAudioDemo by remember { mutableStateOf(false) }
    var audioStatus by remember { mutableStateOf(AudioMonitorStatus.DISABLED) }

    // Sync active Material You dynamic palette into DataStore for WallpaperService
    val dynamicFg = MaterialTheme.colorScheme.primary.toArgb()
    val dynamicBg = MaterialTheme.colorScheme.surfaceContainerLowest.toArgb()
    LaunchedEffect(dynamicFg, dynamicBg) {
        viewModel.syncMaterialYouPalette(dynamicFg, dynamicBg)
    }

    val previewSurface = remember { AsciiPreviewSurface(context) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            previewSurface.applySettings(settings)
        }
    }

    val requestAudioPermission = {
        val currentGranted = hasRecordAudioPermission(context)
        hasAudioPermission = currentGranted
        if (!currentGranted) {
            val activity = context as? Activity
            val canAskDirectly = !permissionRequestedOnce ||
                (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.RECORD_AUDIO,
                ))
            if (canAskDirectly) {
                permissionRequestedOnce = true
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
                openAppDetailsSettings(context)
            }
        }
    }

    DisposableEffect(lifecycleOwner, previewSurface) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasAudioPermission = hasRecordAudioPermission(context)
                    previewSurface.onResume()
                    previewSurface.applySettings(latestSettings)
                }
                Lifecycle.Event.ON_PAUSE -> {
                    previewAudioDemo = false
                    previewSurface.setAudioDemoMode(false)
                    previewSurface.onPause()
                }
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

    LaunchedEffect(previewAudioDemo) {
        previewSurface.setAudioDemoMode(previewAudioDemo)
    }

    LaunchedEffect(showSettingsSheet) {
        if (!showSettingsSheet && previewAudioDemo) {
            previewAudioDemo = false
        }
    }

    LaunchedEffect(showSettingsSheet, settings.audioVisualizerEnabled, hasAudioPermission, previewAudioDemo) {
        if (!showSettingsSheet) return@LaunchedEffect
        while (true) {
            audioStatus = previewSurface.currentAudioStatus()
            delay(450L)
        }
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
        val baseTag = when (settings.sourceType) {
            SourceType.DEMO -> settings.demoPreset.tag
            SourceType.IMAGE -> strings.photoTag
            SourceType.VIDEO -> strings.videoTag
        }
        val sourceTag = if (settings.audioVisualizerEnabled) "$baseTag · ${strings.audioTag}" else baseTag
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
                hasAudioPermission = hasAudioPermission,
                audioStatus = audioStatus,
                previewAudioDemo = previewAudioDemo,
                readAudioBands = previewSurface::copyAudioBands,
                onDismiss = { showSettingsSheet = false },
                onPickMedia = launchPicker,
                onRequestAudioPermission = requestAudioPermission,
                onTogglePreviewAudioDemo = { previewAudioDemo = it },
                onUpdate = viewModel::updateSettings,
            )
        }
    }
}

private fun hasRecordAudioPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
