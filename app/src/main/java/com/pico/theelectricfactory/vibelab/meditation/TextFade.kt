package com.pico.theelectricfactory.vibelab.meditation

/** How a line of the script appears and leaves: fade in, hold, fade out — all inside its slot. */
object TextFade {
    const val IN_MS = 1_200L
    const val OUT_MS = 800L

    /**
     * Opacity of an item shown from [startMs] to [endMs], at [tMs]. 0 outside the slot, rising over
     * [inMs] at the start and falling over [outMs] at the end, eased so neither edge is abrupt. If
     * the slot is too short for both fades, they share it.
     */
    fun alpha(tMs: Long, startMs: Long, endMs: Long, inMs: Long = IN_MS, outMs: Long = OUT_MS): Float {
        if (tMs < startMs || tMs >= endMs) return 0f
        val length = (endMs - startMs).toFloat()
        val scale = minOf(1f, length / (inMs + outMs).coerceAtLeast(1))
        val fadeIn = (inMs * scale).coerceAtLeast(1f)
        val fadeOut = (outMs * scale).coerceAtLeast(1f)
        val rising = (tMs - startMs) / fadeIn
        val falling = (endMs - tMs) / fadeOut
        return Sky.opacity(minOf(rising, falling, 1f))
    }
}
