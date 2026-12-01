package com.ascii.livewallpaper.engine

import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Surface
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.ascii.livewallpaper.R
import com.ascii.livewallpaper.data.AsciiSettings
import com.ascii.livewallpaper.data.SourceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AsciiGLRenderer"

/**
 * Shared OpenGL ES 3.0 ASCII renderer used by both the in-app [AsciiPreviewSurface]
 * and [com.ascii.livewallpaper.service.AsciiWallpaperService].
 */
class AsciiGLRenderer(
    context: Context,
    onAudioWakeRequested: (() -> Unit)? = null,
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val spectrumProcessor = AudioSpectrumProcessor()
    private val audioMonitor = SystemAudioMonitor(appContext, spectrumProcessor, onAudioWakeRequested)
    private val renderBands = FloatArray(AudioSpectrumProcessor.BAND_COUNT)
    private val renderPeaks = FloatArray(AudioSpectrumProcessor.BAND_COUNT)

    @Volatile
    var settings: AsciiSettings = AsciiSettings()
        private set

    @Volatile
    private var previewAudioDemo: Boolean = false

    // ---- GL program & buffers ----
    private var programId: Int = 0
    private var vboId: Int = 0
    private var photoTextureId: Int = 0
    private var videoOesTextureId: Int = 0
    private var atlasTextureId: Int = 0

    @Volatile private var viewportWidth: Int = 1080
    @Volatile private var viewportHeight: Int = 1920
    @Volatile var parallaxOffset: Float = 0f

    // ---- Touch ripple state ----
    @Volatile private var touchX: Float = 0.5f
    @Volatile private var touchY: Float = 0.5f
    @Volatile private var touchTimeNs: Long = 0L

    // ---- Glyph atlas cache ----
    private var loadedAtlasRamp: List<String>? = null
    private var loadedAtlasCount: Int = 10

    // ---- Photo texture cache ----
    private data class PendingImage(val width: Int, val height: Int, val pixels: ByteBuffer)

    @Volatile private var pendingImage: PendingImage? = null
    @Volatile private var needsImageUpload: Boolean = false
    @Volatile private var currentPhotoUri: String? = null
    private var photoLoadJob: Job? = null

    @Volatile private var mediaWidth: Int = 1080
    @Volatile private var mediaHeight: Int = 1920

    // ---- Video OES + ExoPlayer (Main thread ownership) ----
    @Volatile private var surfaceTexture: SurfaceTexture? = null
    @Volatile private var videoSurface: Surface? = null
    @Volatile private var attachedSurface: Surface? = null
    private var exoPlayer: ExoPlayer? = null
    private val frameAvailable = AtomicBoolean(false)
    private val videoMatrix = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
    private var currentVideoUri: String? = null
    private var currentSpeed: Float = 1.0f
    private var currentLoop: Boolean = true
    private var retryCount: Int = 0
    @Volatile private var isVisible: Boolean = true

    private var startTimeNs: Long = System.nanoTime()

    // ---- Uniform locations ----
    private var uGlyphAtlas = -1
    private var uPhotoTex = -1
    private var uVideoTex = -1
    private var uVideoMatrix = -1
    private var uResolution = -1
    private var uMediaResolution = -1
    private var uTime = -1
    private var uSourceMode = -1
    private var uDemoPreset = -1
    private var uScaleMode = -1
    private var uColumns = -1
    private var uCharCount = -1
    private var uStrokeWeight = -1
    private var uParallax = -1
    private var uColorMode = -1
    private var uFgColor = -1
    private var uBgColor = -1
    private var uInvert = -1
    private var uBrightness = -1
    private var uContrast = -1
    private var uGlow = -1
    private var uScanlines = -1
    private var uMatrixRain = -1
    private var uEdgeBoost = -1
    private var uChromatic = -1
    private var uCrtCurvature = -1
    private var uTouchPos = -1
    private var uTouchAge = -1
    private var uVizEnabled = -1
    private var uVizStyle = -1
    private var uVizHeight = -1
    private var uVizBottomMargin = -1
    private var uVizOpacity = -1
    private var uVizBeatPulse = -1
    private var uAudioBands = -1
    private var uAudioPeaks = -1
    private var uAudioBass = -1
    private var uAudioEnergy = -1

    private val quadVertices: FloatBuffer = ByteBuffer
        .allocateDirect(4 * 4 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                     1f, -1f, 1f, 0f,
                    -1f,  1f, 0f, 1f,
                     1f,  1f, 1f, 1f,
                )
            )
            position(0)
        }

    fun updateSettings(newSettings: AsciiSettings) {
        val previous = settings
        settings = newSettings
        audioMonitor.configure(
            isEnabled = newSettings.audioVisualizerEnabled,
            sensitivityValue = newSettings.audioVisualizerSensitivity,
            previewDemoPulse = previewAudioDemo,
        )

        val uri = newSettings.mediaUri
        if (newSettings.sourceType == SourceType.VIDEO && uri != null) {
            clearImageCache()
            prepareVideo(uri, newSettings.playbackSpeed, newSettings.loopVideo)
        } else {
            if (previous.sourceType == SourceType.VIDEO || currentVideoUri != null) {
                stopVideo()
            }
            if (newSettings.sourceType == SourceType.IMAGE && uri != null) {
                loadPhotoIfNeeded(uri)
            } else {
                clearImageCache()
            }
        }
    }

    fun setVisible(visible: Boolean) {
        isVisible = visible
        audioMonitor.setVisible(visible)
        mainHandler.post {
            val player = exoPlayer ?: return@post
            if (visible) {
                if (player.currentMediaItem == null) {
                    val uri = currentVideoUri ?: return@post
                    player.setMediaItem(MediaItem.fromUri(uri.toUri()))
                    player.prepare()
                }
                player.play()
            } else {
                player.pause()
            }
        }
    }

    fun setPreviewAudioDemo(enabled: Boolean) {
        previewAudioDemo = enabled
        audioMonitor.configure(
            isEnabled = settings.audioVisualizerEnabled,
            sensitivityValue = settings.audioVisualizerSensitivity,
            previewDemoPulse = enabled,
        )
    }

    fun needsAudioAnimation(): Boolean = audioMonitor.needsContinuousFrames()

    fun currentAudioStatus(): AudioMonitorStatus = audioMonitor.currentStatus()

    fun copyAudioBands(dest: FloatArray) = audioMonitor.copyBands(dest)

    fun triggerTouchRipple(normX: Float, normY: Float) {
        if (!settings.touchRipple) return
        touchX = normX.coerceIn(0f, 1f)
        // Flip Y from screen top-down coordinates to OpenGL bottom-up UV coordinates
        touchY = (1f - normY).coerceIn(0f, 1f)
        touchTimeNs = System.nanoTime()
    }

    fun hasActiveTouchRipple(): Boolean {
        if (!settings.touchRipple || touchTimeNs == 0L) return false
        val ageSec = (System.nanoTime() - touchTimeNs) / 1_000_000_000f
        return ageSec in 0f..1.65f
    }

    fun onGlContextCreated() {
        GLES30.glClearColor(0f, 0f, 0f, 1f)
        programId = buildProgramWithFallback(
            readRawResource(R.raw.ascii_vertex),
            readRawResource(R.raw.ascii_fragment),
        )
        cacheUniformLocations()

        val buffers = IntArray(1)
        GLES30.glGenBuffers(1, buffers, 0)
        vboId = buffers[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        quadVertices.position(0)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            quadVertices.capacity() * 4,
            quadVertices,
            GLES30.GL_STATIC_DRAW,
        )
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        val textures = IntArray(3)
        GLES30.glGenTextures(3, textures, 0)
        photoTextureId = textures[0]
        videoOesTextureId = textures[1]
        atlasTextureId = textures[2]

        configure2DTexture(photoTextureId)
        configure2DTexture(atlasTextureId)

        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoOesTextureId)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)

        attachVideoTexture(videoOesTextureId)
        loadedAtlasRamp = null
        if (pendingImage != null) {
            needsImageUpload = true
        }

        val current = settings
        audioMonitor.setVisible(isVisible)
        audioMonitor.configure(
            isEnabled = current.audioVisualizerEnabled,
            sensitivityValue = current.audioVisualizerSensitivity,
            previewDemoPulse = previewAudioDemo,
        )
        if (current.sourceType == SourceType.VIDEO && current.mediaUri != null) {
            prepareVideo(current.mediaUri, current.playbackSpeed, current.loopVideo)
        } else if (current.sourceType == SourceType.IMAGE && current.mediaUri != null) {
            loadPhotoIfNeeded(current.mediaUri)
        }
    }

    fun onGlViewportChanged(width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    fun renderFrame() {
        val current = settings
        if (programId == 0) return

        // Rebuild glyph atlas only when character ramp changes
        val ramp = current.orderedRampCodePoints()
        if (ramp != loadedAtlasRamp) {
            val atlas = GlyphAtlas.buildAtlas(ramp)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
            atlas.pixels.position(0)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
                atlas.width, atlas.height, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, atlas.pixels,
            )
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
            loadedAtlasRamp = ramp
            loadedAtlasCount = atlas.charCount
        }

        // Upload photo pixels if newly decoded or context recreated
        if (needsImageUpload) {
            pendingImage?.let { img ->
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photoTextureId)
                img.pixels.position(0)
                GLES30.glTexImage2D(
                    GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
                    img.width, img.height, 0,
                    GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, img.pixels,
                )
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
                mediaWidth = img.width
                mediaHeight = img.height
            }
            needsImageUpload = false
        }

        // Pull latest zero-copy SurfaceTexture frame
        if (current.sourceType == SourceType.VIDEO && frameAvailable.compareAndSet(true, false)) {
            runCatching {
                surfaceTexture?.updateTexImage()
                surfaceTexture?.getTransformMatrix(videoMatrix)
            }
        }

        val nowNs = System.nanoTime()
        if (current.audioVisualizerEnabled) {
            audioMonitor.updateForFrame(nowNs)
        }
        val elapsedSec = ((nowNs - startTimeNs) / 1_000_000_000.0).toFloat() * current.playbackSpeed
        val touchAgeSec = if (current.touchRipple && touchTimeNs != 0L) {
            ((nowNs - touchTimeNs) / 1_000_000_000.0).toFloat()
        } else {
            -1f
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glUseProgram(programId)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
        GLES30.glUniform1i(uGlyphAtlas, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, photoTextureId)
        GLES30.glUniform1i(uPhotoTex, 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoOesTextureId)
        GLES30.glUniform1i(uVideoTex, 2)

        GLES30.glUniformMatrix4fv(uVideoMatrix, 1, false, videoMatrix, 0)
        GLES30.glUniform2f(uResolution, viewportWidth.toFloat(), viewportHeight.toFloat())
        GLES30.glUniform2f(
            uMediaResolution,
            mediaWidth.toFloat().coerceAtLeast(1f),
            mediaHeight.toFloat().coerceAtLeast(1f),
        )
        GLES30.glUniform1f(uTime, elapsedSec)

        val effectiveSource = when {
            current.sourceType == SourceType.IMAGE && current.mediaUri != null -> SourceType.IMAGE.shaderValue
            current.sourceType == SourceType.VIDEO && current.mediaUri != null -> SourceType.VIDEO.shaderValue
            else -> SourceType.DEMO.shaderValue
        }
        GLES30.glUniform1i(uSourceMode, effectiveSource)
        GLES30.glUniform1i(uDemoPreset, current.demoPreset.shaderValue)
        GLES30.glUniform1i(uScaleMode, current.scaleMode.shaderValue)
        GLES30.glUniform1f(uColumns, current.columns.toFloat())
        GLES30.glUniform1f(uCharCount, loadedAtlasCount.coerceIn(2, GlyphAtlas.MAX_CHARS).toFloat())
        GLES30.glUniform1f(uStrokeWeight, current.strokeWeight.coerceIn(0.5f, 2.0f))
        GLES30.glUniform1f(uParallax, parallaxOffset)

        GLES30.glUniform1i(uColorMode, current.colorMode.shaderValue)
        val fgInt = current.effectiveForegroundColor
        val bgInt = current.effectiveBackgroundColor
        GLES30.glUniform3f(uFgColor, Color.red(fgInt) / 255f, Color.green(fgInt) / 255f, Color.blue(fgInt) / 255f)
        GLES30.glUniform3f(uBgColor, Color.red(bgInt) / 255f, Color.green(bgInt) / 255f, Color.blue(bgInt) / 255f)
        GLES30.glUniform1f(uInvert, if (current.invertLuminance) 1f else 0f)
        GLES30.glUniform1f(uBrightness, current.brightness)
        GLES30.glUniform1f(uContrast, current.contrast)
        GLES30.glUniform1f(uGlow, current.glowIntensity)
        GLES30.glUniform1f(uScanlines, current.scanlinesIntensity)

        GLES30.glUniform1i(uMatrixRain, if (current.matrixRain) 1 else 0)
        GLES30.glUniform1f(uEdgeBoost, current.edgeBoost)
        GLES30.glUniform1f(uChromatic, current.chromaticAberration)
        GLES30.glUniform1f(uCrtCurvature, current.crtCurvature)
        GLES30.glUniform2f(uTouchPos, touchX, touchY)
        GLES30.glUniform1f(uTouchAge, touchAgeSec)

        val vizActive = current.audioVisualizerEnabled &&
            (audioMonitor.needsContinuousFrames() ||
                spectrumProcessor.overallEnergy > 0.002f ||
                spectrumProcessor.bassEnergy > 0.002f)
        if (vizActive) {
            spectrumProcessor.snapshotTo(renderBands, renderPeaks)
        } else {
            renderBands.fill(0f)
            renderPeaks.fill(0f)
        }
        GLES30.glUniform1i(uVizEnabled, if (vizActive) 1 else 0)
        GLES30.glUniform1i(uVizStyle, current.audioVisualizerStyle.shaderValue)
        GLES30.glUniform1f(uVizHeight, current.audioVisualizerHeight.coerceIn(0.10f, 0.42f))
        GLES30.glUniform1f(uVizBottomMargin, current.audioVisualizerBottomMargin.coerceIn(0f, 0.18f))
        GLES30.glUniform1f(uVizOpacity, current.audioVisualizerOpacity.coerceIn(0.35f, 1f))
        GLES30.glUniform1f(uVizBeatPulse, current.audioVisualizerBeatPulse.coerceIn(0f, 1f))
        GLES30.glUniform1fv(uAudioBands, AudioSpectrumProcessor.BAND_COUNT, renderBands, 0)
        GLES30.glUniform1fv(uAudioPeaks, AudioSpectrumProcessor.BAND_COUNT, renderPeaks, 0)
        GLES30.glUniform1f(uAudioBass, spectrumProcessor.bassEnergy)
        GLES30.glUniform1f(uAudioEnergy, spectrumProcessor.overallEnergy)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 16, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 16, 8)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    /** Detaches ExoPlayer from the Surface synchronously before destroying GL resources. */
    fun detachVideoSurface() {
        val latch = CountDownLatch(1)
        mainHandler.post {
            exoPlayer?.clearVideoSurface()
            attachedSurface = null
            latch.countDown()
        }
        runCatching { latch.await(400, TimeUnit.MILLISECONDS) }
    }

    /** Releases GL resources on the GL thread and ExoPlayer on the Main thread. */
    fun release() {
        audioMonitor.release()
        ioScope.cancel()
        currentVideoUri = null
        currentPhotoUri = null
        retryCount = 0
        pendingImage = null
        needsImageUpload = false

        val latch = CountDownLatch(1)
        mainHandler.post {
            exoPlayer?.run {
                clearVideoSurface()
                release()
            }
            exoPlayer = null
            attachedSurface = null
            latch.countDown()
        }
        runCatching { latch.await(600, TimeUnit.MILLISECONDS) }

        releaseVideoSurfaceObjects()

        val texIds = intArrayOf(photoTextureId, videoOesTextureId, atlasTextureId).filter { it != 0 }.toIntArray()
        if (texIds.isNotEmpty()) {
            GLES30.glDeleteTextures(texIds.size, texIds, 0)
        }
        photoTextureId = 0
        videoOesTextureId = 0
        atlasTextureId = 0

        if (vboId != 0) {
            GLES30.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
        if (programId != 0) {
            GLES30.glDeleteProgram(programId)
            programId = 0
        }
    }

    // ---- Media helpers ----

    private fun loadPhotoIfNeeded(uriString: String) {
        if (uriString == currentPhotoUri && pendingImage != null) return
        currentPhotoUri = uriString
        photoLoadJob?.cancel()
        photoLoadJob = ioScope.launch {
            val loaded = ImageLoader.loadRgbaPixels(appContext, uriString.toUri(), maxDim = 1600) ?: return@launch
            val buf = ByteBuffer.allocateDirect(loaded.pixels.size).apply {
                put(loaded.pixels)
                position(0)
            }
            pendingImage = PendingImage(loaded.width, loaded.height, buf)
            needsImageUpload = true
        }
    }

    private fun clearImageCache() {
        photoLoadJob?.cancel()
        currentPhotoUri = null
        pendingImage = null
        needsImageUpload = false
    }

    private fun attachVideoTexture(oesTextureId: Int) {
        releaseVideoSurfaceObjects()
        attachedSurface = null

        val st = SurfaceTexture(oesTextureId).apply {
            setDefaultBufferSize(720, 1280)
            setOnFrameAvailableListener {
                frameAvailable.set(true)
            }
        }
        surfaceTexture = st
        val surf = Surface(st)
        videoSurface = surf
        mainHandler.post {
            val player = exoPlayer ?: return@post
            player.setVideoSurface(surf)
            attachedSurface = surf
        }
    }

    private fun releaseVideoSurfaceObjects() {
        videoSurface?.release()
        videoSurface = null
        surfaceTexture?.setOnFrameAvailableListener(null)
        surfaceTexture?.release()
        surfaceTexture = null
    }

    private fun prepareVideo(uriString: String, speed: Float, loop: Boolean) {
        val uriChanged = uriString != currentVideoUri
        val speedChanged = speed != currentSpeed
        val loopChanged = loop != currentLoop

        currentVideoUri = uriString
        currentSpeed = speed
        currentLoop = loop
        if (uriChanged) retryCount = 0

        mainHandler.post {
            val player = exoPlayer ?: buildPlayer().also { exoPlayer = it }
            val surface = videoSurface
            if (surface != null && surface !== attachedSurface) {
                player.setVideoSurface(surface)
                attachedSurface = surface
            }

            val needsPrepare = uriChanged || player.currentMediaItem == null
            if (needsPrepare) {
                player.setMediaItem(MediaItem.fromUri(uriString.toUri()))
                player.prepare()
            }
            if (uriChanged || loopChanged) {
                player.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            }
            if (uriChanged || speedChanged) {
                player.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 2.5f))
            }
            if (isVisible) player.play() else player.pause()
        }
    }

    private fun stopVideo() {
        currentVideoUri = null
        retryCount = 0
        mainHandler.post {
            exoPlayer?.run {
                stop()
                clearMediaItems()
            }
        }
    }

    private fun buildPlayer(): ExoPlayer =
        ExoPlayer.Builder(appContext).build().also { created ->
            created.volume = 0f
            created.addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        mediaWidth = (videoSize.width * videoSize.pixelWidthHeightRatio).toInt().coerceAtLeast(1)
                        mediaHeight = videoSize.height
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && isVisible) {
                        exoPlayer?.play()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "Video playback error: ${error.errorCodeName}", error)
                    retryVideo()
                }
            })
            videoSurface?.let {
                created.setVideoSurface(it)
                attachedSurface = it
            }
        }

    private fun retryVideo() {
        if (retryCount >= 2) return
        retryCount++
        val uri = currentVideoUri ?: return
        mainHandler.postDelayed({
            val player = exoPlayer ?: return@postDelayed
            player.setMediaItem(MediaItem.fromUri(uri.toUri()))
            player.prepare()
            if (isVisible) player.play()
        }, 400L)
    }

    // ---- GL helpers ----

    private fun configure2DTexture(texId: Int) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    private fun cacheUniformLocations() {
        uGlyphAtlas = GLES30.glGetUniformLocation(programId, "uGlyphAtlas")
        uPhotoTex = GLES30.glGetUniformLocation(programId, "uPhotoTex")
        uVideoTex = GLES30.glGetUniformLocation(programId, "uVideoTex")
        uVideoMatrix = GLES30.glGetUniformLocation(programId, "uVideoMatrix")
        uResolution = GLES30.glGetUniformLocation(programId, "uResolution")
        uMediaResolution = GLES30.glGetUniformLocation(programId, "uMediaResolution")
        uTime = GLES30.glGetUniformLocation(programId, "uTime")
        uSourceMode = GLES30.glGetUniformLocation(programId, "uSourceMode")
        uDemoPreset = GLES30.glGetUniformLocation(programId, "uDemoPreset")
        uScaleMode = GLES30.glGetUniformLocation(programId, "uScaleMode")
        uColumns = GLES30.glGetUniformLocation(programId, "uColumns")
        uCharCount = GLES30.glGetUniformLocation(programId, "uCharCount")
        uStrokeWeight = GLES30.glGetUniformLocation(programId, "uStrokeWeight")
        uParallax = GLES30.glGetUniformLocation(programId, "uParallax")
        uColorMode = GLES30.glGetUniformLocation(programId, "uColorMode")
        uFgColor = GLES30.glGetUniformLocation(programId, "uFgColor")
        uBgColor = GLES30.glGetUniformLocation(programId, "uBgColor")
        uInvert = GLES30.glGetUniformLocation(programId, "uInvert")
        uBrightness = GLES30.glGetUniformLocation(programId, "uBrightness")
        uContrast = GLES30.glGetUniformLocation(programId, "uContrast")
        uGlow = GLES30.glGetUniformLocation(programId, "uGlow")
        uScanlines = GLES30.glGetUniformLocation(programId, "uScanlines")
        uMatrixRain = GLES30.glGetUniformLocation(programId, "uMatrixRain")
        uEdgeBoost = GLES30.glGetUniformLocation(programId, "uEdgeBoost")
        uChromatic = GLES30.glGetUniformLocation(programId, "uChromatic")
        uCrtCurvature = GLES30.glGetUniformLocation(programId, "uCrtCurvature")
        uTouchPos = GLES30.glGetUniformLocation(programId, "uTouchPos")
        uTouchAge = GLES30.glGetUniformLocation(programId, "uTouchAge")
        uVizEnabled = GLES30.glGetUniformLocation(programId, "uVizEnabled")
        uVizStyle = GLES30.glGetUniformLocation(programId, "uVizStyle")
        uVizHeight = GLES30.glGetUniformLocation(programId, "uVizHeight")
        uVizBottomMargin = GLES30.glGetUniformLocation(programId, "uVizBottomMargin")
        uVizOpacity = GLES30.glGetUniformLocation(programId, "uVizOpacity")
        uVizBeatPulse = GLES30.glGetUniformLocation(programId, "uVizBeatPulse")
        uAudioBands = GLES30.glGetUniformLocation(programId, "uAudioBands")
        uAudioPeaks = GLES30.glGetUniformLocation(programId, "uAudioPeaks")
        uAudioBass = GLES30.glGetUniformLocation(programId, "uAudioBass")
        uAudioEnergy = GLES30.glGetUniformLocation(programId, "uAudioEnergy")
    }

    private fun buildProgramWithFallback(vertSrc: String, fragSrc: String): Int {
        var frag = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        if (frag == 0) {
            Log.w(TAG, "Falling back to GL_OES_EGL_image_external")
            val fallback = fragSrc.replace(
                "#extension GL_OES_EGL_image_external_essl3 : require",
                "#extension GL_OES_EGL_image_external : require",
            )
            frag = compileShader(GLES30.GL_FRAGMENT_SHADER, fallback)
        }
        val vert = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vert)
        GLES30.glAttachShader(prog, frag)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vert)
        GLES30.glDeleteShader(frag)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error ($type): ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun readRawResource(resId: Int): String =
        appContext.resources.openRawResource(resId).bufferedReader().use { it.readText() }
}
