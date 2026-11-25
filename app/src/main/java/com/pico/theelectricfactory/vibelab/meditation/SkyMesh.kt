package com.pico.theelectricfactory.vibelab.meditation

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A sphere's geometry as plain arrays: `positions` and `uvs` hold one vertex per (x, y, z) and
 * (u, v) group, and every three `indices` make a triangle. The uvs are in the engine's convention,
 * see [SkyMesh.textureV].
 */
class SphereMesh(val positions: FloatArray, val uvs: FloatArray, val indices: IntArray) {
    val vertexCount: Int get() = positions.size / 3
}

/**
 * The geometry of a sky sphere, built here rather than taken from the SDK so the way the panorama
 * wraps around the user is explicit.
 *
 * The mapping, for a user standing at the centre facing −Z (where a Stage puts "forward"):
 * - The **centre of the image** (u = 0.5, v = 0.5) is straight ahead, at eye level.
 * - **u grows to the user's right**; the left and right edges of the image meet behind them.
 * - The **top of the image** (v = 0) is straight up; the bottom (v = 1) is straight down.
 *
 * Each image row is one elevation and each column one direction, both linear (equirectangular).
 */
object SkyMesh {

    /**
     * The direction a texture coordinate is shown in, as a unit vector (x right, y up, z back).
     * See the class comment for the mapping.
     */
    fun direction(u: Float, v: Float): FloatArray {
        val azimuth = (u - 0.5) * 2 * PI   // 0 ahead, positive to the right
        val elevation = (0.5 - v) * PI     // 0 at eye level, positive up
        val flat = cos(elevation)
        return floatArrayOf(
            (sin(azimuth) * flat).toFloat(),
            sin(elevation).toFloat(),
            (-cos(azimuth) * flat).toFloat(),
        )
    }

    /**
     * The texture coordinate the engine needs for an image row [imageV] (0 = top of the image).
     * The engine samples v = 0 at the **bottom** row, so it is flipped: without
     * the flip the sky shows upside down.
     */
    fun textureV(imageV: Float): Float = 1f - imageV

    /**
     * A latitude–longitude sphere of [radius] meters around the origin, [columns] around and [rows]
     * from top to bottom. The seam column is duplicated so u runs cleanly from 0 to 1. Triangles are
     * wound to face the centre, where the user is.
     */
    fun build(radius: Float, columns: Int = 64, rows: Int = 32): SphereMesh {
        require(radius > 0f && columns >= 3 && rows >= 2) { "Invalid sphere" }
        val stride = columns + 1
        val vertexCount = stride * (rows + 1)
        val positions = FloatArray(vertexCount * 3)
        val uvs = FloatArray(vertexCount * 2)

        for (row in 0..rows) {
            for (col in 0..columns) {
                val k = row * stride + col
                val u = col.toFloat() / columns
                val v = row.toFloat() / rows
                val d = direction(u, v)
                positions[k * 3] = d[0] * radius
                positions[k * 3 + 1] = d[1] * radius
                positions[k * 3 + 2] = d[2] * radius
                uvs[k * 2] = u
                uvs[k * 2 + 1] = textureV(v)
            }
        }

        // Seen from the centre, columns go left → right and rows top → bottom, like a screen.
        // Counter-clockwise from there means the triangles face the user.
        val indices = IntArray(columns * rows * 6)
        var i = 0
        for (row in 0 until rows) {
            for (col in 0 until columns) {
                val topLeft = row * stride + col
                val topRight = topLeft + 1
                val bottomLeft = topLeft + stride
                val bottomRight = bottomLeft + 1
                indices[i++] = topLeft; indices[i++] = bottomLeft; indices[i++] = bottomRight
                indices[i++] = topLeft; indices[i++] = bottomRight; indices[i++] = topRight
            }
        }
        return SphereMesh(positions, uvs, indices)
    }
}
