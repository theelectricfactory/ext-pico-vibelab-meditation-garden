package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The 2D pieces that hang in front of the sky (clouds, stars, the moons), each a transparent PNG in
 * `assets/skybox/layers/`. [widthPx] and [heightPx] are the image's own size: only the proportion is used, so
 * the piece is never stretched.
 */
enum class SkySprite(val path: String, val widthPx: Int, val heightPx: Int) {
    GROUNDING_CLOUD_BIG("skybox/layers/fase1/f1_2_nube_grande_baja.png", 1146, 647),
    GROUNDING_CLOUD_LONG("skybox/layers/fase1/f1_3_nube_larga_baja.png", 1146, 529),
    GROUNDING_CLOUD_BANK("skybox/layers/fase1/f1_4_banco_nubes_bajo.png", 1024, 434),
    GROUNDING_CLOUD_SMALL("skybox/layers/fase1/f1_5_nubecita_media.png", 594, 275),
    GROUNDING_MOON("skybox/layers/fase1/f1_6_luna.png", 628, 640),
    SYNCING_MOUNTAINS_FAR("skybox/layers/fase2/f2_1_montanas_lejanas.png", 1280, 363),
    SYNCING_MOUNTAINS_NEAR("skybox/layers/fase2/f2_2_montanas_cercanas.png", 1280, 363),
    SYNCING_MIST("skybox/layers/fase2/f2_3_neblina.png", 1536, 420),
    SYNCING_STAR("skybox/layers/fase2/f2_7_estrella.png", 256, 256),
    SYNCING_MOON("skybox/layers/fase2/f2_6_luna.png", 640, 636),
    AWAKENING_PEAKS("skybox/layers/fase3/f3_1_picos.png", 1400, 483),
    AWAKENING_CLOUD_BIG("skybox/layers/fase3/f3_3_nube_grande.png", 1037, 479),
    AWAKENING_CLOUD_LONG("skybox/layers/fase3/f3_4_nube_larga.png", 1126, 399),
    ;

    val aspect: Float get() = heightPx.toFloat() / widthPx
}

/**
 * One piece in the sky: where it is, seen from the user, and how big.
 *
 * [azimuthDeg] is the direction around the user, as in `docs/skybox-map.md`: 0 straight ahead, positive to the right,
 * ±180 behind. [elevationDeg] is above (+) or below (−) the eyes. [distanceM] is how far from the user, and [widthM]
 * how wide the piece is there; its height follows the image. [mirror] flips it left-right, so one image can show
 * up twice without looking like a copy.
 */
data class SkyProp(
    val sprite: SkySprite,
    val azimuthDeg: Float,
    val elevationDeg: Float,
    val distanceM: Float,
    val widthM: Float,
    val mirror: Boolean = false,
)

/** The four corners of a piece in space, and where it is centred. Positions are meters from the eyes. */
class PropQuad(
    val center: FloatArray,
    /** Top-left, top-right, bottom-left, bottom-right, relative to [center], as seen from the user. */
    val corners: Array<FloatArray>,
    /** The (u, v) of each corner, in the engine's texture convention, in the same order as [corners]. */
    val uvs: Array<FloatArray>,
)

object SkyProps {
    /**
     * The moons of the first two skies: where each one was painted (`docs/skybox-map.md`), now a round piece of its own.
     * Both the same size ([MOON_WIDTH_M] at the same distance): the first was 8 m wide, then halved.
     */
    const val MOON_WIDTH_M = 4f
    val MOON_GROUNDING = SkyProp(SkySprite.GROUNDING_MOON, azimuthDeg = 65f, elevationDeg = 35f, distanceM = 29f, widthM = MOON_WIDTH_M)
    val MOON_SYNCING = SkyProp(SkySprite.SYNCING_MOON, azimuthDeg = -36f, elevationDeg = 58f, distanceM = 29f, widthM = MOON_WIDTH_M)

