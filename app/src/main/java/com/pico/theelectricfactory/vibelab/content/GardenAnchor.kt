package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3

/**
 * Where the garden is: the parent of everything laid out round the user — the platform (with its petals), the balls of
 * light, the little gold lights, the butterflies and the 2D pieces in front of the skies. Each of those is written as if
 * the user stood at the origin facing -Z; the Stage's origin is not always where they stand, so [centreOnUser] moves
 * the whole garden under their feet and turns it the way they face, and the user is always in the middle of the
 * platform, on the mat. The skies (which follow the head) and the lights (which have only a direction) are not in it.
 */
class GardenAnchor {
    val entity: Entity = Entity().apply { setName("garden_anchor") }

    /** Puts [child] in the garden. */
    fun add(child: Entity) = entity.addChild(child)

    /**
     * Moves the garden under the user's feet and turns it the way they face, from the latest head reading. Call it at a
     * moment when the garden is not showing (the title screen, before the first sky comes in), so the move is not seen.
     */
    fun centreOnUser() {
        val head = HeadPose.position
        val yaw = HeadPose.yawDeg
        entity.components[TransformComponent::class.java]?.apply {
            position = Vector3(head.x, 0f, head.z)
            setQuaternion(EulerAngles(0f, yaw, 0f).toQuat())
        }
    }
}
