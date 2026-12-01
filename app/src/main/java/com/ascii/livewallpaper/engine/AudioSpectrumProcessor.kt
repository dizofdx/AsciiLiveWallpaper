package com.ascii.livewallpaper.engine

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation audio spectrum processor.
 *
 * Supports both raw unsigned 8-bit PCM waveforms (`Visualizer.getWaveForm`) via an in-place
 * Hann-windowed radix-2 float FFT and precomputed FFT byte arrays (`Visualizer.getFft`),
 * producing 24 logarithmically-spaced bands with adaptive gain control (AGC), fast-attack /
 * smooth-decay envelope smoothing, and gravitational peak-hold caps.
 */
class AudioSpectrumProcessor {

    private val stateLock = Any()

    val smoothedBands = FloatArray(BAND_COUNT)
    val peakBands = FloatArray(BAND_COUNT)

    @Volatile var bassEnergy: Float = 0f
        private set
    @Volatile var overallEnergy: Float = 0f
        private set

    private val targetBands = FloatArray(BAND_COUNT)
    private val rawBandBuffer = FloatArray(BAND_COUNT)
    private var targetBass: Float = 0f
    private var targetOverall: Float = 0f
    private var agcEnvelope: Float = AGC_FLOOR

    private var fftWorkSize: Int = 0
    private var fftReal = FloatArray(0)
    private var fftImag = FloatArray(0)
    private var hannWindow = FloatArray(0)

    private var cachedBinSize: Int = -1
    private var cachedSampleRateHz: Float = -1f
    private val binLowCache = FloatArray(BAND_COUNT)
    private val binHighCache = FloatArray(BAND_COUNT)

    /**
     * Converts Android `Visualizer` unsigned 8-bit PCM [waveformBytes] (`128` centered) into
     * 24 logarithmically-spaced spectrum targets using an in-place Hann-windowed float FFT.
     *
     * Returns true if audible signal energy above noise floor was detected.
     */
    fun ingestWaveform(
        waveformBytes: ByteArray,
        sampleRateHz: Int,
        sensitivity: Float,
        rmsMillibels: Int? = null,
    ): Boolean {
        val rawLen = waveformBytes.size
        val n = highestPowerOfTwo(rawLen)
        if (n < 32) {
            clearTargets()
            return false
        }

        // Only gate on PeakRms when HAL explicitly reports a valid non-default quiet dB level
        if (rmsMillibels != null && rmsMillibels > -9599 && rmsMillibels <= SILENCE_RMS_MB) {
            clearTargets()
            return false
        }

        val sr = sampleRateHz.coerceIn(8_000, 192_000).toFloat()

        synchronized(stateLock) {
            ensureFftWorkspace(n)
            if (n != cachedBinSize || sr != cachedSampleRateHz) {
                rebuildBandBins(n, sr)
            }

            // Compute DC mean and remove DC bias
            var sum = 0f
            for (i in 0 until n) {
                sum += ((waveformBytes[i].toInt() and 0xFF) - 128) / 128f
            }
            val mean = sum / n

            var sumSq = 0f
            for (i in 0 until n) {
                val sample = (((waveformBytes[i].toInt() and 0xFF) - 128) / 128f) - mean
                sumSq += sample * sample
                fftReal[i] = sample * hannWindow[i]
                fftImag[i] = 0f
            }

            val timeRms = sqrt(sumSq / n)
            if (timeRms < WAVE_SILENCE_RMS) {
                clearTargetsLocked()
                return false
            }

            // Scale gently when HAL provides valid dB RMS; keep 1.0 when PeakRms is uninitialized (-9600/0)
            val loudnessFactor = if (rmsMillibels != null && rmsMillibels in -9599..-1) {
                ((rmsMillibels - SILENCE_RMS_MB) / 3400f).coerceIn(0.45f, 1.0f)
            } else {
                1.0f
            }

            runRadix2Fft(fftReal, fftImag, n)

            val maxBin = (n / 2) - 1
            val invNorm = 1f / (n * 0.25f)
            var frameMax = 0f

            for (b in 0 until BAND_COUNT) {
                val lowF = binLowCache[b]
                val highF = binHighCache[b]
                val lowCeil = ceil(lowF).toInt().coerceIn(1, maxBin)
                val highFloor = floor(highF).toInt().coerceIn(1, maxBin)

                val mag = if (highFloor > lowCeil) {
                    var accSq = 0f
                    var count = 0
                    for (k in lowCeil..highFloor) {
                        val re = fftReal[k]
                        val im = fftImag[k]
                        accSq += re * re + im * im
                        count++
                    }
                    sqrt(accSq / max(count, 1)) * invNorm
                } else {
                    val midF = ((lowF + highF) * 0.5f).coerceIn(1f, maxBin.toFloat())
                    val k0 = floor(midF).toInt().coerceIn(1, maxBin)
                    val k1 = (k0 + 1).coerceAtMost(maxBin)
                    val frac = midF - k0
                    val m0 = sqrt(fftReal[k0] * fftReal[k0] + fftImag[k0] * fftImag[k0]) * invNorm
                    val m1 = sqrt(fftReal[k1] * fftReal[k1] + fftImag[k1] * fftImag[k1]) * invNorm
                    m0 + (m1 - m0) * frac
                }

                val tilt = 1.0f + 1.15f * (b.toFloat() / (BAND_COUNT - 1))
                val tilted = mag * tilt
                rawBandBuffer[b] = tilted
                if (tilted > frameMax) frameMax = tilted
            }

            applyAgcAndStoreTargetsLocked(frameMax, sensitivity, loudnessFactor)
            return true
        }
    }

