package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.sin

/**
 * The numbers behind the garden's light, as plain maths.
 *
 * The garden has one faint directional light from almost straight above (see `createGardenLight`). The SDK has no
 * ambient light, so the soft, even light on top of it is a ring of weak directional lights leaning in from every side,
 * none casting shadows: together they fill the forms evenly instead of lighting them from one direction.
 */
object GardenLight {
    /** How much light the fill adds on a surface facing up, as a share of what the main light gives it. */
    const val FILL_SHARE = 0.5f

    /** The fill comes from this many sides, evenly spread round the garden. */
    const val FILL_COUNT = 4

    /** How far down each fill light points, in degrees (-90 is straight down). Low, so it comes in from the side. */
    const val FILL_PITCH_DEG = -35f

    /**
     * The light from below: a weak directional light pointing up, so what faces down (the underside of a petal, a
     * butterfly, a leaf) is not left black. Its strength is a share of the main light's.
     */
    const val UNDER_SHARE = 0.4f

    /** How far up the light from below points, in degrees (90 is straight up): nearly, so it lights the undersides. */
    const val UNDER_PITCH_DEG = 80f

    /** The strength of the light from below, in lux, for a main light of [mainLux]. */
    fun underLux(mainLux: Float): Float = mainLux * UNDER_SHARE

    /** The tone of the garden's light in each phase, as red, green and blue from 0 to 1: violet, blue and gold. Pale, so they tint rather than colour. */
    val VIOLET = floatArrayOf(0.84f, 0.76f, 1.0f)
    val BLUE = floatArrayOf(0.66f, 0.78f, 1.0f)
    val GOLD = floatArrayOf(1.0f, 0.85f, 0.58f)

    /**
     * The tone of the light while the second sky is [syncing] of the way in and the third is [awakening] (each 0 to 1, as
     * the skies fade): violet at first, going to blue with the second sky and then to gold with the third. It follows the
     * skies, so the light changes at the same pace as the sky does.
     */
    fun tint(syncing: Float, awakening: Float): FloatArray {
        val s = syncing.coerceIn(0f, 1f)
        val a = awakening.coerceIn(0f, 1f)
        return FloatArray(3) { c ->
            val blue = VIOLET[c] + (BLUE[c] - VIOLET[c]) * s
            blue + (GOLD[c] - blue) * a
        }
    }

    /** The yaw of the [index]-th fill light, in degrees: evenly spread over a full turn. */
    fun fillYawDeg(index: Int): Float = 360f * index / FILL_COUNT

    /** What a surface facing up receives from a light of [lux] pointing [pitchDeg] down: lux times the sine of its elevation. */
    fun onUpwardSurface(lux: Float, pitchDeg: Float): Float = lux * sin(Math.toRadians(Math.abs(pitchDeg).toDouble())).toFloat()

    /**
     * The strength of each fill light, in lux, so that together they add [share] of what the main light of [mainLux]
     * pointing [mainPitchDeg] down gives an upward-facing surface.
     */
    fun fillLux(mainLux: Float, mainPitchDeg: Float, share: Float = FILL_SHARE, count: Int = FILL_COUNT, fillPitchDeg: Float = FILL_PITCH_DEG): Float =
        share * onUpwardSurface(mainLux, mainPitchDeg) / (count * onUpwardSurface(1f, fillPitchDeg))
}
