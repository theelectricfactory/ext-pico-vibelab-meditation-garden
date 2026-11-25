package com.pico.theelectricfactory.vibelab.meditation

/**
 * The moment a phase begins, as something to see and not only to hear. The gongs ring at the start of the
 * second and the third phase ([Cues]); this says how long ago that was, and how strong the flash that goes
 * with it still is. Pure Kotlin; the entities that flash are the app's job.
 */
object Impact {
    /** How long a flash takes to reach its top, and then to die away, in seconds. */
    const val ATTACK_S = 1.5f
    const val DECAY_S = 6.0f

    /** The age given to a gong that rang long ago (the end screen), so everything that rises has finished. */
    const val SETTLED_S = 1_000_000f

    /** How strong the flash of a gong that rang [ageSec] ago is, 0 to 1: it swells up gently and then dies away slowly, with no abrupt edge. Null means no gong yet. */
    fun flare(ageSec: Float?): Float {
        if (ageSec == null || ageSec < 0f) return 0f
        if (ageSec < ATTACK_S) return smooth(ageSec / ATTACK_S)
        val x = (ageSec - ATTACK_S) / DECAY_S
        if (x >= 1f) return 0f
        return smooth(1f - x)
    }

    private fun smooth(u: Float) = u * u * (3f - 2f * u)

    /**
     * How long ago each of the two phase gongs rang, in seconds; null while it has not rung. [phase3LengthSec] is how
     * long the third phase lasts in this meditation (null when nothing is running).
     */
    data class Reading(val phase2AgeSec: Float?, val phase3AgeSec: Float?, val phase3LengthSec: Float? = null) {
        /** The strongest flash of the two. */
        val flare: Float get() = maxOf(flare(phase2AgeSec), flare(phase3AgeSec))
    }

    private val NONE = Reading(null, null)

    /** The reading for [state]: counted from the start of the phases while running, settled at the end, none before. */
    fun readingFor(state: MeditationState): Reading = when (state) {
        is MeditationState.Running -> Reading(
            ageSince(state, Phase.SYNCING),
            ageSince(state, Phase.AWAKENING),
            (state.timeline.totalMs - state.timeline.phaseStartMs(Phase.AWAKENING)) / 1000f,
        )
        is MeditationState.Finished -> Reading(SETTLED_S, SETTLED_S)
        else -> NONE
    }

    private fun ageSince(state: MeditationState.Running, phase: Phase): Float? {
        val ms = state.elapsedMs - state.timeline.phaseStartMs(phase)
        return if (ms < 0) null else ms / 1000f
    }
}