    /**
     * Fallback parser for `Visualizer.getFft(...)` byte arrays without heap allocations.
     */
    fun ingestFft(
        fftBytes: ByteArray,
        sampleRateHz: Int,
        sensitivity: Float,
    ): Boolean {
        val n = fftBytes.size
        if (n < 8) {
            clearTargets()
            return false
        }

        val sr = sampleRateHz.coerceIn(8_000, 192_000).toFloat()

        synchronized(stateLock) {
            if (n != cachedBinSize || sr != cachedSampleRateHz) {
                rebuildBandBins(n, sr)
            }

            val maxBin = (n / 2) - 1
            var frameMax = 0f

            for (b in 0 until BAND_COUNT) {
                val lowF = binLowCache[b]
                val highF = binHighCache[b]
                val lowCeil = ceil(lowF).toInt().coerceIn(1, maxBin)
                val highFloor = floor(highF).toInt().coerceIn(1, maxBin)

                val rawMag = if (highFloor > lowCeil) {
                    var sumSq = 0f
                    var count = 0
                    for (k in lowCeil..highFloor) {
                        val re = fftBytes[2 * k].toInt()
                        val im = fftBytes[2 * k + 1].toInt()
                        sumSq += (re * re + im * im).toFloat()
                        count++
                    }
                    sqrt(sumSq / max(count, 1))
                } else {
                    val midF = ((lowF + highF) * 0.5f).coerceIn(1f, maxBin.toFloat())
                    val k0 = floor(midF).toInt().coerceIn(1, maxBin)
                    val k1 = (k0 + 1).coerceAtMost(maxBin)
                    val frac = midF - k0
                    val m0 = binMag(fftBytes, k0)
                    val m1 = binMag(fftBytes, k1)
                    m0 + (m1 - m0) * frac
                }

                val amplitude = if (rawMag < FFT_NOISE_FLOOR) {
                    0f
                } else {
                    val tilt = 1.0f + 1.05f * (b.toFloat() / (BAND_COUNT - 1))
                    val scaled = (rawMag - FFT_NOISE_FLOOR) * tilt
                    ln(1.0f + scaled * 0.45f) / LOG_NORM_DENOM
                }

                rawBandBuffer[b] = amplitude
                if (amplitude > frameMax) frameMax = amplitude
            }

            if (frameMax <= 0.001f) {
                clearTargetsLocked()
                return false
            }

            applyAgcAndStoreTargetsLocked(frameMax, sensitivity, loudnessFactor = 1.0f, agcMinFloor = 0.25f)
            return true
        }
    }

