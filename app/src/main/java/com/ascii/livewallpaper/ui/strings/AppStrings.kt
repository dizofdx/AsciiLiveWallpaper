package com.ascii.livewallpaper.ui.strings

import androidx.compose.runtime.staticCompositionLocalOf
import com.ascii.livewallpaper.data.AppLanguage
import com.ascii.livewallpaper.data.AudioVisualizerStyle
import com.ascii.livewallpaper.data.CharsetPreset
import com.ascii.livewallpaper.data.ColorMode
import com.ascii.livewallpaper.data.DemoPreset
import com.ascii.livewallpaper.data.ScaleMode
import com.ascii.livewallpaper.data.SourceType
import com.ascii.livewallpaper.data.StyleBundle

data class AppStrings(
    val appTitle: String,
    val liveLabel: String,
    val colsUnit: String,
    val fpsUnit: String,
    val photoTag: String,
    val videoTag: String,
    val audioTag: String,

    // Toolbar
    val pickMediaCd: String,
    val cycleDemoCd: String,
    val openSettingsCd: String,
    val applyWallpaper: String,

    // Tabs
    val tabSource: String,
    val tabAscii: String,
    val tabColorFx: String,
    val tabAudio: String,
    val tabMotion: String,

    // Source tab
    val secLanguage: String,
    val languageRu: String,
    val languageEn: String,
    val secMediaFile: String,
    val pickMediaButton: String,
    val replaceMediaButton: String,
    val secDemoScenes: String,
    val newBadge: String,

    // ASCII tab
    val secCharset: String,
    val customCharsLabel: String,
    val secGridResolution: String,
    val densityTitle: String,
    val densityValue: (Int) -> String,
    val densityCaption: String,
    val strokeWeightTitle: String,

    // Color & FX tab
    val secStyleBundles: String,
    val randomizeStyle: String,
    val secColorMode: String,
    val fgColorTitle: String,
    val bgColorTitle: String,
    val invertTitle: String,
    val invertSubtitle: String,
    val dynamicThemeTitle: String,
    val dynamicThemeSubtitle: String,
    val secCorrectionsFx: String,
    val brightnessTitle: String,
    val contrastTitle: String,
    val glowTitle: String,
    val scanlinesTitle: String,
    val matrixRainTitle: String,
    val matrixRainSubtitle: String,
    val edgeBoostTitle: String,
    val chromaticTitle: String,
    val crtCurvatureTitle: String,
    val touchRippleTitle: String,
    val touchRippleSubtitle: String,

    // Motion tab
    val secMediaScale: String,
    val secSpeedFps: String,
    val playbackSpeedTitle: String,
    val fpsCaption: String,
    val loopVideoTitle: String,
    val loopVideoSubtitle: String,

    // Audio Visualizer tab
    val secAudioViz: String,
    val audioVizEnableTitle: String,
    val audioVizEnableSubtitle: String,
    val audioPermissionNeededTitle: String,
    val audioPermissionNeededSubtitle: String,
    val audioGrantPermissionButton: String,
    val audioStatusDisabled: String,
    val audioStatusActive: String,
    val audioStatusPaused: String,
    val audioStatusNoPerm: String,
    val audioStatusUnavailable: String,
    val audioDemoPulseTitle: String,
    val audioDemoPulseSubtitle: String,
    val secAudioStyle: String,
    val secAudioLayout: String,
    val audioHeightTitle: String,
    val audioBottomMarginTitle: String,
    val audioSensitivityTitle: String,
    val audioBeatPulseTitle: String,
    val audioOpacityTitle: String,
) {
    fun sourceLabel(type: SourceType): String = when (type) {
        SourceType.DEMO -> if (this === RuStrings) "3D-Демо" else "3D Demo"
        SourceType.IMAGE -> if (this === RuStrings) "Фото" else "Photo"
        SourceType.VIDEO -> if (this === RuStrings) "Видео" else "Video"
    }

    fun demoTitle(preset: DemoPreset): String = when (preset) {
        DemoPreset.FUSILLI -> if (this === RuStrings) "Макароны" else "Twin Fusilli"
        DemoPreset.FUSILLI_XXL -> if (this === RuStrings) "Макароны XXL" else "Fusilli XXL"
        DemoPreset.CUBES -> if (this === RuStrings) "Кубы" else "Twin Cubes"
        DemoPreset.CUBES_XXL -> if (this === RuStrings) "Кубы XXL" else "Cubes XXL"
        DemoPreset.WIREFRAME_CUBE -> if (this === RuStrings) "Большой куб" else "Big Cube"
        DemoPreset.DNA_HELIX -> if (this === RuStrings) "ДНК-спираль" else "DNA Helix"
        DemoPreset.EVENT_HORIZON -> if (this === RuStrings) "Чёрная дыра" else "Event Horizon"
        DemoPreset.TORUS_3D -> if (this === RuStrings) "3D-Тор (Donut)" else "3D Torus Donut"
        DemoPreset.CYBER_WAVE -> if (this === RuStrings) "Топо-волна" else "Topo Wave"
        DemoPreset.HYPER_TUNNEL -> if (this === RuStrings) "Гипертуннель" else "Hyper Tunnel"
    }

    fun demoSubtitle(preset: DemoPreset): String = when (preset) {
        DemoPreset.FUSILLI -> if (this === RuStrings)
            "Две объёмные спирали, вращающиеся навстречу" else "Two counter-rotating volumetric helical spirals"
        DemoPreset.FUSILLI_XXL -> if (this === RuStrings)
            "Гигантские спирали на весь экран с винтовыми рёбрами" else "Full-height diagonal spirals with deep helical ridges"
        DemoPreset.CUBES -> if (this === RuStrings)
            "Два 3D-каркаса с перспективной глубиной рёбер" else "Dual perspective wireframe cubes with depth shading"
        DemoPreset.CUBES_XXL -> if (this === RuStrings)
            "Два крупных каркаса во всю высоту экрана" else "Giant counter-rotating wireframe cubes spanning screen"
        DemoPreset.WIREFRAME_CUBE -> if (this === RuStrings)
            "Крупный центральный 3D-куб на фиксированной дистанции" else "Large central 3D cube on fixed perspective camera"
        DemoPreset.DNA_HELIX -> if (this === RuStrings)
            "Бесконечная диагональная двойная спираль с перекладинами" else "Infinite diagonal double-helix with animated rungs"
        DemoPreset.EVENT_HORIZON -> if (this === RuStrings)
            "Горизонт событий, фотонное кольцо, диск и звёзды" else "Black hole shadow, photon ring, accretion disk & stars"
        DemoPreset.TORUS_3D -> if (this === RuStrings)
            "Классический объёмный ASCII-бублик с освещением" else "Classic raymarched 3D ASCII donut with Phong shading"
        DemoPreset.CYBER_WAVE -> if (this === RuStrings)
            "Перспективная сетка волнового ландшафта" else "Perspective undulating wireframe sine-wave terrain"
        DemoPreset.HYPER_TUNNEL -> if (this === RuStrings)
            "Бесконечный кибер-туннель с ускорением вглубь" else "Infinite geometric vortex racing toward the camera"
    }

    fun charsetTitle(preset: CharsetPreset): String = when (preset) {
        CharsetPreset.CLASSIC -> if (this === RuStrings) "Классика" else "Classic"
        CharsetPreset.MINIMAL -> if (this === RuStrings) "Минимал" else "Minimal"
        CharsetPreset.BLOCKS -> if (this === RuStrings) "Блочный" else "Blocks"
        CharsetPreset.MATRIX -> if (this === RuStrings) "Матрица" else "Matrix"
        CharsetPreset.BRAILLE -> if (this === RuStrings) "Брайль" else "Braille"
        CharsetPreset.CUSTOM -> if (this === RuStrings) "Свой" else "Custom"
    }

    fun colorModeTitle(mode: ColorMode): String = when (mode) {
        ColorMode.MONOCHROME -> if (this === RuStrings) "Монохром" else "Monochrome"
        ColorMode.ORIGINAL -> if (this === RuStrings) "Оригинал" else "Original"
        ColorMode.DUOTONE -> if (this === RuStrings) "Дуотон" else "Duotone"
        ColorMode.MATERIAL_YOU -> "Material You"
    }

    fun scaleModeTitle(mode: ScaleMode): String = when (mode) {
        ScaleMode.FILL -> if (this === RuStrings) "Заполнить (Fill)" else "Fill (Crop)"
        ScaleMode.FIT -> if (this === RuStrings) "Вместить (Fit)" else "Fit (Letterbox)"
    }

    fun styleBundleTitle(bundle: StyleBundle): String = when (bundle) {
        StyleBundle.OLED_TERMINAL -> if (this === RuStrings) "OLED Терминал" else "OLED Terminal"
        StyleBundle.MATRIX_CODE -> if (this === RuStrings) "Код Матрицы" else "Matrix Code"
        StyleBundle.CYBERPUNK_CRT -> if (this === RuStrings) "Кибер-ЭЛТ" else "Cyber CRT"
        StyleBundle.AMBER_RETRO -> if (this === RuStrings) "Янтарь 1984" else "Amber 1984"
        StyleBundle.MATERIAL_YOU -> "Material You"
    }

    fun audioStyleTitle(style: AudioVisualizerStyle): String = when (style) {
        AudioVisualizerStyle.BARS -> if (this === RuStrings) "Столбики" else "Bars"
        AudioVisualizerStyle.MIRROR_WAVE -> if (this === RuStrings) "Волна" else "Mirror Wave"
        AudioVisualizerStyle.HORIZON -> if (this === RuStrings) "Горизонт" else "Horizon"
        AudioVisualizerStyle.DOTS -> if (this === RuStrings) "Точки" else "Dots"
        AudioVisualizerStyle.MATRIX_PULSE -> if (this === RuStrings) "Матрица" else "Matrix Pulse"
    }

    fun audioStyleSubtitle(style: AudioVisualizerStyle): String = when (style) {
        AudioVisualizerStyle.BARS -> if (this === RuStrings)
            "Классические столбики с плавно падающими пиками" else "Classic equalizer bars with falling peak caps"
        AudioVisualizerStyle.MIRROR_WAVE -> if (this === RuStrings)
            "Симметричная волна от центра экрана к краям" else "Symmetric audio pulse outward from screen center"
        AudioVisualizerStyle.HORIZON -> if (this === RuStrings)
            "Сплошной профиль спектра со светящейся кромкой" else "Filled spectrum silhouette with a glowing ridge"
        AudioVisualizerStyle.DOTS -> if (this === RuStrings)
            "Минималистичная дискретная сетка под OLED и Брайль" else "Minimalist stepped dot matrix for OLED & Braille"
        AudioVisualizerStyle.MATRIX_PULSE -> if (this === RuStrings)
            "Восходящие цифровые импульсы с затухающим хвостом" else "Rising digital column pulses with fading trails"
    }
}

