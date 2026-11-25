package com.pico.theelectricfactory.vibelab.meditation

/**
 * Where each sky layer is heading. The first sky (grounding) paints in over the dark at the
 * end of the intro; the second and third lie over it, nearer the user, and fade in by phase.
 *
 * The values are targets (0 = hidden, 1 = fully shown), not the current opacity: [Sky.step] walks
 * the real opacity toward them over time.
 */
data class SkyTargets(val grounding: Float, val syncing: Float, val awakening: Float) {
    fun of(phase: Phase): Float = when (phase) {
        Phase.GROUNDING -> grounding
        Phase.SYNCING -> syncing
        Phase.AWAKENING -> awakening
    }
}

/** The pure rules for which sky is showing and how one gives way to the next. */
object Sky {
    /** How long a change of sky takes. */
    const val FADE_MS = 8_000L

    private val ROOM = SkyTargets(grounding = 0f, syncing = 0f, awakening = 0f)
    private val FIRST = SkyTargets(grounding = 1f, syncing = 0f, awakening = 0f)

    /**
     * The sky for each moment of the app. The intro shows the dark until the title has fully
     * faded out, then fades the first sky in; the menu shows the first sky, the end of a meditation stays on the last one,
     * and starting again fades back down to the first.
     */
    fun targetsFor(state: MeditationState): SkyTargets = when (state) {
        is MeditationState.Intro -> if (state.skyShowing) FIRST else ROOM
        is MeditationState.Tip -> FIRST
        is MeditationState.Menu -> FIRST
        is MeditationState.Running -> targetsFor(state.phase)
        is MeditationState.Finished -> targetsFor(Phase.AWAKENING)
    }

    fun targetsFor(phase: Phase): SkyTargets = when (phase) {
        Phase.GROUNDING -> FIRST
        Phase.SYNCING -> SkyTargets(grounding = 1f, syncing = 1f, awakening = 0f)
        Phase.AWAKENING -> SkyTargets(grounding = 1f, syncing = 1f, awakening = 1f)
    }

    /**
     * How much of a phase's own props (the clouds, mountains and stars hung in front of its sky) should show: all of
     * them while its sky is the latest to be fully in, fading out as the next sky comes over it. A prop belongs to
     * its sky, so it does not float over the next phase's.
     */
    fun presence(targets: SkyTargets, phase: Phase): Float = when (phase) {
        Phase.GROUNDING -> targets.grounding - targets.syncing
        Phase.SYNCING -> targets.syncing - targets.awakening
        Phase.AWAKENING -> targets.awakening
    }.coerceIn(0f, 1f)

    /** How long a fade takes toward [target] from [progress]: [inMs] when it is coming in, [outMs] when it is going out. */
    fun fadeMs(progress: Float, target: Float, inMs: Long, outMs: Long): Long = if (target < progress) outMs else inMs

    /**
     * Moves [progress] toward [target] at a steady rate: a full 0 → 1 trip takes [fadeMs]. It
     * never overshoots, and runs backwards when the target is lower.
     */
    fun step(progress: Float, target: Float, dtMs: Float, fadeMs: Long): Float {
        val maxMove = (dtMs / fadeMs).coerceAtLeast(0f)
        return when {
            progress < target -> minOf(progress + maxMove, target)
            progress > target -> maxOf(progress - maxMove, target)
            else -> progress
        }
    }

    /** The opacity to show for a given [progress]: eased so a change starts and ends gently. */
    fun opacity(progress: Float): Float {
        val x = progress.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }
}