    /**
     * Generates a synthetic rhythmic beat pattern for in-app preview testing when muted.
     */
    fun ingestDemoBeat(elapsedSec: Float, sensitivity: Float) {
        val sens = sensitivity.coerceIn(0.3f, 2.5f)
        val beatPhase = (elapsedSec * 2.15f) % 1f
        val kick = exp(-beatPhase * 5.8f)
        val snarePhase = ((elapsedSec * 2.15f + 0.5f) % 1f)
        val snare = exp(-snarePhase * 8.5f) * 0.72f
        val hatPhase = (elapsedSec * 4.30f) % 1f
        val hihat = exp(-hatPhase * 12.0f) * 0.55f

        synchronized(stateLock) {
            var bassSum = 0f
            var overallSum = 0f
            for (b in 0 until BAND_COUNT) {
                val norm = b.toFloat() / (BAND_COUNT - 1)
                val bassPart = kick * exp(-norm * 4.2f)
                val midPart = snare * exp(-((norm - 0.45f) * 4.0f).let { it * it })
                val highPart = hihat * exp(-((norm - 0.82f) * 5.0f).let { it * it })
                val groove = 0.08f * (0.5f + 0.5f * sin(elapsedSec * 3.5f + b * 0.45f))
                val value = ((bassPart + midPart + highPart + groove) * sens * 0.85f).coerceIn(0f, 1f)
                targetBands[b] = value
                overallSum += value
                if (b < BASS_BAND_COUNT) {
                    bassSum += value
                }
            }
            targetBass = (bassSum / BASS_BAND_COUNT).coerceIn(0f, 1f)
            targetOverall = (overallSum / BAND_COUNT).coerceIn(0f, 1f)
        }
    }

    /** Marks targets as silent so bars smoothly decay down to zero. */
    fun clearTargets() {
        synchronized(stateLock) {
            clearTargetsLocked()
        }
    }

    /** Immediately zeroes all smoothed bands and peaks. */
    fun resetImmediate() {
        synchronized(stateLock) {
            clearTargetsLocked()
            agcEnvelope = AGC_FLOOR
            for (i in 0 until BAND_COUNT) {
                smoothedBands[i] = 0f
                peakBands[i] = 0f
            }
            bassEnergy = 0f
            overallEnergy = 0f
        }
    }

    /**
     * Advances attack/decay smoothing and peak-hold caps by [dtSec].
     * Returns true if any band still has visible energy (false means settled at zero).
     */
    fun stepFrame(dtSec: Float): Boolean {
        val dt = dtSec.coerceIn(0.001f, 0.1f)
        val attackAlpha = 1f - exp(-dt * 28f)
        val decayAlpha = 1f - exp(-dt * 9.5f)
        val peakDrop = 0.44f * dt

        synchronized(stateLock) {
            var maxVal = 0f
            for (i in 0 until BAND_COUNT) {
                val target = targetBands[i]
                val current = smoothedBands[i]
                val alpha = if (target > current) attackAlpha else decayAlpha
                val next = (current + (target - current) * alpha).let {
                    if (it < SETTLE_EPSILON && target == 0f) 0f else it
                }
                smoothedBands[i] = next

                val nextPeak = if (next >= peakBands[i]) {
                    next
                } else {
                    max(next, peakBands[i] - peakDrop).let {
                        if (it < SETTLE_EPSILON && target == 0f) 0f else it
                    }
                }
                peakBands[i] = nextPeak

                if (next > maxVal) maxVal = next
                if (nextPeak > maxVal) maxVal = nextPeak
            }

            val bassAlpha = if (targetBass > bassEnergy) attackAlpha else 1f - exp(-dt * 11f)
            bassEnergy = (bassEnergy + (targetBass - bassEnergy) * bassAlpha).let {
                if (it < SETTLE_EPSILON && targetBass == 0f) 0f else it
            }

            val energyAlpha = if (targetOverall > overallEnergy) attackAlpha else decayAlpha
            overallEnergy = (overallEnergy + (targetOverall - overallEnergy) * energyAlpha).let {
                if (it < SETTLE_EPSILON && targetOverall == 0f) 0f else it
            }

            return maxVal >= SETTLE_EPSILON || bassEnergy >= SETTLE_EPSILON || overallEnergy >= SETTLE_EPSILON
        }
    }

    /** Thread-safe zero-allocation copy of smoothed bands & peaks for GL uniform upload or UI preview. */
    fun snapshotTo(bandsOut: FloatArray, peaksOut: FloatArray? = null) {
        synchronized(stateLock) {
            val count = min(BAND_COUNT, bandsOut.size)
            System.arraycopy(smoothedBands, 0, bandsOut, 0, count)
            if (peaksOut != null) {
                val pCount = min(BAND_COUNT, peaksOut.size)
                System.arraycopy(peakBands, 0, peaksOut, 0, pCount)
            }
        }
    }

    private fun clearTargetsLocked() {
        for (i in 0 until BAND_COUNT) {
            targetBands[i] = 0f
        }
        targetBass = 0f
        targetOverall = 0f
    }

