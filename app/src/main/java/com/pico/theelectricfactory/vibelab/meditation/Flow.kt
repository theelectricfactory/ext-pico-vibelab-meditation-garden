package com.pico.theelectricfactory.vibelab.meditation

sealed interface MeditationState {
    /**
     * The title over the gradient, before anything else, in two steps:
     * 1. The title stays up until it has been shown for [IntroTiming.TITLE_MIN_MS] ([titleShown]) and
     *    the first sky has loaded ([skyReady]).
     * 2. The title screen — the title and the gradient behind it — fades into the scene: the title fades out
     *    while the first sky fades in, together ([revealing], which is also [skyShowing]). The [Tip] comes
     *    when the sky is fully shown.
     */
    data class Intro(
        val titleShown: Boolean = false,
        val skyReady: Boolean = false,
    ) : MeditationState {
        val revealing: Boolean get() = titleShown && skyReady

        /** The sky starts to fade in at the same moment as the title starts to fade out. */
        val skyShowing: Boolean get() = revealing
    }

    /**
     * The tip, "Best enjoyed seated", left alone over the first sky once the title has gone into it: it came in under
     * the title during the [Intro] and stays where it was. It stays for [IntroTiming.TIP_MS] more (and until the scene is
     * complete), then fades out ([fading], for [IntroTiming.TIP_FADE_MS]); when it is gone the menu appears.
     */
    data class Tip(val fading: Boolean = false) : MeditationState

    /** Choose 3, 5 or 10 minutes, then start. [selected] is the duration the start button will use. */
    data class Menu(val selected: MeditationDuration = MeditationFlow.DEFAULT_DURATION) : MeditationState

    /** A meditation in progress. [elapsedMs] is the session clock, driven by whoever owns the clock. */
    data class Running(val timeline: Timeline, val elapsedMs: Long) : MeditationState {
        val duration: MeditationDuration get() = timeline.duration
        val phase: Phase get() = timeline.phaseAt(elapsedMs)
        val currentEvent: TimelineEvent? get() = timeline.eventAt(elapsedMs)
    }

    /** The meditation ended. Offers to run the same one again, or to go back to the menu. */
    data class Finished(val duration: MeditationDuration) : MeditationState
}

sealed interface MeditationEvent {
    /** The title has been up long enough on its own. */
    data object TitleShown : MeditationEvent

    /** The first sky has loaded and can be painted in. Remembered across [MeditationFlow.reset]. */
    data object SkyReady : MeditationEvent

    /** The first sky has finished fading in: the tip appears. Only counts once the sky is showing. */
    data object IntroFinished : MeditationEvent

    /** The tip has been up long enough: it starts to fade out. */
    data object TipHeld : MeditationEvent

    /** The tip has finished fading out: the menu appears. Only counts once it has started to fade. */
    data object TipFaded : MeditationEvent

    /** The user picked a duration card in the menu. It does not start anything yet. */
    data class Select(val duration: MeditationDuration) : MeditationEvent

    /** The start button: begins the selected duration. */
    data object Start : MeditationEvent

    /** From the end: the same duration again, from the beginning. */
    data object Restart : MeditationEvent

    /** From the end: back to the menu, with the last duration still selected. */
    data object BackHome : MeditationEvent

    /** The session clock moved to [elapsedMs] since the meditation began. */
    data class Tick(val elapsedMs: Long) : MeditationEvent
}

/**
 * The app's flow: Intro → Tip → Menu → Running → Finished → (Running | Menu) → …
 *
 * There is deliberately no pause and no cancel: the user leaves with the headset's Home button,
 * which the app sees only as the container losing focus (see [reset]). Events that make no sense in
 * the current state are ignored, so a stray tap can never corrupt the flow.
 */
class MeditationFlow(
    private val timelineFor: (MeditationDuration) -> Timeline = { Timeline.build(it) },
) {
    companion object {
        /** The card that is already selected when the menu first appears. */
        val DEFAULT_DURATION = MeditationDuration.FIVE
    }

    var state: MeditationState = MeditationState.Intro()
        private set

    /** The skies load once; coming back from Home must not wait for them again. */
    private var skyReady = false

    /**
     * Back to the very start, losing any progress. The app calls this when the user leaves with
     * Home: there is no resuming, coming back means starting over.
     */
    fun reset() {
        state = MeditationState.Intro(skyReady = skyReady)
    }

    /** Applies [event]. Returns true when it changed the state, false when it was ignored. */
    fun dispatch(event: MeditationEvent): Boolean {
        if (event == MeditationEvent.SkyReady) skyReady = true
        val next = reduce(state, event)
        if (next == state) return false
        state = next
        return true
    }

    private fun reduce(current: MeditationState, event: MeditationEvent): MeditationState =
        when (current) {
            is MeditationState.Intro -> when (event) {
                MeditationEvent.TitleShown -> current.copy(titleShown = true)
                MeditationEvent.SkyReady -> current.copy(skyReady = true)
                MeditationEvent.IntroFinished -> if (current.skyShowing) MeditationState.Tip() else current
                else -> current
            }

            is MeditationState.Tip -> when (event) {
                MeditationEvent.TipHeld -> current.copy(fading = true)
                MeditationEvent.TipFaded -> if (current.fading) MeditationState.Menu() else current
                else -> current
            }

            is MeditationState.Menu -> when (event) {
                is MeditationEvent.Select -> current.copy(selected = event.duration)
                MeditationEvent.Start -> startOf(current.selected)
                else -> current
            }

            is MeditationState.Running -> when (event) {
                is MeditationEvent.Tick -> tick(current, event.elapsedMs)
                else -> current // the duration is locked for the whole session
            }

            is MeditationState.Finished -> when (event) {
                MeditationEvent.Restart -> startOf(current.duration)
                MeditationEvent.BackHome -> MeditationState.Menu(selected = current.duration)
                else -> current
            }
        }

    private fun startOf(duration: MeditationDuration) =
        MeditationState.Running(timelineFor(duration), elapsedMs = 0)

    private fun tick(running: MeditationState.Running, elapsedMs: Long): MeditationState = when {
        elapsedMs >= running.timeline.totalMs -> MeditationState.Finished(running.duration)
        elapsedMs > running.elapsedMs -> running.copy(elapsedMs = elapsedMs) // the clock never runs backwards
        else -> running
    }
}

/** How the intro plays out, in milliseconds. Not scaled by [MeditationDemo.TIME_SCALE]: the intro is not a session. */
object IntroTiming {
    /**
     * The least time the title screen stays up, even if the sky is ready sooner: long enough for the tip to come in under
     * the title and be read.
     */
    const val TITLE_MIN_MS = 5_000L

    /** How long after the title can be seen the tip comes in under it, and how long it takes to fade in. */
    const val TIP_DELAY_MS = 2_000L
    const val TIP_FADE_IN_MS = 1_000L

    /**
     * How long the title screen takes to fade into the first sky: the title fades out and the sky fades in over this
     * time, together. The tip appears when it is done.
     */
    const val SKY_REVEAL_MS = 3_000L

    /** How long the tip stays alone over the sky, once the title has gone, before it may start to fade out. */
    const val TIP_MS = 2_000L

    /** How long the tip takes to fade out. The menu does not appear until it is completely gone. */
    const val TIP_FADE_MS = 1_000L

    /** What the tip says. */
    const val TIP_TEXT = "Best enjoyed seated"
}
