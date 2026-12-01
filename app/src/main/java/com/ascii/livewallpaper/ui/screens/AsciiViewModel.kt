package com.ascii.livewallpaper.ui.screens

import android.app.Application
import android.content.ContentResolver
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ascii.livewallpaper.data.AsciiSettings
import com.ascii.livewallpaper.data.DemoPreset
import com.ascii.livewallpaper.data.SettingsRepository
import com.ascii.livewallpaper.data.SourceType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AsciiViewModel"

class AsciiViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)

    val settings: StateFlow<AsciiSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AsciiSettings(),
    )

    fun updateSettings(transform: (AsciiSettings) -> AsciiSettings) {
        viewModelScope.launch {
            repository.update(transform)
        }
    }

    fun syncMaterialYouPalette(foregroundArgb: Int, backgroundArgb: Int) {
        val current = settings.value
        if (current.dynamicForegroundColor == foregroundArgb &&
            current.dynamicBackgroundColor == backgroundArgb
        ) {
            return
        }
        viewModelScope.launch {
            repository.update {
                it.copy(
                    dynamicForegroundColor = foregroundArgb,
                    dynamicBackgroundColor = backgroundArgb,
                )
            }
        }
    }

    fun onMediaPicked(uri: Uri) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.onFailure { e ->
            Log.w(TAG, "Could not take persistent URI permission for $uri", e)
        }
        val sourceType = if (isVideoUri(app, resolver, uri)) SourceType.VIDEO else SourceType.IMAGE
        viewModelScope.launch {
            repository.update {
                it.copy(
                    sourceType = sourceType,
                    mediaUri = uri.toString(),
                )
            }
        }
    }

    fun cycleDemoPreset() {
        val current = settings.value
        val presets = DemoPreset.entries
        val next = if (current.sourceType != SourceType.DEMO) {
            presets.first()
        } else {
            presets[(current.demoPreset.ordinal + 1) % presets.size]
        }
        viewModelScope.launch {
            repository.update {
                it.copy(
                    sourceType = SourceType.DEMO,
                    demoPreset = next,
                )
            }
        }
    }

    private fun isVideoUri(
        app: Application,
        resolver: ContentResolver,
        uri: Uri,
    ): Boolean {
        val mimeType = runCatching { resolver.getType(uri) }.getOrNull()
        if (!mimeType.isNullOrBlank()) {
            return mimeType.startsWith("video/")
        }
        val path = uri.toString().lowercase()
        if (VIDEO_EXTENSIONS.any(path::endsWith)) {
            return true
        }
        return runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(app, uri)
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)
            retriever.release()
            hasVideo == "yes"
        }.getOrDefault(false)
    }

    private companion object {
        val VIDEO_EXTENSIONS = listOf(".mp4", ".mov", ".webm", ".mkv", ".3gp", ".m4v", ".avi")
    }
}