    private fun applyAgcAndStoreTargetsLocked(
        frameMax: Float,
        sensitivity: Float,
        loudnessFactor: Float,
        agcMinFloor: Float = AGC_FLOOR,
    ) {
        agcEnvelope = if (frameMax > agcEnvelope) {
            agcEnvelope + (frameMax - agcEnvelope) * 0.35f
        } else {
            max(agcMinFloor, agcEnvelope + (frameMax - agcEnvelope) * 0.012f)
        }
        val normRef = max(agcEnvelope, agcMinFloor)
        val sens = sensitivity.coerceIn(0.3f, 2.5f) * loudnessFactor

        var bassSum = 0f
        var overallSum = 0f
        for (b in 0 until BAND_COUNT) {
            val normalized = (rawBandBuffer[b] / normRef).coerceIn(0f, 1.35f)
            val shaped = (normalized.pow(0.74f) * sens * 0.88f).coerceIn(0f, 1f)
            targetBands[b] = shaped
            overallSum += shaped
            if (b < BASS_BAND_COUNT) {
                bassSum += shaped
            }
        }
        targetBass = (bassSum / BASS_BAND_COUNT).coerceIn(0f, 1f)
        targetOverall = (overallSum / BAND_COUNT).coerceIn(0f, 1f)
    }

    private fun ensureFftWorkspace(n: Int) {
        if (fftWorkSize == n) return
        fftWorkSize = n
        fftReal = FloatArray(n)
        fftImag = FloatArray(n)
        hannWindow = FloatArray(n) { i ->
            (0.5 * (1.0 - cos((2.0 * PI * i) / (n - 1)))).toFloat()
        }
    }

    private fun runRadix2Fft(real: FloatArray, imag: FloatArray, n: Int) {
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tmpR = real[i]
                real[i] = real[j]
                real[j] = tmpR
                val tmpI = imag[i]
                imag[i] = imag[j]
                imag[j] = tmpI
            }
        }

        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angleStep = (-2.0 * PI / len).toFloat()
            val wLenCos = cos(angleStep)
            val wLenSin = sin(angleStep)
            var start = 0
            while (start < n) {
                var wCos = 1f
                var wSin = 0f
                for (k in 0 until halfLen) {
                    val evenIdx = start + k
                    val oddIdx = evenIdx + halfLen
                    val oR = real[oddIdx]
                    val oI = imag[oddIdx]
                    val tR = wCos * oR - wSin * oI
                    val tI = wCos * oI + wSin * oR
                    val eR = real[evenIdx]
                    val eI = imag[evenIdx]
                    real[evenIdx] = eR + tR
                    imag[evenIdx] = eI + tI
                    real[oddIdx] = eR - tR
                    imag[oddIdx] = eI - tI
                    val nextCos = wCos * wLenCos - wSin * wLenSin
                    wSin = wCos * wLenSin + wSin * wLenCos
                    wCos = nextCos
                }
                start += len
            }
            len = len shl 1
        }
    }

    private fun rebuildBandBins(fftSize: Int, sampleRateHz: Float) {
        cachedBinSize = fftSize
        cachedSampleRateHz = sampleRateHz
        val maxBin = ((fftSize / 2) - 1).coerceAtLeast(1).toFloat()
        val minFreq = 55f
        val maxFreq = min(14_000f, sampleRateHz * 0.42f).coerceAtLeast(minFreq * 2f)
        val ratio = maxFreq / minFreq

        for (b in 0 until BAND_COUNT) {
            val f0 = minFreq * ratio.pow(b.toFloat() / BAND_COUNT)
            val f1 = minFreq * ratio.pow((b + 1).toFloat() / BAND_COUNT)
            val low = (f0 * fftSize / sampleRateHz).coerceIn(1f, maxBin)
            val high = (f1 * fftSize / sampleRateHz).coerceIn(low, maxBin)
            binLowCache[b] = low
            binHighCache[b] = high
        }
    }

    private fun binMag(fftBytes: ByteArray, bin: Int): Float {
        val re = fftBytes[2 * bin].toInt()
        val im = fftBytes[2 * bin + 1].toInt()
        return sqrt((re * re + im * im).toFloat())
    }

    private fun highestPowerOfTwo(value: Int): Int {
        var p = 1
        while ((p shl 1) <= value) {
            p = p shl 1
        }
        return p
    }

    companion object {
        const val BAND_COUNT = 24
        private const val BASS_BAND_COUNT = 5
        private const val WAVE_SILENCE_RMS = 0.008f
        private const val SILENCE_RMS_MB = -6200
        private const val AGC_FLOOR = 0.08f
        private const val FFT_NOISE_FLOOR = 0.45f
        private const val SETTLE_EPSILON = 0.002f
        private val LOG_NORM_DENOM = ln(1.0f + 16.0f)
    }
}