val RuStrings = AppStrings(
    appTitle = "ASCII-обои",
    liveLabel = "LIVE",
    colsUnit = "COLS",
    fpsUnit = "FPS",
    photoTag = "ФОТО",
    videoTag = "ВИДЕО",
    audioTag = "EQ",

    pickMediaCd = "Выбрать фото или видео",
    cycleDemoCd = "Сменить 3D-сцену",
    openSettingsCd = "Настройки ASCII",
    applyWallpaper = "Установить",

    tabSource = "Источник",
    tabAscii = "Символы",
    tabColorFx = "Цвет и FX",
    tabAudio = "Аудио",
    tabMotion = "Видео",

    secLanguage = "Язык интерфейса",
    languageRu = "Русский",
    languageEn = "English",
    secMediaFile = "Медиафайл",
    pickMediaButton = "Выбрать фото / видео из галереи",
    replaceMediaButton = "Заменить фото или видео",
    secDemoScenes = "Встроенные 3D-сцены (GPU)",
    newBadge = "NEW",

    secCharset = "Набор символов",
    customCharsLabel = "От тёмного к светлому (минимум 2 символа)",
    secGridResolution = "Разрешение сетки",
    densityTitle = "Плотность символов",
    densityValue = { cols -> "$cols по ширине" },
    densityCaption = "Меньше столбцов — крупнее терминальные глифы. Больше — выше детализация.",
    strokeWeightTitle = "Жирность штрихов",

    secStyleBundles = "Быстрые пресеты стиля",
    randomizeStyle = "Случайный",
    secColorMode = "Цветовая модель",
    fgColorTitle = "Цвет символов",
    bgColorTitle = "Цвет фона",
    invertTitle = "Инверсия яркости",
    invertSubtitle = "Меняет местами плотные и пустые символы",
    dynamicThemeTitle = "Dynamic Color (Material You)",
    dynamicThemeSubtitle = "Системные цвета Android 12+ для интерфейса",
    secCorrectionsFx = "Коррекция и GPU-эффекты",
    brightnessTitle = "Яркость",
    contrastTitle = "Контрастность",
    glowTitle = "Фосфорное свечение (Glow)",
    scanlinesTitle = "CRT-сканлайны",
    matrixRainTitle = "Цифровой дождь (Matrix Rain)",
    matrixRainSubtitle = "Анимированные падающие потоки поверх сцены или медиа",
    edgeBoostTitle = "Выделение контуров (Sobel Edges)",
    chromaticTitle = "Хроматическая аберрация (RGB Shift)",
    crtCurvatureTitle = "ЭЛТ-линза и виньетка (CRT Curve)",
    touchRippleTitle = "Интерактивная волна касания",
    touchRippleSubtitle = "ASCII-импульс при нажатии на экран",

    secMediaScale = "Масштабирование медиа",
    secSpeedFps = "Скорость и частота кадров",
    playbackSpeedTitle = "Скорость анимации / видео",
    fpsCaption = "60 FPS — оптимальный баланс плавности и автономности. 120 FPS для LTPO-экранов.",
    loopVideoTitle = "Зацикливать видео",
    loopVideoSubtitle = "Бесшовное повторение выбранного ролика",

    secAudioViz = "Аудио-визуализатор",
    audioVizEnableTitle = "Визуализатор музыки снизу",
    audioVizEnableSubtitle = "Реагирует на музыку и звук из приложений (видео обоев без звука)",
    audioPermissionNeededTitle = "Нужен доступ к аудио-миксу",
    audioPermissionNeededSubtitle = "Android требует разрешение на аудио (RECORD_AUDIO) только для чтения спектра воспроизведения — микрофон не пишется.",
    audioGrantPermissionButton = "Разрешить доступ",
    audioStatusDisabled = "ВЫКЛ",
    audioStatusActive = "СЛУШАЕТ",
    audioStatusPaused = "ПАУЗА · 0% НАГРУЗКИ",
    audioStatusNoPerm = "НЕТ ДОСТУПА",
    audioStatusUnavailable = "НЕДОСТУПНО",
    audioDemoPulseTitle = "Тест ритма в превью",
    audioDemoPulseSubtitle = "Синтетический бит только здесь (на обоях выключен)",
    secAudioStyle = "Стиль визуализатора",
    secAudioLayout = "Положение и реакция",
    audioHeightTitle = "Высота зоны снизу",
    audioBottomMarginTitle = "Отступ от низа (жесты)",
    audioSensitivityTitle = "Чувствительность спектра",
    audioBeatPulseTitle = "«Кач» от басов (Beat Kick)",
    audioOpacityTitle = "Яркость и подложка",
)

