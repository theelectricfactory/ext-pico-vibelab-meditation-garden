package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.MeditationDemo
import com.pico.theelectricfactory.vibelab.meditation.PetalFlight

private const val TAG = "Petals"

/**
 * One flying petal: which one it is, where it started on its flower, and how long it has been in the
 * air. [flyingForMs] is -1 while it is landed (hidden, waiting on its flower).
 */
class PetalFlightComponent(val index: Int, val start: Vector3, val burstSet: Int = -1) : Component() {
    var flyingForMs = -1f

    override fun clone(): Component = PetalFlightComponent(index, start, burstSet).also { it.flyingForMs = flyingForMs }
}

/**
 * When the petals burst in this session, counted from when they were called ([PetalFlight.burstTimesMs]). Written when a
 * session starts; [PetalFlightSystem] reads it.
 */
object PetalBursts {
    @Volatile var timesMs: List<Long> = emptyList()
}

/**
 * Moves every flying petal, once per frame, and hides the ones that are landed or lost. The flight
 * itself is [PetalFlight]; this only applies it. Distances are divided by the platform's scale and
 * turned by its yaw because the petals are children of the platform, which is shown at
 * [PLATFORM_SCALE] and turned by [PLATFORM_YAW_DEG].
 */
class PetalFlightSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val petals = context.scene.queryEntity(EntityQueryCondition.hasComponent(PetalFlightComponent::class.java))
        for (petal in petals) {
            val flight = petal.components[PetalFlightComponent::class.java] ?: continue
            if (flight.flyingForMs < 0f) {
                if (petal.enabled) petal.enabled = false
                continue
            }
            flight.flyingForMs += context.deltaTime * 1000f

            val pose =
                if (flight.burstSet < 0) PetalFlight.pose(flight.index, flight.flyingForMs, MeditationDemo.TIME_SCALE)
                else PetalFlight.burstPose(flight.burstSet, flight.index, flight.flyingForMs, PetalBursts.timesMs)
            if (!pose.visible) {
                if (petal.enabled) petal.enabled = false
                continue
            }
            val (sideX, sideZ) = PetalFlight.toLocalSideways(pose.dx, pose.dz, PLATFORM_YAW_DEG)
            petal.components[TransformComponent::class.java]?.apply {
                position = Vector3(
                    flight.start.x + PetalFlight.toLocal(sideX, PLATFORM_SCALE),
                    flight.start.y + PetalFlight.toLocal(pose.dy, PLATFORM_SCALE),
                    flight.start.z + PetalFlight.toLocal(sideZ, PLATFORM_SCALE),
                )
                eulerAngles = EulerAngles(0f, pose.yawDeg, 0f)
            }
            petal.components[OpacityControllerComponent::class.java]?.opacity = pose.opacity
            if (!petal.enabled) petal.enabled = true
        }
    }
}

/**
 * The petals that rise: [PetalFlight.POOL] **copies**, three of each of the flowers' fourteen petals, added
 * beside the originals so the flowers keep every petal. The copies start exactly where their originals
 * are, hidden, and fly when told to; the flight itself, including when each one leaves and when a lost
 * one is used again, is [PetalFlight]. [setFlying] can be called before the petals exist: it is remembered.
 */
class PetalFlock {
    private val petals = mutableListOf<Entity>()
    private var flying = false

    /**
     * Clones the petals of [platform] and adds the copies to it, hidden: the [PetalFlight.POOL] that fly all the while,
     * and [PetalFlight.BURST_SETS] sets of [PetalFlight.BURST_PETALS] more that only rise when the script speaks of
     * the petals. Call once the model is loaded.
     */
    fun attachTo(platform: Entity) {
        for (index in 0 until PetalFlight.POOL) {
            addCopy(platform, PlatformNodes.PETALS_IN_LAUNCH_ORDER[PetalFlight.originalOf(index)], "flight_$index", index, burstSet = -1)
        }
        for (set in 0 until PetalFlight.BURST_SETS) for (copy in 0 until PetalFlight.BURST_PETALS) {
            addCopy(platform, PlatformNodes.PETALS_IN_LAUNCH_ORDER[PetalFlight.burstOriginalOf(copy)], "burst_${set}_$copy", copy, set)
        }
        setFlying(flying)
    }

    private fun addCopy(platform: Entity, name: String, label: String, index: Int, burstSet: Int) {
        val original = platform.findEntity(name)
        if (original == null) {
            Log.w(TAG, "petal '$name' not found in the model, skipped")
            return
        }
        // Not recursive: a petal is a single mesh. The copy has its own material and no parent.
        val copy = original.clone() ?: return
        copy.setName("${name}_$label")
        val start = original.components[TransformComponent::class.java]?.position ?: Vector3(0f, 0f, 0f)
        copy.components.set(OpacityControllerComponent(1f))
        copy.components.set(PetalFlightComponent(index, start, burstSet))
        copy.enabled = false
        platform.addChild(copy)
        petals += copy
    }

    /** Launches the petals, or lands them again and sends them back to their flowers. */
    fun setFlying(fly: Boolean) {
        flying = fly
        petals.forEach { petal ->
            val flight = petal.components[PetalFlightComponent::class.java] ?: return@forEach
            if (fly && flight.flyingForMs < 0f) flight.flyingForMs = 0f
            if (!fly) {
                flight.flyingForMs = -1f
                petal.enabled = false
            }
        }
    }
}
