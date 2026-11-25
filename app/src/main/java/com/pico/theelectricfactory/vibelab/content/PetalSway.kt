package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.theelectricfactory.vibelab.meditation.PetalSway

private const val TAG = "PetalSway"

/** Marks a petal that sways on its flower; [index] picks its own beat. */
class PetalSwayComponent(val index: Int) : Component() {
    var seconds = 0f

    override fun clone(): Component = PetalSwayComponent(index).also { it.seconds = seconds }
}

/**
 * Makes the petals of the flowers sway. Call it **after** the flying copies have been cloned
 * ([PetalFlock.attachTo]), or the copies would inherit the sway and fight the flight for their rotation.
 * The petals are modelled upright with no rotation, so the sway is the whole rotation.
 */
internal fun startPetalSway(garden: Entity) {
    var started = 0
    PlatformNodes.ALL_PETALS.forEachIndexed { index, name ->
        val petal = garden.findEntity(name)
        if (petal == null) {
            Log.w(TAG, "petal '$name' not found, it does not sway")
            return@forEachIndexed
        }
        petal.components.set(PetalSwayComponent(index))
        started++
    }
}

/** Sets the tilt of every swaying petal each frame from [PetalSway]. */
class PetalSwaySystem : System() {
    override fun update(context: SceneUpdateContext) {
        val petals = context.scene.queryEntity(EntityQueryCondition.hasComponent(PetalSwayComponent::class.java))
        for (petal in petals) {
            val sway = petal.components[PetalSwayComponent::class.java] ?: continue
            sway.seconds += context.deltaTime
            val (x, z) = PetalSway.tiltDeg(sway.index, sway.seconds)
            petal.components[TransformComponent::class.java]?.eulerAngles = EulerAngles(x, 0f, z)
        }
    }
}
