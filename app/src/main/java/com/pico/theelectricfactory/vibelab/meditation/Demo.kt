package com.pico.theelectricfactory.vibelab.meditation

/**
 * The pacing of the session.
 *
 * Everything that is a duration is divided by [TIME_SCALE]: the session length, how long a line
 * stays up, the breathing cycle. The script and its order are untouched. At 1 the sessions last
 * their real 3 / 5 / 10 minutes.
 */
object MeditationDemo {
    const val TIME_SCALE = 1

    private fun scaled(ms: Long) = ms / TIME_SCALE

    val settings: BreathSettings = BreathSettings().let { real ->
        real.copy(
            pattern = BreathPattern(
                inhaleMs = scaled(real.pattern.inhaleMs),
                holdMs = scaled(real.pattern.holdMs),
                exhaleMs = scaled(real.pattern.exhaleMs),
                restMs = scaled(real.pattern.restMs),
            ),
            fadeMs = scaled(real.fadeMs),
        )
    }

    /** How long a change of sky takes. */
    val skyFadeMs: Long = scaled(Sky.FADE_MS)

    /** How long a line takes to fade in and out. */
    val textFadeInMs: Long = scaled(TextFade.IN_MS)
    val textFadeOutMs: Long = scaled(TextFade.OUT_MS)

    fun totalMs(duration: MeditationDuration): Long = scaled(duration.totalMs)

    /**
     * The timeline of [duration]. [voiceMsOf] is how long each line's recording lasts (null when it is not known): a
     * line stays up exactly that long, and is not scaled, since a recording cannot be played faster.
     */
    fun timelineFor(duration: MeditationDuration, voiceMsOf: (ScriptItem.Line) -> Long? = { null }): Timeline =
        Timeline.build(
            duration = duration,
            settings = settings,
            lineMs = scaled(Timeline.DEFAULT_LINE_MS),
            totalMs = totalMs(duration),
            lineMsOf = { voiceMsOf(it) ?: scaled(Timeline.DEFAULT_LINE_MS) },
        )
}
