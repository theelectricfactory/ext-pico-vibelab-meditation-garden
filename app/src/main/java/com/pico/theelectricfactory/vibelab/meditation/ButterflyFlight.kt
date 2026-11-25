package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How the butterflies wake and fly round the user, from "Butterflies wake around you." on. Pure geometry and timing:
 * where each one is, [pose], and whether they should be flying at all, [shouldFly]; moving the entities and playing
 * their own wing-beat clip is the app's job.
 *
 * There are [COUNT] of them, one per rig of the model. They wake one after the other, [LAUNCH_GAP_S] apart: each rises
 * from the garden, growing from nothing, over [RISE_S] seconds, into a slow loop round the user — each its own
 * distance, height, speed and way round, bobbing up and down and drifting in and out a little, so they never move as a
 * flock. After a while most of them leave — out and up, growing smaller until they are gone — and only
 * [STAYING] stay with the user, about a third. Positions are meters in the Stage, with the user's feet at the origin; every number about a butterfly is a
 * function of its index, so there is no randomness and every run is the same.
 */
object ButterflyFlight {
    const val COUNT = 6

    /** The seconds between one butterfly waking and the next. */
    const val LAUNCH_GAP_S = 0.7f

    /** How long a butterfly takes to rise from the garden into its loop, growing as it goes. */
    const val RISE_S = 3.5f

    /** How long a butterfly takes to grow from nothing to its size. */
    const val GROW_S = 1.2f

    /** The nearest and farthest a loop passes from the user, and the lowest and highest it flies. */
    const val NEAR_M = 1.3f
    const val FAR_M = 2.3f
    const val LOW_M = 0.7f
    const val HIGH_M = 1.8f

    /** How high above the floor they start: on the garden, among the flowers. */
    const val START_HEIGHT_M = 0.15f

    /** The slowest and fastest a butterfly flies along its loop, in meters a second. */
    const val SLOW_MS = 0.3f
    const val FAST_MS = 0.55f

    /** How far a butterfly bobs up and down, and drifts in and out of its loop, in meters. */
    const val BOB_M = 0.15f
    const val DRIFT_M = 0.25f

    /** The butterflies that stay for the rest of the meditation: two of the six, about 30 %. */
    val STAYING: Set<Int> = setOf(1, 4)

    /** How long the others fly round the user before they start to leave, after waking; each a little later than the last. */
    const val STAY_S = 20f
    const val STAY_STEP_S = 2.5f

    /** How long one takes to leave, and how far out and up it goes while it does. */
    const val LEAVE_S = 7f
    const val LEAVE_OUT_M = 5f
    const val LEAVE_UP_M = 3f

    /** Seconds after waking at which butterfly [index] starts to leave; null if it stays. */
    fun leavesAtS(index: Int): Float? = if (index in STAYING) null else STAY_S + STAY_STEP_S * index

    /** How far a butterfly hops up and down with its wing beats, in meters, and how many hops it makes a second (slowest, fastest). */
    const val FLUTTER_M = 0.035f
    const val FLUTTER_SLOW_HZ = 1.6f
    const val FLUTTER_FAST_HZ = 2.4f

    /** How far a butterfly weaves either side of its course, in degrees, so it never flies a perfect line. */
    const val WEAVE_DEG = 14f

    /** The most a butterfly leans into a turn, and tips its head up or down as it climbs or sinks, in degrees. */
    const val MAX_BANK_DEG = 28f
    const val MAX_PITCH_DEG = 30f

    /**
     * Where a butterfly is, and how it is turned: [headingYawDeg] which way it is going (as in [Gaze]), [pitchDeg] how
     * far its head is up (+) or down as it climbs or sinks, [bankDeg] how far it leans into a turn (+ to its right).
     * [scale] 0 is not there yet.
     */
    data class Pose(
        val x: Float,
        val y: Float,
        val z: Float,
        val headingYawDeg: Float,
        val scale: Float,
        val pitchDeg: Float = 0f,
        val bankDeg: Float = 0f,
    ) {
        val visible: Boolean get() = scale > 0f
    }

    private val HIDDEN = Pose(0f, 0f, 0f, 0f, 0f)

    private fun frac(x: Float) = x - kotlin.math.floor(x)

    /** The slowest and fastest a butterfly beats its wings, as a share of the pace its clip was made at. */
    const val WING_SLOW = 0.9f
    const val WING_FAST = 1.1f

    /** How fast butterfly [index] beats its wings, as a share of its clip's own pace: each its own. */
    fun wingSpeed(index: Int): Float = WING_SLOW + (WING_FAST - WING_SLOW) * frac(index * 0.618034f + 0.77f)

    /** Where in its clip butterfly [index] starts, in seconds: each at a different point of the beat. */
    fun wingStartS(index: Int): Float = 4f * frac(index * 0.381966f + 0.21f)

