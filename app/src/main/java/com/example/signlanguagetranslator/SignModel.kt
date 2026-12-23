package com.example.signlanguagetranslator

import android.content.Context
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.sqrt

data class Prediction(val word: String, val confidence: Float)

class SignModel(context: Context) {

    private val words: List<String>
    private val w1: Array<FloatArray>
    private val b1: FloatArray
    private val w2: Array<FloatArray>
    private val b2: FloatArray

    init {
        val text = context.assets.open("sign_model.json").bufferedReader().use { it.readText() }
        val json = JSONObject(text)

        val labels = json.getJSONArray("labels")
        words = List(labels.length()) { labels.getJSONObject(it).getString("word") }
        w1 = matrix(json.getJSONArray("w1"))
        b1 = vector(json.getJSONArray("b1"))
        w2 = matrix(json.getJSONArray("w2"))
        b2 = vector(json.getJSONArray("b2"))
    }

    private fun vector(a: JSONArray) = FloatArray(a.length()) { a.getDouble(it).toFloat() }

    private fun matrix(a: JSONArray) = Array(a.length()) { vector(a.getJSONArray(it)) }

    // Python'daki normalize() ile birebir aynı: x,y piksel; bilek orijin; bilek-orta parmak tabanı = 1
    private fun normalize(lm: List<NormalizedLandmark>, w: Float, h: Float): FloatArray {
        val xs = FloatArray(21) { lm[it].x() * w }
        val ys = FloatArray(21) { lm[it].y() * h }
        val ox = xs[0]
        val oy = ys[0]
        var scale = sqrt((xs[9] - ox) * (xs[9] - ox) + (ys[9] - oy) * (ys[9] - oy))
        if (scale < 1e-6f) scale = 1f
        val out = FloatArray(42)
        for (i in 0 until 21) {
            out[i * 2] = (xs[i] - ox) / scale
            out[i * 2 + 1] = (ys[i] - oy) / scale
        }
        return out
    }

    fun predict(lm: List<NormalizedLandmark>, w: Float, h: Float): Prediction {
        val x = normalize(lm, w, h)

        val hidden = FloatArray(b1.size)
        for (j in hidden.indices) {
            var s = b1[j]
            for (i in x.indices) s += x[i] * w1[i][j]
            hidden[j] = if (s > 0f) s else 0f
        }

        val logits = FloatArray(b2.size)
        for (k in logits.indices) {
            var s = b2[k]
            for (j in hidden.indices) s += hidden[j] * w2[j][k]
            logits[k] = s
        }

        val max = logits.max()
        val exps = FloatArray(logits.size) { exp(logits[it] - max) }
        val sum = exps.sum()
        var best = 0
        for (k in exps.indices) if (exps[k] > exps[best]) best = k
        return Prediction(words[best], exps[best] / sum)
    }
}