package com.ascii.livewallpaper.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.asciiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ascii_live_wallpaper_prefs"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val DYNAMIC_THEME = booleanPreferencesKey("dynamic_theme")
        val SOURCE_TYPE = stringPreferencesKey("source_type")
        val DEMO_PRESET = stringPreferencesKey("demo_preset")
        val MEDIA_URI = stringPreferencesKey("media_uri")
        val CHARSET_PRESET = stringPreferencesKey("charset_preset")
        val CUSTOM_CHARSET = stringPreferencesKey("custom_charset")
        val COLUMNS = intPreferencesKey("columns")
        val STROKE_WEIGHT = floatPreferencesKey("stroke_weight")
        val COLOR_MODE = stringPreferencesKey("color_mode")
        val FG_COLOR = intPreferencesKey("fg_color")
        val BG_COLOR = intPreferencesKey("bg_color")
        val DYNAMIC_FG_COLOR = intPreferencesKey("dynamic_fg_color")
        val DYNAMIC_BG_COLOR = intPreferencesKey("dynamic_bg_color")
        val INVERT = booleanPreferencesKey("invert")
        val BRIGHTNESS = floatPreferencesKey("brightness")
        val CONTRAST = floatPreferencesKey("contrast")
        val GLOW = floatPreferencesKey("glow")
        val SCANLINES = floatPreferencesKey("scanlines")
        val MATRIX_RAIN = booleanPreferencesKey("matrix_rain")
        val EDGE_BOOST = floatPreferencesKey("edge_boost")
        val CHROMATIC_ABERRATION = floatPreferencesKey("chromatic_aberration")
        val CRT_CURVATURE = floatPreferencesKey("crt_curvature")
        val TOUCH_RIPPLE = booleanPreferencesKey("touch_ripple")
        val SCALE_MODE = stringPreferencesKey("scale_mode")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LOOP_VIDEO = booleanPreferencesKey("loop_video")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val AUDIO_VIZ_ENABLED = booleanPreferencesKey("audio_viz_enabled")
        val AUDIO_VIZ_STYLE = stringPreferencesKey("audio_viz_style")
        val AUDIO_VIZ_HEIGHT = floatPreferencesKey("audio_viz_height")
        val AUDIO_VIZ_BOTTOM_MARGIN = floatPreferencesKey("audio_viz_bottom_margin")
        val AUDIO_VIZ_SENSITIVITY = floatPreferencesKey("audio_viz_sensitivity")
        val AUDIO_VIZ_BEAT_PULSE = floatPreferencesKey("audio_viz_beat_pulse")
        val AUDIO_VIZ_OPACITY = floatPreferencesKey("audio_viz_opacity")
    }

    val settingsFlow: Flow<AsciiSettings> = context.asciiDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> prefs.toAsciiSettings() }

    suspend fun update(transform: (AsciiSettings) -> AsciiSettings) {
        context.asciiDataStore.edit { prefs ->
            val current = prefs.toAsciiSettings()
            val updated = transform(current)
            prefs[Keys.APP_LANGUAGE] = updated.appLanguage.name
            prefs[Keys.DYNAMIC_THEME] = updated.dynamicTheme
            prefs[Keys.SOURCE_TYPE] = updated.sourceType.name
            prefs[Keys.DEMO_PRESET] = updated.demoPreset.name
            if (updated.mediaUri != null) {
                prefs[Keys.MEDIA_URI] = updated.mediaUri
            } else {
                prefs.remove(Keys.MEDIA_URI)
            }
            prefs[Keys.CHARSET_PRESET] = updated.charsetPreset.name
            prefs[Keys.CUSTOM_CHARSET] = updated.customCharset
            prefs[Keys.COLUMNS] = updated.columns.coerceIn(32, 200)
            prefs[Keys.STROKE_WEIGHT] = updated.strokeWeight.coerceIn(0.5f, 2.0f)
            prefs[Keys.COLOR_MODE] = updated.colorMode.name
            prefs[Keys.FG_COLOR] = updated.foregroundColor
            prefs[Keys.BG_COLOR] = updated.backgroundColor
            prefs[Keys.DYNAMIC_FG_COLOR] = updated.dynamicForegroundColor
            prefs[Keys.DYNAMIC_BG_COLOR] = updated.dynamicBackgroundColor
            prefs[Keys.INVERT] = updated.invertLuminance
            prefs[Keys.BRIGHTNESS] = updated.brightness.coerceIn(-0.45f, 0.45f)
            prefs[Keys.CONTRAST] = updated.contrast.coerceIn(0.5f, 2.2f)
            prefs[Keys.GLOW] = updated.glowIntensity.coerceIn(0f, 1f)
            prefs[Keys.SCANLINES] = updated.scanlinesIntensity.coerceIn(0f, 1f)
            prefs[Keys.MATRIX_RAIN] = updated.matrixRain
            prefs[Keys.EDGE_BOOST] = updated.edgeBoost.coerceIn(0f, 1f)
            prefs[Keys.CHROMATIC_ABERRATION] = updated.chromaticAberration.coerceIn(0f, 1f)
            prefs[Keys.CRT_CURVATURE] = updated.crtCurvature.coerceIn(0f, 1f)
            prefs[Keys.TOUCH_RIPPLE] = updated.touchRipple
            prefs[Keys.SCALE_MODE] = updated.scaleMode.name
            prefs[Keys.PLAYBACK_SPEED] = updated.playbackSpeed.coerceIn(0.25f, 2.5f)
            prefs[Keys.LOOP_VIDEO] = updated.loopVideo
            prefs[Keys.TARGET_FPS] = updated.targetFps.coerceIn(30, 120)
            prefs[Keys.AUDIO_VIZ_ENABLED] = updated.audioVisualizerEnabled
            prefs[Keys.AUDIO_VIZ_STYLE] = updated.audioVisualizerStyle.name
            prefs[Keys.AUDIO_VIZ_HEIGHT] = updated.audioVisualizerHeight.coerceIn(0.10f, 0.42f)
            prefs[Keys.AUDIO_VIZ_BOTTOM_MARGIN] = updated.audioVisualizerBottomMargin.coerceIn(0f, 0.18f)
            prefs[Keys.AUDIO_VIZ_SENSITIVITY] = updated.audioVisualizerSensitivity.coerceIn(0.4f, 2.2f)
            prefs[Keys.AUDIO_VIZ_BEAT_PULSE] = updated.audioVisualizerBeatPulse.coerceIn(0f, 1f)
            prefs[Keys.AUDIO_VIZ_OPACITY] = updated.audioVisualizerOpacity.coerceIn(0.35f, 1f)
        }
    }

    private fun Preferences.toAsciiSettings(): AsciiSettings = AsciiSettings(
        appLanguage = this[Keys.APP_LANGUAGE]
            ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.defaultForLocale(),
        dynamicTheme = this[Keys.DYNAMIC_THEME] ?: true,
        sourceType = this[Keys.SOURCE_TYPE]
            ?.let { runCatching { SourceType.valueOf(it) }.getOrNull() }
            ?: SourceType.DEMO,
        demoPreset = this[Keys.DEMO_PRESET]
            ?.let { runCatching { DemoPreset.valueOf(it) }.getOrNull() }
            ?: DemoPreset.DNA_HELIX,
        mediaUri = this[Keys.MEDIA_URI]?.takeIf { it.isNotBlank() },
        charsetPreset = this[Keys.CHARSET_PRESET]
            ?.let { runCatching { CharsetPreset.valueOf(it) }.getOrNull() }
            ?: CharsetPreset.CLASSIC,
        customCharset = this[Keys.CUSTOM_CHARSET] ?: CharsetPreset.CLASSIC.chars,
        columns = (this[Keys.COLUMNS] ?: 96).coerceIn(32, 200),
        strokeWeight = (this[Keys.STROKE_WEIGHT] ?: 1.0f).coerceIn(0.5f, 2.0f),
        colorMode = this[Keys.COLOR_MODE]
            ?.let { runCatching { ColorMode.valueOf(it) }.getOrNull() }
            ?: ColorMode.MONOCHROME,
        foregroundColor = this[Keys.FG_COLOR] ?: 0xFFFFFFFF.toInt(),
        backgroundColor = this[Keys.BG_COLOR] ?: 0xFF000000.toInt(),
        dynamicForegroundColor = this[Keys.DYNAMIC_FG_COLOR] ?: 0xFFC8F582.toInt(),
        dynamicBackgroundColor = this[Keys.DYNAMIC_BG_COLOR] ?: 0xFF0A0D0A.toInt(),
        invertLuminance = this[Keys.INVERT] ?: false,
        brightness = (this[Keys.BRIGHTNESS] ?: 0.0f).coerceIn(-0.45f, 0.45f),
        contrast = (this[Keys.CONTRAST] ?: 1.15f).coerceIn(0.5f, 2.2f),
        glowIntensity = (this[Keys.GLOW] ?: 0.25f).coerceIn(0f, 1f),
        scanlinesIntensity = (this[Keys.SCANLINES] ?: 0.08f).coerceIn(0f, 1f),
        matrixRain = this[Keys.MATRIX_RAIN] ?: false,
        edgeBoost = (this[Keys.EDGE_BOOST] ?: 0.0f).coerceIn(0f, 1f),
        chromaticAberration = (this[Keys.CHROMATIC_ABERRATION] ?: 0.0f).coerceIn(0f, 1f),
        crtCurvature = (this[Keys.CRT_CURVATURE] ?: 0.0f).coerceIn(0f, 1f),
        touchRipple = this[Keys.TOUCH_RIPPLE] ?: true,
        scaleMode = this[Keys.SCALE_MODE]
            ?.let { runCatching { ScaleMode.valueOf(it) }.getOrNull() }
            ?: ScaleMode.FILL,
        playbackSpeed = (this[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.25f, 2.5f),
        loopVideo = this[Keys.LOOP_VIDEO] ?: true,
        targetFps = (this[Keys.TARGET_FPS] ?: 60).coerceIn(30, 120),
        audioVisualizerEnabled = this[Keys.AUDIO_VIZ_ENABLED] ?: false,
        audioVisualizerStyle = this[Keys.AUDIO_VIZ_STYLE]
            ?.let { runCatching { AudioVisualizerStyle.valueOf(it) }.getOrNull() }
            ?: AudioVisualizerStyle.BARS,
        audioVisualizerHeight = (this[Keys.AUDIO_VIZ_HEIGHT] ?: 0.22f).coerceIn(0.10f, 0.42f),
        audioVisualizerBottomMargin = (this[Keys.AUDIO_VIZ_BOTTOM_MARGIN] ?: 0.04f).coerceIn(0f, 0.18f),
        audioVisualizerSensitivity = (this[Keys.AUDIO_VIZ_SENSITIVITY] ?: 1.15f).coerceIn(0.4f, 2.2f),
        audioVisualizerBeatPulse = (this[Keys.AUDIO_VIZ_BEAT_PULSE] ?: 0.45f).coerceIn(0f, 1f),
        audioVisualizerOpacity = (this[Keys.AUDIO_VIZ_OPACITY] ?: 0.90f).coerceIn(0.35f, 1f),
    )
}