    /**
     * The first sky, Grounding: a ring of low clouds around the platform so the eye settles on the ground, and only
     * a few small clouds at the middle height. No stars: they come with the second sky.
     */
    val GROUNDING: List<SkyProp> = listOf(
        // Low clouds around the platform, nearer first. The bank is the filler; the big ones are the accents.
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 0f, elevationDeg = -17f, distanceM = 9f, widthM = 10f),
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 62f, elevationDeg = -19f, distanceM = 10f, widthM = 12f, mirror = true),
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 128f, elevationDeg = -16f, distanceM = 9f, widthM = 10f),
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 190f, elevationDeg = -20f, distanceM = 10f, widthM = 12f, mirror = true),
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 252f, elevationDeg = -17f, distanceM = 9f, widthM = 10f),
        SkyProp(SkySprite.GROUNDING_CLOUD_BANK, azimuthDeg = 312f, elevationDeg = -19f, distanceM = 10f, widthM = 12f),
        SkyProp(SkySprite.GROUNDING_CLOUD_BIG, azimuthDeg = 32f, elevationDeg = -12f, distanceM = 15f, widthM = 14f),
        SkyProp(SkySprite.GROUNDING_CLOUD_BIG, azimuthDeg = 160f, elevationDeg = -11f, distanceM = 16f, widthM = 15f, mirror = true),
        SkyProp(SkySprite.GROUNDING_CLOUD_BIG, azimuthDeg = 282f, elevationDeg = -13f, distanceM = 15f, widthM = 14f),
        SkyProp(SkySprite.GROUNDING_CLOUD_LONG, azimuthDeg = -35f, elevationDeg = -9f, distanceM = 18f, widthM = 16f),
        SkyProp(SkySprite.GROUNDING_CLOUD_LONG, azimuthDeg = 98f, elevationDeg = -8f, distanceM = 19f, widthM = 17f, mirror = true),
        SkyProp(SkySprite.GROUNDING_CLOUD_LONG, azimuthDeg = 222f, elevationDeg = -9f, distanceM = 18f, widthM = 16f),

        // The few at the middle height: small and far, so they only hint at depth.
        SkyProp(SkySprite.GROUNDING_CLOUD_SMALL, azimuthDeg = -70f, elevationDeg = 12f, distanceM = 24f, widthM = 9f),
        SkyProp(SkySprite.GROUNDING_CLOUD_SMALL, azimuthDeg = 150f, elevationDeg = 18f, distanceM = 26f, widthM = 10f, mirror = true),

        // The moon, where the painting had it (to the right and up), as a piece of its own so it is round: about 16 deg
        // across. The sky behind no longer has it.
        MOON_GROUNDING,
    )

    /**
     * The second sky, Syncing: a deep night, and the only one with stars, twinkling all over its upper half
     * ([TwinkleStars]); two rings of violet mountains around the platform,
     * the far ones paler and the near ones darker and lower, with a big, soft, bluish mist between and below them. No
     * clouds. The mountains fade into the mist at their feet, so they have no base.
     */
    val SYNCING: List<SkyProp> = listOf(
        // The moon, high and to the left as the painting had it, smaller than the first: about 11 deg across. The
        // twinkling stars keep clear of it.
        MOON_SYNCING,

        // Far mountains: a full turn of six, wide enough to overlap.
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 0f, elevationDeg = -16f, distanceM = 28f, widthM = 34f),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 60f, elevationDeg = -17f, distanceM = 28f, widthM = 34f, mirror = true),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 120f, elevationDeg = -15f, distanceM = 28f, widthM = 34f),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 180f, elevationDeg = -16f, distanceM = 28f, widthM = 34f, mirror = true),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 240f, elevationDeg = -17f, distanceM = 28f, widthM = 34f),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_FAR, azimuthDeg = 300f, elevationDeg = -15f, distanceM = 28f, widthM = 34f, mirror = true),

        // Mist along the foot of the far mountains.
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 20f, elevationDeg = -12f, distanceM = 22f, widthM = 34f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 140f, elevationDeg = -12f, distanceM = 22f, widthM = 34f, mirror = true),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 260f, elevationDeg = -12f, distanceM = 22f, widthM = 34f),

        // Near mountains: five, offset from the far ones so the two rings interlock; darker, closer and lower.
        SkyProp(SkySprite.SYNCING_MOUNTAINS_NEAR, azimuthDeg = 30f, elevationDeg = -24f, distanceM = 16f, widthM = 24f, mirror = true),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_NEAR, azimuthDeg = 102f, elevationDeg = -25f, distanceM = 16f, widthM = 24f),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_NEAR, azimuthDeg = 174f, elevationDeg = -23f, distanceM = 16f, widthM = 24f, mirror = true),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_NEAR, azimuthDeg = 246f, elevationDeg = -25f, distanceM = 16f, widthM = 24f),
        SkyProp(SkySprite.SYNCING_MOUNTAINS_NEAR, azimuthDeg = 318f, elevationDeg = -23f, distanceM = 16f, widthM = 24f, mirror = true),

        // Mist at the foot of the near ones, close around the platform.
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 0f, elevationDeg = -18f, distanceM = 12f, widthM = 26f, mirror = true),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 72f, elevationDeg = -18f, distanceM = 12f, widthM = 26f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 144f, elevationDeg = -18f, distanceM = 12f, widthM = 26f, mirror = true),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 216f, elevationDeg = -18f, distanceM = 12f, widthM = 26f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 288f, elevationDeg = -18f, distanceM = 12f, widthM = 26f, mirror = true),

        // A low ring just behind the platform's edge (about -39 deg from the eyes), to fill what is left between
        // the near mountains and the platform.
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 0f, elevationDeg = -34f, distanceM = 8f, widthM = 16f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 60f, elevationDeg = -36f, distanceM = 8f, widthM = 16f, mirror = true),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 120f, elevationDeg = -33f, distanceM = 8f, widthM = 16f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 180f, elevationDeg = -36f, distanceM = 8f, widthM = 16f, mirror = true),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 240f, elevationDeg = -34f, distanceM = 8f, widthM = 16f),
        SkyProp(SkySprite.SYNCING_MIST, azimuthDeg = 300f, elevationDeg = -35f, distanceM = 8f, widthM = 16f, mirror = true),
    ) + TwinkleStars.stars

    /**
     * The third sky, Awakening: a golden dusk. A turn of violet peaks far away, a big cumulus rising behind the ridge and a small long cloud high up, and nothing across the sun (azimuth 59°, elevation 2°).
     */
    val AWAKENING: List<SkyProp> = listOf(
        // Peaks: six, a turn all the way round, with their feet below the horizon so none rises to the sun.
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 0f, elevationDeg = -18f, distanceM = 30f, widthM = 36f),
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 60f, elevationDeg = -19f, distanceM = 30f, widthM = 36f, mirror = true),
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 120f, elevationDeg = -18f, distanceM = 30f, widthM = 36f),
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 180f, elevationDeg = -19f, distanceM = 30f, widthM = 36f, mirror = true),
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 240f, elevationDeg = -18f, distanceM = 30f, widthM = 36f),
        SkyProp(SkySprite.AWAKENING_PEAKS, azimuthDeg = 300f, elevationDeg = -19f, distanceM = 30f, widthM = 36f, mirror = true),

        // The clouds follow the reference design of this sky, placed relative to the sun (the reference's horizon sits
        // lower than this sky's, so absolute angles do not carry over). Two of them: the big cumulus ahead and to the
        // left, which rises from behind the ridge with its flat base hidden (it is beyond the peaks, at 30 m, so they draw
        // over its foot), and a small long cloud high up.
        SkyProp(SkySprite.AWAKENING_CLOUD_BIG, azimuthDeg = -26f, elevationDeg = -4f, distanceM = 36f, widthM = 48f, mirror = true),
        SkyProp(SkySprite.AWAKENING_CLOUD_LONG, azimuthDeg = 35f, elevationDeg = 42f, distanceM = 36f, widthM = 30f),
    )

    /** The pieces that belong to [phase]'s sky. */
    fun forPhase(phase: Phase): List<SkyProp> = when (phase) {
        Phase.GROUNDING -> GROUNDING
        Phase.SYNCING -> SYNCING
        Phase.AWAKENING -> AWAKENING
    }

    /** The unit direction of an azimuth and elevation (x right, y up, z back), the same convention as [SkyMesh.direction]. */
    fun direction(azimuthDeg: Float, elevationDeg: Float): FloatArray {
        val az = Math.toRadians(azimuthDeg.toDouble())
        val el = Math.toRadians(elevationDeg.toDouble())
        return floatArrayOf((sin(az) * cos(el)).toFloat(), sin(el).toFloat(), (-cos(az) * cos(el)).toFloat())
    }

    /**
     * Lays [prop] out in space around eyes at the origin: a flat rectangle at [SkyProp.distanceM], turned to face the
     * user, with its top edge up and its left-right edge level (never rolled). Seen from the user it reads as an
     * ordinary picture, left to right, top to bottom.
     */
    fun quad(prop: SkyProp): PropQuad {
        val d = direction(prop.azimuthDeg, prop.elevationDeg)
        val center = floatArrayOf(d[0] * prop.distanceM, d[1] * prop.distanceM, d[2] * prop.distanceM)

        // Right: level, to the user's right of this direction. Up: perpendicular to both, tilted with the elevation.
        val az = Math.toRadians(prop.azimuthDeg.toDouble())
        val right = floatArrayOf(cos(az).toFloat(), 0f, sin(az).toFloat())
        val toUser = floatArrayOf(-d[0], -d[1], -d[2])
        val up = cross(toUser, right)

        val halfW = prop.widthM / 2f
        val halfH = prop.widthM * prop.sprite.aspect / 2f
        fun corner(sx: Float, sy: Float) = floatArrayOf(
            right[0] * halfW * sx + up[0] * halfH * sy,
            right[1] * halfW * sx + up[1] * halfH * sy,
            right[2] * halfW * sx + up[2] * halfH * sy,
        )
        val left = if (prop.mirror) 1f else 0f
        val rightU = 1f - left
        return PropQuad(
            center = center,
            corners = arrayOf(corner(-1f, 1f), corner(1f, 1f), corner(-1f, -1f), corner(1f, -1f)),
            // The engine samples v = 0 at the bottom row of the image (see SkyMesh.textureV).
            uvs = arrayOf(
                floatArrayOf(left, SkyMesh.textureV(0f)), floatArrayOf(rightU, SkyMesh.textureV(0f)),
                floatArrayOf(left, SkyMesh.textureV(1f)), floatArrayOf(rightU, SkyMesh.textureV(1f)),
            ),
        )
    }

    private fun cross(a: FloatArray, b: FloatArray): FloatArray {
        val x = a[1] * b[2] - a[2] * b[1]
        val y = a[2] * b[0] - a[0] * b[2]
        val z = a[0] * b[1] - a[1] * b[0]
        val length = sqrt(x * x + y * y + z * z)
        return floatArrayOf(x / length, y / length, z / length)
    }
}
