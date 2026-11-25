package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.SkyProp
import com.pico.theelectricfactory.vibelab.meditation.SkyProps
import com.pico.theelectricfactory.vibelab.meditation.SkySprite
import com.pico.theelectricfactory.vibelab.meditation.TwinkleStars
import kotlinx.coroutines.Deferred

private const val TAG = "SkyProps"

/**
 * Depth by colour (aerial perspective), in the third sky only: each of its
 * 2D pieces is multiplied by a colour that depends on how far it is (its peaks at 30 m are the near, its clouds at 36 m
 * the far). The pieces of the first two skies keep their own colours. The nearest ([NEAR_M]) get [NEAR_TINT], a cold,
 * deep violet; the farthest ([FAR_M]) get [FAR_TINT], a warm amber and part see-through, so they melt into
 * the sky behind like things seen through haze. In between it blends evenly. Set [DEPTH_TINT] to false to show every
 * piece in its own colours.
 */
private const val DEPTH_TINT = true
private const val NEAR_M = 30f
private const val FAR_M = 36f
private val NEAR_TINT = floatArrayOf(0.6f, 0.32f, 0.9f, 1f) // r, g, b, a: cold, deep violet
private val FAR_TINT = floatArrayOf(1f, 0.86f, 0.62f, 0.65f) // warm amber, part see-through

private fun depthTint(sprite: SkySprite, distanceM: Float): Color4? {
    if (!DEPTH_TINT || !sprite.name.startsWith("AWAKENING_")) return null
    val t = ((distanceM - NEAR_M) / (FAR_M - NEAR_M)).coerceIn(0f, 1f)
    val c = FloatArray(4) { NEAR_TINT[it] + (FAR_TINT[it] - NEAR_TINT[it]) * t }
    return Color4(c[0], c[1], c[2], c[3])
}

/**
 * The 2D pieces in front of the sky: clouds and stars as transparent pictures hung around the user, at
 * different distances, so the sky has depth and moves a little against them when the user shifts their head.
 *
 * Where each one goes is [SkyProps]; this builds them. Each is a flat quad with an unlit, see-through
 * material, no depth writing (so a soft edge never cuts out what is behind it), and it is placed at its own
 * place in the Stage and does *not* follow the head: that is what gives the parallax. They are the sky's
 * furniture, not the sky, so they are drawn over it (they are nearer than its spheres, which the engine sorts back).
 *
 * A call to [build] makes one root with all the pieces it is given, which is what the caller fades. The pictures are
 * asked for ahead of time with [prefetch], which reads them in the background, so [build] finds them ready.
 */
class SkyPropsLayer {
    private val textures = mutableMapOf<SkySprite, TextureResource>()
    private val requests = mutableMapOf<SkySprite, Deferred<TextureResource?>>()

    /** Asks for the pictures of [sprites], in this order, to be read in the background. Asking again for one does nothing. */
    internal fun prefetch(queue: LoadQueue, sprites: Collection<SkySprite>) {
        for (sprite in sprites) requests.getOrPut(sprite) { queue.texture(sprite.path) }
    }

    /**
     * Returns a root holding one quad per piece of [props], centred on [eyes] (the middle of the sky). It waits for the
     * pictures if they are not read yet. A picture that cannot be loaded is skipped and logged; the rest carry on.
     */
    internal suspend fun build(props: List<SkyProp>, eyes: Vector3, queue: LoadQueue): Entity {
        val name = props.firstOrNull()?.sprite?.name?.lowercase() ?: "empty"
        // Laid out round standing eyes; it rises and sinks with the user's head, so sitting down does not leave it high.
        val root = Entity().apply {
            setName("sky_props_$name")
            components.set(FollowsHeadHeightComponent())
        }
        val loaded = mutableMapOf<SkySprite, TextureResource>()
        for (sprite in props.map { it.sprite }.distinct()) {
            val texture = requests.getOrPut(sprite) { queue.texture(sprite.path) }.await()
            if (texture == null) {
                Log.w(TAG, "${sprite.path} could not be loaded, its pieces are skipped")
                continue
            }
            textures[sprite] = texture
            loaded[sprite] = texture
        }
        // One material per picture and distance, since the tint depends on how far the piece is.
        val materials = mutableMapOf<Pair<SkySprite, Float>, UnlitMaterial>()
        fun materialFor(prop: SkyProp): UnlitMaterial? {
            val texture = loaded[prop.sprite] ?: return null
            return materials.getOrPut(prop.sprite to prop.distanceM) {
                UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
                    setBaseColorTexture(texture)
                    depthTint(prop.sprite, prop.distanceM)?.let { setBaseColor(it) }
                    // A flat picture is seen from one side, but this way the winding cannot hide it.
                    setCullingMode(MaterialCullingMode.NONE)
                    setDepthWrite(false)
                }
            }
        }
        var built = 0
        props.forEachIndexed { index, prop ->
            val material = materialFor(prop) ?: return@forEachIndexed
            val quad = SkyProps.quad(prop)
            val piece = ModelEntity(quadMesh(quad.corners, quad.uvs, prop.widthM, "sky_prop_$name$index"), material)
            piece.setName("sky_prop_${name}_$index")
            piece.components[TransformComponent::class.java]?.setPosition(
                Vector3(eyes.x + quad.center[0], eyes.y + quad.center[1], eyes.z + quad.center[2]),
            )
            // A star of the second sky twinkles: TwinkleSystem swells and shrinks it, about its own centre.
            if (prop.sprite == SkySprite.SYNCING_STAR) {
                val star = TwinkleStars.stars.indexOf(prop)
                if (star >= 0) piece.components.set(TwinkleComponent(star))
            }
            root.addChild(piece)
            built++
        }
        return root
    }

    /** Releases the pictures. Call when the Stage goes away. */
    fun close() {
        textures.values.forEach { it.close() }
        textures.clear()
        requests.clear()
    }

    /** A rectangle around its own origin, given by its four corners (top-left, top-right, bottom-left, bottom-right). */
    private fun quadMesh(corners: Array<FloatArray>, uvs: Array<FloatArray>, widthM: Float, name: String): MeshResource {
        val positions = corners.map { Vector3(it[0], it[1], it[2]) }
        val model = MeshModel(
            positions = positions,
            triangleIndices = listOf(0, 2, 3, 0, 3, 1),
            uv0 = uvs.map { Vector2(it[0], it[1]) },
        )
        val half = widthM / 2f
        return MeshResource.createWithMeshModel(
            model = model,
            bounds = BoundingBox(center = Vector3(0f, 0f, 0f), halfExtent = Vector3(half, half, half)),
            name = name,
        )
    }
}

/** Marks a twinkling star of the second sky: which one it is in [TwinkleStars.stars]. */
class TwinkleComponent(val index: Int) : Component() {
    override fun clone(): Component = TwinkleComponent(index)
}

/** Makes the stars of the second sky twinkle, once per frame: each swells and shrinks as [TwinkleStars.scale] says. */
class TwinkleSystem : System() {
    private var seconds = 0f

    override fun update(context: SceneUpdateContext) {
        seconds += context.deltaTime
        val stars = context.scene.queryEntity(EntityQueryCondition.hasComponent(TwinkleComponent::class.java))
        for (star in stars) {
            if (!star.enabled) continue
            val index = star.components[TwinkleComponent::class.java]?.index ?: continue
            star.components[TransformComponent::class.java]?.setScaleVector(Vector3(TwinkleStars.scale(index, seconds)))
        }
    }
}
