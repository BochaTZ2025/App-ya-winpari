package com.example.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained synthesized PCM sound effects engine for Aviator and all WinPari Casino games.
 * Requires no external audio assets and respects the user's persistent sound toggle.
 */
object CasinoSoundEngine {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val enabled = AtomicBoolean(true)
    private val lastClimbTickAtMs = AtomicLong(0L)

    fun setEnabled(isEnabled: Boolean) {
        enabled.set(isEnabled)
    }

    fun isEnabled(): Boolean = enabled.get()

    fun playTap() {
        if (!enabled.get()) return
        playAsync {
            renderToneSweep(
                startHz = 920.0,
                endHz = 620.0,
                durationMs = 36,
                volume = 0.25,
                harmonicMix = 0.15
            )
        }
    }

    fun playChipPlace() {
        if (!enabled.get()) return
        playAsync {
            val a = renderToneSweep(2150.0, 1850.0, durationMs = 42, volume = 0.26, harmonicMix = 0.35)
            val b = renderToneSweep(3150.0, 2700.0, durationMs = 30, volume = 0.18, harmonicMix = 0.1)
            mixBuffers(a, b)
        }
    }

    fun playCardDeal() {
        if (!enabled.get()) return
        playAsync {
            val snap = renderNoiseBurst(durationMs = 48, volume = 0.32, bright = true)
            val body = renderToneSweep(260.0, 130.0, durationMs = 45, volume = 0.22, harmonicMix = 0.1)
            mixBuffers(snap, body)
        }
    }

    fun playTakeoff() {
        if (!enabled.get()) return
        playAsync {
            val sweep = renderToneSweep(155.0, 560.0, durationMs = 260, volume = 0.34, harmonicMix = 0.3)
            val whoosh = renderNoiseBurst(durationMs = 220, volume = 0.14, bright = false)
            mixBuffers(sweep, whoosh)
        }
    }

    fun playClimbTick(multiplier: Double) {
        if (!enabled.get()) return
        val now = System.currentTimeMillis()
        val intervalMs = when {
            multiplier >= 10.0 -> 210L
            multiplier >= 4.0 -> 270L
            multiplier >= 2.0 -> 340L
            else -> 420L
        }
        val prev = lastClimbTickAtMs.get()
        if (now - prev < intervalMs) return
        if (!lastClimbTickAtMs.compareAndSet(prev, now)) return

        val pitchBoost = ln(multiplier.coerceAtLeast(1.0)) * 185.0
        val baseHz = (280.0 + pitchBoost).coerceIn(280.0, 1180.0)
        playAsync {
            renderToneSweep(
                startHz = baseHz,
                endHz = baseHz * 1.12,
                durationMs = 68,
                volume = 0.20,
                harmonicMix = 0.22
            )
        }
    }

    fun playCashoutWin() {
        if (!enabled.get()) return
        playAsync {
            val notes = listOf(523.25, 659.25, 783.99, 1046.50) // C5 E5 G5 C6
            renderArpeggio(notes, noteMs = 72, gapMs = 8, volume = 0.34)
        }
    }

    fun playCrashFlewAway() {
        if (!enabled.get()) return
        playAsync {
            val drop = renderToneSweep(340.0, 68.0, durationMs = 310, volume = 0.38, harmonicMix = 0.45)
            val rumble = renderNoiseBurst(durationMs = 240, volume = 0.18, bright = false)
            mixBuffers(drop, rumble)
        }
    }

    fun playWheelTick() {
        if (!enabled.get()) return
        playAsync {
            renderToneSweep(1350.0, 740.0, durationMs = 24, volume = 0.24, harmonicMix = 0.25)
        }
    }

    fun playReelSpinTick() {
        if (!enabled.get()) return
        playAsync {
            renderToneSweep(740.0, 510.0, durationMs = 22, volume = 0.18, harmonicMix = 0.2)
        }
    }

    fun playReelLock(columnIndex: Int) {
        if (!enabled.get()) return
        val hz = 240.0 + columnIndex * 65.0
        playAsync {
            renderToneSweep(hz, hz * 0.72, durationMs = 58, volume = 0.30, harmonicMix = 0.28)
        }
    }

