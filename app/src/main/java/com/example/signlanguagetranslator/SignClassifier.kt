package com.example.signlanguagetranslator

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import kotlin.math.sqrt

data class FingerState(
    val thumb: Boolean,
    val index: Boolean,
    val middle: Boolean,
    val ring: Boolean,
    val pinky: Boolean
) {
    fun describe(): String =
        "Başparmak:${b(thumb)}  İşaret:${b(index)}  Orta:${b(middle)}  Yüzük:${b(ring)}  Serçe:${b(pinky)}"

    private fun b(v: Boolean) = if (v) "açık" else "kapalı"
}

object SignClassifier {

    private const val THUMB_RATIO = 0.6f

    fun fingerStates(lm: List<NormalizedLandmark>, w: Float, h: Float): FingerState {
        fun dist(a: Int, b: Int): Float {
            val dx = (lm[a].x() - lm[b].x()) * w
            val dy = (lm[a].y() - lm[b].y()) * h
            return sqrt(dx * dx + dy * dy)
        }

        val index = dist(8, 0) > dist(6, 0)
        val middle = dist(12, 0) > dist(10, 0)
        val ring = dist(16, 0) > dist(14, 0)
        val pinky = dist(20, 0) > dist(18, 0)

        val handSize = dist(0, 5)
        val thumb = dist(4, 5) > THUMB_RATIO * handSize

        return FingerState(thumb, index, middle, ring, pinky)
    }

    fun classify(s: FingerState): String? = when {
        s.thumb && s.index && s.middle && s.ring && s.pinky -> "Merhaba"
        !s.thumb && !s.index && !s.middle && !s.ring && !s.pinky -> "Evet"
        !s.thumb && s.index && !s.middle && !s.ring && !s.pinky -> "Ben"
        !s.thumb && s.index && s.middle && !s.ring && !s.pinky -> "Hayır"
        s.thumb && !s.index && !s.middle && !s.ring && !s.pinky -> "Tamam"
        s.thumb && s.index && !s.middle && !s.ring && s.pinky -> "Seni seviyorum"
        else -> null
    }
}