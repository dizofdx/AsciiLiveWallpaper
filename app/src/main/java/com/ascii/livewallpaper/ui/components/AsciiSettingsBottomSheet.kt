package com.ascii.livewallpaper.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ascii.livewallpaper.data.AppLanguage
import com.ascii.livewallpaper.data.AsciiSettings
import com.ascii.livewallpaper.data.AudioVisualizerStyle
import com.ascii.livewallpaper.data.CharsetPreset
import com.ascii.livewallpaper.data.ColorMode
import com.ascii.livewallpaper.data.DemoPreset
import com.ascii.livewallpaper.data.ScaleMode
import com.ascii.livewallpaper.data.SourceType
import com.ascii.livewallpaper.data.StyleBundle
import com.ascii.livewallpaper.engine.AudioMonitorStatus
import com.ascii.livewallpaper.engine.AudioSpectrumProcessor
import com.ascii.livewallpaper.ui.strings.LocalAppStrings
import com.ascii.livewallpaper.ui.theme.ExpressiveMotion
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class SettingsTab {
    SOURCE,
    ASCII,
    COLOR_FX,
    AUDIO,
    MOTION,
}

private val FG_SWATCHES = listOf(
    0xFFFFFFFF.toInt(),
    0xFFC8F582.toInt(),
    0xFF00FF66.toInt(),
    0xFF7DD3FC.toInt(),
    0xFFFDE047.toInt(),
    0xFFFF7A90.toInt(),
    0xFFD8B4FE.toInt(),
)

