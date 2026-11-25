package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * How the petals leave the flowers and rise until they are lost in the sky. Pure geometry and
 * timing: it says where each petal copy is, [pose], and whether they should be flying at all,
 * [shouldFly]; moving the entities is the app's job.
 *
 * There are [POOL] copies, [PER_ORIGINAL] of each of the fourteen petals of the flowers. They are
 * launched in a numbered order, and that order has two parts: a first **wave** of [WAVE_PETALS]
 * petals in quick succession, so the sky fills at once, and then a **trickle**, one more every
 * [TRICKLE_GAP_S] seconds for as long as the flight lasts, so there is always something rising. A
 * copy that has been lost in the sky is used again for a later launch, from its flower.
 *
 * Offsets are in world meters from where the copy started on its flower. Each launch is a little
 * different — speed, sway, spin. Every launch first lifts off quickly, rising about [LIFT_M] in its first few seconds
 * so it is soon up where it is seen rather than crawling along the ground, and then climbs slowly, gently speeding
 * up, drifts sideways in a slow circle, and fades out between [FADE_FROM_M] and [FADE_TO_M] of height.
 */
object PetalFlight {
    const val ORIGINALS = 14
    const val PER_ORIGINAL = 3
    const val POOL = ORIGINALS * PER_ORIGINAL

    /** Petals in the first wave, and the seconds between one and the next. */
    const val WAVE_PETALS = 24
    const val WAVE_GAP_S = 0.2f

    /** The pause between the wave and the first loose petal, and then the gap between loose petals. */
    const val WAVE_TO_TRICKLE_S = 4f
    const val TRICKLE_GAP_S = 2f

    /** Height at which a petal starts to fade, and at which it is gone. */
    const val FADE_FROM_M = 8f
    const val FADE_TO_M = 24f

    /** How high the lift-off takes a petal, on top of its slow climb, and how quickly: most of it in [LIFT_S] seconds. */
    const val LIFT_M = 1.5f
    const val LIFT_S = 2f

    private const val BASE_SPEED_MS = 0.25f
    private const val SPEED_RANGE_MS = 0.12f
    private const val ACCELERATION = 0.02f
    private const val SWAY_BASE_M = 0.25f
    private const val SWAY_GROWTH = 0.06f
    private const val SWAY_MAX_M = 1.5f

    /** Where a petal is, relative to its start. [opacity] is 0 before it leaves and once it is lost. */
    data class Pose(val dx: Float, val dy: Float, val dz: Float, val yawDeg: Float, val opacity: Float) {
        val visible: Boolean get() = opacity > 0f
    }

    private val HIDDEN = Pose(0f, 0f, 0f, 0f, 0f)

    private fun frac(x: Float) = x - kotlin.math.floor(x)

    /** The second, counted from the call, at which launch number [n] leaves. */
    fun launchTimeS(n: Int): Float =
        if (n < WAVE_PETALS) n * WAVE_GAP_S
        else (WAVE_PETALS - 1) * WAVE_GAP_S + WAVE_TO_TRICKLE_S + (n - WAVE_PETALS) * TRICKLE_GAP_S

    /** Which of the six petals of the flowers copy [slot] is a copy of. */
    fun originalOf(slot: Int): Int = slot % ORIGINALS

    private fun speedOf(n: Int) = BASE_SPEED_MS + SPEED_RANGE_MS * frac(n * 0.618034f + 0.1f)

    /** How high launch [n] is [s] seconds after leaving: the lift-off, then the slow climb that speeds up. */
    private fun heightOf(n: Int, s: Float): Float =
        LIFT_M * (1f - exp(-s / LIFT_S)) + speedOf(n) * s + 0.5f * ACCELERATION * s * s

    /**
     * The pose of copy [slot] [msSinceLaunch] after the petals were called. [timeScale] speeds the whole
     * flight up, matching [MeditationDemo.TIME_SCALE]: at scale 4 everything takes a quarter of the time.
     */
    fun pose(slot: Int, msSinceLaunch: Float, timeScale: Int = 1): Pose {
        require(slot in 0 until POOL) { "petal copy $slot" }
        val now = msSinceLaunch / 1000f * timeScale

        // The copy's latest launch that has already left: it takes launches slot, slot + POOL, …
        var n = slot
        while (launchTimeS(n + POOL) <= now) n += POOL
        return flight(n, now - launchTimeS(n))
    }

