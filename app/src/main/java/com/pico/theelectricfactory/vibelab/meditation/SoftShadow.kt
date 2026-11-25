package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * A soft shadow, or glow, built from a stack of plain rounded rectangles instead of the platform's blur.
 *
 * The platform's shadow layer (`Paint.setShadowLayer`) blurs inside the system, and on the panel it once drew a hard black
 * band across it. A blur is only a soft edge, and a soft edge can be made by stacking shapes, each a little bigger and a
 * little more transparent than the last, which needs nothing but ordinary drawing. This is the maths of that stack, pure
 * Kotlin with no SDK dependency; `PanelStyle.dropShadow` draws it.
 *
 * The edge it imitates is a Gaussian blur of the shape: the shadow is [peakAlpha] well inside the shape, half of it at
 * the shape's edge, and fades to nothing a couple of blur widths outside it.
 */
object SoftShadow {
    /** One rectangle of the stack: grown by [grow] times the blur's sigma (negative: shrunk), drawn with [alpha]. */
    data class Layer(val grow: Float, val alpha: Float)

    /** How many blur widths either side of the edge the stack covers. */
    const val REACH_SIGMAS = 2.5f

    /** How many rectangles make up the stack. */
    const val STEPS = 14

    /** The width (sigma) of the Gaussian that the platform would use for a shadow of [radius], in the same unit. */
    fun sigmaOf(radius: Float): Float = 0.57735f * radius

    /** The Gaussian's cumulative curve: the share of a blur's weight that lies beyond [z] sigmas. 1 far inside, 0.5 at 0, 0 far outside. */
    fun share(z: Float): Float {
        // Abramowitz & Stegun 7.1.26, good to about 1e-7.
        val x = abs(z) / sqrt(2f)
        val t = 1f / (1f + 0.3275911f * x)
        val y = 1f - (((((1.061405429f * t - 1.453152027f) * t) + 1.421413741f) * t - 0.284496736f) * t + 0.254829592f) * t * exp(-x * x)
        val cdf = if (z >= 0f) 0.5f * (1f + y) else 0.5f * (1f - y)
        return 1f - cdf
    }

    /**
     * The stack, outermost first. Drawn in order, one on top of the next with ordinary transparency, the total opacity at
     * a distance `d` outside the shape's edge is [peakAlpha] times the Gaussian's [share] at `d` / sigma; each layer's own
     * alpha is worked out from that so the stacking comes out right.
     */
    fun layers(peakAlpha: Float, steps: Int = STEPS): List<Layer> {
        require(steps >= 2) { "a stack needs at least two layers" }
        val peak = peakAlpha.coerceIn(0f, 1f)
        val step = 2f * REACH_SIGMAS / steps
        val out = ArrayList<Layer>(steps)
        var covered = 0f
        for (k in 0 until steps) {
            val grow = REACH_SIGMAS - step * k // outermost first, shrinking inward
            // The opacity wanted just inside this layer's edge: that of the middle of its step.
            val wanted = peak * share(grow - step / 2f)
            val alpha = if (covered >= 1f) 0f else (1f - (1f - wanted) / (1f - covered)).coerceIn(0f, 1f)
            out += Layer(grow, alpha)
            covered = 1f - (1f - covered) * (1f - alpha)
        }
        return out
    }
}
