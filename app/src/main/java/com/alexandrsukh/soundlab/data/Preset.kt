package com.alexandrsukh.soundlab.data

/** Частоты 10 полос эквалайзера (Гц). */
val BANDS_HZ = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
const val GAIN_MIN = -12f
const val GAIN_MAX = 12f

/**
 * Пресет звука.
 * gains — 10 полос (дБ, -12..+12) на частотах BANDS_HZ.
 * bassBoost / virtualizer / loudness — 0..1, используются системным EQ (а также как доп. параметры).
 */
data class Preset(
    val id: String,
    val name: String,
    val category: String,
    val gains: List<Float>,
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val loudness: Float = 0f,
    val description: String = "",
    val builtin: Boolean = true
) {
    fun gainArray(): FloatArray = FloatArray(BANDS_HZ.size) { gains.getOrElse(it) { 0f } }
}
