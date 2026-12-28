package com.alexandrsukh.soundlab.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.alexandrsukh.soundlab.data.BANDS_HZ
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow
import kotlin.math.tanh

/**
 * DSP-процессор для ExoPlayer (PCM 16-bit):
 *  10-полосный параметрический эквалайзер (биквадратные фильтры) + preamp
 *  + стерео-расширение (mid/side, параметр virtualizer пресета)
 *  + лаудность (post-gain, параметр loudness пресета) с мягким лимитером (soft clip).
 * Обрабатывает PCM до вывода — работает и через Bluetooth.
 */
@UnstableApi
class DspAudioProcessor : BaseAudioProcessor() {

    @Volatile private var gains: FloatArray = FloatArray(BANDS_HZ.size)
    @Volatile private var enabledInternal: Boolean = true
    @Volatile private var filterSets: Array<Array<Biquad>> = emptyArray()
    @Volatile private var preamp: Float = 1f
    @Volatile private var width: Float = 0f       // 0..1 — стерео-расширение
    @Volatile private var loudness: Float = 0f    // 0..1 — +0..+4 дБ
    @Volatile private var sampleRate: Int = 44100
    @Volatile private var channelCount: Int = 2

    fun setEnabled(on: Boolean) {
        enabledInternal = on
    }

    fun setWidth(w: Float) {
        width = w.coerceIn(0f, 1f)
    }

    fun setLoudness(l: Float) {
        loudness = l.coerceIn(0f, 1f)
    }

    fun setGains(newGains: FloatArray) {
        val fixed = FloatArray(BANDS_HZ.size) { i -> newGains.getOrElse(i) { 0f } }
        gains = fixed
        rebuild()
    }

    private fun rebuild() {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        val ch = channelCount.coerceIn(1, 8)
        val g = gains
        var peak = 0f
        for (v in g) if (v > peak) peak = v
        preamp = 10.0.pow(-(peak.coerceAtLeast(0f) + 0.5f) / 20.0).toFloat()
        val sets = Array(ch) {
            Array(BANDS_HZ.size) { i -> Biquad.peaking(BANDS_HZ[i], g[i], 1.4f, sr) }
        }
        filterSets = sets
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        rebuild()
        return inputAudioFormat
    }

    override fun onFlush() {
        filterSets.forEach { set -> set.forEach { it.reset() } }
    }

    override fun onReset() {
        filterSets.forEach { set -> set.forEach { it.reset() } }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return
        val out = replaceOutputBuffer(remaining)
        val order = ByteOrder.nativeOrder()
        inputBuffer.order(order)
        out.order(order)

        val sets = filterSets
        if (!enabledInternal || sets.isEmpty()) {
            // DSP выключен — прозрачный проброс
            out.put(inputBuffer)
            out.flip()
            return
        }

        val ch = channelCount.coerceIn(1, 8)
        val pre = preamp
        val w = width
        val postGain = 10.0.pow((loudness * 4.0) / 20.0).toFloat()

        if (ch == 2) {
            val fl = sets[0]
            val fr = sets.getOrElse(1) { sets[0] }
            val sideBoost = 1f + w * 0.8f
            while (inputBuffer.remaining() >= 4) {
                var l = inputBuffer.short.toFloat() / 32768f * pre
                var r = inputBuffer.short.toFloat() / 32768f * pre
                for (i in fl.indices) l = fl[i].process(l)
                for (i in fr.indices) r = fr[i].process(r)
                if (w > 0f) {
                    val mid = (l + r) * 0.5f
                    val side = (l - r) * 0.5f * sideBoost
                    l = mid + side
                    r = mid - side
                }
                l *= postGain
                r *= postGain
                out.putShort((softClip(l) * 32767f).toInt().toShort())
                out.putShort((softClip(r) * 32767f).toInt().toShort())
            }
        } else {
            var channel = 0
            while (inputBuffer.remaining() >= 2) {
                var x = inputBuffer.short.toFloat() / 32768f * pre
                val fs = sets[channel % sets.size]
                for (i in fs.indices) x = fs[i].process(x)
                x *= postGain
                out.putShort((softClip(x) * 32767f).toInt().toShort())
                channel++
                if (channel >= ch) channel = 0
            }
        }
        out.flip()
    }

    /** Мягкий лимитер: до 0.85 без изменений, выше — плавно упирается в 1.0 (tanh). */
    private fun softClip(x: Float): Float {
        val t = 0.85f
        val ax = if (x < 0f) -x else x
        if (ax <= t) return x
        val over = (ax - t) / (1f - t)
        val limited = t + (1f - t) * tanh(over.toDouble()).toFloat()
        return if (x < 0f) -limited else limited
    }
}
