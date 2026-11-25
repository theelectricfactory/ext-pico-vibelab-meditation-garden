package com.pico.theelectricfactory.vibelab.meditation

/**
 * One-off sounds tied to moments of the session, and the silence they need so they are never heard over the voice.
 * Pure timing: playing them is the app's job.
 */
object Cues {

    /** The phases whose start rings the gong: every change of phase, as the sky changes. */
    val GONG_PHASES: Set<Phase> = setOf(Phase.SYNCING, Phase.AWAKENING)

    /** How long the gong rings, in milliseconds: the length of `res/raw/gong.wav`. */
    const val GONG_MS = 11_920L

    /**
     * How long the chimes ring, in milliseconds: the length of `res/raw/chimes_soft.wav`, the longer of the two sounds
     * played together then (the sparkle, `sparkles.wav`, lasts 2.5 s).
     */
    const val CHIMES_MS = 9_080L

    /**
     * The silence at the start of [phase], before its first line: a phase that opens with the gong waits for it to ring
     * out, so the voice never speaks over it.
     */
    fun silenceBeforeMs(phase: Phase): Long = if (phase in GONG_PHASES) GONG_MS else 0L

    /**
     * The silence after [item], before the next one: "Listen to the chimes." is followed by the chimes, which ring once
     * the line has been read, and the next line waits for them to ring out.
     */
    fun silenceAfterMs(item: ScriptItem): Long = if ((item as? ScriptItem.Line)?.cue == ScriptCue.CHIMES) CHIMES_MS else 0L

    /**
     * The gongs due when the session clock moves from [fromMs] to [toMs]: one per gong phase whose
     * start lies in (fromMs, toMs]. A clock that jumps over several starts rings each once; a clock
     * that does not move rings nothing, so every gong rings exactly once per session.
     */
    fun gongsBetween(timeline: Timeline, fromMs: Long, toMs: Long): List<Phase> {
        if (toMs <= fromMs) return emptyList()
        return GONG_PHASES.sorted().filter { timeline.phaseStartMs(it) in (fromMs + 1)..toMs }
    }

    /** When the chimes ring: as "Listen to the chimes." ends ([ScriptCue.CHIMES]); null in a meditation without it. */
    fun chimesAtMs(timeline: Timeline): Long? =
        timeline.events.firstOrNull { (it.item as? ScriptItem.Line)?.cue == ScriptCue.CHIMES }?.endMs

    /**
     * Whether the chimes (and the sparkle with them) are due when the clock moves from [fromMs] to [toMs]: once the line
     * that calls them has been read ([chimesAtMs]), by the same rule as [gongsBetween].
     */
    fun chimesBetween(timeline: Timeline, fromMs: Long, toMs: Long): Boolean {
        val at = chimesAtMs(timeline) ?: return false
        return toMs > fromMs && at in (fromMs + 1)..toMs
    }

    /**
     * The lines whose recording is due when the clock moves from [fromMs] to [toMs]: those that begin in
     * [fromMs, toMs), so each is heard exactly once, as its text starts to appear — the first one too, which begins
     * at 0, when the clock does.
     */
    fun voicesBetween(timeline: Timeline, fromMs: Long, toMs: Long): List<ScriptItem.Line> {
        if (toMs <= fromMs) return emptyList()
        return timeline.events.filter { it.startMs in fromMs until toMs }.mapNotNull { it.item as? ScriptItem.Line }
    }

    /**
     * The moments of the guided breathing whose recording is due when the clock moves from [fromMs] to [toMs]: those
     * that begin in [fromMs, toMs), by the same rule as [voicesBetween], so each is heard once, as its word appears.
     */
    fun breathsBetween(timeline: Timeline, fromMs: Long, toMs: Long): List<BreathStage> {
        if (toMs <= fromMs) return emptyList()
        return timeline.breathCueStarts().filter { it.first in fromMs until toMs }.map { it.second }
    }
}
