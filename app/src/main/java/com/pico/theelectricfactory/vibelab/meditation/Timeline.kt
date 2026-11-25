package com.pico.theelectricfactory.vibelab.meditation

/** One script item placed in time. [endMs] is exclusive. */
data class TimelineEvent(
    val phase: Phase,
    val startMs: Long,
    val endMs: Long,
    val item: ScriptItem,
)

/**
 * The whole meditation laid out in time. Pure data: nothing here knows about the SDK, and the UI
 * only reads it.
 */
class Timeline internal constructor(
    val duration: MeditationDuration,
    val totalMs: Long,
    val events: List<TimelineEvent>,
    private val phaseStartsMs: Map<Phase, Long>,
    private val pattern: BreathPattern,
    private val fadeMs: Long,
) {
    /** Which moment of the breath [tMs] is in, or null when it is not during a breathing item. */
    fun breathStageAt(tMs: Long): BreathStage? {
        val e = eventAt(tMs) ?: return null
        if (e.item !is ScriptItem.Breathing) return null
        return pattern.stageAt(tMs - e.startMs)
    }

    /**
     * When each spoken moment of the guided breathing begins ("Breathe in…", "Hold…", "Breathe out…"), in order: every
     * cycle of every breathing item. The rest says nothing, and neither does a moment that lasts no time.
     */
    fun breathCueStarts(): List<Pair<Long, BreathStage>> = events.flatMap { e ->
        val item = e.item as? ScriptItem.Breathing ?: return@flatMap emptyList()
        val offsets = listOf(
            0L to BreathStage.INHALE, pattern.inhaleMs to BreathStage.HOLD, pattern.inhaleMs + pattern.holdMs to BreathStage.EXHALE,
        ).filter { (_, stage) -> stage != BreathStage.HOLD || pattern.holdMs > 0 }
        (0 until item.cycles).flatMap { cycle -> offsets.map { (at, stage) -> e.startMs + cycle * pattern.cycleMs + at to stage } }
    }

    /** Phase the session is in at [tMs]. Past the end it stays in the last phase. */
    fun phaseAt(tMs: Long): Phase =
        Phase.entries.last { tMs >= phaseStartsMs.getValue(it) || it == Phase.GROUNDING }

    /** The item being shown at [tMs], or null in the silence between items. */
    fun eventAt(tMs: Long): TimelineEvent? = events.firstOrNull { tMs >= it.startMs && tMs < it.endMs }

    /** When the line carrying [cue] begins, or null if this meditation has no such line. */
    fun cueStartMs(cue: ScriptCue): Long? =
        events.firstOrNull { (it.item as? ScriptItem.Line)?.cue == cue }?.startMs

    /** Where a phase begins; this is when its skybox transition and gong start. */
    fun phaseStartMs(phase: Phase): Long = phaseStartsMs.getValue(phase)

    /**
     * 0 when things are only breathing idly, 1 during guided breathing, ramping over [fadeMs]
     * on both sides so the change in intensity never jumps.
     */
    fun guidedWeightAt(tMs: Long): Float = breathingEventAt(tMs)?.second ?: 0f

    /**
     * Where the breathing event that guides the breath at [tMs] begins, or null when the breath is only
     * idle. The guided breath is counted from there, so what breathes lines up with the "Breathe in…".
     */
    fun guidedStartMs(tMs: Long): Long? = breathingEventAt(tMs)?.first?.startMs

    /** The breathing event with the greatest weight at [tMs], with that weight; null if none has any. */
    private fun breathingEventAt(tMs: Long): Pair<TimelineEvent, Float>? {
        var best: Pair<TimelineEvent, Float>? = null
        for (e in events) {
            if (e.item !is ScriptItem.Breathing) continue
            val w = when {
                tMs < e.startMs - fadeMs || tMs > e.endMs + fadeMs -> 0f
                tMs < e.startMs -> (tMs - (e.startMs - fadeMs)).toFloat() / fadeMs
                tMs <= e.endMs -> 1f
                else -> 1f - (tMs - e.endMs).toFloat() / fadeMs
            }
            if (w > 0f && (best == null || w > best.second)) best = Pair(e, w)
        }
        return best
    }

    companion object {
        /** How long a line stays on screen when its recording's length is not known. */
        const val DEFAULT_LINE_MS = 4_000L

        /**
         * Builds the timeline for [duration]. Items that fit the duration's tiers are kept in script
         * order; each phase gets time in proportion to its content, and whatever is left over becomes
         * silence spread evenly between its items. A longer meditation is therefore a slower one,
         * not a different one.
         *
         * [lineMsOf] says how long each line stays up: the app passes the length of the line's recording, so the text
         * is on screen exactly while it is heard.
         *
         * Some silence is kept free of anything else, on top of what is spread out: [silenceBeforeMs] at the start of a
         * phase, before its first item (the gong rings out there), and [silenceAfterMs] after an item, before the next
         * (the chimes ring out after their line). See [Cues].
         */
        fun build(
            duration: MeditationDuration,
            settings: BreathSettings = BreathSettings(),
            lineMs: Long = DEFAULT_LINE_MS,
            script: Map<Phase, List<ScriptItem>> = MeditationScript.phases,
            totalMs: Long = duration.totalMs,
            lineMsOf: (ScriptItem.Line) -> Long = { lineMs },
            silenceBeforeMs: (Phase) -> Long = Cues::silenceBeforeMs,
            silenceAfterMs: (ScriptItem) -> Long = Cues::silenceAfterMs,
        ): Timeline {
            val cycleMs = settings.pattern.cycleMs
            fun ownMs(item: ScriptItem): Long = when (item) {
                is ScriptItem.Line -> lineMsOf(item)
                is ScriptItem.Breathing -> item.cycles * cycleMs
            }
            fun fixedMs(item: ScriptItem): Long = ownMs(item) + silenceAfterMs(item)

            val items = Phase.entries.associateWith { phase ->
                script.getValue(phase).filter { it.tier in duration.includes }
            }
            val fixedPerPhase = items.mapValues { (phase, list) -> silenceBeforeMs(phase) + list.sumOf(::fixedMs) }
            val fixedTotal = fixedPerPhase.values.sum()
            require(fixedTotal <= totalMs) {
                "Content needs ${fixedTotal}ms but the session is only ${totalMs}ms"
            }

            val events = mutableListOf<TimelineEvent>()
            val phaseStarts = linkedMapOf<Phase, Long>()
            var phaseStart = 0L
            Phase.entries.forEachIndexed { index, phase ->
                val list = items.getValue(phase)
                val fixed = fixedPerPhase.getValue(phase)
                val isLast = index == Phase.entries.lastIndex
                val budget = if (isLast) totalMs - phaseStart
                else totalMs * fixed / fixedTotal
                val gapTotal = budget - fixed

                phaseStarts[phase] = phaseStart
                var fixedBefore = silenceBeforeMs(phase)
                list.forEachIndexed { i, item ->
                    val start = phaseStart + fixedBefore + gapTotal * i / list.size
                    events += TimelineEvent(phase, start, start + ownMs(item), item)
                    fixedBefore += fixedMs(item)
                }
                phaseStart += budget
            }
            return Timeline(duration, totalMs, events, phaseStarts, settings.pattern, settings.fadeMs)
        }
    }
}
