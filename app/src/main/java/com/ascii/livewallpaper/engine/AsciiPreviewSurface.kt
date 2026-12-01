package com.ascii.livewallpaper.engine

import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.MotionEvent
import com.ascii.livewallpaper.data.AsciiSettings
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * GLSurfaceView hosting the shared [AsciiGLRenderer] on an OpenGL ES 3.0 context
 * with target FPS pacing and interactive touch shockwave ripples.
 */
class AsciiPreviewSurface @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : GLSurfaceView(context, attrs) {

    val renderer = AsciiGLRenderer(context)

    private inner class PacedRenderer : Renderer {
        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            renderer.onGlContextCreated()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            renderer.onGlViewportChanged(width, height)
        }

        override fun onDrawFrame(gl: GL10?) {
            val startNs = System.nanoTime()
            renderer.renderFrame()
            val targetFps = renderer.settings.targetFps.coerceIn(30, 120)
            val intervalNs = 1_000_000_000L / targetFps
            val sleepMs = (intervalNs - (System.nanoTime() - startNs)) / 1_000_000L
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(PacedRenderer())
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun applySettings(settings: AsciiSettings) {
        queueEvent {
            renderer.updateSettings(settings)
        }
    }

    fun setAudioDemoMode(enabled: Boolean) {
        queueEvent {
            renderer.setPreviewAudioDemo(enabled)
        }
    }

    fun currentAudioStatus(): AudioMonitorStatus = renderer.currentAudioStatus()

    fun copyAudioBands(dest: FloatArray) = renderer.copyAudioBands(dest)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN ||
            event.actionMasked == MotionEvent.ACTION_MOVE
        ) {
            val w = width.coerceAtLeast(1).toFloat()
            val h = height.coerceAtLeast(1).toFloat()
            renderer.triggerTouchRipple(event.x / w, event.y / h)
        }
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            performClick()
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onPause() {
        queueEvent { renderer.setVisible(false) }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        queueEvent { renderer.setVisible(true) }
    }

    fun release() {
        queueEvent { renderer.release() }
    }
}
