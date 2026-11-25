package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Where the user is looking, and where to put something so it is in front of them. Pure maths in the
 * Stage's own coordinates (meters, +Y up, −Z the way the user faced when the app opened).
 * Angles are in degrees; yaw 0 is straight ahead (−Z) and grows to the user's left.
 */
object Gaze {
    /** The yaw of a direction given by its x and z (y is ignored). Straight down or up reads 0. */
    fun yawDeg(x: Float, z: Float): Float =
        if (x * x + z * z < 1e-8f) 0f else Math.toDegrees(atan2(-x.toDouble(), -z.toDouble())).toFloat()

    /** The tilt of a direction: positive looking up, negative looking down. */
    fun pitchDeg(x: Float, y: Float, z: Float): Float {
        val length = sqrt(x * x + y * y + z * z)
        return if (length < 1e-6f) 0f else Math.toDegrees(asin((y / length).coerceIn(-1f, 1f).toDouble())).toFloat()
    }

    /**
     * How something at [at] has to be turned to face [head] square on, as a yaw and a pitch in degrees: turned [yawDeg]
     * about the vertical and then tilted [pitchDeg] about its own horizontal axis, its front (+Z) looks straight at the
     * head — up at it from below, down at it from above.
     */
    fun facing(at: Triple<Float, Float, Float>, head: Triple<Float, Float, Float>): Pair<Float, Float> {
        val x = at.first - head.first
        val y = at.second - head.second
        val z = at.third - head.third
        return Pair(yawDeg(x, z), pitchDeg(x, y, z))
    }

    /** A point [distanceM] away from [head], in the direction given by [yawDeg] and [pitchDeg]. */
    fun pointAt(head: Triple<Float, Float, Float>, yawDeg: Float, pitchDeg: Float, distanceM: Float): Triple<Float, Float, Float> {
        val yaw = Math.toRadians(yawDeg.toDouble())
        val pitch = Math.toRadians(pitchDeg.toDouble())
        val horizontal = cos(pitch)
        return Triple(
            head.first + (-sin(yaw) * horizontal * distanceM).toFloat(),
            head.second + (sin(pitch) * distanceM).toFloat(),
            head.third + (-cos(yaw) * horizontal * distanceM).toFloat(),
        )
    }
}
