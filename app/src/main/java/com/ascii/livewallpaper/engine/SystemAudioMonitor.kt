package com.ascii.livewallpaper.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat

private const val TAG = "SystemAudioMonitor"

enum class AudioMonitorStatus {
    DISABLED,
    NO_PERMISSION,
    IDLE_PAUSED,
    ACTIVE_MUSIC,
    UNAVAILABLE,
}

/**
 * Battery-conscious system audio mix monitor using Android [Visualizer] on session 0
 * combined with [AudioManager.AudioPlaybackCallback].
 *
 * - Captures raw PCM waveform via both [Visualizer.setDataCaptureListener] and pull fallback,
 *   running a zero-allocation float FFT in [AudioSpectrumProcessor].
 * - Immediately disables/releases [Visualizer] when invisible, disabled, or after confirmed silence.
 */
class SystemAudioMonitor(
    context: Context,
    private val processor: AudioSpectrumProcessor = AudioSpectrumProcessor(),
    private val onWakeRequested: (() -> Unit)? = null,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var enabled: Boolean = false
    @Volatile private var visible: Boolean = false
    @Volatile private var sensitivity: Float = 1.15f
    @Volatile private var demoPulseInPreview: Boolean = false
    @Volatile private var playbackPossiblyActive: Boolean = false
    @Volatile private var lastInitFailureNs: Long = 0L
    @Volatile private var lastCallbackCaptureNs: Long = 0L
    @Volatile private var lastAudioSignalNs: Long = 0L
    @Volatile private var probeUntilNs: Long = 0L

    private var visualizer: Visualizer? = null
    private var captureBuffer: ByteArray = ByteArray(0)
    private var sampleRateHz: Int = 44_100
    private var callbackRegistered: Boolean = false
    private val peakRms = Visualizer.MeasurementPeakRms()

    private var lastPollNs: Long = 0L
    private var lastAudioCheckNs: Long = 0L
    private var lastStepNs: Long = 0L
    private var demoStartNs: Long = System.nanoTime()

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            val activeAttr = hasMediaAttribute(configs)
            val musicActive = audioManager?.isMusicActive == true
            val now = System.nanoTime()
            if (activeAttr || musicActive) {
                probeUntilNs = now + PROBE_WINDOW_NS
            }
            playbackPossiblyActive = musicActive || activeAttr
            if (playbackPossiblyActive && enabled && visible) {
                onWakeRequested?.invoke()
            }
        }
    }

    private val captureListener = object : Visualizer.OnDataCaptureListener {
        override fun onWaveFormDataCapture(
            vis: Visualizer?,
            waveform: ByteArray?,
            samplingRate: Int,
        ) {
            if (!enabled || !visible || demoPulseInPreview || waveform == null) return
            val now = System.nanoTime()
            lastCallbackCaptureNs = now
            val sr = if (samplingRate > 0) (samplingRate / 1000).coerceIn(8_000, 192_000) else sampleRateHz
            val rmsMb = readPeakRmsSafe(vis)
            if (processor.ingestWaveform(waveform, sr, sensitivity, rmsMb)) {
                lastAudioSignalNs = now
                onWakeRequested?.invoke()
            }
        }

        override fun onFftDataCapture(
            vis: Visualizer?,
            fft: ByteArray?,
            samplingRate: Int,
        ) = Unit
    }

    fun hasRecordPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    fun currentStatus(): AudioMonitorStatus {
        if (!enabled) return AudioMonitorStatus.DISABLED
        if (demoPulseInPreview) return AudioMonitorStatus.ACTIVE_MUSIC
        if (!hasRecordPermission()) return AudioMonitorStatus.NO_PERMISSION
        val recentlyFailed = lastInitFailureNs != 0L && (System.nanoTime() - lastInitFailureNs) < RETRY_COOLDOWN_NS
        if (recentlyFailed && visualizer == null) return AudioMonitorStatus.UNAVAILABLE
        val activeSignal = (System.nanoTime() - lastAudioSignalNs) < SIGNAL_HOLD_NS
        return if (isMusicPlayingNow() || activeSignal) {
            AudioMonitorStatus.ACTIVE_MUSIC
        } else {
            AudioMonitorStatus.IDLE_PAUSED
        }
    }

    fun configure(
        isEnabled: Boolean,
        sensitivityValue: Float,
        previewDemoPulse: Boolean = false,
    ) {
        val wasEnabled = enabled
        enabled = isEnabled
        sensitivity = sensitivityValue.coerceIn(0.3f, 2.5f)
        demoPulseInPreview = previewDemoPulse
        if (!isEnabled) {
            releaseVisualizer()
            unregisterPlaybackCallback()
            processor.resetImmediate()
        } else if (visible) {
            registerPlaybackCallbackIfNeeded()
            refreshPlaybackFlag()
            lastAudioCheckNs = 0L
            lastPollNs = 0L
            if (!wasEnabled) {
                lastInitFailureNs = 0L
                probeUntilNs = System.nanoTime() + PROBE_WINDOW_NS
            }
        }
    }

    fun setVisible(isVisible: Boolean) {
        visible = isVisible
        if (!isVisible) {
            releaseVisualizer()
            unregisterPlaybackCallback()
            processor.resetImmediate()
            lastStepNs = 0L
        } else if (enabled) {
            registerPlaybackCallbackIfNeeded()
            refreshPlaybackFlag()
            lastInitFailureNs = 0L
            lastAudioCheckNs = 0L
            lastPollNs = 0L
            probeUntilNs = System.nanoTime() + PROBE_WINDOW_NS
        }
    }

    /**
     * Advances audio smoothing and pulls fallback samples if capture callbacks are throttled.
     * Safe to invoke on the GL thread.
     */
    fun updateForFrame(nowNs: Long): Boolean {
        if (!enabled || !visible) {
            processor.resetImmediate()
            return false
        }

        val dtSec = if (lastStepNs == 0L) {
            1f / 60f
        } else {
            ((nowNs - lastStepNs) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
        }
        lastStepNs = nowNs

        if (demoPulseInPreview) {
            val demoElapsed = ((nowNs - demoStartNs) / 1_000_000_000.0).toFloat()
            processor.ingestDemoBeat(demoElapsed, sensitivity)
            return processor.stepFrame(dtSec)
        }

        if (!hasRecordPermission()) {
            releaseVisualizer()
            processor.clearTargets()
            return processor.stepFrame(dtSec)
        }

        // Refresh playback state periodically without per-frame Binder traffic
        if (nowNs - lastAudioCheckNs >= AUDIO_STATE_CHECK_INTERVAL_NS) {
            lastAudioCheckNs = nowNs
            refreshPlaybackFlag()
        }

        val shouldMonitorAudio = playbackPossiblyActive ||
            nowNs < probeUntilNs ||
            (nowNs - lastAudioSignalNs) < SIGNAL_HOLD_NS

        if (!shouldMonitorAudio) {
            processor.clearTargets()
            val stillMoving = processor.stepFrame(dtSec)
            if (!stillMoving) {
                releaseVisualizer()
            }
            return stillMoving
        }

        val vis = ensureVisualizer(nowNs)
        if (vis != null &&
            (nowNs - lastCallbackCaptureNs) >= CALLBACK_STALE_NS &&
            (nowNs - lastPollNs) >= FALLBACK_POLL_INTERVAL_NS
        ) {
            lastPollNs = nowNs
            pollVisualizerFallback(vis, nowNs)
        } else if (vis == null) {
            processor.clearTargets()
        }

        return processor.stepFrame(dtSec)
    }

    /** True if the visualizer is actively tracking audio or still fading down to silence. */
    fun needsContinuousFrames(): Boolean {
        if (!enabled || !visible) return false
        if (demoPulseInPreview) return true
        if (!hasRecordPermission()) return false
        val activeWindow = playbackPossiblyActive ||
            System.nanoTime() < probeUntilNs ||
            (System.nanoTime() - lastAudioSignalNs) < SIGNAL_HOLD_NS
        return activeWindow ||
            processor.bassEnergy > 0.002f ||
            processor.overallEnergy > 0.002f
    }

    fun copyBands(dest: FloatArray) {
        processor.snapshotTo(dest)
    }

    fun release() {
        enabled = false
        visible = false
        unregisterPlaybackCallback()
        releaseVisualizer()
        processor.resetImmediate()
    }

    private fun pollVisualizerFallback(vis: Visualizer, nowNs: Long) {
        val waveOk = runCatching {
            if (!vis.enabled) vis.enabled = true
            vis.getWaveForm(captureBuffer) == Visualizer.SUCCESS
        }.getOrDefault(false)

        if (waveOk) {
            val rmsMb = readPeakRmsSafe(vis)
            if (processor.ingestWaveform(captureBuffer, sampleRateHz, sensitivity, rmsMb)) {
                lastAudioSignalNs = nowNs
            } else if ((nowNs - lastAudioSignalNs) > SILENCE_DECAY_GRACE_NS) {
                processor.clearTargets()
            }
            return
        }

        val fftOk = runCatching {
            vis.getFft(captureBuffer) == Visualizer.SUCCESS
        }.getOrDefault(false)

        if (fftOk) {
            if (processor.ingestFft(captureBuffer, sampleRateHz, sensitivity)) {
                lastAudioSignalNs = nowNs
            } else if ((nowNs - lastAudioSignalNs) > SILENCE_DECAY_GRACE_NS) {
                processor.clearTargets()
            }
        } else {
            processor.clearTargets()
        }
    }

    private fun readPeakRmsSafe(vis: Visualizer?): Int? {
        vis ?: return null
        return runCatching {
            if (vis.getMeasurementPeakRms(peakRms) == Visualizer.SUCCESS) peakRms.mRms else null
        }.getOrNull()
    }

    private fun isMusicPlayingNow(): Boolean {
        val am = audioManager ?: return false
        return am.isMusicActive || hasMediaAttribute(am.activePlaybackConfigurations)
    }

    private fun hasMediaAttribute(configs: List<AudioPlaybackConfiguration>?): Boolean =
        configs?.any { cfg ->
            val usage = cfg.audioAttributes.usage
            usage == AudioAttributes.USAGE_MEDIA ||
                usage == AudioAttributes.USAGE_GAME ||
                usage == AudioAttributes.USAGE_UNKNOWN
        } ?: false

    private fun refreshPlaybackFlag() {
        val am = audioManager
        if (am == null) {
            playbackPossiblyActive = false
            return
        }
        playbackPossiblyActive = am.isMusicActive || hasMediaAttribute(am.activePlaybackConfigurations)
    }

    private fun ensureVisualizer(nowNs: Long): Visualizer? {
        visualizer?.let { return it }
        if (!hasRecordPermission()) return null
        if (lastInitFailureNs != 0L && (nowNs - lastInitFailureNs) < RETRY_COOLDOWN_NS) return null

        return try {
            val range = Visualizer.getCaptureSizeRange()
            val desiredSize = 256.coerceIn(range[0], range[1])
            val captureRate = (Visualizer.getMaxCaptureRate() / 2).coerceIn(8_000, 20_000)
            val created = Visualizer(0).apply {
                enabled = false
                captureSize = desiredSize
                scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                runCatching { measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS }
                setDataCaptureListener(captureListener, captureRate, true, false)
                enabled = true
            }
            val actualSize = created.captureSize
            sampleRateHz = (created.samplingRate / 1000).coerceIn(8_000, 192_000)
            if (captureBuffer.size != actualSize) {
                captureBuffer = ByteArray(actualSize)
            }
            lastInitFailureNs = 0L
            visualizer = created
            created
        } catch (t: Throwable) {
            Log.w(TAG, "System Visualizer unavailable on this device/session", t)
            lastInitFailureNs = nowNs
            releaseVisualizer()
            null
        }
    }

    private fun releaseVisualizer() {
        val current = visualizer ?: return
        visualizer = null
        runCatching {
            current.setDataCaptureListener(null, 0, false, false)
            if (current.enabled) current.enabled = false
            current.release()
        }
    }

    private fun registerPlaybackCallbackIfNeeded() {
        if (callbackRegistered) return
        val am = audioManager ?: return
        runCatching {
            am.registerAudioPlaybackCallback(playbackCallback, mainHandler)
            callbackRegistered = true
        }.onFailure { e ->
            Log.w(TAG, "Could not register AudioPlaybackCallback", e)
        }
    }

    private fun unregisterPlaybackCallback() {
        if (!callbackRegistered) return
        callbackRegistered = false
        runCatching {
            audioManager?.unregisterAudioPlaybackCallback(playbackCallback)
        }
    }

    companion object {
        private const val FALLBACK_POLL_INTERVAL_NS = 33_000_000L // ~30 Hz
        private const val CALLBACK_STALE_NS = 55_000_000L
        private const val AUDIO_STATE_CHECK_INTERVAL_NS = 350_000_000L
        private const val PROBE_WINDOW_NS = 2_000_000_000L
        private const val SIGNAL_HOLD_NS = 2_000_000_000L
        private const val SILENCE_DECAY_GRACE_NS = 250_000_000L
        private const val RETRY_COOLDOWN_NS = 2_500_000_000L
    }
}
