package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos

/**
 * The four moments of one breath, in the order they happen: what is written ([cue]) and the recording that says it,
 * `res/raw/<voice>.mp3` ([voice]). The rest has neither.
 */
enum class BreathStage(val cue: String?, val voice: String?) {
    INHALE("Breathe in…", "breathe_in"),
    HOLD("Hold…", "hold"),
    EXHALE("Breathe out…", "breathe_out"),
    REST(null, null),
}

/** How long each moment of a breath lasts. Every animation in the app is paced by this. */
data class BreathPattern(
    val inhaleMs: Long = 4_000,
    val holdMs: Long = 2_000,
    val exhaleMs: Long = 6_000,
    val restMs: Long = 2_000,
) {
    init {
        require(inhaleMs > 0 && holdMs >= 0 && exhaleMs > 0 && restMs >= 0) { "Invalid breath pattern" }
    }

    val cycleMs: Long get() = inhaleMs + holdMs + exhaleMs + restMs

    /** Which moment of the breath [tMs] falls in. [tMs] is time since the cycle began, and wraps. */
    fun stageAt(tMs: Long): BreathStage {
        val t = wrap(tMs)
        return when {
            t < inhaleMs -> BreathStage.INHALE
            t < inhaleMs + holdMs -> BreathStage.HOLD
            t < inhaleMs + holdMs + exhaleMs -> BreathStage.EXHALE
            else -> BreathStage.REST
        }
    }

    /**
     * How full the breath is, 0 (empty) to 1 (full). Eased with a cosine so motion starts and ends
     * at zero speed — the hold and the rest are genuinely still.
     */
    fun levelAt(tMs: Long): Float {
        val t = wrap(tMs)
        return when (stageAt(t)) {
            BreathStage.INHALE -> ease(t.toFloat() / inhaleMs)
            BreathStage.HOLD -> 1f
            BreathStage.EXHALE -> 1f - ease((t - inhaleMs - holdMs).toFloat() / exhaleMs)
            BreathStage.REST -> 0f
        }
    }

    private fun wrap(tMs: Long): Long = ((tMs % cycleMs) + cycleMs) % cycleMs

    private fun ease(x: Float): Float = ((1.0 - cos(PI * x.coerceIn(0f, 1f))) / 2.0).toFloat()
}

/**
 * How strongly things breathe. Idle is the barely-there background motion; during guided breathing
 * it is multiplied by [guidedMultiplier]. Both can be tuned by eye.
 */
data class BreathSettings(
    val pattern: BreathPattern = BreathPattern(),
    val idleAmplitude: Float = 0.1f,
    val guidedMultiplier: Float = 3f,
    /** How long the idle → guided change takes, so it never jumps. */
    val fadeMs: Long = 2_000,
) {
    init {
        require(idleAmplitude >= 0f && guidedMultiplier >= 1f && fadeMs > 0) { "Invalid breath settings" }
    }

    /**
     * The breath at [tMs] into the session: how full it is, and how guided. [guidedWeight] is 0 when
     * idle and 1 when fully guided — see [Timeline.guidedWeightAt]. During guided breathing the breath is
     * counted from where the breathing event begins ([guidedStartMs]), so it matches the written cues;
     * the change from the idle clock to that one is blended by the weight, so it never jumps.
     */
    fun readingAt(tMs: Long, guidedWeight: Float, guidedStartMs: Long? = null): BreathReading {
        val weight = guidedWeight.coerceIn(0f, 1f)
        val idle = pattern.levelAt(tMs)
        val level = if (guidedStartMs == null) idle else idle + (pattern.levelAt(tMs - guidedStartMs) - idle) * weight
        return BreathReading(level, weight)
    }

    /** The reading for [state]: the breath of a running session (see [Timeline]), or null when nothing is running. */
    fun readingFor(state: MeditationState): BreathReading? = when (state) {
        is MeditationState.Running ->
            readingAt(state.elapsedMs, state.timeline.guidedWeightAt(state.elapsedMs), state.timeline.guidedStartMs(state.elapsedMs))
        else -> null
    }
}

/** The breath at one moment: how full it is (0 empty, 1 full) and how guided (0 idle, 1 fully guided). */
data class BreathReading(val level: Float, val guided: Float)