val EnStrings = AppStrings(
    appTitle = "ASCII Wallpaper",
    liveLabel = "LIVE",
    colsUnit = "COLS",
    fpsUnit = "FPS",
    photoTag = "PHOTO",
    videoTag = "VIDEO",
    audioTag = "EQ",

    pickMediaCd = "Pick photo or video",
    cycleDemoCd = "Next 3D scene",
    openSettingsCd = "ASCII settings",
    applyWallpaper = "Set Wallpaper",

    tabSource = "Source",
    tabAscii = "Glyphs",
    tabColorFx = "Color & FX",
    tabAudio = "Audio",
    tabMotion = "Motion",

    secLanguage = "Interface Language",
    languageRu = "Русский",
    languageEn = "English",
    secMediaFile = "Media Source",
    pickMediaButton = "Pick Photo or Video from Gallery",
    replaceMediaButton = "Replace Photo or Video",
    secDemoScenes = "Built-in GPU 3D Scenes",
    newBadge = "NEW",

    secCharset = "Character Set",
    customCharsLabel = "Dark to bright (minimum 2 characters)",
    secGridResolution = "Grid Resolution",
    densityTitle = "Character Density",
    densityValue = { cols -> "$cols cols wide" },
    densityCaption = "Fewer columns yield bold terminal glyphs; more columns increase detail.",
    strokeWeightTitle = "Glyph Stroke Weight",

    secStyleBundles = "Quick Style Presets",
    randomizeStyle = "Surprise",
    secColorMode = "Color Model",
    fgColorTitle = "Glyph Ink Color",
    bgColorTitle = "Backdrop Color",
    invertTitle = "Invert Luminance",
    invertSubtitle = "Swaps dense and sparse characters",
    dynamicThemeTitle = "Dynamic Color (Material You)",
    dynamicThemeSubtitle = "Use Android 12+ system palette for UI",
    secCorrectionsFx = "Image Tuning & GPU FX",
    brightnessTitle = "Brightness",
    contrastTitle = "Contrast",
    glowTitle = "Phosphor Glow",
    scanlinesTitle = "CRT Scanlines",
    matrixRainTitle = "Matrix Code Rain",
    matrixRainSubtitle = "Animated falling trails modulated over any scene or media",
    edgeBoostTitle = "Edge Detection (Sobel)",
    chromaticTitle = "Chromatic Aberration (RGB Shift)",
    crtCurvatureTitle = "CRT Curvature & Vignette",
    touchRippleTitle = "Interactive Touch Ripple",
    touchRippleSubtitle = "Expanding ASCII shockwave on tap & drag",

    secMediaScale = "Media Scaling",
    secSpeedFps = "Speed & Frame Rate",
    playbackSpeedTitle = "Animation / Video Speed",
    fpsCaption = "60 FPS balances crisp fluidity and battery life; 120 FPS targets LTPO displays.",
    loopVideoTitle = "Loop Video",
    loopVideoSubtitle = "Seamless continuous video playback",

    secAudioViz = "Audio Visualizer",
    audioVizEnableTitle = "Bottom Music Visualizer",
    audioVizEnableSubtitle = "Reacts to music & app audio (wallpaper video is muted)",
    audioPermissionNeededTitle = "Audio Mix Access Required",
    audioPermissionNeededSubtitle = "Android requires RECORD_AUDIO to read playback FFT spectrum (microphone is never recorded).",
    audioGrantPermissionButton = "Grant Access",
    audioStatusDisabled = "OFF",
    audioStatusActive = "ACTIVE",
    audioStatusPaused = "IDLE · 0% LOAD",
    audioStatusNoPerm = "NO PERMISSION",
    audioStatusUnavailable = "UNAVAILABLE",
    audioDemoPulseTitle = "Studio Beat Test",
    audioDemoPulseSubtitle = "Synthetic beat in preview only (never runs on wallpaper)",
    secAudioStyle = "Visualizer Style",
    secAudioLayout = "Layout & Reactivity",
    audioHeightTitle = "Bottom Zone Height",
    audioBottomMarginTitle = "Bottom Safe Offset",
    audioSensitivityTitle = "Spectrum Sensitivity",
    audioBeatPulseTitle = "Bass Beat Kick",
    audioOpacityTitle = "Prominence & Backdrop",
)

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.RUSSIAN -> RuStrings
    AppLanguage.ENGLISH -> EnStrings
}

val LocalAppStrings = staticCompositionLocalOf { RuStrings }
