package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.exp
import kotlin.math.sqrt

/**
 * How the script follows the user's gaze: round them and up and down, slowly, and only once they have really looked
 * away. Pure, so it is tested on the JVM; moving the panel is the app's job. Angles are in degrees, as in [Gaze].
 *
 * The text stays where it is while the gaze wanders a little ([START_DEG] from it, in any direction). Once the gaze
 * goes further, the text sets off after it, easing in ([TIME_CONSTANT_S]) and never faster than [MAX_SPEED_DEG_S], and
 * keeps going until it is in front of the user again ([SETTLE_DEG]) — so it does not stop at the edge and start again
 * with every small movement. It never goes higher or lower than [MAX_PITCH_DEG], so it is not lost overhead or
 * underfoot.
 */
object GazeFollow {
    /** How far the gaze has to leave the text, in any direction, before the text follows. */
    const val START_DEG = 12f

    /** Once it follows, it goes on until it is this close to straight in front of the gaze. */
    const val SETTLE_DEG = 1f

    /** How quickly the text closes in on the gaze: about two thirds of the way in this many seconds. */
    const val TIME_CONSTANT_S = 1.2f

    /** The fastest the text ever moves, in degrees a second. */
    const val MAX_SPEED_DEG_S = 40f

    /** The highest (and, below the eyes, the lowest) the text goes. */
    const val MAX_PITCH_DEG = 60f

    /** Where the text is, as a yaw and a pitch, and whether it is on its way to the gaze. */
    data class State(val yawDeg: Float, val pitchDeg: Float, val following: Boolean = false)

    /** [state] [dtS] seconds later, with the gaze at [gazeYawDeg] and [gazePitchDeg]. */
    fun step(state: State, gazeYawDeg: Float, gazePitchDeg: Float, dtS: Float): State {
        val yawDiff = shortestDeg(gazeYawDeg - state.yawDeg)
        val pitchDiff = clampPitch(gazePitchDeg) - state.pitchDeg
        val distance = sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff)
        val following = if (state.following) distance > SETTLE_DEG else distance > START_DEG
        if (!following || dtS <= 0f) return state.copy(following = following)
        val eased = distance * (1f - exp(-dtS / TIME_CONSTANT_S))
        val share = minOf(eased, MAX_SPEED_DEG_S * dtS) / distance
        return State(shortestDeg(state.yawDeg + yawDiff * share), state.pitchDeg + pitchDiff * share, true)
    }

    /** [current] eased toward [target] over [dtS] seconds, at the same pace as the text: for the head's position. */
    fun ease(current: Float, target: Float, dtS: Float): Float {
        if (dtS <= 0f) return current
        return current + (target - current) * (1f - exp(-dtS / TIME_CONSTANT_S))
    }

    /** [pitchDeg] kept between [MAX_PITCH_DEG] below and above the eyes. */
    fun clampPitch(pitchDeg: Float): Float = pitchDeg.coerceIn(-MAX_PITCH_DEG, MAX_PITCH_DEG)

    /** [deg] as the shortest turn, between -180 and 180. */
    fun shortestDeg(deg: Float): Float {
        val d = ((deg + 180f) % 360f + 360f) % 360f - 180f
        return if (d == -180f) 180f else d
    }
}
