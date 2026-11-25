package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.sin

/**
 * How the candle flames breathe: a brightness multiplier around 1 that wavers smoothly and never
 * repeats in a way the eye catches. Pure maths; `Flames.kt` applies it.
 */
object Flicker {
    /** How far the brightness strays from 1, at most (0.18: between 82% and 118%). */
    const val AMPLITUDE = 0.18f

    // Three sines at frequencies that are not multiples of each other, so the sum does not settle into a pattern.
    private val HERTZ = floatArrayOf(2.1f, 3.7f, 6.3f)
    private val WEIGHT = floatArrayOf(0.55f, 0.30f, 0.15f)
    private val PHASE = floatArrayOf(0.0f, 1.9f, 4.1f)

    /** The brightness multiplier at [seconds] since the flames were lit. Always within 1 ± [AMPLITUDE]. */
    fun intensity(seconds: Float): Float {
        var wave = 0f
        for (i in HERTZ.indices) wave += WEIGHT[i] * sin(2.0 * PI * HERTZ[i] * seconds + PHASE[i]).toFloat()
        return 1f + AMPLITUDE * wave
    }
}
