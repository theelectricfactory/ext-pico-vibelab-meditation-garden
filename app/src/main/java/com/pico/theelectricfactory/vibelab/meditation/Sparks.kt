package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The little lights that fill the garden in the last phase, on top of the orbs of [LightOrbs]. Pure
 * rules — when each one leaves, where it floats, how it twinkles — while moving the entities is the
 * app's job.
 *
 * They are all off until the gong of the third phase. When it rings they all rise at once from the
 * garden, round the user: each leaves after a delay of its own (up to [DELAY_MAX_S]), climbs in a slow
 * spiral and spreads out over ten to fifteen seconds, easing in and out, and then floats where it settled,
 * all the way round the user, so the light wraps around them.
 * Everything about a spark is a function of its index, so there is no randomness and every run is the same.
 */
object Sparks {
    const val COUNT = 200

    /**
     * No spark leaves before this many seconds after the gong: the gong rings on for about twelve seconds (it is at
     * -30 dB by the fifth), so the lights come while it is dying away.
     */
    const val START_DELAY_S = 5f

    /**
     * The least time the sparks take to leave, once they start: each waits up to this much. In a meditation they are
     * spread over the whole third phase instead ([spreadS]), so they keep coming in, a few at a time, until near its end.
     */
    const val DELAY_MAX_S = 10f

    /** How long before the end of the third phase the last spark leaves, so it has time to climb into its place. */
    const val LAST_SETTLE_S = 18f

    /** Over how many seconds the sparks leave, in a third phase [phase3LengthSec] long: all of it they can (null: [DELAY_MAX_S]). */
    fun spreadS(phase3LengthSec: Float?): Float =
        if (phase3LengthSec == null) DELAY_MAX_S else maxOf(DELAY_MAX_S, phase3LengthSec - START_DELAY_S - LAST_SETTLE_S)

    /** How long a spark takes to fade in once it leaves, in seconds: long and eased, so it is painted in softly. */
    const val FADE_IN_S = 6f

    private fun frac(x: Float) = x - kotlin.math.floor(x)

    /** Seconds after the gong at which spark [index] leaves: after [START_DELAY_S], spread over [spread] seconds. */
    fun delayS(index: Int, spread: Float = DELAY_MAX_S): Float {
        require(index in 0 until COUNT) { "spark $index" }
        return START_DELAY_S + spread * frac(index * 0.7548777f + 0.2f)
    }

    /** Seconds spark [index] takes to climb to its place: ten to fifteen. */
    fun climbS(index: Int): Float {
        require(index in 0 until COUNT) { "spark $index" }
        return 10f + 5f * frac(index * 0.618034f + 0.4f)
    }

    /** How far up its climb spark [index] is, [ageSec] seconds after the gong: 0 not yet, 1 arrived. Null means the gong has not rung. */
    fun climb(index: Int, ageSec: Float?, spread: Float = DELAY_MAX_S): Float {
        if (ageSec == null) return 0f
        val x = ((ageSec - delayS(index, spread)) / climbS(index)).coerceIn(0f, 1f)
        // Eases in and out: gentle at the start and at the end. Clamped, so rounding never takes it past 1.
        return (x * x * x * (x * (6f * x - 15f) + 10f)).coerceIn(0f, 1f)
    }

    /** Whether spark [index] has left yet. */
    fun left(index: Int, ageSec: Float?, spread: Float = DELAY_MAX_S): Boolean = ageSec != null && ageSec >= delayS(index, spread)

