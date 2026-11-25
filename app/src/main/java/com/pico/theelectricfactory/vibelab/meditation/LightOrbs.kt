package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The little balls of light that float over the platform. Pure rules — where each one is, how much
 * it twinkles, how many there are and what colour — while moving the entities is the app's job.
 *
 * They follow the three phases. Their "level" is the phase as a number, 0, 1 or 2, that eases from
 * one to the next, so the look changes gradually: few, low and pink while grounding; more, higher and
 * blue-white while syncing (the fireflies of the script); the most, highest and gold while awakening.
 * Everything about an orb is a function of its index, so there is no randomness and every run is the same.
 */
object LightOrbs {
    const val COUNT = 20

    /**
     * How big each orb is, as a multiple of the base orb (1.2 cm core, 4.5 cm halo). Never more than
     * double; most are smaller, a few are the biggest.
     */
    const val MIN_SIZE = 0.6f
    const val MAX_SIZE = 2.0f

    /** How long the look takes to move from one phase's to the next's. */
    const val LEVEL_MS = 9_000L

    /** How long an orb takes to switch on or off when the count changes. */
    const val SWITCH_MS = 2_000L

    /** One phase's look: how many orbs are lit, the band of heights they float in, and their colour. */
    data class Look(val count: Float, val minHeight: Float, val maxHeight: Float, val red: Float, val green: Float, val blue: Float)

    /** Phase 1, 2 and 3. Colours are the phase accents (pink, blue, gold) of the design. The orbs are always all there, floating: what changes is where they float and their colour. */
    val LOOKS = listOf(
        Look(count = 20f, minHeight = 0.15f, maxHeight = 0.8f, red = 0.96f, green = 0.71f, blue = 0.81f),
        Look(count = 20f, minHeight = 0.3f, maxHeight = 1.3f, red = 0.66f, green = 0.72f, blue = 1.0f),
        Look(count = 20f, minHeight = 0.5f, maxHeight = 1.9f, red = 1.0f, green = 0.81f, blue = 0.54f),
    )

    /** The level the orbs head for in [state]: the phase while running, the last one at the end. */
    fun levelFor(state: MeditationState): Float = when (state) {
        is MeditationState.Running -> state.phase.ordinal.toFloat()
        is MeditationState.Finished -> (Phase.entries.size - 1).toFloat()
        else -> 0f
    }

    /** The look at a [level] between phases: every number blended, easing in and out so a change of phase starts and ends gently. */
    fun lookAt(level: Float): Look {
        val l = level.coerceIn(0f, (LOOKS.size - 1).toFloat())
        val i = l.toInt().coerceAtMost(LOOKS.size - 2)
        val u = l - i
        val f = u * u * (3f - 2f * u)
        val a = LOOKS[i]
        val b = LOOKS[i + 1]
        fun mix(x: Float, y: Float) = x + (y - x) * f
        return Look(mix(a.count, b.count), mix(a.minHeight, b.minHeight), mix(a.maxHeight, b.maxHeight), mix(a.red, b.red), mix(a.green, b.green), mix(a.blue, b.blue))
    }

    /** 1 if orb [index] should be lit under [look], 0 if not: the first `count` orbs are the lit ones. */
    fun targetOn(index: Int, look: Look): Float = if (index < look.count) 1f else 0f

    /** The size of orb [index], [MIN_SIZE] to [MAX_SIZE]: squared so the small ones are the common ones. */
    fun size(index: Int): Float {
        require(index in 0 until COUNT) { "orb $index" }
        val u = frac(index * 0.7548777f + 0.31f)
        return MIN_SIZE + (MAX_SIZE - MIN_SIZE) * u * u
    }

    /** A position in the room, in meters, x right, y up, z back — the user stands at the origin on the floor. */
    data class Position(val x: Float, val y: Float, val z: Float)

    /**
     * The angle, from straight ahead, nobody floats within: that is where the panel hangs. The panel is
     * about 0.85 m wide at 1 m, so about 23 degrees either side; this leaves room for that and for the
     * wander of an orb at the edge.
     */
    const val CLEAR_AHEAD_DEG = 45f

    private const val GOLDEN = 0.6180339887f

    /** The wander of an orb, at most this fraction of its distance from the user. */
    const val MAX_WANDER_OF_RADIUS = 0.17f

    private fun frac(x: Float) = x - kotlin.math.floor(x)

    /** Where orb [index] is, [tSec] seconds in, under [look]. */
    fun position(index: Int, tSec: Float, look: Look): Position {
        require(index in 0 until COUNT) { "orb $index" }
        // Spread round the user by the golden ratio, leaving the way ahead clear.
        val azimuth = Math.toRadians((CLEAR_AHEAD_DEG + frac(index * GOLDEN) * (360f - 2 * CLEAR_AHEAD_DEG)).toDouble()).toFloat()
        val radius = 0.5f + 1.7f * frac(index * 0.381966f + 0.3f)
        val height = look.minHeight + (look.maxHeight - look.minHeight) * frac(index * 0.7548777f + 0.17f)

        // A slow wander, different for each orb.
        // Never more than 17 % of its distance, about 10 degrees as seen from the user, so the
        // wander cannot carry an orb into the cleared sector ahead.
        val reach = minOf(0.15f + 0.2f * frac(index * 0.7f), MAX_WANDER_OF_RADIUS * radius)
        val two = (2 * PI).toFloat()
        val dx = reach * sin(two * tSec / (7f + (index % 5) * 1.7f) + index)
        val dz = reach * cos(two * tSec / (9f + (index % 4) * 1.3f) + index * 0.6f)
        val dy = (0.08f + 0.1f * frac(index * 0.3f)) * sin(two * tSec / (5f + (index % 3) * 2f) + index * 1.3f)

        return Position(
            x = radius * sin(azimuth) + dx,
            y = height + dy,
            z = -radius * cos(azimuth) + dz,
        )
    }

    /** How bright orb [index] is at [tSec], 0.3 to 1: a slow, uneven twinkle. */
    fun twinkle(index: Int, tSec: Float): Float {
        val two = (2 * PI).toFloat()
        return 0.65f + 0.35f * sin(two * tSec / (3f + index % 4) + index)
    }

    // --- breathing and the flare of the gongs ----------------------------------------------

    /** How much bigger an orb is, at the top of a full breath, when idle (0.12: 12 % bigger) and when fully guided (1.6: 2.6 times its size). */
    const val IDLE_SWELL = 0.12f
    const val GUIDED_SWELL = 1.6f

    /** How much bigger an orb is at the height of a flare (0.5: half as big again), and how far out they are pushed (0.12: 12 % further from the user). */
    const val FLARE_SWELL = 0.5f
    const val FLARE_PUSH = 0.12f

    /** How much bigger than its own size an orb is for [reading] and [flare]: 1 when the breath is empty and nothing flares. */
    fun scaleFor(reading: BreathReading, flare: Float): Float {
        val swell = reading.level * (IDLE_SWELL + (GUIDED_SWELL - IDLE_SWELL) * reading.guided)
        return 1f + swell + FLARE_SWELL * flare.coerceIn(0f, 1f)
    }

    /** How much brighter an orb is for a [scale]: it glows more as it swells, up to full. */
    fun glowFor(scale: Float): Float = 1f + 0.5f * (scale - 1f)

    /** [position] pushed outward from the user by a [flare], to give the flare the feel of a shockwave. */
    fun pushed(p: Position, flare: Float): Position {
        val k = 1f + FLARE_PUSH * flare.coerceIn(0f, 1f)
        return Position(p.x * k, p.y, p.z * k)
    }
}
