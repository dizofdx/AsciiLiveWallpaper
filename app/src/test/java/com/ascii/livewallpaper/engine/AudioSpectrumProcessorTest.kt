package com.ascii.livewallpaper.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

class AudioSpectrumProcessorTest {

    @Test
    fun `silence waveform and low FFT noise gate cleanly to zero`() {
        val processor = AudioSpectrumProcessor()
        val silentWave = ByteArray(256) { 128.toByte() }

        assertFalse(processor.ingestWaveform(silentWave, sampleRateHz = 48_000, sensitivity = 1.2f))
        assertFalse(processor.stepFrame(1f / 60f))
        assertEquals(0f, processor.bassEnergy, 0.0001f)
        assertEquals(0f, processor.overallEnergy, 0.0001f)

        val silentFft = ByteArray(256)
        assertFalse(processor.ingestFft(silentFft, sampleRateHz = 48_000, sensitivity = 1.2f))
        assertFalse(processor.stepFrame(1f / 60f))
    }

    @Test
    fun `waveform radix-2 FFT separates bass and treble frequencies with AGC`() {
        val processor = AudioSpectrumProcessor()
        val sr = 48_000
        val waveLow = sineWaveform(length = 256, freqHz = 180f, sampleRateHz = sr, amplitude = 24f)

        // -9600 mB (uninitialized HAL) must NOT block real audible waveform energy
        assertTrue(processor.ingestWaveform(waveLow, sr, sensitivity = 1.15f, rmsMillibels = -9600))
        assertTrue(processor.stepFrame(1f / 30f))

        val lowSnapshot = FloatArray(AudioSpectrumProcessor.BAND_COUNT)
        val peakSnapshot = FloatArray(AudioSpectrumProcessor.BAND_COUNT)
        processor.snapshotTo(lowSnapshot, peakSnapshot)

        val bassAvg = (0..5).map { lowSnapshot[it] }.average()
        val highAvg = (16..23).map { lowSnapshot[it] }.average()
        assertTrue("180 Hz tone should energize bass bands ($bassAvg vs $highAvg)", bassAvg > highAvg * 2.0)
        assertTrue(peakSnapshot[2] >= lowSnapshot[2])

        // Now feed high frequency 5000 Hz tone
        processor.resetImmediate()
        val waveHigh = sineWaveform(length = 256, freqHz = 5000f, sampleRateHz = sr, amplitude = 24f)
        assertTrue(processor.ingestWaveform(waveHigh, sr, sensitivity = 1.15f, rmsMillibels = -1800))
        assertTrue(processor.stepFrame(1f / 30f))

        val highSnapshot = FloatArray(AudioSpectrumProcessor.BAND_COUNT)
        processor.snapshotTo(highSnapshot)
        val highBandAvg = (14..21).map { highSnapshot[it] }.average()
        val lowBandAvg = (0..4).map { highSnapshot[it] }.average()
        assertTrue("5000 Hz tone should energize upper bands ($highBandAvg vs $lowBandAvg)", highBandAvg > lowBandAvg * 2.0)
    }

    @Test
    fun `valid quiet PeakRms below -62dB gates silence and clears smoothly`() {
        val processor = AudioSpectrumProcessor()
        val tinyNoiseWave = sineWaveform(length = 256, freqHz = 300f, sampleRateHz = 48_000, amplitude = 8f)

        // Valid quiet HAL dB (-7500 mB = -75 dB) should be gated out as background floor
        assertFalse(processor.ingestWaveform(tinyNoiseWave, 48_000, sensitivity = 1.5f, rmsMillibels = -7500))
        assertFalse(processor.stepFrame(1f / 60f))
    }

    @Test
    fun `low frequency FFT fallback drives bass bands and settles to zero`() {
        val processor = AudioSpectrumProcessor()
        val fft = ByteArray(256)
        fft[2] = 60
        fft[3] = 30

        assertTrue(processor.ingestFft(fft, sampleRateHz = 48_000, sensitivity = 1.15f))
        assertTrue(processor.stepFrame(1f / 30f))
        assertTrue(processor.bassEnergy > 0.25f)

        processor.clearTargets()
        repeat(180) {
            processor.stepFrame(1f / 60f)
        }
        assertFalse(processor.stepFrame(1f / 60f))
        assertEquals(0f, processor.bassEnergy, 0.0001f)
    }

    @Test
    fun `synthetic demo beat generates non-zero dynamic bands across spectrum`() {
        val processor = AudioSpectrumProcessor()
        processor.ingestDemoBeat(elapsedSec = 0.05f, sensitivity = 1.2f)
        assertTrue(processor.stepFrame(1f / 30f))
        assertTrue(processor.bassEnergy > 0.1f)
        assertTrue(processor.overallEnergy > 0.05f)

        processor.resetImmediate()
        assertEquals(0f, processor.overallEnergy, 0.0001f)
        assertFalse(processor.stepFrame(1f / 60f))
    }

    private fun sineWaveform(
        length: Int,
        freqHz: Float,
        sampleRateHz: Int,
        amplitude: Float,
    ): ByteArray = ByteArray(length) { i ->
        val sample = 128 + (amplitude * sin(2.0 * PI * freqHz * i / sampleRateHz)).roundToInt()
        sample.coerceIn(0, 255).toByte()
    }
}