    fun playJackpotWin() {
        if (!enabled.get()) return
        playAsync {
            val fanfare = listOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
            renderArpeggio(fanfare, noteMs = 82, gapMs = 10, volume = 0.38)
        }
    }

    fun playLoss() {
        if (!enabled.get()) return
        playAsync {
            renderArpeggio(listOf(246.94, 185.00), noteMs = 110, gapMs = 18, volume = 0.24)
        }
    }

    private fun playAsync(builder: () -> ShortArray) {
        scope.launch {
            if (!enabled.get()) return@launch
            runCatching {
                val pcm = builder()
                writePcm(pcm)
            }
        }
    }

    private fun writePcm(pcm: ShortArray) {
        if (pcm.isEmpty() || !enabled.get()) return
        val byteLen = pcm.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(byteLen)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf.coerceAtLeast(byteLen))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val waitMs = ((pcm.size.toDouble() / SAMPLE_RATE) * 1000.0).toLong() + 45L
            Thread.sleep(waitMs)
        } finally {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            }
        }
    }

    private fun renderToneSweep(
        startHz: Double,
        endHz: Double,
        durationMs: Int,
        volume: Double,
        harmonicMix: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        var phase2 = 0.0
        val attackSamples = (count * 0.08).toInt().coerceAtLeast(1)

        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            phase2 += 2.0 * PI * (freq * 2.0) / SAMPLE_RATE

            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay = exp(-3.2 * t)
            val env = attack * decay

            val sample = (sin(phase) + harmonicMix * sin(phase2)) / (1.0 + harmonicMix)
            val scaled = (sample * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }

    private fun renderNoiseBurst(
        durationMs: Int,
        volume: Double,
        bright: Boolean
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs / 1000.0).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var prev = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val white = Random.nextDouble(-1.0, 1.0)
            val filtered = if (bright) {
                (white - prev * 0.65).coerceIn(-1.0, 1.0)
            } else {
                (prev * 0.78 + white * 0.22).coerceIn(-1.0, 1.0)
            }
            prev = white
            val env = exp(-4.5 * t)
            val scaled = (filtered * env * volume * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = scaled.toShort()
        }
        return out
    }

    private fun renderArpeggio(
        freqs: List<Double>,
        noteMs: Int,
        gapMs: Int,
        volume: Double
    ): ShortArray {
        val noteSamples = (SAMPLE_RATE * noteMs / 1000.0).toInt().coerceAtLeast(1)
        val gapSamples = (SAMPLE_RATE * gapMs / 1000.0).toInt().coerceAtLeast(0)
        val step = noteSamples + gapSamples
        val total = freqs.size * step + (SAMPLE_RATE * 120 / 1000.0).toInt()
        val acc = DoubleArray(total)

        freqs.forEachIndexed { idx, hz ->
            val offset = idx * step
            val tailLen = noteSamples + (SAMPLE_RATE * 90 / 1000.0).toInt()
            var phase = 0.0
            var phase2 = 0.0
            for (j in 0 until tailLen) {
                val pos = offset + j
                if (pos >= total) break
                val t = j.toDouble() / tailLen
                phase += 2.0 * PI * hz / SAMPLE_RATE
                phase2 += 2.0 * PI * (hz * 1.5) / SAMPLE_RATE
                val attack = if (j < 120) j / 120.0 else 1.0
                val decay = exp(-4.2 * t)
                val s = (sin(phase) * 0.8 + sin(phase2) * 0.2) * attack * decay * volume
                acc[pos] += s
            }
        }

        return ShortArray(total) { i ->
            (acc[i].coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun mixBuffers(a: ShortArray, b: ShortArray): ShortArray {
        val len = maxOf(a.size, b.size)
        return ShortArray(len) { idx ->
            val sa = if (idx < a.size) a[idx].toInt() else 0
            val sb = if (idx < b.size) b[idx].toInt() else 0
            (sa + sb).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