private val BG_SWATCHES = listOf(
    0xFF000000.toInt(),
    0xFF0A0D0B.toInt(),
    0xFF0B1120.toInt(),
    0xFF140D1B.toInt(),
    0xFF1A1410.toInt(),
    0xFFF4F6F0.toInt(),
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AsciiSettingsBottomSheet(
    settings: AsciiSettings,
    sheetState: SheetState,
    hasAudioPermission: Boolean,
    audioStatus: AudioMonitorStatus,
    previewAudioDemo: Boolean,
    readAudioBands: (FloatArray) -> Unit,
    onDismiss: () -> Unit,
    onPickMedia: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onTogglePreviewAudioDemo: (Boolean) -> Unit,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current
    var activeTab by rememberSaveable { mutableStateOf(SettingsTab.SOURCE) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.16f),
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                // Quick RU / EN language switcher right in the header
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        MorphingSelectionChip(
                            label = lang.nativeLabel,
                            selected = settings.appLanguage == lang,
                            onClick = { onUpdate { it.copy(appLanguage = lang) } },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Spring-morphing scrollable category tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsTab.entries.forEach { tab ->
                    val title = when (tab) {
                        SettingsTab.SOURCE -> strings.tabSource
                        SettingsTab.ASCII -> strings.tabAscii
                        SettingsTab.COLOR_FX -> strings.tabColorFx
                        SettingsTab.AUDIO -> strings.tabAudio
                        SettingsTab.MOTION -> strings.tabMotion
                    }
                    MorphingSelectionChip(
                        label = title,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val enter = slideInHorizontally(ExpressiveMotion.spatialDefault()) {
                        if (forward) it / 4 else -it / 4
                    } + fadeIn(ExpressiveMotion.effectsDefault())
                    val exit = slideOutHorizontally(ExpressiveMotion.spatialFast()) {
                        if (forward) -it / 4 else it / 4
                    } + fadeOut(ExpressiveMotion.effectsDefault())
                    enter togetherWith exit
                },
                label = "settingsTabTransition",
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    when (tab) {
                        SettingsTab.SOURCE -> SourceTabContent(
                            settings = settings,
                            onPickMedia = onPickMedia,
                            onUpdate = onUpdate,
                        )
                        SettingsTab.ASCII -> AsciiTabContent(
                            settings = settings,
                            onUpdate = onUpdate,
                        )
                        SettingsTab.COLOR_FX -> ColorFxTabContent(
                            settings = settings,
                            onUpdate = onUpdate,
                        )
                        SettingsTab.AUDIO -> AudioTabContent(
                            settings = settings,
                            hasAudioPermission = hasAudioPermission,
                            audioStatus = audioStatus,
                            previewAudioDemo = previewAudioDemo,
                            readAudioBands = readAudioBands,
                            onRequestAudioPermission = onRequestAudioPermission,
                            onTogglePreviewAudioDemo = onTogglePreviewAudioDemo,
                            onUpdate = onUpdate,
                        )
                        SettingsTab.MOTION -> MotionTabContent(
                            settings = settings,
                            onUpdate = onUpdate,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceTabContent(
    settings: AsciiSettings,
    onPickMedia: () -> Unit,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current

    ExpressiveSectionHeader(
        index = "01",
        title = strings.secLanguage,
        trailingText = settings.appLanguage.nativeLabel,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppLanguage.entries.forEach { lang ->
            val label = if (lang == AppLanguage.RUSSIAN) strings.languageRu else strings.languageEn
            MorphingSelectionChip(
                label = label,
                selected = settings.appLanguage == lang,
                onClick = { onUpdate { it.copy(appLanguage = lang) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    ExpressiveSectionHeader(
        index = "02",
        title = strings.secMediaFile,
        trailingText = strings.sourceLabel(settings.sourceType).uppercase(),
    )

    FilledTonalButton(
        onClick = onPickMedia,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
    ) {
        Icon(imageVector = Icons.Rounded.PhotoLibrary, contentDescription = null)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (settings.mediaUri != null && settings.sourceType != SourceType.DEMO) {
                strings.replaceMediaButton
            } else {
                strings.pickMediaButton
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }

    ExpressiveSectionHeader(
        index = "03",
        title = strings.secDemoScenes,
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DemoPreset.entries.forEach { preset ->
            val isNew = preset == DemoPreset.TORUS_3D ||
                preset == DemoPreset.CYBER_WAVE ||
                preset == DemoPreset.HYPER_TUNNEL
            DemoPresetRadioCard(
                title = strings.demoTitle(preset),
                subtitle = strings.demoSubtitle(preset),
                tag = preset.tag,
                badge = if (isNew) strings.newBadge else null,
                selected = settings.sourceType == SourceType.DEMO && settings.demoPreset == preset,
                onClick = {
                    onUpdate {
                        it.copy(
                            sourceType = SourceType.DEMO,
                            demoPreset = preset,
                        )
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AsciiTabContent(
    settings: AsciiSettings,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current

    ExpressiveSectionHeader(
        index = "01",
        title = strings.secCharset,
        trailingText = strings.charsetTitle(settings.charsetPreset).uppercase(),
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CharsetPreset.entries.forEach { preset ->
            MorphingSelectionChip(
                label = strings.charsetTitle(preset),
                sublabel = if (preset == CharsetPreset.CUSTOM) "abc" else preset.chars.trim().take(6),
                selected = settings.charsetPreset == preset,
                onClick = { onUpdate { it.copy(charsetPreset = preset) } },
            )
        }
    }

    if (settings.charsetPreset == CharsetPreset.CUSTOM) {
        var customText by rememberSaveable { mutableStateOf(settings.customCharset) }
        OutlinedTextField(
            value = customText,
            onValueChange = { text ->
                customText = text
                onUpdate { it.copy(customCharset = text) }
            },
            label = { Text(strings.customCharsLabel) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    ExpressiveSectionHeader(
        index = "02",
        title = strings.secGridResolution,
        trailingText = "${settings.columns} ${strings.colsUnit}",
    )

    ExpressiveHapticSlider(
        title = strings.densityTitle,
        valueText = strings.densityValue(settings.columns),
        value = settings.columns.toFloat(),
        valueRange = 32f..200f,
        hapticSteps = 24,
        caption = strings.densityCaption,
        onValueChange = { value ->
            onUpdate { it.copy(columns = value.roundToInt()) }
        },
    )

    ExpressiveHapticSlider(
        title = strings.strokeWeightTitle,
        valueText = String.format(Locale.US, "%.2fx", settings.strokeWeight),
        value = settings.strokeWeight,
        valueRange = 0.5f..2.0f,
        onValueChange = { v -> onUpdate { it.copy(strokeWeight = v) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorFxTabContent(
    settings: AsciiSettings,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current

    ExpressiveSectionHeader(
        index = "01",
        title = strings.secStyleBundles,
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StyleBundle.entries.forEach { bundle ->
            MorphingSelectionChip(
                label = strings.styleBundleTitle(bundle),
                selected = settings.colorMode == bundle.colorMode &&
                    settings.foregroundColor == bundle.fgColor &&
                    settings.matrixRain == bundle.matrixRain &&
                    absDiff(settings.chromaticAberration, bundle.chromaticAberration) < 0.05f,
                onClick = { onUpdate { it.applyStyleBundle(bundle) } },
            )
        }

        OutlinedButton(
            onClick = {
                onUpdate { current ->
                    val fg = FG_SWATCHES[Random.nextInt(FG_SWATCHES.size)]
                    val mode = ColorMode.entries[Random.nextInt(ColorMode.entries.size)]
                    val charset = listOf(
                        CharsetPreset.CLASSIC,
                        CharsetPreset.MINIMAL,
                        CharsetPreset.BLOCKS,
                        CharsetPreset.MATRIX,
                        CharsetPreset.BRAILLE,
                    ).random()
                    current.copy(
                        colorMode = mode,
                        foregroundColor = fg,
                        backgroundColor = 0xFF000000.toInt(),
                        charsetPreset = charset,
                        glowIntensity = Random.nextFloat() * 0.6f,
                        scanlinesIntensity = Random.nextFloat() * 0.45f,
                        matrixRain = Random.nextFloat() > 0.72f,
                        edgeBoost = if (Random.nextFloat() > 0.6f) Random.nextFloat() * 0.6f else 0f,
                        chromaticAberration = if (Random.nextFloat() > 0.55f) Random.nextFloat() * 0.55f else 0f,
                        crtCurvature = if (Random.nextFloat() > 0.65f) Random.nextFloat() * 0.5f else 0f,
                    )
                }
            },
            shape = RoundedCornerShape(22.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Casino,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.randomizeStyle)
        }
    }

    ExpressiveSectionHeader(
        index = "02",
        title = strings.secColorMode,
        trailingText = strings.colorModeTitle(settings.colorMode).uppercase(),
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ColorMode.entries.forEach { mode ->
            MorphingSelectionChip(
                label = strings.colorModeTitle(mode),
                selected = settings.colorMode == mode,
                onClick = { onUpdate { it.copy(colorMode = mode) } },
            )
        }
    }

    if (settings.colorMode == ColorMode.MONOCHROME || settings.colorMode == ColorMode.DUOTONE) {
        ColorSwatchRow(
            title = strings.fgColorTitle,
            selectedColor = settings.foregroundColor,
            swatches = FG_SWATCHES,
            onSelect = { color -> onUpdate { it.copy(foregroundColor = color) } },
        )
        ColorSwatchRow(
            title = strings.bgColorTitle,
            selectedColor = settings.backgroundColor,
            swatches = BG_SWATCHES,
            onSelect = { color -> onUpdate { it.copy(backgroundColor = color) } },
        )
    }

    ExpressiveToggleRow(
        title = strings.invertTitle,
        subtitle = strings.invertSubtitle,
        checked = settings.invertLuminance,
        onCheckedChange = { inv -> onUpdate { it.copy(invertLuminance = inv) } },
    )

    ExpressiveToggleRow(
        title = strings.dynamicThemeTitle,
        subtitle = strings.dynamicThemeSubtitle,
        checked = settings.dynamicTheme,
        onCheckedChange = { dyn -> onUpdate { it.copy(dynamicTheme = dyn) } },
    )

    ExpressiveSectionHeader(index = "03", title = strings.secCorrectionsFx)

    ExpressiveHapticSlider(
        title = strings.brightnessTitle,
        valueText = String.format(Locale.US, "%+.2f", settings.brightness),
        value = settings.brightness,
        valueRange = -0.45f..0.45f,
        onValueChange = { v -> onUpdate { it.copy(brightness = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.contrastTitle,
        valueText = String.format(Locale.US, "%.2fx", settings.contrast),
        value = settings.contrast,
        valueRange = 0.5f..2.2f,
        onValueChange = { v -> onUpdate { it.copy(contrast = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.glowTitle,
        valueText = "${(settings.glowIntensity * 100).roundToInt()}%",
        value = settings.glowIntensity,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(glowIntensity = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.scanlinesTitle,
        valueText = "${(settings.scanlinesIntensity * 100).roundToInt()}%",
        value = settings.scanlinesIntensity,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(scanlinesIntensity = v) } },
    )

    ExpressiveToggleRow(
        title = strings.matrixRainTitle,
        subtitle = strings.matrixRainSubtitle,
        checked = settings.matrixRain,
        onCheckedChange = { rain -> onUpdate { it.copy(matrixRain = rain) } },
    )

    ExpressiveHapticSlider(
        title = strings.edgeBoostTitle,
        valueText = "${(settings.edgeBoost * 100).roundToInt()}%",
        value = settings.edgeBoost,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(edgeBoost = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.chromaticTitle,
        valueText = "${(settings.chromaticAberration * 100).roundToInt()}%",
        value = settings.chromaticAberration,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(chromaticAberration = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.crtCurvatureTitle,
        valueText = "${(settings.crtCurvature * 100).roundToInt()}%",
        value = settings.crtCurvature,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(crtCurvature = v) } },
    )

    ExpressiveToggleRow(
        title = strings.touchRippleTitle,
        subtitle = strings.touchRippleSubtitle,
        checked = settings.touchRipple,
        onCheckedChange = { ripple -> onUpdate { it.copy(touchRipple = ripple) } },
    )
}

@Composable
private fun MotionTabContent(
    settings: AsciiSettings,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current

    ExpressiveSectionHeader(
        index = "01",
        title = strings.secMediaScale,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScaleMode.entries.forEach { mode ->
            MorphingSelectionChip(
                label = strings.scaleModeTitle(mode),
                selected = settings.scaleMode == mode,
                onClick = { onUpdate { it.copy(scaleMode = mode) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    ExpressiveSectionHeader(
        index = "02",
        title = strings.secSpeedFps,
        trailingText = "${settings.targetFps} ${strings.fpsUnit}",
    )

    ExpressiveHapticSlider(
        title = strings.playbackSpeedTitle,
        valueText = String.format(Locale.US, "%.2fx", settings.playbackSpeed),
        value = settings.playbackSpeed,
        valueRange = 0.25f..2.5f,
        onValueChange = { v -> onUpdate { it.copy(playbackSpeed = v) } },
    )

    ExpressiveFpsSelector(
        selectedFps = settings.targetFps,
        onSelect = { fps -> onUpdate { it.copy(targetFps = fps) } },
    )

    Text(
        text = strings.fpsCaption,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    ExpressiveToggleRow(
        title = strings.loopVideoTitle,
        subtitle = strings.loopVideoSubtitle,
        checked = settings.loopVideo,
        onCheckedChange = { loop -> onUpdate { it.copy(loopVideo = loop) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioTabContent(
    settings: AsciiSettings,
    hasAudioPermission: Boolean,
    audioStatus: AudioMonitorStatus,
    previewAudioDemo: Boolean,
    readAudioBands: (FloatArray) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onTogglePreviewAudioDemo: (Boolean) -> Unit,
    onUpdate: ((AsciiSettings) -> AsciiSettings) -> Unit,
) {
    val strings = LocalAppStrings.current
    val statusBadge = when (audioStatus) {
        AudioMonitorStatus.DISABLED -> strings.audioStatusDisabled
        AudioMonitorStatus.NO_PERMISSION -> strings.audioStatusNoPerm
        AudioMonitorStatus.IDLE_PAUSED -> strings.audioStatusPaused
        AudioMonitorStatus.ACTIVE_MUSIC -> strings.audioStatusActive
        AudioMonitorStatus.UNAVAILABLE -> strings.audioStatusUnavailable
    }

    ExpressiveSectionHeader(
        index = "01",
        title = strings.secAudioViz,
        trailingText = statusBadge,
    )

    ExpressiveToggleRow(
        title = strings.audioVizEnableTitle,
        subtitle = strings.audioVizEnableSubtitle,
        checked = settings.audioVisualizerEnabled,
        onCheckedChange = { enabled ->
            onUpdate { it.copy(audioVisualizerEnabled = enabled) }
            if (enabled && !hasAudioPermission) {
                onRequestAudioPermission()
            }
            if (!enabled) {
                onTogglePreviewAudioDemo(false)
            }
        },
    )

    if (settings.audioVisualizerEnabled) {
        LiveAudioSpectrumCard(
            style = settings.audioVisualizerStyle,
            opacity = settings.audioVisualizerOpacity,
            readAudioBands = readAudioBands,
        )
    }

    if (settings.audioVisualizerEnabled && !hasAudioPermission) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = strings.audioPermissionNeededTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = strings.audioPermissionNeededSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
                FilledTonalButton(
                    onClick = onRequestAudioPermission,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.audioGrantPermissionButton)
                }
            }
        }
    }

    if (settings.audioVisualizerEnabled) {
        ExpressiveToggleRow(
            title = strings.audioDemoPulseTitle,
            subtitle = strings.audioDemoPulseSubtitle,
            checked = previewAudioDemo,
            onCheckedChange = onTogglePreviewAudioDemo,
        )
    }

    ExpressiveSectionHeader(
        index = "02",
        title = strings.secAudioStyle,
        trailingText = strings.audioStyleTitle(settings.audioVisualizerStyle).uppercase(),
    )

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AudioVisualizerStyle.entries.forEach { style ->
            MorphingSelectionChip(
                label = strings.audioStyleTitle(style),
                selected = settings.audioVisualizerStyle == style,
                onClick = { onUpdate { it.copy(audioVisualizerStyle = style) } },
            )
        }
    }

    Text(
        text = strings.audioStyleSubtitle(settings.audioVisualizerStyle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    ExpressiveSectionHeader(
        index = "03",
        title = strings.secAudioLayout,
    )

    ExpressiveHapticSlider(
        title = strings.audioHeightTitle,
        valueText = "${(settings.audioVisualizerHeight * 100).roundToInt()}%",
        value = settings.audioVisualizerHeight,
        valueRange = 0.10f..0.42f,
        onValueChange = { v -> onUpdate { it.copy(audioVisualizerHeight = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.audioBottomMarginTitle,
        valueText = "${(settings.audioVisualizerBottomMargin * 100).roundToInt()}%",
        value = settings.audioVisualizerBottomMargin,
        valueRange = 0f..0.18f,
        onValueChange = { v -> onUpdate { it.copy(audioVisualizerBottomMargin = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.audioSensitivityTitle,
        valueText = String.format(Locale.US, "%.2fx", settings.audioVisualizerSensitivity),
        value = settings.audioVisualizerSensitivity,
        valueRange = 0.4f..2.2f,
        onValueChange = { v -> onUpdate { it.copy(audioVisualizerSensitivity = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.audioBeatPulseTitle,
        valueText = "${(settings.audioVisualizerBeatPulse * 100).roundToInt()}%",
        value = settings.audioVisualizerBeatPulse,
        valueRange = 0f..1f,
        onValueChange = { v -> onUpdate { it.copy(audioVisualizerBeatPulse = v) } },
    )

    ExpressiveHapticSlider(
        title = strings.audioOpacityTitle,
        valueText = "${(settings.audioVisualizerOpacity * 100).roundToInt()}%",
        value = settings.audioVisualizerOpacity,
        valueRange = 0.35f..1f,
        onValueChange = { v -> onUpdate { it.copy(audioVisualizerOpacity = v) } },
    )
}

@Composable
private fun LiveAudioSpectrumCard(
    style: AudioVisualizerStyle,
    opacity: Float,
    readAudioBands: (FloatArray) -> Unit,
) {
    val bands = remember { FloatArray(AudioSpectrumProcessor.BAND_COUNT) }
    var drawTick by remember { mutableIntStateOf(0) }
    val accentColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.surfaceContainerLowest

    LaunchedEffect(Unit) {
        while (true) {
            readAudioBands(bands)
            drawTick++
            delay(33L)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            if (drawTick < 0) return@Canvas
            val count = bands.size
            val slotW = size.width / count
            val alpha = opacity.coerceIn(0.35f, 1f)
            val barColor = accentColor.copy(alpha = alpha)

            when (style) {
                AudioVisualizerStyle.BARS,
                AudioVisualizerStyle.MATRIX_PULSE -> {
                    val barW = (slotW * 0.64f).coerceAtLeast(2f)
                    for (i in 0 until count) {
                        val amp = bands[i].coerceIn(0.03f, 1f)
                        val h = size.height * amp
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(i * slotW + (slotW - barW) * 0.5f, size.height - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    }
                }
                AudioVisualizerStyle.DOTS -> {
                    val rows = 6
                    val dotR = (minOf(slotW, size.height / rows) * 0.32f).coerceAtLeast(2f)
                    for (i in 0 until count) {
                        val litRows = (bands[i].coerceIn(0f, 1f) * rows).roundToInt().coerceAtLeast(1)
                        val cx = i * slotW + slotW * 0.5f
                        for (r in 0 until litRows) {
                            val cy = size.height - (r + 0.5f) * (size.height / rows)
                            drawCircle(
                                color = barColor,
                                radius = dotR,
                                center = Offset(cx, cy),
                            )
                        }
                    }
                }
                AudioVisualizerStyle.MIRROR_WAVE -> {
                    val midY = size.height * 0.5f
                    val barW = (slotW * 0.68f).coerceAtLeast(2f)
                    for (i in 0 until count) {
                        val mirrorIdx = kotlin.math.abs((i.toFloat() / (count - 1)) - 0.5f) * 2f
                        val srcIdx = (mirrorIdx * (count - 1)).roundToInt().coerceIn(0, count - 1)
                        val halfH = (size.height * 0.48f) * bands[srcIdx].coerceIn(0.05f, 1f)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(i * slotW + (slotW - barW) * 0.5f, midY - halfH),
                            size = Size(barW, halfH * 2f),
                            cornerRadius = CornerRadius(3f, 3f),
                        )
                    }
                }
                AudioVisualizerStyle.HORIZON -> {
                    val path = Path()
                    val strokePath = Path()
                    path.moveTo(0f, size.height)
                    for (i in 0 until count) {
                        val x = (i.toFloat() / (count - 1)) * size.width
                        val y = size.height * (1f - bands[i].coerceIn(0.03f, 0.95f))
                        if (i == 0) {
                            strokePath.moveTo(x, y)
                        } else {
                            strokePath.lineTo(x, y)
                        }
                        path.lineTo(x, y)
                    }
                    path.lineTo(size.width, size.height)
                    path.close()
                    drawPath(path = path, color = barColor.copy(alpha = alpha * 0.35f))
                    drawPath(path = strokePath, color = barColor, style = Stroke(width = 3f))
                }
            }
        }
    }
}

private fun absDiff(a: Float, b: Float): Float = kotlin.math.abs(a - b)
