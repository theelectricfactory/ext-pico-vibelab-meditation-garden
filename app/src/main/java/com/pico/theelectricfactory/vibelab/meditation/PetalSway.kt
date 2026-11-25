package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.sin

/**
 * How the petals that stay on their flowers sway: a slow, small tilt about the point where the petal
 * meets the flower, each petal on its own beat so they never move as a block. Pure maths, with no SDK
 * dependency; `PetalSway.kt` in `content/` applies it.
 */
object PetalSway {
    /** The biggest tilt, in degrees, about each axis. A petal is about 10 cm long, so 8 degrees moves its tip about 1.4 cm. */
    const val MAX_TILT_DEG = 8f

    /** The tilt about the x axis and about the z axis, in degrees, of petal [index] at [seconds]. */
    fun tiltDeg(index: Int, seconds: Float): Pair<Float, Float> {
        // Slow (0.20 to 0.45 Hz), and different for every petal and for each of the two axes.
        val fx = 0.20f + 0.025f * ((index * 7) % 10)
        val fz = 0.45f - 0.025f * ((index * 3) % 10)
        val px = index * 2.399f
        val pz = index * 4.113f + 1f
        val x = sin(2.0 * PI * fx * seconds + px).toFloat()
        val z = sin(2.0 * PI * fz * seconds + pz).toFloat()
        return Pair(MAX_TILT_DEG * x, MAX_TILT_DEG * z)
    }
}
