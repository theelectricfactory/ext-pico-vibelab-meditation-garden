package com.pico.theelectricfactory.vibelab.content

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.SortAsUIElementComponent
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
import com.pico.theelectricfactory.vibelab.meditation.Backdrop
import com.pico.theelectricfactory.vibelab.meditation.Phase
import com.pico.theelectricfactory.vibelab.meditation.Sky
import com.pico.theelectricfactory.vibelab.meditation.SkyMesh
import com.pico.theelectricfactory.vibelab.meditation.SkyTargets
import kotlinx.coroutines.Deferred

private const val TAG = "Skybox"

/** Radius of the outermost sphere, in meters. */
private const val SKY_RADIUS = 39f

/** Each later sky is this much smaller, so it sits just in front of the one before it. */
private const val SKY_LAYER_SPACING = 0.5f

/**
 * Sorting bias for the fading layers, in meters. The engine sorts a transparent entity by where its
 * origin is — for a sky sphere that is the user's head, so without a bias the sky counted as the
 * nearest thing and was drawn after the panel, which then hid it (the panel's see-through quad
 * showed the base sky through a rectangle). Pushing the layers back by about their radius makes them
 * draw before the panel. Each later layer is a little less far back, so it draws after the one before.
 */
private const val SKY_SORT_BIAS = -SKY_RADIUS

/** A colour the third sky's picture is multiplied by, or null for none: a warm gold, so the sky (the
 * farthest thing) reads warm against the cold violet of the peaks in front of it (see the depth tint in SkyPropsLayer).
 * The first two skies keep their own colours. Set it back to null for the picture's own colours. */
private val AWAKENING_SKY_TINT: Color4? = Color4(1f, 0.9f, 0.68f, 1f)

/**
 * Eye level, in meters above the floor of the Stage. The sky is centred on it, so it is also the height
 * of the middle of the sphere — the horizon line of the panoramas — and the panel hangs at the same
 * height, straight in front of the user's eyes.
 */
internal const val EYE_HEIGHT_M = 1.5f

/** Where the sky starts, before the head tracking has given a reading: around a standing user's head. Then it follows the head. */
private val SKY_CENTER = Vector3(0f, EYE_HEIGHT_M, 0f)

/** Where the panorama of [phase] is in the assets. */
internal fun skyTexturePath(phase: Phase): String = SKY_TEXTURES.getValue(phase)

/** The panoramas, in the order the phases use them. They live in `app/src/main/assets/skybox/`. */
private val SKY_TEXTURES = mapOf(
    Phase.GROUNDING to "skybox/sky_1_grounding_v13.png",
    Phase.SYNCING to "skybox/sky_2_syncing_BG.png",
    Phase.AWAKENING to "skybox/sky_3_awakening_v10.png",
)

/**
 * A sphere mesh whose texture mapping is defined by [SkyMesh] — image centre ahead, top straight up,
 * edges meeting behind — instead of whatever `MeshResource.createSphere` uses, which is undocumented.
 */
private fun skySphere(radius: Float): MeshResource {
    val sphere = SkyMesh.build(radius)
    val positions = List(sphere.vertexCount) { k ->
        Vector3(sphere.positions[k * 3], sphere.positions[k * 3 + 1], sphere.positions[k * 3 + 2])
    }
    val uvs = List(sphere.vertexCount) { k -> Vector2(sphere.uvs[k * 2], sphere.uvs[k * 2 + 1]) }
    return MeshResource.createWithMeshModel(
        model = MeshModel(positions = positions, triangleIndices = sphere.indices.toList(), uv0 = uvs),
        bounds = BoundingBox(center = Vector3(0f, 0f, 0f), halfExtent = Vector3(radius, radius, radius)),
        name = "sky_sphere",
    )
}

/**
 * How far in the second and third skies are, 0 to 1, as shown (eased like their opacity). [SkyFadeSystem] writes it
 * every frame; things that change with the phase, like the tone of the garden's light, follow it so they move at the
 * same pace as the sky.
 *
 * It outlives the Stage (opening the app again can reuse the same process), so a new scene must start it from
 * nothing with [reset]: left at the last session's values, the first sky would read as already shown and the
 * [SkyBackdrop] would be switched off behind the title.
 */
object SkyProgress {
    /** The first sky, which is what covers the [SkyBackdrop]. */
    var grounding = 0f
    var syncing = 0f
    var awakening = 0f

    fun reset() {
        grounding = 0f
        syncing = 0f
        awakening = 0f
    }
}

/**
 * Where a fading sky layer is heading, and how far along it is. Read by [SkyFadeSystem]. It takes [fadeMs] to come in
 * and [fadeOutMs] to go out (the same unless told otherwise).
 */
