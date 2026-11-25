package com.pico.theelectricfactory.vibelab.meditation

/**
 * The gradient behind everything, which is what the user sees in the intro before the first sky has come in (and again
 * whenever the skies are faded out, as when they come back from Home). It replaces the plain black a Full space shows
 * where nothing is drawn. Pure maths, so it is tested on the JVM; `SkyBackdrop` turns it into a small generated texture.
 *
 * It is a vertical gradient from a deep night blue above to a lighter violet below, laid on the sphere by elevation so
 * that what the user sees looking ahead is the whole range, top to bottom, like a still picture of it: it runs between
 * [TOP_ELEVATION_DEG] and [BOTTOM_ELEVATION_DEG], and is flat beyond them.
 */
object Backdrop {
    /** The colour at the top, as red, green and blue from 0 to 255. */
    val TOP = intArrayOf(17, 14, 48)

    /** The colour at the bottom. */
    val BOTTOM = intArrayOf(55, 50, 106)

    /** Above this elevation the gradient has reached [TOP]; it stays that colour up to the zenith. */
    const val TOP_ELEVATION_DEG = 50f

    /** Below this elevation it has reached [BOTTOM]; it stays that colour down to the nadir. */
    const val BOTTOM_ELEVATION_DEG = -50f

    /** The size of the generated picture: as wide as it needs to be (the gradient does not change across), and tall enough not to band. */
    const val WIDTH_PX = 4
    const val HEIGHT_PX = 256

    /** How far down the gradient [elevationDeg] is, 0 at the top and 1 at the bottom. */
    fun progressAt(elevationDeg: Float): Float =
        ((TOP_ELEVATION_DEG - elevationDeg) / (TOP_ELEVATION_DEG - BOTTOM_ELEVATION_DEG)).coerceIn(0f, 1f)

    /** The colour looking [elevationDeg] above (negative: below) the eyes, as red, green and blue from 0 to 255. */
    fun colorAt(elevationDeg: Float): IntArray {
        val t = progressAt(elevationDeg)
        return IntArray(3) { c -> Math.round(TOP[c] + (BOTTOM[c] - TOP[c]) * t) }
    }

    /** The elevation a row of the generated picture is seen at: row 0 is the zenith, the last row the nadir. */
    fun elevationOfRow(row: Int, rows: Int = HEIGHT_PX): Float {
        require(rows > 1 && row in 0 until rows) { "row $row of $rows" }
        return 90f - 180f * row / (rows - 1)
    }

    /** The colour of a row of the generated picture. */
    fun colorOfRow(row: Int, rows: Int = HEIGHT_PX): IntArray = colorAt(elevationOfRow(row, rows))
}