    /** Seconds after the call at which butterfly [index] wakes. */
    fun launchS(index: Int): Float = index * LAUNCH_GAP_S

    private fun radiusOf(i: Int) = NEAR_M + (FAR_M - NEAR_M) * frac(i * 0.618034f + 0.3f)
    private fun heightOf(i: Int) = LOW_M + (HIGH_M - LOW_M) * frac(i * 0.381966f + 0.15f)
    private fun speedOf(i: Int) = SLOW_MS + (FAST_MS - SLOW_MS) * frac(i * 0.7548777f + 0.4f)

    /** +1 one way round the user, -1 the other: they take turns. */
    private fun wayOf(i: Int) = if (i % 2 == 0) 1f else -1f

    /** Where on the loop butterfly [i] wakes: spread all round the user. */
    private fun startAngleOf(i: Int) = (2 * PI * frac(i * 0.4142136f)).toFloat()

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** How far through leaving butterfly [i] is, [s] seconds after waking: 0 still here, 1 gone. */
    private fun gone(i: Int, s: Float): Float {
        val at = leavesAtS(i) ?: return 0f
        return smooth((s - at) / LEAVE_S)
    }

    /** Where butterfly [i] is [s] seconds after waking, without its heading. */
    private fun place(i: Int, s: Float): Triple<Float, Float, Float> {
        val radius = radiusOf(i)
        val angle = startAngleOf(i) + wayOf(i) * speedOf(i) / radius * s
        val drift = DRIFT_M * sin(2 * PI * s / (7f + 3f * frac(i * 0.29f))).toFloat()
        val bob = BOB_M * sin(2 * PI * s / (3f + 2f * frac(i * 0.53f)) + i).toFloat()
        // Rising out of the garden: from a little nearer and low among the flowers, out and up into the loop.
        val rise = smooth(s / RISE_S)
        val away = gone(i, s)
        val reach = radius * (0.6f + 0.4f * rise) + drift * rise + LEAVE_OUT_M * away
        // The little hop of each wing beat, which is what makes it look like a butterfly and not a glider.
        val hz = FLUTTER_SLOW_HZ + (FLUTTER_FAST_HZ - FLUTTER_SLOW_HZ) * frac(i * 0.2763932f + 0.6f)
        val flutter = FLUTTER_M * sin(2 * PI * hz * s + i * 2.1f).toFloat()
        // And a weave either side of its course.
        val weave = Math.toRadians(WEAVE_DEG.toDouble()).toFloat() * sin(2 * PI * s / (2.2f + 1.3f * frac(i * 0.47f)) + i).toFloat()
        val r = reach * (1f + 0.08f * weave)
        val a = angle + 0.05f * weave
        val y = START_HEIGHT_M + (heightOf(i) + bob - START_HEIGHT_M) * rise + LEAVE_UP_M * away + flutter * rise
        return Triple(r * cos(a), y, -r * sin(a))
    }

    /** Butterfly [index] [msSinceCall] after they were called. */
    fun pose(index: Int, msSinceCall: Float): Pose {
        require(index in 0 until COUNT) { "butterfly $index" }
        val s = msSinceCall / 1000f - launchS(index)
        if (s <= 0f) return HIDDEN
        val scale = smooth(s / GROW_S) * (1f - gone(index, s))
        if (scale <= 0f) return HIDDEN
        val (x, y, z) = place(index, s)
        // Its heading, climb and turn, from where it is a moment before and after: smoothed over a little time, so the
        // hop of the wing beats tips it only gently.
        val dt = 0.15f
        val (bx, by, bz) = place(index, maxOf(s - dt, 0f))
        val (ax, ay, az) = place(index, s + dt)
        val heading = Gaze.yawDeg(ax - x, az - z)
        val before = Gaze.yawDeg(x - bx, z - bz)
        val run = sqrt((ax - bx) * (ax - bx) + (az - bz) * (az - bz))
        val pitch = Math.toDegrees(atan2((ay - by).toDouble(), run.toDouble())).toFloat().coerceIn(-MAX_PITCH_DEG, MAX_PITCH_DEG)
        // Yaw grows to the left, so a turn to the right is a falling yaw: lean right into it.
        val turnDegPerS = GazeFollow.shortestDeg(heading - before) / dt
        val bank = (-turnDegPerS * 0.35f).coerceIn(-MAX_BANK_DEG, MAX_BANK_DEG)
        return Pose(x, y, z, heading, scale, pitch, bank)
    }

    /**
     * Whether the butterflies should be flying for [state]: from "Butterflies wake around you." until the meditation
     * is over, and still while the end screen is up. A new session, or leaving, puts them away.
     */
    fun shouldFly(state: MeditationState): Boolean = when (state) {
        is MeditationState.Running -> state.timeline.cueStartMs(ScriptCue.BUTTERFLIES)?.let { state.elapsedMs >= it } == true
        is MeditationState.Finished -> true
        else -> false
    }
}
