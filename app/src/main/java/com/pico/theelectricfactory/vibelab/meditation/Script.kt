package com.pico.theelectricfactory.vibelab.meditation

enum class Phase { GROUNDING, SYNCING, AWAKENING }

/** TRUNK is in every meditation; EXTRA_A adds in 5 and 10 minutes; EXTRA_B only in 10. */
enum class Tier { TRUNK, EXTRA_A, EXTRA_B }

enum class MeditationDuration(val minutes: Int, val includes: Set<Tier>) {
    THREE(3, setOf(Tier.TRUNK)),
    FIVE(5, setOf(Tier.TRUNK, Tier.EXTRA_A)),
    TEN(10, setOf(Tier.TRUNK, Tier.EXTRA_A, Tier.EXTRA_B));

    val totalMs: Long get() = minutes * 60_000L
}

/** A moment in the script that something outside the text reacts to. */
enum class ScriptCue {
    /** "Notice the petals. They drift upward." — the petals leave the flowers and rise. */
    PETALS_RISE,

    /** A later line about the petals: more of them rise, on top of those already in the air. */
    PETALS_MORE,

    /** "Butterflies wake around you." — the butterflies wake and fly round the user. */
    BUTTERFLIES,

    /** "Listen to the chimes." — the chimes sound. */
    CHIMES,
}

sealed interface ScriptItem {
    val tier: Tier

    data class Line(val text: String, override val tier: Tier = Tier.TRUNK, val cue: ScriptCue? = null) : ScriptItem

    /** [cycles] guided breaths in a row. */
    data class Breathing(val cycles: Int, override val tier: Tier = Tier.TRUNK) : ScriptItem {
        init {
            require(cycles > 0) { "A breathing item needs at least one cycle" }
        }
    }
}

/**
 * The script text as data, so wording can change without touching the timeline logic.
 *
 * Every line has a recording of its own: `res/raw/voice_NN.mp3`, numbered in script order across the three phases
 * (see [voiceOf]). Breathing has no recording yet.
 */
object MeditationScript {

    /**
     * How fast the voice is played, as a share of the speed it was recorded at: below 1 it is slower and more unhurried,
     * at the same pitch (Android stretches it in time). Every recording, lines and breathing words alike, is played at
     * this speed, and each line stays up for its slowed length. The session still lasts exactly its 3 / 5 / 10 minutes:
     * the extra time comes out of the silence between lines. Recorded at 1, the voice ran about 140 words a minute.
     */
    const val VOICE_SPEED = 0.85f

    /** How long a recording of [recordedMs] lasts when it is played at [VOICE_SPEED]. */
    fun spokenMs(recordedMs: Long): Long = kotlin.math.ceil(recordedMs / VOICE_SPEED.toDouble()).toLong()

    private fun line(text: String, tier: Tier = Tier.TRUNK, cue: ScriptCue? = null) = ScriptItem.Line(text, tier, cue)
    private fun breathe(cycles: Int, tier: Tier = Tier.TRUNK) = ScriptItem.Breathing(cycles, tier)

    val phases: Map<Phase, List<ScriptItem>> = mapOf(
        Phase.GROUNDING to listOf(
            line("Welcome to this space."),
            line("Settle into the floor."),
            line("Feel the mat beneath you.", Tier.EXTRA_B),
            line("Let the world fade."),
            line("Hear the quiet around you.", Tier.EXTRA_A),
            line("Look at the stones and the plants."),
            line("Ancient, grounded, and still."),
            line("Borrow their heavy weight."),
            line("Feel your weight, supported.", Tier.EXTRA_A),
            line("Soften your shoulders.", Tier.EXTRA_B),
            line("Let your jaw rest.", Tier.EXTRA_B),
            line("Breathe into this space."),
            breathe(1),
            line("Rest here, rest now."),
        ),
        Phase.SYNCING to listOf(
            line("The sky opens above."),
            line("Vast, quiet, and deep."),
            line("Let the sky hold your thoughts.", Tier.EXTRA_A),
            line("Notice the petals. They drift upward.", cue = ScriptCue.PETALS_RISE),
            line("Watch your thoughts drift away like petals.", Tier.EXTRA_A, cue = ScriptCue.PETALS_MORE),
            line("Butterflies wake around you.", cue = ScriptCue.BUTTERFLIES),
            line("Count them, one by one.", Tier.EXTRA_B),
            line("Nothing to solve. Nothing to hold.", Tier.EXTRA_B),
            line("Find your natural rhythm."),
            line("Let us breathe together."),
            breathe(2),
            breathe(1, Tier.EXTRA_B),
        ),
        Phase.AWAKENING to listOf(
            line("A new light breaks."),
            line("Feel the returning warmth."),
            line("Notice the colors waking.", Tier.EXTRA_A),
            line("Gentle energy fills you."),
            line("Let the petals carry your gaze upward.", cue = ScriptCue.PETALS_MORE),
            line("Rise with the light, slowly.", Tier.EXTRA_B),
            line("Feel your quiet strength."),
            line("Let a small smile arrive.", Tier.EXTRA_A),
            line("Listen to the chimes.", cue = ScriptCue.CHIMES),
            line("Let the warmth reach your chest.", Tier.EXTRA_B),
            breathe(1),
            line("Awaken to your space."),
            line("Carry this peace onward."),
        ),
    )

    /** Every line of the script, in the order it is read: all of the first phase, then the second, then the third. */
    val lines: List<ScriptItem.Line> = Phase.entries.flatMap { phases.getValue(it).filterIsInstance<ScriptItem.Line>() }

    /** The number of [line]'s recording, `voice_NN`: its place in [lines], counted from 1. */
    fun voiceOf(line: ScriptItem.Line): Int {
        val index = lines.indexOf(line)
        require(index >= 0) { "\"${line.text}\" is not in the script" }
        return index + 1
    }
}
