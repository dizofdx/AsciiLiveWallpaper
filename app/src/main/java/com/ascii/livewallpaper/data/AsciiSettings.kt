package com.ascii.livewallpaper.data

import java.util.Locale

enum class AppLanguage(val code: String, val nativeLabel: String) {
    RUSSIAN("ru", "RU"),
    ENGLISH("en", "EN");

    companion object {
        fun defaultForLocale(): AppLanguage {
            return if (Locale.getDefault().language.equals("ru", ignoreCase = true)) {
                RUSSIAN
            } else {
                ENGLISH
            }
        }
    }
}

enum class SourceType(val shaderValue: Int) {
    DEMO(0),
    IMAGE(1),
    VIDEO(2),
}

enum class DemoPreset(val shaderValue: Int, val tag: String) {
    FUSILLI(0, "FUSILLI ×2"),
    FUSILLI_XXL(1, "FUSILLI MAX"),
    CUBES(2, "CUBES ×2"),
    CUBES_XXL(3, "CUBES MAX"),
    WIREFRAME_CUBE(4, "BIG CUBE ×1"),
    DNA_HELIX(5, "DNA HELIX"),
    EVENT_HORIZON(6, "EVENT HORIZON"),
    TORUS_3D(7, "DONUT 3D"),
    CYBER_WAVE(8, "CYBER WAVE"),
    HYPER_TUNNEL(9, "HYPER TUNNEL"),
}

enum class CharsetPreset(val chars: String) {
    CLASSIC(" .:-=+*#%@"),
    MINIMAL(" .:+*#"),
    BLOCKS(" ░▒▓█"),
    MATRIX(" 01ﾊﾐﾋｰｳｼﾅﾓﾆｻﾜﾂｵﾘｱﾎﾃﾏｹﾒｴｶｷﾑﾕﾗｾﾈｽﾀﾇﾍ"),
    BRAILLE(" ⠀⠁⠃⠇⠏⠟⠿⣿"),
    CUSTOM(" .:-=+*#%@"),
}

enum class ColorMode(val shaderValue: Int) {
    MONOCHROME(0),
    ORIGINAL(1),
    DUOTONE(2),
    MATERIAL_YOU(3),
}

enum class ScaleMode(val shaderValue: Int) {
    FILL(0),
    FIT(1),
}

enum class AudioVisualizerStyle(val shaderValue: Int) {
    BARS(0),
    MIRROR_WAVE(1),
    HORIZON(2),
    DOTS(3),
    MATRIX_PULSE(4),
}

enum class StyleBundle(
    val colorMode: ColorMode,
    val fgColor: Int,
    val bgColor: Int,
    val charsetPreset: CharsetPreset,
    val glow: Float,
    val scanlines: Float,
    val matrixRain: Boolean,
    val chromaticAberration: Float,
    val edgeBoost: Float,
    val crtCurvature: Float,
) {
    OLED_TERMINAL(
        colorMode = ColorMode.MONOCHROME,
        fgColor = 0xFFFFFFFF.toInt(),
        bgColor = 0xFF000000.toInt(),
        charsetPreset = CharsetPreset.CLASSIC,
        glow = 0.22f,
        scanlines = 0.08f,
        matrixRain = false,
        chromaticAberration = 0f,
        edgeBoost = 0f,
        crtCurvature = 0f,
    ),
    MATRIX_CODE(
        colorMode = ColorMode.MONOCHROME,
        fgColor = 0xFF00FF66.toInt(),
        bgColor = 0xFF000000.toInt(),
        charsetPreset = CharsetPreset.MATRIX,
        glow = 0.55f,
        scanlines = 0.25f,
        matrixRain = true,
        chromaticAberration = 0f,
        edgeBoost = 0f,
        crtCurvature = 0f,
    ),
    CYBERPUNK_CRT(
        colorMode = ColorMode.ORIGINAL,
        fgColor = 0xFF7DD3FC.toInt(),
        bgColor = 0xFF050814.toInt(),
        charsetPreset = CharsetPreset.CLASSIC,
        glow = 0.45f,
        scanlines = 0.35f,
        matrixRain = false,
        chromaticAberration = 0.55f,
        edgeBoost = 0.30f,
        crtCurvature = 0.45f,
    ),
    AMBER_RETRO(
        colorMode = ColorMode.DUOTONE,
        fgColor = 0xFFFDE047.toInt(),
        bgColor = 0xFF140D05.toInt(),
        charsetPreset = CharsetPreset.BLOCKS,
        glow = 0.38f,
        scanlines = 0.45f,
        matrixRain = false,
        chromaticAberration = 0.15f,
        edgeBoost = 0f,
        crtCurvature = 0.60f,
    ),
    MATERIAL_YOU(
        colorMode = ColorMode.MATERIAL_YOU,
        fgColor = 0xFFC8F582.toInt(),
        bgColor = 0xFF0A0D0A.toInt(),
        charsetPreset = CharsetPreset.CLASSIC,
        glow = 0.28f,
        scanlines = 0.08f,
        matrixRain = false,
        chromaticAberration = 0f,
        edgeBoost = 0.15f,
        crtCurvature = 0f,
    ),
}

val FPS_OPTIONS = listOf(30, 45, 60, 90, 120)