class SkyFadeComponent(var target: Float, val fadeMs: Long, val fadeOutMs: Long = fadeMs) : Component() {
    var progress = 0f

    override fun clone(): Component = SkyFadeComponent(target, fadeMs, fadeOutMs).also { it.progress = progress }
}

/**
 * Walks every fading sky layer toward its target, once per frame, and sets its opacity. A layer that
 * is fully faded out is disabled, so it costs nothing to draw.
 */
class SkyFadeSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val layers = context.scene.queryEntity(EntityQueryCondition.hasComponent(SkyFadeComponent::class.java))
        for (layer in layers) {
            val fade = layer.components[SkyFadeComponent::class.java] ?: continue
            val ms = Sky.fadeMs(fade.progress, fade.target, fade.fadeMs, fade.fadeOutMs)
            val next = Sky.step(fade.progress, fade.target, context.deltaTime * 1000f, ms)
            if (next == fade.progress) continue
            fade.progress = next
            when (layer.getName()) {
                "sky_grounding" -> SkyProgress.grounding = Sky.opacity(next)
                "sky_syncing" -> SkyProgress.syncing = Sky.opacity(next)
                "sky_awakening" -> SkyProgress.awakening = Sky.opacity(next)
            }
            layer.components[OpacityControllerComponent::class.java]?.opacity = Sky.opacity(next)
            layer.enabled = next > 0f
        }
        // The backdrop is only drawn while the first sky does not yet cover it completely.
        val backdrops = context.scene.queryEntity(EntityQueryCondition.hasComponent(BackdropComponent::class.java))
        val needed = SkyProgress.grounding < 1f
        for (backdrop in backdrops) if (backdrop.enabled != needed) backdrop.enabled = needed
    }
}

/** Marks the backdrop, so [SkyFadeSystem] can switch it off once the first sky has covered it. */
class BackdropComponent : Component() {
    override fun clone(): Component = BackdropComponent()
}

/** The backdrop is a sphere a little inside the skies, and drawn before all of them. */
private const val BACKDROP_RADIUS = SKY_RADIUS - 2f
private const val BACKDROP_SORT_BIAS = SKY_SORT_BIAS - 1f

/**
 * The gradient behind everything: a deep blue above to a violet below ([Backdrop]), on a sphere round the user. It is
 * what shows in the intro, in place of the black a Full space has where nothing is drawn, and again whenever the skies
 * are faded out. It is generated here, as a 4 x 256 picture, so it costs nothing to ship; it is drawn first, behind
 * every sky, and switched off by [SkyFadeSystem] once the first sky covers it.
 */
class SkyBackdrop {
    private var texture: TextureResource? = null

    /** Builds the sphere, switched on and ready to be added to the scene. A new scene: no sky is shown yet. */
    fun build(): Entity {
        SkyProgress.reset()
        val bitmap = Bitmap.createBitmap(Backdrop.WIDTH_PX, Backdrop.HEIGHT_PX, Bitmap.Config.ARGB_8888)
        for (row in 0 until Backdrop.HEIGHT_PX) {
            val c = Backdrop.colorOfRow(row)
            val argb = Color.rgb(c[0], c[1], c[2])
            for (x in 0 until Backdrop.WIDTH_PX) bitmap.setPixel(x, row, argb)
        }
        val created = TextureResource.create(bitmap)
        texture = created
        val material = UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColorTexture(created)
            setCullingMode(MaterialCullingMode.NONE)
            setDepthWrite(false)
        }
        val sphere = ModelEntity(skySphere(BACKDROP_RADIUS), material)
        sphere.setName("sky_backdrop")
        sphere.components[TransformComponent::class.java]?.setPosition(SKY_CENTER)
        sphere.components.set(SortAsUIElementComponent(BACKDROP_SORT_BIAS))
        sphere.components.set(FollowsHeadComponent())
        sphere.components.set(BackdropComponent())
        return sphere
    }

    /** Releases the picture. Call when the Stage goes away. */
    fun close() {
        texture?.close()
        texture = null
    }
}

/**
 * The three skies: [skySphere] meshes seen from the inside, with an unlit panorama on each, and all
 * three fade. The first paints in over the gradient behind it as soon as it is ready, as the title screen fades away
 * — the Stage is Full, so nothing but the sky and the garden is drawn — and the second and third lie over it and fade
 * in as the meditation moves on. Each is made with [create] when its picture has been read, not all at the start.
 *
 * Each later sky is a slightly smaller sphere, so it is nearer the user, and [SKY_SORT_BIAS] keeps
 * the layers drawn first-to-last, and before the panel, however the user moves their head.
 */
