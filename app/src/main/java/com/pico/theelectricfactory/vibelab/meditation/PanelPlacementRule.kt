package com.pico.theelectricfactory.vibelab.meditation

/**
 * When the panel shows up again where the user is looking, and how high above (or below) their eyes
 * it sits when it does. Pure Kotlin; [Gaze] turns the answer into a place.
 *
 * The panel is placed in front of where the user looks at the moment a new screen appears — the title (and the tip
 * under it, which stays where the title was), the menu, the meditation, the end screen. The screens then stay where
 * they are, at eye level, so the user can look around without them chasing them; the script alone follows the gaze,
 * slowly, round the user and up and down ([GazeFollow]).
 */
object PanelPlacementRule {
    /** The title, the tip, the menu and the end screen sit at the user's eye level. */
    const val EYE_LEVEL_DEG = 0f

    /**
     * Changes exactly when the panel should be placed again: once per screen. The tip keeps the title's key, since it
     * appears under the title and stays where it was; the meditation is placed once, as it starts, and then follows the
     * gaze by itself (not on every line, which would make it jump).
     */
    fun keyFor(state: MeditationState): String = when (state) {
        is MeditationState.Intro, is MeditationState.Tip -> "intro"
        is MeditationState.Menu -> "menu"
        is MeditationState.Running -> "run"
        is MeditationState.Finished -> "finished"
    }

    /** Whether the panel follows the gaze for [state]: only while the script is read. */
    fun followsGaze(state: MeditationState): Boolean = state is MeditationState.Running

    /**
     * How far above the user's eyes (negative: below) the panel goes when it is placed for [state], looking at
     * [gazePitchDeg]: the screens at eye level, the script where the user is looking.
     */
    fun elevationDeg(state: MeditationState, gazePitchDeg: Float): Float =
        if (followsGaze(state)) GazeFollow.clampPitch(gazePitchDeg) else EYE_LEVEL_DEG
}
