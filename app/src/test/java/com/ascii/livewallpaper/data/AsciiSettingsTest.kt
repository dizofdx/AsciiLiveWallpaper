package com.ascii.livewallpaper.data

import com.ascii.livewallpaper.ui.strings.EnStrings
import com.ascii.livewallpaper.ui.strings.RuStrings
import com.ascii.livewallpaper.ui.strings.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsciiSettingsTest {

    @Test
    fun `default settings use DNA Helix demo, 96 columns, and 60 FPS`() {
        val settings = AsciiSettings()
        assertEquals(SourceType.DEMO, settings.sourceType)
        assertEquals(DemoPreset.DNA_HELIX, settings.demoPreset)
        assertEquals(CharsetPreset.CLASSIC, settings.charsetPreset)
        assertEquals(96, settings.columns)
        assertEquals(ColorMode.MONOCHROME, settings.colorMode)
        assertEquals(60, settings.targetFps)
        assertTrue(settings.touchRipple)
    }

    @Test
    fun `all 10 demo presets have distinct shader values and localized strings`() {
        val presets = DemoPreset.entries
        assertEquals(10, presets.size)
        assertEquals(presets.size, presets.map { it.shaderValue }.toSet().size)
        presets.forEach { preset ->
            assertTrue(RuStrings.demoTitle(preset).isNotBlank())
            assertTrue(EnStrings.demoTitle(preset).isNotBlank())
            assertTrue(RuStrings.demoSubtitle(preset).isNotBlank())
            assertTrue(EnStrings.demoSubtitle(preset).isNotBlank())
        }
    }

    @Test
    fun `orderedRampCodePoints handles custom dense-to-sparse and surrogate pairs`() {
        val denseToSparse = AsciiSettings(
            charsetPreset = CharsetPreset.CUSTOM,
            customCharset = "@#*:. ",
        )
        assertEquals(listOf(" ", ".", ":", "*", "#", "@"), denseToSparse.orderedRampCodePoints())

        val emojiRamp = AsciiSettings(
            charsetPreset = CharsetPreset.CUSTOM,
            customCharset = "🌑🌓🌕",
        )
        assertEquals(listOf("🌑", "🌓", "🌕"), emojiRamp.orderedRampCodePoints())

        val singleChar = AsciiSettings(
            charsetPreset = CharsetPreset.CUSTOM,
            customCharset = "#",
        )
        assertEquals(listOf(" ", ".", ":", "-", "=", "+", "*", "#", "%", "@"), singleChar.orderedRampCodePoints())
    }

    @Test
    fun `applyStyleBundle updates visual parameters cleanly`() {
        val base = AsciiSettings()
        val matrix = base.applyStyleBundle(StyleBundle.MATRIX_CODE)
        assertEquals(CharsetPreset.MATRIX, matrix.charsetPreset)
        assertTrue(matrix.matrixRain)
        assertEquals(0xFF00FF66.toInt(), matrix.foregroundColor)

        val cyber = base.applyStyleBundle(StyleBundle.CYBERPUNK_CRT)
        assertEquals(ColorMode.ORIGINAL, cyber.colorMode)
        assertTrue(cyber.chromaticAberration > 0f)
        assertTrue(cyber.crtCurvature > 0f)
    }

    @Test
    fun `effective colors follow Material You when active`() {
        val settings = AsciiSettings(
            colorMode = ColorMode.MATERIAL_YOU,
            foregroundColor = 0xFFFFFFFF.toInt(),
            backgroundColor = 0xFF000000.toInt(),
            dynamicForegroundColor = 0xFF123456.toInt(),
            dynamicBackgroundColor = 0xFF654321.toInt(),
        )
        assertEquals(0xFF123456.toInt(), settings.effectiveForegroundColor)
        assertEquals(0xFF654321.toInt(), settings.effectiveBackgroundColor)
    }

    @Test
    fun `language switcher maps Russian and English string sets`() {
        assertEquals(RuStrings, stringsFor(AppLanguage.RUSSIAN))
        assertEquals(EnStrings, stringsFor(AppLanguage.ENGLISH))
        assertFalse(RuStrings.appTitle == EnStrings.appTitle)
        assertFalse(RuStrings.applyWallpaper == EnStrings.applyWallpaper)
    }

    @Test
    fun `all 5 audio visualizer styles have unique shader values and RU-EN strings`() {
        val styles = AudioVisualizerStyle.entries
        assertEquals(5, styles.size)
        assertEquals(styles.size, styles.map { it.shaderValue }.toSet().size)
        styles.forEach { style ->
            assertTrue(RuStrings.audioStyleTitle(style).isNotBlank())
            assertTrue(EnStrings.audioStyleTitle(style).isNotBlank())
            assertTrue(RuStrings.audioStyleSubtitle(style).isNotBlank())
            assertTrue(EnStrings.audioStyleSubtitle(style).isNotBlank())
        }

        val defaults = AsciiSettings()
        assertFalse(defaults.audioVisualizerEnabled)
        assertEquals(AudioVisualizerStyle.BARS, defaults.audioVisualizerStyle)
    }
}
