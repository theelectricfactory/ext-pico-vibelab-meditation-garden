package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.LightOrbs
import com.pico.theelectricfactory.vibelab.meditation.Sky

/** The bright centre of an orb, and the soft glow around it, in meters. */
private const val CORE_RADIUS_M = 0.012f
private const val HALO_RADIUS_M = 0.045f

/** The halo is the core's colour at this strength; both add to what is behind them. */
private const val HALO_STRENGTH = 0.22f

/**
 * Everything the orbs share: the two materials, the level they are easing toward and how long they
 * have been floating. It lives on the root entity [OrbSystem] looks for.
 */
class OrbCloudComponent(
    val orbs: List<Entity>,
    private val core: UnlitMaterial,
    private val halo: UnlitMaterial,
) : Component() {
    var targetLevel = 0f
    var level = 0f
    var seconds = 0f
    var litOrbs = -1
    private var lastColor = Triple(-1f, -1f, -1f)

    fun paint(look: LightOrbs.Look) {
        val color = Triple(look.red, look.green, look.blue)
        if (color == lastColor) return
        lastColor = color
        core.setBaseColor(Color4(look.red, look.green, look.blue, 1f))
        halo.setBaseColor(Color4(look.red * HALO_STRENGTH, look.green * HALO_STRENGTH, look.blue * HALO_STRENGTH, 1f))
    }

    override fun clone(): Component = this
}

/** One orb: which it is, and how switched-on it is (0 to 1). */
class OrbComponent(val index: Int) : Component() {
    var on = 0f

    override fun clone(): Component = OrbComponent(index).also { it.on = on }
}

/**
 * Floats every orb, once per frame, and lights or dims them as the look changes. What the orbs do is
 * [LightOrbs]; this only applies it.
 */
class OrbSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val clouds = context.scene.queryEntity(EntityQueryCondition.hasComponent(OrbCloudComponent::class.java))
        val dtMs = context.deltaTime * 1000f
        for (root in clouds) {
            val cloud = root.components[OrbCloudComponent::class.java] ?: continue
            cloud.seconds += context.deltaTime
            cloud.level = Sky.step(cloud.level, cloud.targetLevel, dtMs, LightOrbs.LEVEL_MS)
            val look = LightOrbs.lookAt(cloud.level)
            cloud.paint(look)
            val flare = ImpactSignal.reading.flare
            val scale = LightOrbs.scaleFor(BreathSignal.now(cloud.seconds), flare)

            var lit = 0
            for (orb in cloud.orbs) {
                val state = orb.components[OrbComponent::class.java] ?: continue
                state.on = Sky.step(state.on, LightOrbs.targetOn(state.index, look), dtMs, LightOrbs.SWITCH_MS)
                if (state.on <= 0f) {
                    if (orb.enabled) orb.enabled = false
                    continue
                }
                // At the gong of a phase they flare: they swell, brighten and are pushed out for a moment.
                val p = LightOrbs.pushed(LightOrbs.position(state.index, cloud.seconds, look), flare)
                // And they breathe: they swell and brighten as the breath fills, and ease back as it empties.
                orb.components[TransformComponent::class.java]?.apply {
                    position = Vector3(p.x, p.y, p.z)
                    setScaleVector(Vector3(LightOrbs.size(state.index) * scale))
                }
                orb.components[OpacityControllerComponent::class.java]?.opacity =
                    (Sky.opacity(state.on) * LightOrbs.twinkle(state.index, cloud.seconds) * LightOrbs.glowFor(scale)).coerceAtMost(1f)
                if (!orb.enabled) orb.enabled = true
                lit++
            }
            if (lit != cloud.litOrbs) {
                cloud.litOrbs = lit
            }
        }
    }
}

/** The balls of light. Create it, add [root] to the scene, and tell it the level with [setLevel]. */
class OrbCloud {
    var root: Entity? = null
        private set

    /** Builds [LightOrbs.COUNT] orbs, all switched off. Each is a bright core inside a soft halo. */
    fun build(): Entity {
        val core = UnlitMaterial.create(BlendingMode.ADD).apply { setDepthWrite(false) }
        val halo = UnlitMaterial.create(BlendingMode.ADD).apply { setDepthWrite(false) }
        val coreMesh = MeshResource.createSphere(CORE_RADIUS_M)
        val haloMesh = MeshResource.createSphere(HALO_RADIUS_M)

        val orbs = List(LightOrbs.COUNT) { index ->
            Entity().apply {
                setName("orb_$index")
                // Core and halo are children, so scaling the orb scales both together.
                components[TransformComponent::class.java]?.setScaleVector(Vector3(LightOrbs.size(index)))
                addChild(ModelEntity(coreMesh, core))
                addChild(ModelEntity(haloMesh, halo))
                components.set(OpacityControllerComponent(0f))
                components.set(OrbComponent(index))
                enabled = false
            }
        }
        val cloud = OrbCloudComponent(orbs, core, halo).also { it.paint(LightOrbs.lookAt(0f)) }
        val built = Entity().apply {
            setName("light_orbs")
            components.set(cloud)
            orbs.forEach { addChild(it) }
        }
        root = built
        return built
    }

    /** Where the orbs head: the phase as 0, 1 or 2. Remembered if called before [build]. */
    fun setLevel(level: Float) {
        pending = level
        root?.components?.get(OrbCloudComponent::class.java)?.targetLevel = level
    }

    private var pending = 0f

    /** Applies a level asked for before the orbs existed. */
    fun applyPending() {
        root?.components?.get(OrbCloudComponent::class.java)?.targetLevel = pending
    }
}