/**
 * Immutable snapshot of all ASCII wallpaper settings.
 * Flows from DataStore -> GL ASCII Engine -> WallpaperService & Preview UI.
 */
data class AsciiSettings(
    // --- UI & localization ---
    val appLanguage: AppLanguage = AppLanguage.defaultForLocale(),
    val dynamicTheme: Boolean = true,

    // --- Media source ---
    val sourceType: SourceType = SourceType.DEMO,
    val demoPreset: DemoPreset = DemoPreset.DNA_HELIX,
    val mediaUri: String? = null,

    // --- ASCII rendering ---
    val charsetPreset: CharsetPreset = CharsetPreset.CLASSIC,
    val customCharset: String = " .:-=+*#%@",
    val columns: Int = 96,                  // grid columns across width [32..200]
    val strokeWeight: Float = 1.0f,         // glyph stroke weight / contrast sharpness [0.5..2.0]

    // --- Color mode ---
    val colorMode: ColorMode = ColorMode.MONOCHROME,
    val foregroundColor: Int = 0xFFFFFFFF.toInt(),
    val backgroundColor: Int = 0xFF000000.toInt(),
    val dynamicForegroundColor: Int = 0xFFC8F582.toInt(),
    val dynamicBackgroundColor: Int = 0xFF0A0D0A.toInt(),
    val invertLuminance: Boolean = false,

    // --- Image & GPU Post-FX ---
    val brightness: Float = 0.0f,           // -0.45..+0.45
    val contrast: Float = 1.15f,            // 0.5..2.2
    val glowIntensity: Float = 0.25f,       // 0..1
    val scanlinesIntensity: Float = 0.08f,  // 0..1
    val matrixRain: Boolean = false,        // animated falling Matrix rain modulation
    val edgeBoost: Float = 0.0f,            // 0..1 Sobel contour boost
    val chromaticAberration: Float = 0.0f,  // 0..1 RGB shift
    val crtCurvature: Float = 0.0f,         // 0..1 CRT screen curvature + vignette
    val touchRipple: Boolean = true,        // interactive touch shockwave on wallpaper & preview

    // --- Video & motion ---
    val scaleMode: ScaleMode = ScaleMode.FILL,
    val playbackSpeed: Float = 1.0f,        // 0.25..2.5
    val loopVideo: Boolean = true,
    val targetFps: Int = 60,                // 30, 45, 60, 90, 120

    // --- Bottom Audio Visualizer ---
    val audioVisualizerEnabled: Boolean = false,
    val audioVisualizerStyle: AudioVisualizerStyle = AudioVisualizerStyle.BARS,
    val audioVisualizerHeight: Float = 0.22f,       // 0.10..0.42 fraction of screen height
    val audioVisualizerBottomMargin: Float = 0.04f, // 0.0..0.18 safe bottom offset
    val audioVisualizerSensitivity: Float = 1.15f,  // 0.4..2.2
    val audioVisualizerBeatPulse: Float = 0.45f,    // 0.0..1.0 bass kick on glow & scene
    val audioVisualizerOpacity: Float = 0.90f,      // 0.35..1.0
) {
    val activeCharset: String
        get() {
            val raw = if (charsetPreset == CharsetPreset.CUSTOM) customCharset else charsetPreset.chars
            val codePoints = splitCodePoints(raw)
            return if (codePoints.size >= 2) raw else CharsetPreset.CLASSIC.chars
        }

    fun orderedRampCodePoints(): List<String> {
        val codePoints = splitCodePoints(activeCharset)
        if (codePoints.isEmpty()) return listOf(" ", "@")
        if (codePoints.size == 1) {
            return if (codePoints[0] == " ") listOf(" ", "@") else listOf(" ", codePoints[0])
        }
        // If user entered dense->sparse ending in space, reverse to sparse->dense (lum 0..1)
        return if (charsetPreset == CharsetPreset.CUSTOM &&
            codePoints.last() == " " && codePoints.first() != " "
        ) {
            codePoints.reversed()
        } else {
            codePoints
        }
    }

    val effectiveForegroundColor: Int
        get() = if (colorMode == ColorMode.MATERIAL_YOU) dynamicForegroundColor else foregroundColor

    val effectiveBackgroundColor: Int
        get() = if (colorMode == ColorMode.MATERIAL_YOU) dynamicBackgroundColor else backgroundColor

    fun applyStyleBundle(bundle: StyleBundle): AsciiSettings = copy(
        colorMode = bundle.colorMode,
        foregroundColor = bundle.fgColor,
        backgroundColor = bundle.bgColor,
        charsetPreset = bundle.charsetPreset,
        glowIntensity = bundle.glow,
        scanlinesIntensity = bundle.scanlines,
        matrixRain = bundle.matrixRain,
        chromaticAberration = bundle.chromaticAberration,
        edgeBoost = bundle.edgeBoost,
        crtCurvature = bundle.crtCurvature,
    )

    companion object {
        fun splitCodePoints(input: String): List<String> {
            val result = ArrayList<String>(input.length)
            var i = 0
            while (i < input.length) {
                val cp = input.codePointAt(i)
                result.add(String(Character.toChars(cp)))
                i += Character.charCount(cp)
            }
            return result
        }
    }
}
