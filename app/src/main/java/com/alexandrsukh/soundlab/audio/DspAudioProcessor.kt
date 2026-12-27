package com.alexandrsukh.soundlab.audio

import androidx.media3.common.AudioFormat
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.alexandrsukh.soundlab.data.BANDS_HZ
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

/**
 * DSP-процессор для ExoPlayer: 10-полосный параметрический эквалайзер + preamp + лимитер.
 * Обрабатывает PCM до отправки на выход, поэтому работает и через Bluetooth (в отличие от системного AudioEffect).
 */
@UnstableApi
class DspAudioProcessor : BaseAudioProcessor() {

    @Volatile private var gains: FloatArray = FloatArray(BANDS_HZ.size)
    @Volatile private var enabledInternal: Boolean = true
    @Volatile private var filterSets: Array<Array<Biquad>> = emptyArray()
    @Volatile private var preamp: Float = 1f
    @Volatile private var sampleRate: Int = 44100
    @Volatile private var channelCount: Int = 2

    fun setEnabled(on: Boolean) {
        enabledInternal = on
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

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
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

        val ch = channelCount.coerceIn(1, 8)
        val sets = filterSets
        val gain = preamp
        val en = enabledInternal
        var channel = 0

        while (inputBuffer.remaining() >= 2) {
            var x = inputBuffer.short.toFloat() / 32768f
            if (en && sets.isNotEmpty()) {
                x *= gain
                val fs = sets[channel % sets.size]
                for (i in fs.indices) x = fs[i].process(x)
            }
            if (x > 1f) x = 1f else if (x < -1f) x = -1f
            out.putShort((x * 32767f).toInt().toShort())
            channel++
            if (channel >= ch) channel = 0
        }
        out.flip()
    }
}
