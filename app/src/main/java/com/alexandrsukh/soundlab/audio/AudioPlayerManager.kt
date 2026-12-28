package com.alexandrsukh.soundlab.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Плеер с DSP-цепочкой: PCM -> DspAudioProcessor (эквалайзер) -> AudioTrack -> любое устройство (включая Bluetooth).
 */
@UnstableApi
class AudioPlayerManager(context: Context) {

    private val appContext = context.applicationContext
    private val dsp = DspAudioProcessor()
    val player: ExoPlayer

    init {
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessorChain(DefaultAudioSink.DefaultAudioProcessorChain(dsp))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
        player = ExoPlayer.Builder(appContext, renderersFactory).build()
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
    }

    fun setGains(gains: FloatArray) = dsp.setGains(gains)

    fun setDspEnabled(on: Boolean) = dsp.setEnabled(on)

    fun setEffects(width: Float, loudness: Float) {
        dsp.setWidth(width)
        dsp.setLoudness(loudness)
    }

    fun release() {
        try { player.release() } catch (_: Throwable) {}
    }
}