class SkyLayers {
    private val textures = mutableListOf<TextureResource>()
    private var targets = SkyTargets(0f, 0f, 0f)
    private val layers = mutableMapOf<Phase, Entity>()
    private val followers = mutableListOf<Entity>()
    private val phaseFollowers = mutableListOf<Pair<Entity, Phase>>()

    /** Skies whose image could not be loaded (not in the app yet): they are skipped, and the rest carries on. */
    private val missing = mutableSetOf<Phase>()

    /** Tells the layers where to head. Safe to call before they have loaded. */
    fun applyTargets(next: SkyTargets) {
        targets = next
        layers.forEach { (phase, layer) -> layer.components.get(SkyFadeComponent::class.java)?.target = next.of(phase) }
        followers.forEach { it.components.get(SkyFadeComponent::class.java)?.target = next.grounding }
        phaseFollowers.forEach { (entity, phase) -> entity.components.get(SkyFadeComponent::class.java)?.target = Sky.presence(next, phase) }
    }

    /**
     * Makes [entity] fade in and out together with the first sky — shown with it, hidden with it —
     * taking [fadeMs] to come in and [fadeOutMs] to go out. It starts hidden, and if the sky is already in when it is
     * added it fades in at once, which is how the things that arrive after the sky are shown.
     */
    fun followGrounding(entity: Entity, fadeMs: Long, fadeOutMs: Long = fadeMs) {
        entity.components.set(OpacityControllerComponent(0f))
        entity.components.set(SkyFadeComponent(targets.grounding, fadeMs, fadeOutMs))
        entity.enabled = false
        followers += entity
    }

    /**
     * Makes [entity] belong to [phase]'s sky: it fades in with that sky and out when the next one comes over it
     * ([Sky.presence]), taking [fadeMs] to come in and [fadeOutMs] to go out. It starts hidden, and if the sky is
     * already in when it is added it fades in at once. Used for the clouds, mountains and stars of each phase.
     */
    fun followPhase(entity: Entity, phase: Phase, fadeMs: Long, fadeOutMs: Long = fadeMs) {
        entity.components.set(OpacityControllerComponent(0f))
        entity.components.set(SkyFadeComponent(Sky.presence(targets, phase), fadeMs, fadeOutMs))
        entity.enabled = false
        phaseFollowers += entity to phase
    }

    /** How far a layer's fade has got, 0 to 1. 0 until the layer exists. */
    fun progressOf(phase: Phase): Float =
        if (phase in missing) followers.firstOrNull()?.components?.get(SkyFadeComponent::class.java)?.progress ?: 0f
        else layers[phase]?.components?.get(SkyFadeComponent::class.java)?.progress ?: 0f

    /**
     * Makes the layer of [phase] from its [texture] (waiting for it if it is not read yet) and returns it for the caller
     * to add to the scene; null if the picture could not be loaded, and then this sky is skipped. The first sky paints in
     * over [revealMs]; the later ones change over [fadeMs].
     */
    suspend fun create(phase: Phase, texture: Deferred<TextureResource?>, revealMs: Long, fadeMs: Long): Entity? {
        val path = SKY_TEXTURES.getValue(phase)
        val loaded = texture.await()
        if (loaded == null) {
            Log.w(TAG, "could not load $path, this sky is skipped")
            missing += phase
            return null
        }
        textures += loaded
        val index = phase.ordinal

        val material = UnlitMaterial.create(BlendingMode.TRANSPARENT).apply {
            setBaseColorTexture(loaded)
            if (phase == Phase.AWAKENING) AWAKENING_SKY_TINT?.let { setBaseColor(it) }
            // From inside a sphere no face is ever seen from behind, so culling saves nothing;
            // turning it off means the winding convention cannot hide the sky.
            setCullingMode(MaterialCullingMode.NONE)
            setDepthWrite(false)
        }
        val layer = ModelEntity(skySphere(SKY_RADIUS - index * SKY_LAYER_SPACING), material)
        layer.setName("sky_${phase.name.lowercase()}")
        layer.components[TransformComponent::class.java]?.setPosition(SKY_CENTER)
        layer.components.set(SortAsUIElementComponent(SKY_SORT_BIAS + index * SKY_LAYER_SPACING))
        layer.components.set(OpacityControllerComponent(0f))
        layer.components.set(FollowsHeadComponent())
        layer.components.set(SkyFadeComponent(targets.of(phase), if (index == 0) revealMs else fadeMs))
        layer.enabled = false
        layers[phase] = layer
        return layer
    }

    /** Releases the textures. Call when the Stage goes away. */
    fun close() {
        textures.forEach { it.close() }
        textures.clear()
    }
}
