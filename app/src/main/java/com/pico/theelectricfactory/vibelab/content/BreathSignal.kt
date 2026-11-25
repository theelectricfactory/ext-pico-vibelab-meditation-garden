package com.pico.theelectricfactory.vibelab.content

import com.pico.theelectricfactory.vibelab.meditation.BreathReading
import com.pico.theelectricfactory.vibelab.meditation.Impact
import com.pico.theelectricfactory.vibelab.meditation.MeditationDemo

/**
 * The breath of the session, which whatever breathes follows: how full it is, 0 to 1, and how guided.
 * The controller writes it every frame while a session runs, from the script's own clock, so what
 * breathes matches the written "Breathe in…" cues. The systems that read it run on the render thread,
 * hence the `@Volatile`.
 */
object BreathSignal {
    @Volatile var running: BreathReading? = null

    /** The breath to use now: the session's if one is running, the idle one on a free-running clock of [freeSeconds] otherwise. */
    fun now(freeSeconds: Float): BreathReading =
        running ?: MeditationDemo.settings.readingAt((freeSeconds * 1000f).toLong(), 0f)
}

/**
 * How long ago each phase gong rang (see [Impact]), written by the controller every frame. What flashes
 * at a gong, and what rises with it, reads it from here.
 */
object ImpactSignal {
    private val NONE = Impact.Reading(null, null)

    @Volatile var reading: Impact.Reading = NONE

    fun clear() {
        reading = NONE
    }
}
