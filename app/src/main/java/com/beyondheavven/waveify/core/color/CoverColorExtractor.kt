package com.beyondheavven.waveify.core.color

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Two accent colours taken from a cover, as ARGB ints, already tuned for a dark glass UI. */
data class CoverTint(val primary: Int, val secondary: Int) {
    companion object {
        /** Used when there is no cover: cool violet and cyan, not the old red. */
        val Default = CoverTint(primary = 0xFF8B7CFF.toInt(), secondary = 0xFF4FC8FF.toInt())
    }
}

/**
 * Picks the two most characteristic colours of a cover. Pure Kotlin on ARGB pixels, so the
 * same code runs on Android and iOS; the platform only has to decode a small bitmap.
 */
object CoverColorExtractor {

    private const val MIN_HUE_DISTANCE = 35f

    fun extract(pixels: IntArray): CoverTint {
        if (pixels.isEmpty()) return CoverTint.Default

        // Histogram over 12 hue sectors x 3 saturation/lightness classes, weighted by colourfulness.
        val bucketCount = 36
        val weights = FloatArray(bucketCount)
        val sumH = FloatArray(bucketCount)
        val sumS = FloatArray(bucketCount)
        val sumL = FloatArray(bucketCount)
        val hsl = FloatArray(3)

        for (argb in pixels) {
            if ((argb ushr 24) < 128) continue
            toHsl(argb, hsl)
            val (h, s, l) = Triple(hsl[0], hsl[1], hsl[2])
            if (l < 0.08f || l > 0.95f || s < 0.12f) continue
            val sector = ((h / 30f).toInt()).coerceIn(0, 11)
            val tone = when {
                l < 0.35f -> 0
                l < 0.65f -> 1
                else -> 2
            }
            val bucket = sector * 3 + tone
            val weight = s * (1f - abs(l - 0.5f))
            weights[bucket] += weight
            sumH[bucket] += h * weight
            sumS[bucket] += s * weight
            sumL[bucket] += l * weight
        }

        val order = weights.indices.filter { weights[it] > 0f }.sortedByDescending { weights[it] }
        if (order.isEmpty()) return CoverTint.Default

        fun average(bucket: Int) = floatArrayOf(
            sumH[bucket] / weights[bucket],
            sumS[bucket] / weights[bucket],
            sumL[bucket] / weights[bucket],
        )

        val first = average(order[0])
        val second = order.drop(1)
            .map { average(it) }
            .firstOrNull { hueDistance(it[0], first[0]) >= MIN_HUE_DISTANCE }
            ?: floatArrayOf((first[0] + 40f) % 360f, first[1], first[2])

        return CoverTint(primary = tune(first), secondary = tune(second))
    }

    /** Bright and saturated enough to glow on a dark background, never washed out. */
    private fun tune(hsl: FloatArray): Int {
        val s = hsl[1].coerceIn(0.55f, 0.95f)
        val l = hsl[2].coerceIn(0.55f, 0.70f)
        return fromHsl(hsl[0], s, l)
    }

    private fun hueDistance(a: Float, b: Float): Float {
        val d = abs(a - b) % 360f
        return min(d, 360f - d)
    }

    internal fun toHsl(argb: Int, out: FloatArray) {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) / 2f
        val d = maxC - minC
        var h = 0f
        var s = 0f
        if (d > 1e-6f) {
            s = d / (1f - abs(2f * l - 1f))
            h = when (maxC) {
                r -> 60f * (((g - b) / d) % 6f)
                g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }
            if (h < 0f) h += 360f
        }
        out[0] = h
        out[1] = s.coerceIn(0f, 1f)
        out[2] = l
    }

    internal fun fromHsl(h: Float, s: Float, l: Float): Int {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when ((h / 60f).toInt() % 6) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        fun channel(v: Float) = ((v + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    }
}
