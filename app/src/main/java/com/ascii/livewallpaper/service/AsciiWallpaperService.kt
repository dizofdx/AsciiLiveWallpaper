package com.ascii.livewallpaper.service

import android.os.Handler
import android.os.HandlerThread
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.ascii.livewallpaper.data.AsciiSettings
import com.ascii.livewallpaper.data.SettingsRepository
import com.ascii.livewallpaper.data.SourceType
import com.ascii.livewallpaper.engine.AsciiGLRenderer
import com.ascii.livewallpaper.engine.EglSurfaceManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Battery-efficient Live Wallpaper service driving [AsciiGLRenderer] on an OpenGL ES 3.0 EGL14 context.
 *
 * - Halts GPU rendering & ExoPlayer decoding immediately when invisible.
 * - Stops continuous polling for static photos once drawn (re-rendering on settings or touch ripple).
 * - Supports launcher swipe parallax and interactive touch ripples on the homescreen.
 */
class AsciiWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = AsciiEngine()

    private inner class AsciiEngine : Engine() {

        private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val repository = SettingsRepository(applicationContext)
        private val eglManager = EglSurfaceManager()

        private var renderThread: HandlerThread? = null
        private var renderHandler: Handler? = null

        @Volatile private var isVisible = false
        @Volatile private var frameLoopActive = false
        @Volatile private var viewportW = 1080
        @Volatile private var viewportH = 1920
        @Volatile private var currentSettings = AsciiSettings()

        private val renderer = AsciiGLRenderer(applicationContext) {
            renderHandler?.post {
                if (isVisible && eglManager.isReady && !frameLoopActive) {
                    scheduleNextFrame()
                }
            }
        }

        private val frameRunnable = object : Runnable {
            override fun run() {
                if (!isVisible || !eglManager.isReady) {
                    frameLoopActive = false
                    return
                }
                frameLoopActive = true

                val frameStartMs = System.currentTimeMillis()
                if (eglManager.makeCurrent()) {
                    renderer.renderFrame()
                    eglManager.swapBuffers()
                }

                // Static photos sleep at 0% GPU once drawn unless Matrix Rain, Ripple, or active Audio is running
                val audioActive = renderer.needsAudioAnimation()
                val isStaticPhoto = currentSettings.sourceType == SourceType.IMAGE &&
                    currentSettings.mediaUri != null &&
                    !currentSettings.matrixRain &&
                    !renderer.hasActiveTouchRipple() &&
                    !audioActive
                if (isStaticPhoto) {
                    frameLoopActive = false
                    return
                }

                val effectiveFps = if (currentSettings.sourceType == SourceType.IMAGE &&
                    !currentSettings.matrixRain &&
                    !renderer.hasActiveTouchRipple() &&
                    audioActive
                ) {
                    currentSettings.targetFps.coerceIn(30, 60)
                } else {
                    currentSettings.targetFps.coerceIn(30, 120)
                }
                val targetFrameMs = (1000L / effectiveFps).coerceAtLeast(8L)
                val elapsedMs = System.currentTimeMillis() - frameStartMs
                val delayMs = (targetFrameMs - elapsedMs).coerceAtLeast(1L)
                renderHandler?.postDelayed(this, delayMs)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)

            val thread = HandlerThread("AsciiWallpaperGL").apply { start() }
            renderThread = thread
            renderHandler = Handler(thread.looper)

            serviceScope.launch {
                repository.settingsFlow.collect { updated ->
                    currentSettings = updated
                    renderHandler?.post {
                        renderer.updateSettings(updated)
                        if (isVisible) {
                            scheduleNextFrame()
                        }
                    }
                }
            }
        }

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            renderHandler?.post {
                if (eglManager.init(holder)) {
                    renderer.onGlContextCreated()
                    renderer.updateSettings(currentSettings)
                    renderer.setVisible(isVisible)
                    if (eglManager.makeCurrent()) {
                        renderer.renderFrame()
                        eglManager.swapBuffers()
                    }
                    if (isVisible) {
                        scheduleNextFrame()
                    }
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            viewportW = width.coerceAtLeast(1)
            viewportH = height.coerceAtLeast(1)
            renderHandler?.post {
                if (eglManager.makeCurrent()) {
                    renderer.onGlViewportChanged(viewportW, viewportH)
                    if (isVisible) {
                        scheduleNextFrame()
                    }
                }
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            isVisible = visible
            renderHandler?.post {
                frameLoopActive = false
                renderHandler?.removeCallbacks(frameRunnable)
                renderer.setVisible(visible)
                if (visible && eglManager.isReady) {
                    scheduleNextFrame()
                }
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int,
        ) {
            renderer.parallaxOffset = (xOffset - 0.5f).coerceIn(-0.5f, 0.5f)
            if (isVisible && currentSettings.sourceType == SourceType.IMAGE) {
                renderHandler?.post { scheduleNextFrame() }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            super.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                event.actionMasked == MotionEvent.ACTION_MOVE
            ) {
                renderer.triggerTouchRipple(
                    event.x / viewportW.toFloat(),
                    event.y / viewportH.toFloat(),
                )
                if (isVisible && currentSettings.touchRipple) {
                    renderHandler?.post { scheduleNextFrame() }
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            isVisible = false
            frameLoopActive = false
            val latch = CountDownLatch(1)
            renderHandler?.post {
                renderHandler?.removeCallbacks(frameRunnable)
                renderer.setVisible(false)
                renderer.detachVideoSurface()
                if (eglManager.makeCurrent()) {
                    renderer.release()
                }
                eglManager.release()
                latch.countDown()
            }
            runCatching { latch.await(1500, TimeUnit.MILLISECONDS) }
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            serviceScope.cancel()
            renderHandler?.removeCallbacksAndMessages(null)
            renderThread?.quitSafely()
            renderThread = null
            renderHandler = null
            super.onDestroy()
        }

        private fun scheduleNextFrame() {
            frameLoopActive = true
            renderHandler?.removeCallbacks(frameRunnable)
            renderHandler?.post(frameRunnable)
        }
    }
}
