package com.alexandrsukh.soundlab.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.alexandrsukh.soundlab.data.BANDS_HZ
import kotlin.math.ln

/**
 * Системный эквалайзер Android (AudioEffect на глобальной сессии 0).
 * Действует на звук всех приложений для динамика телефона и проводного выхода.
 * Bluetooth-выход (A2DP) идёт мимо эффектов — для BT используется плеер с DSP.
 */
class SystemEqualizer(@Suppress("UNUSED_PARAMETER") context: Context) {

    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var virt: Virtualizer? = null
    private var loud: LoudnessEnhancer? = null
    private var dyn: DynamicsProcessing? = null
    private var lastEnabled = true

    var initError: String? = null
        private set
    var available: Boolean = false
        private set

    init {
        try {
            eq = Equalizer(0, 0)
            available = true
            try { bass = BassBoost(0, 0) } catch (_: Throwable) {}
            try { virt = Virtualizer(0, 0) } catch (_: Throwable) {}
            try { loud = LoudnessEnhancer(0) } catch (_: Throwable) {}
        } catch (t: Throwable) {
            initError = t.message ?: t.javaClass.simpleName
            available = false
        }
    }

    /** Частоты полос аппаратного эквалайзера (Гц) — для отладки/инфо. */
    fun deviceBandFrequencies(): List<Float> {
        val e = eq ?: return emptyList()
        return try {
            (0 until e.numberOfBands.toInt()).map { e.getCenterFreq(it.toShort()) / 1000f }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /** Диапазон усиления аппаратного эквалайзера (дБ). */
    fun deviceBandRangeDb(): Pair<Float, Float> {
        val e = eq ?: return -15f to 15f
        return try {
            val r = e.bandLevelRange
            (r[0] / 100f) to (r[1] / 100f)
        } catch (_: Throwable) {
            -15f to 15f
        }
    }

    fun apply(gains: List<Float>, bassStrength: Float, virtStrength: Float, loudness: Float, enabled: Boolean) {
        val e = eq ?: return
        lastEnabled = enabled
        try { dyn?.setEnabled(enabled) } catch (_: Throwable) {}
        try {
            val range = e.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val numBands = e.numberOfBands.toInt()
            for (i in 0 until numBands) {
                val freqHz = e.getCenterFreq(i.toShort()) / 1000f
                val gainDb = interpolateGain(gains, freqHz)
                val mb = (gainDb * 100f).toInt().coerceIn(minMb, maxMb)
                e.setBandLevel(i.toShort(), mb.toShort())
            }
            e.setEnabled(enabled)
        } catch (t: Throwable) {
            initError = t.message ?: t.javaClass.simpleName
        }
        try {
            bass?.let { b ->
                if (b.strengthSupported) {
                    b.setStrength((bassStrength.coerceIn(0f, 1f) * 1000f).toInt().toShort())
                }
                b.setEnabled(enabled && bassStrength > 0.01f)
            }
        } catch (_: Throwable) {}
        try {
            virt?.let { v ->
                if (v.strengthSupported) {
                    v.setStrength((virtStrength.coerceIn(0f, 1f) * 1000f).toInt().toShort())
                }
                v.setEnabled(enabled && virtStrength > 0.01f)
            }
        } catch (_: Throwable) {}
        try {
            loud?.let { l ->
                l.setTargetGain((loudness.coerceIn(0f, 1f) * 1000f).toInt())
                l.setEnabled(enabled && loudness > 0.01f)
            }
        } catch (_: Throwable) {}
    }

    private var dpLimiterWanted = false
    private var dpCompressorWanted = false

    /** Экспериментально: системный лимитер DynamicsProcessing (сессия 0). */
    fun setDynamicLimiter(on: Boolean) {
        dpLimiterWanted = on
        rebuildDynamics()
    }

    /** Экспериментально: 3-полосный компрессор DynamicsProcessing (ночной режим) на сессии 0. */
    fun setDynamicCompressor(on: Boolean) {
        dpCompressorWanted = on
        rebuildDynamics()
    }

    private fun rebuildDynamics() {
        val limiter = dpLimiterWanted
        val comp = dpCompressorWanted
        if (!limiter && !comp) {
            try { dyn?.release() } catch (_: Throwable) {}
            dyn = null
            return
        }
        try {
            val builder = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_TIME_RESOLUTION,
                2,
                false, 0,                       // preEq
                comp, if (comp) 3 else 0,       // multiband compressor (3 полосы)
                false, 0,                       // postEq
                limiter                         // limiter in use
            )
            if (limiter) {
                builder.setLimiterAllChannelsTo(
                    DynamicsProcessing.Limiter(true, true, 0, 1f, 50f, 10f, 0f, 0f)
                )
            }
            if (comp) {
                val mbc = DynamicsProcessing.Mbc(true, true, 3)
                // MbcBand(enabled, cutoffHz, attackMs, releaseMs, ratio, thresholdDb, kneeDb, gateDb, expanderRatio, preGainDb, postGainDb)
                mbc.setBand(0, DynamicsProcessing.MbcBand(true, 200f, 10f, 150f, 3f, -24f, 6f, -60f, 2f, 0f, 0f))
                mbc.setBand(1, DynamicsProcessing.MbcBand(true, 2000f, 10f, 150f, 3f, -24f, 6f, -60f, 2f, 0f, 0f))
                mbc.setBand(2, DynamicsProcessing.MbcBand(true, 20000f, 10f, 150f, 3f, -24f, 6f, -60f, 2f, 0f, 0f))
                builder.setMbcAllChannelsTo(mbc)
            }
            val config = builder.build()
            try { dyn?.release() } catch (_: Throwable) {}
            dyn = DynamicsProcessing(0, 0, config)
            dyn?.setEnabled(lastEnabled)
        } catch (_: Throwable) {
            dyn = null
        }
    }

    val dynamicLimiterActive: Boolean get() = dyn != null

    fun release() {
        try { dyn?.release() } catch (_: Throwable) {}
        dyn = null
        try { eq?.release() } catch (_: Throwable) {}
        try { bass?.release() } catch (_: Throwable) {}
        try { virt?.release() } catch (_: Throwable) {}
        try { loud?.release() } catch (_: Throwable) {}
    }

    /** Линейная интерполяция кривой пресета (10 полос) в логарифмической шкале частот. */
    private fun interpolateGain(gains: List<Float>, freqHz: Float): Float {
        if (gains.isEmpty()) return 0f
        val bands = BANDS_HZ
        if (freqHz <= bands.first()) return gains.first()
        if (freqHz >= bands.last()) return gains.last()
        for (i in 0 until bands.size - 1) {
            if (freqHz >= bands[i] && freqHz <= bands[i + 1]) {
                val t = ln(freqHz / bands[i]) / ln(bands[i + 1] / bands[i])
                return gains[i] + t * (gains[i + 1] - gains[i])
            }
        }
        return 0f
    }
}
