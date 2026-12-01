<div align="center">

# `ASCII // LIVE WALLPAPER`

**GPU-ускоренные живые обои для Android на базе OpenGL ES 3.0 и Material 3 Expressive, превращающие 3D-сцены, фото и видео в поток ASCII-символов в реальном времени**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-MD3%20Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![OpenGL ES](https://img.shields.io/badge/OpenGL%20ES-3.0%20GLSL-5586A4?style=for-the-badge&logo=opengl&logoColor=white)](https://www.khronos.org/opengles/)
[![Latest Release](https://img.shields.io/github/v/release/dizofdx/AsciiLiveWallpaper?style=for-the-badge&color=A6E3A1&label=Release)](https://github.com/dizofdx/AsciiLiveWallpaper/releases/latest)

</div>

---

## ✨ Возможности (v1.2.0)

* **Чистый GPU-рендеринг (OpenGL ES 3.0):** аналитический расчёт 10 3D-сцен, выбор глифов из текстурного атласа `8×8`, пост-обработка (Matrix Rain, Sobel Edge Boost, Chromatic Aberration, CRT Curvature, Glow, Scanlines), волна касаний и **нижний аудио-визуализатор** выполняются прямо в едином GLSL-шейдере.
* **Аудио-визуализатор музыки внизу экрана (`NEW`):** 24 логарифмические полосы (float FFT по волне + AGC), 5 сменных стилей (`Столбики`, `Волна`, `Горизонт`, `Точки`, `Матрица`), реакция на бит (`Beat Kick`), настройка высоты/отступа от жестов и автосон при паузе или скрытии.
* **Фото и видео без нагрузки на CPU:** выбор любых изображений и видеороликов через системный Android Photo Picker (`PickVisualMedia`). Видео декодируется аппаратно через **Media3 (ExoPlayer)** напрямую в `SurfaceTexture` (`samplerExternalOES`).
* **Material 3 Expressive + переключение языка `RU / EN`:** пружинная физика (`MotionScheme.expressive()`), морфинг чипов и кнопок, плавающая панель инструментов, тактильный отклик на слайдерах, опциональный Dynamic Color (Material You) и мгновенное переключение интерфейса между **Русским** и **English** прямо в настройках.
* **Энергоэффективность:** мгновенная остановка рендера и видеодекодера при `onVisibilityChanged(false)`, а для статичных фото без анимационных эффектов цикл перерисовки автоматически засыпает (`0%` нагрузки в простое).

---

## 🧊 Встроенные 3D-сцены (10 сцен на GPU)

| Сцена | Тег в превью | Описание |
| :--- | :--- | :--- |
| **Макароны** | `FUSILLI ×2` | Две объёмные спиральные фигуры, вращающиеся в противоположных направлениях |
| **Макароны XXL** | `FUSILLI MAX` | Гигантские спирали на весь экран — крупный объём и винтовые рёбра |
| **Кубы** | `CUBES ×2` | Два 3D-каркаса с перспективной проекцией и глубиной рёбер |
| **Кубы XXL** | `CUBES MAX` | Два крупных каркаса во всю высоту экрана с глубиной рёбер |
| **Большой куб** | `BIG CUBE ×1` | Крупный центральный 3D-куб на фиксированной дистанции |
| **ДНК-спираль** | `DNA HELIX` | Бесконечная диагональная двойная спираль с анимированными перекладинами |
| **Чёрная дыра** | `EVENT HORIZON` | Горизонт событий, фотонное кольцо, вращающийся аккреционный диск и звёзды |
| **3D-Тор (Donut)** `NEW` | `DONUT 3D` | Классический объёмный ASCII-бублик (raymarching SDF + освещение по Фонгу) |
| **Топо-волна** `NEW` | `CYBER WAVE` | Перспективная сетка волнового ландшафта с горизонтом |
| **Гипертуннель** `NEW` | `HYPER TUNNEL` | Бесконечный геометрический кибер-вихорь с ускорением вглубь |

---

## ⚡ Эффекты и настройки (v1.2.0)

* **01 / Источник и Язык:** мгновенное переключение языка **Русский / English** (`RU | EN` в шапке шторки и во вкладке «Источник»), выбор фото/видео из галереи и 10 3D-сцен.
* **02 / Символы:** 6 наборов (`Классика`, `Минимал`, `Блоки`, `Матрица`, `Брайль`, `Свой набор` с поддержкой Юникода и эмодзи), плотность сетки **32–200 столбцов** и регулятор **жирности штрихов (`0.5×–2.0×`)**.
* **03 / Цвет и FX:**
  * **Быстрые пресеты стиля:** `OLED Терминал`, `Код Матрицы`, `Кибер-ЭЛТ`, `Янтарь 1984`, `Material You` + кнопка **«Случайный»**.
  * **Цветовые модели:** `Монохром`, `Оригинал`, `Дуотон`, `Material You`, инверсия яркости и переключатель динамической темы интерфейса.
  * **GPU-эффекты:** **Цифровой дождь (`Matrix Rain`)**, **Выделение контуров (`Sobel Edge Boost`)**, **Хроматическая аберрация (`RGB Shift`)**, **ЭЛТ-линза (`CRT Curvature`)**, **Фосфорное свечение (`Glow`)**, **CRT-сканлайны** и **Интерактивная волна касания (`Touch Ripple`)**.
* **04 / Аудио (`NEW`):** нижний музыкальный визуализатор (`Bars`, `Mirror Wave`, `Horizon`, `Dots`, `Matrix Pulse`), настройка высоты и безопасного отступа снизу, чувствительность, **Bass Beat Kick** и живая мини-шкала в настройках (+ тест ритма без музыки).
* **05 / Видео и движение:** масштабирование `Fill / Fit`, скорость `0.25×–2.5×`, зацикливание и ограничитель **30 / 45 / 60 / 90 / 120 FPS**.

---

## 📲 Установка APK

1. Перейдите на страницу **[Releases](https://github.com/dizofdx/AsciiLiveWallpaper/releases/latest)** и скачайте актуальный файл `AsciiLiveWallpaper-v*.apk`.
2. Откройте скачанный APK на смартфоне (Android 8.0+) и разрешите установку из этого источника при запросе.
3. Запустите **ASCII Live Wallpaper**, выберите сцену или фото/видео и настройте эффекты.
4. Нажмите **«Установить» / «Set Wallpaper»** в нижней панели для применения на рабочий стол и экран блокировки.

> **Примечание:** если ранее была установлена сборка с другим пакетом или другой подписью, удалите её перед установкой нового APK.

---

## 🛠️ Сборка из исходников

* **Android Studio** (актуальная версия с поддержкой AGP 9.x)
* **JDK 21**
* **Android SDK 37**

```bash
git clone https://github.com/dizofdx/AsciiLiveWallpaper.git
cd AsciiLiveWallpaper
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Готовый APK появится в `app/build/outputs/apk/debug/app-debug.apk`. Также настроен CI-пайплайн **GitHub Actions** (`.github/workflows/build-apk.yml`).

---

## 🏗️ Стек технологий

* **Язык:** Kotlin, Coroutines, StateFlow
* **UI:** Jetpack Compose, Material 3 Expressive (`1.5.0`), Edge-to-Edge
* **Графика:** OpenGL ES 3.0 (`#version 300 es`), общий `AsciiGLRenderer` и `EglSurfaceManager`
* **Видео:** AndroidX Media3 (`ExoPlayer`) → `SurfaceTexture` (`GL_OES_EGL_image_external_essl3`)
* **Хранилище:** Jetpack DataStore Preferences