    /** How much of its light spark [index] shows [ageSec] seconds after the gong: it fades in as it leaves, eased at both ends. */
    fun fadeIn(index: Int, ageSec: Float?, spread: Float = DELAY_MAX_S): Float {
        if (ageSec == null) return 0f
        val x = ((ageSec - delayS(index, spread)) / FADE_IN_S).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /** The size of spark [index] as a multiple of the base spark: 0.6 to 1.6, the small ones the most common. */
    fun size(index: Int): Float {
        require(index in 0 until COUNT) { "spark $index" }
        val u = frac(index * 0.7548777f + 0.53f)
        return 0.6f + 1.0f * u * u
    }

    /** A position in the room, in meters, with the user at the origin on the floor: x right, y up, z back. */
    data class Position(val x: Float, val y: Float, val z: Float)

    /** The closest and the furthest a spark settles from the user, ignoring its wander, in meters. */
    const val MIN_RADIUS_M = 1.2f
    const val MAX_RADIUS_M = 5f

    /** The lowest and the highest a spark settles, ignoring its wander, in meters above the floor. */
    const val MIN_HEIGHT_M = 0.3f
    const val MAX_HEIGHT_M = 4.2f

    /** The most a spark wanders from its place, sideways and up, in meters. */
    const val WANDER_M = 0.25f
    const val WANDER_UP_M = 0.12f

    /** Where a spark starts its climb: in a ring round the user, this fraction of the way to where it settles but no further than this, and this high. */
    private const val START_RADIUS_FRACTION = 0.7f
    private const val START_RADIUS_MAX_M = 1.8f
    private const val START_HEIGHT_M = 0.15f

    /** How far round the user a spark swings on its way up, in radians (about 115 degrees): the spiral that wraps the light round them. */
    private const val SWIRL_RAD = 2.0f

    private const val GOLDEN = 0.6180339887f

    /** Where spark [index] floats once it has settled, [tSec] seconds in. */
    fun settled(index: Int, tSec: Float): Position {
        require(index in 0 until COUNT) { "spark $index" }
        val two = (2 * PI).toFloat()
        // All the way round the user, by the golden ratio, so they are never in rows.
        val azimuth = two * frac(index * GOLDEN + 0.07f)
        val radius = MIN_RADIUS_M + (MAX_RADIUS_M - MIN_RADIUS_M) * frac(index * 0.381966f + 0.11f)
        val height = MIN_HEIGHT_M + (MAX_HEIGHT_M - MIN_HEIGHT_M) * frac(index * 0.7548777f + 0.43f)

        val dx = WANDER_M * sin(two * tSec / (8f + (index % 5) * 1.9f) + index)
        val dz = WANDER_M * cos(two * tSec / (10f + (index % 4) * 1.7f) + index * 0.6f)
        val dy = WANDER_UP_M * sin(two * tSec / (6f + (index % 3) * 2.2f) + index * 1.3f)
        return Position(
            x = radius * sin(azimuth) + dx,
            y = height + dy,
            z = -radius * cos(azimuth) + dz,
        )
    }

    /** Where spark [index] is, [tSec] seconds in and [ageSec] seconds after the gong: climbing from the garden to where it settles. */
    fun position(index: Int, tSec: Float, ageSec: Float?, spread: Float = DELAY_MAX_S): Position {
        val end = settled(index, tSec)
        val k = climb(index, ageSec, spread)
        // In polar terms round the user: it leaves a close ring, turned a little round from where it settles,
        // and as it rises it opens out to its distance and turns into its place: a slow spiral.
        val endRadius = kotlin.math.sqrt(end.x * end.x + end.z * end.z)
        val endAzimuth = kotlin.math.atan2(end.x, -end.z)
        val startRadius = minOf(START_RADIUS_FRACTION * endRadius, START_RADIUS_MAX_M)
        val radius = startRadius + (endRadius - startRadius) * k
        val azimuth = endAzimuth + SWIRL_RAD * (1f - k)
        return Position(
            radius * sin(azimuth),
            START_HEIGHT_M + (end.y - START_HEIGHT_M) * k,
            -radius * cos(azimuth),
        )
    }

    /** How bright spark [index] is at [tSec], 0.45 to 1: quicker and deeper than the orbs, like a firefly. */
    fun twinkle(index: Int, tSec: Float): Float {
        val two = (2 * PI).toFloat()
        return 0.45f + 0.55f * (0.5f + 0.5f * sin(two * tSec / (1.6f + (index % 5) * 0.5f) + index * 2.1f))
    }
}
