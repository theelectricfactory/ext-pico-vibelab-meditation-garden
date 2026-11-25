package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.math.Color4
import com.pico.theelectricfactory.vibelab.meditation.GardenLight

/** Marks a light of the garden whose tone follows the phase. [GardenLightSystem] looks for it. */
class GardenLightComponent : Component() {
    /** The tone last given to the light, so it is only set when it really changes. */
    var lastTone: FloatArray? = null

    override fun clone(): Component = GardenLightComponent()
}

/**
 * Gives every garden light the tone of the phase, once per frame: violet, then blue, then gold, changing at the
 * pace of the skies ([SkyProgress]). What the tone is, and how it blends, is [GardenLight.tint]; this only applies it.
 */
class GardenLightSystem : System() {
    override fun update(context: SceneUpdateContext) {
        val tone = GardenLight.tint(SkyProgress.syncing, SkyProgress.awakening)
        val lights = context.scene.queryEntity(EntityQueryCondition.hasComponent(GardenLightComponent::class.java))
        for (light in lights) {
            val marker = light.components[GardenLightComponent::class.java] ?: continue
            val last = marker.lastTone
            if (last != null && last.contentEquals(tone)) continue
            light.components[DirectionalLightComponent::class.java]?.color = Color4(tone[0], tone[1], tone[2], 1f)
            marker.lastTone = tone
        }
    }
}
