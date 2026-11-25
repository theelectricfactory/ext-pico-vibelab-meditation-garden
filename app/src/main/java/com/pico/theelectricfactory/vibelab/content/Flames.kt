package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.math.Color4
import com.pico.theelectricfactory.vibelab.meditation.Flicker

private const val TAG = "Flames"

/** Marks the flames and keeps what the flicker needs: their material and the glow it started with. */
class FlameFlickerComponent(val material: PhysicallyBasedMaterial, val base: Color4) : Component() {
    var seconds = 0f

    override fun clone(): Component = FlameFlickerComponent(material, base).also { it.seconds = seconds }
}

/**
 * Starts the flicker on the node that holds the candle flames. The five flames are one mesh with one
 * material, so they breathe together; only the glow changes, nothing moves. Returns false (and logs
 * why) if the node or its material is not what the model is expected to have.
 */
internal fun startFlameFlicker(garden: Entity): Boolean {
    val flames = garden.findEntity(PlatformNodes.CANDLE_FLAMES)
    if (flames == null) {
        Log.w(TAG, "no '${PlatformNodes.CANDLE_FLAMES}' node, the flames do not flicker")
        return false
    }
    val material = flames.components[ModelComponent::class.java]?.materials?.get(0)
    if (material !is PhysicallyBasedMaterial) {
        Log.w(TAG, "the flames' material is ${material?.javaClass?.simpleName}, not a PhysicallyBasedMaterial: no flicker")
        return false
    }
    val base = material.getEmissiveColor()
    flames.components.set(FlameFlickerComponent(material, base))
    return true
}

/** Sets the glow of the flames every frame from [Flicker]. */
class FlameFlickerSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val flames = context.scene.queryEntity(EntityQueryCondition.hasComponent(FlameFlickerComponent::class.java))
        for (flame in flames) {
            val flicker = flame.components[FlameFlickerComponent::class.java] ?: continue
            flicker.seconds += context.deltaTime
            val k = Flicker.intensity(flicker.seconds)
            val base = flicker.base
            flicker.material.setEmissiveColor(Color4(base.red * k, base.green * k, base.blue * k, base.alpha))
        }
    }
}