    /** Petals in each burst, the seconds between one and the next, and how many sets of copies the bursts take turns with. */
    const val BURST_PETALS = ORIGINALS * 3
    const val BURST_GAP_S = 0.12f
    const val BURST_SETS = 2

    /** Launch numbers for the bursts start here, so each of their petals flies a little differently from the others. */
    private const val BURST_LAUNCHES = 10_000

    /** Which of the fourteen petals of the flowers burst copy [copy] is a copy of. */
    fun burstOriginalOf(copy: Int): Int = copy % ORIGINALS

    /**
     * When the petals burst, counted from the call (the gong of the second phase), in [timeline]: as each line about
     * them begins ([ScriptCue.PETALS_RISE], [ScriptCue.PETALS_MORE]). Burst k flies set k % [BURST_SETS] of the copies.
     */
    fun burstTimesMs(timeline: Timeline): List<Long> {
        val call = timeline.phaseStartMs(Phase.SYNCING)
        return timeline.events
            .filter { (it.item as? ScriptItem.Line)?.cue.let { cue -> cue == ScriptCue.PETALS_RISE || cue == ScriptCue.PETALS_MORE } }
            .map { it.startMs - call }
    }

    /**
     * The pose of copy [copy] of burst set [set], [msSinceCall] after the petals were called, with bursts at [burstsMs]
     * ([burstTimesMs]): it flies with the latest burst of its set that has begun, its petals leaving [BURST_GAP_S] apart.
     */
    fun burstPose(set: Int, copy: Int, msSinceCall: Float, burstsMs: List<Long>): Pose {
        require(set in 0 until BURST_SETS && copy in 0 until BURST_PETALS) { "burst copy $set/$copy" }
        val k = burstsMs.indices.lastOrNull { it % BURST_SETS == set && burstsMs[it] <= msSinceCall } ?: return HIDDEN
        val s = (msSinceCall - burstsMs[k]) / 1000f - copy * BURST_GAP_S
        return flight(BURST_LAUNCHES + k * BURST_PETALS + copy, s)
    }

    /** Launch [n], [s] seconds after it left. */
    private fun flight(n: Int, s: Float): Pose {
        if (s <= 0f) return HIDDEN

        val dy = heightOf(n, s)
        val opacity = 1f - ((dy - FADE_FROM_M) / (FADE_TO_M - FADE_FROM_M)).coerceIn(0f, 1f)
        if (opacity <= 0f) return HIDDEN

        val sway = min(SWAY_BASE_M + SWAY_GROWTH * dy, SWAY_MAX_M)
        val period = 7f + 5f * frac(n * 0.37f)
        val phase = n * 1.1f
        val angle = (2 * PI * s / period).toFloat() + phase
        return Pose(
            dx = sway * sin(angle),
            dy = dy,
            dz = sway * cos(angle * 0.77f),
            yawDeg = (20f + 25f * frac(n * 0.53f)) * s,
            opacity = opacity,
        )
    }

    /** Converts a world-space distance to the units of a parent that is scaled by [parentScale]. */
    fun toLocal(worldMeters: Float, parentScale: Float): Float = worldMeters / parentScale

    /**
     * Turns a sideways world-space offset ([dx], [dz]) into the local axes of a parent that is turned
     * [parentYawDeg] about the vertical (the convention of `EulerAngles`: world = local turned by the yaw).
     * Without it, turning the model would also turn which way the petals drift.
     */
    fun toLocalSideways(dx: Float, dz: Float, parentYawDeg: Float): Pair<Float, Float> {
        val a = Math.toRadians(parentYawDeg.toDouble())
        val c = kotlin.math.cos(a).toFloat()
        val s = kotlin.math.sin(a).toFloat()
        return Pair(dx * c - dz * s, dx * s + dz * c)
    }

    /**
     * Whether the petals should be in the air for [state]: from the gong of the second phase until the
     * meditation is over, and still while the end screen is up. A new session, or leaving, lands them.
     */
    fun shouldFly(state: MeditationState): Boolean = when (state) {
        // They burst out with the gong of the second phase.
        is MeditationState.Running -> state.elapsedMs >= state.timeline.phaseStartMs(Phase.SYNCING)
        is MeditationState.Finished -> true
        else -> false
    }
}
