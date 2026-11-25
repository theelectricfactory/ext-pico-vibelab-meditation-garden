package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.sin
import kotlin.math.tan

/**
 * The stars of the second sky: little four-pointed stars, like the sparkles by the title, scattered over the whole upper
 * half of the sky — from just above the horizon to nearly overhead, so the band at eye level has its share and is not
 * left bare — each twinkling at its own pace. Pure Kotlin: where each star is ([stars], laid out as
 * [SkyProp]s like the other pieces of the sky) and how big it is at a given moment ([scale]); building and animating them
 * is the app's job.
 *
 * Nothing goes near the moon ([MOON_CLEAR_DEG]): the stars are nearer than it, and would show in front of it. Every
 * number about a star is a function of its index, so there is no randomness.
 */
object TwinkleStars {
    /** How many stars are tried; those that would fall near the moon are left out. */
    const val TRIED = 160

    /** The lowest and highest a star sits, in degrees above the eyes. */
    const val LOWEST_DEG = 4f
    const val HIGHEST_DEG = 86f

    /** How far from the user, in meters: nearer than the moon (29 m), in front of the sky (37 m and more). */
    const val NEAR_M = 22f
    const val FAR_M = 27f

    /** How big a star is, seen from the user, in degrees across (glow included): small ones the most common. */
    const val SMALLEST_DEG = 0.7f
    const val LARGEST_DEG = 2.0f

    /** How far round the moon is kept clear of stars, in degrees. */
    const val MOON_CLEAR_DEG = 9f

    /** How long one twinkle takes, slowest and quickest, in seconds; the title's sparkles take 2.6. */
    const val SLOWEST_S = 3.4f
    const val QUICKEST_S = 2.0f

    /** How small a star gets between twinkles, as a share of its full size. */
    const val DIMMEST = 0.3f

    private fun frac(x: Float) = x - kotlin.math.floor(x)

    private fun azimuthOf(i: Int) = 360f * frac(i * 0.618034f + 0.11f) - 180f

    /** Even over the area of the dome, so there are as many near the horizon as its size calls for, not crowded overhead. */
    private fun elevationOf(i: Int): Float {
        val low = sin(Math.toRadians(LOWEST_DEG.toDouble()))
        val high = sin(Math.toRadians(HIGHEST_DEG.toDouble()))
        val u = frac(i * 0.7548777f + 0.37f)
        return Math.toDegrees(asin(low + (high - low) * u)).toFloat()
    }

    /** The angle between two directions given as azimuth and elevation, in degrees. */
    fun angleBetweenDeg(az1: Float, el1: Float, az2: Float, el2: Float): Float {
        val a = SkyProps.direction(az1, el1)
        val b = SkyProps.direction(az2, el2)
        val dot = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1f, 1f)
        return Math.toDegrees(acos(dot.toDouble())).toFloat()
    }

    /** The stars, as pieces of the second sky. The index of each in this list is the one [scale] takes. */
    val stars: List<SkyProp> = (0 until TRIED).mapNotNull { i ->
        val azimuth = azimuthOf(i)
        val elevation = elevationOf(i)
        val moon = SkyProps.MOON_SYNCING
        if (angleBetweenDeg(azimuth, elevation, moon.azimuthDeg, moon.elevationDeg) < MOON_CLEAR_DEG) return@mapNotNull null
        val distance = NEAR_M + (FAR_M - NEAR_M) * frac(i * 0.381966f + 0.5f)
        val u = frac(i * 0.2763932f + 0.9f)
        val across = SMALLEST_DEG + (LARGEST_DEG - SMALLEST_DEG) * u * u
        val width = 2f * distance * tan(Math.toRadians(across / 2.0)).toFloat()
        SkyProp(SkySprite.SYNCING_STAR, azimuth, elevation, distance, width)
    }

    /**
     * How big star [index] is at [tSec], as a share of its full size: it swells and shrinks like the sparkles by the
     * title — the same wave, squared so it lingers small and flashes up — each at its own pace and out of step.
     */
    fun scale(index: Int, tSec: Float): Float {
        val period = QUICKEST_S + (SLOWEST_S - QUICKEST_S) * frac(index * 0.618034f + 0.23f)
        val phase = frac(index * 0.381966f + 0.71f)
        val wave = ((sin(2 * PI * (tSec / period + phase)) + 1.0) / 2.0).toFloat()
        return DIMMEST + (1f - DIMMEST) * wave * wave
    }
}
