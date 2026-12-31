package org.printlab.printsearch.data

import kotlin.math.pow

/**
 * The main colour of PrintSearch 0.6.0: blue by default, one of six colours or a custom one, adapted so that it stays
 * visible on the page background. Port of `applyAccent` in the desktop interface (same thresholds, same steps).
 */
object Accent {
    /** The six colours offered by the desktop app; "" = the default blue. */
    val PRESETS = listOf("", "#7c4dff", "#0f8a5f", "#d9600a", "#d63c4a", "#c2338a")

    private const val DEFAULT_LIGHT = 0x2f6fed
    private const val DEFAULT_DARK = 0x6b9bff
    private val HEX = Regex("^#[0-9a-fA-F]{6}$")

    fun isHex(v: String?): Boolean = v != null && HEX.matches(v)

    private fun luminance(c: DoubleArray): Double {
        var sum = 0.0
        val weights = doubleArrayOf(.2126, .7152, .0722)
        for (i in 0..2) {
            val v = c[i] / 255
            sum += (if (v <= .03928) v / 12.92 else ((v + .055) / 1.055).pow(2.4)) * weights[i]
        }
        return sum
    }

    /** Returns (the colour to draw with, the colour of the text on it), both as 0xRRGGBB. */
    fun resolve(accent: String, dark: Boolean): Pair<Int, Int> {
        if (!isHex(accent)) return (if (dark) DEFAULT_DARK else DEFAULT_LIGHT) to 0xFFFFFF
        var c = doubleArrayOf(
            accent.substring(1, 3).toInt(16).toDouble(),
            accent.substring(3, 5).toInt(16).toDouble(),
            accent.substring(5, 7).toInt(16).toDouble(),
        )
        var i = 0
        while (i < 20 && (if (dark) luminance(c) < .16 else luminance(c) > .3)) {
            c = DoubleArray(3) { k -> if (dark) c[k] + (255 - c[k]) * .12 else c[k] * .88 }
            i++
        }
        val rgb = (0..2).fold(0) { acc, k -> (acc shl 8) or Math.round(c[k]).toInt().coerceIn(0, 255) }
        val on = if (1.05 / (luminance(c) + .05) >= 3) 0xFFFFFF else 0x000000
        return rgb to on
    }
}
