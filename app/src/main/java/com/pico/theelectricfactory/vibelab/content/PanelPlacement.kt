package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.Gaze
import com.pico.theelectricfactory.vibelab.meditation.GazeFollow
import com.pico.theelectricfactory.vibelab.meditation.MeditationState
import com.pico.theelectricfactory.vibelab.meditation.PanelPlacementRule

/** How far from the user's head the panel is, always: standing or sitting, the distance does not change. */
internal const val PANEL_DISTANCE_M = 1.0f

/**
 * Puts the panel in front of where the user is looking, when a new screen appears (see [PanelPlacementRule]): placed
 * once, in one go — when whatever was there has already faded out and the new thing has not faded in. A screen then
 * stays where it is; the script is the exception, and [PanelFollowSystem] takes it round after the gaze.
 */
class PanelPlacer {
    private var panel: Entity? = null
    private var waitingState: MeditationState? = null

    /** Connects the panel entity. It stays hidden until it has been placed for the first time. */
    fun attach(entity: Entity) {
        entity.enabled = false
        panel = entity
        waitingState?.let { place(it) }
        waitingState = null
    }

    /** Puts the panel in front of the user's gaze right now, at the height that [state] asks for. */
    fun place(state: MeditationState) {
        val entity = panel
        if (entity == null) {
            waitingState = state
            return
        }
        val head = HeadPose.position
        val yaw = HeadPose.yawDeg
        val elevation = PanelPlacementRule.elevationDeg(state, HeadPose.pitchDeg)
        val at = Gaze.pointAt(Triple(head.x, head.y, head.z), yaw, elevation, PANEL_DISTANCE_M)
        entity.components[TransformComponent::class.java]?.apply {
            position = Vector3(at.first, at.second, at.third)
            setQuaternion(facingHead(at, head))
        }
        entity.enabled = true
        PanelFollow.placed(entity, yaw, elevation, head, at)
    }
}

/** The turn that makes the panel at [at] face [head] square on, from below or above as well as from the side. */
private fun facingHead(at: Triple<Float, Float, Float>, head: Vector3): Quat {
    val (yaw, pitch) = Gaze.facing(at, Triple(head.x, head.y, head.z))
    // Turned about the vertical first, then tilted about its own horizontal axis.
    return EulerAngles(0f, yaw, 0f).toQuat() * EulerAngles(pitch, 0f, 0f).toQuat()
}

/**
 * Keeps the panel turned to the user, always (a billboard), and takes the script after the gaze. Every screen is
 * turned every frame to face the head square on, wherever the user moves it; [active] is set from the state
 * ([PanelPlacementRule.followsGaze]) and, while it is, the panel also moves after the gaze. It starts from wherever the
 * panel was last placed. The other screens stay where they were put, except in height: they rise and sink with the head,
 * keeping the height they had against the eyes, so a user who sits down (or stands up) finds them at their eyes still.
 * The head it follows is eased, so small movements of it do not make the panel twitch.
 */
internal object PanelFollow {
    var active = false

    private var panel: Entity? = null
    private var gaze = GazeFollow.State(0f, 0f)
    private var head = Vector3(0f, 0f, 0f)
    private var at = Triple(0f, 0f, 0f)

    /** How far above the eyes (below, if negative) the screen was put, in meters: it keeps it as the head moves. */
    private var aboveEyesM = 0f

    fun placed(entity: Entity, yawDeg: Float, elevationDeg: Float, head: Vector3, at: Triple<Float, Float, Float>) {
        panel = entity
        gaze = GazeFollow.State(yawDeg, elevationDeg)
        this.head = head
        this.at = at
        aboveEyesM = at.second - head.y
    }

    fun update(dtS: Float) {
        val entity = panel ?: return
        if (!HeadPose.tracked) return
        val now = HeadPose.position
        head = Vector3(GazeFollow.ease(head.x, now.x, dtS), GazeFollow.ease(head.y, now.y, dtS), GazeFollow.ease(head.z, now.z, dtS))
        if (active) {
            gaze = GazeFollow.step(gaze, HeadPose.yawDeg, HeadPose.pitchDeg, dtS)
            at = Gaze.pointAt(Triple(head.x, head.y, head.z), gaze.yawDeg, gaze.pitchDeg, PANEL_DISTANCE_M)
        } else {
            at = Triple(at.first, head.y + aboveEyesM, at.third)
        }
        entity.components[TransformComponent::class.java]?.apply {
            position = Vector3(at.first, at.second, at.third)
            setQuaternion(facingHead(at, head))
        }
    }
}

/** Turns the panel to the user, and moves the script after the gaze, once per frame (see [PanelFollow]). */
class PanelFollowSystem : System() {
    override fun update(context: SceneUpdateContext) = PanelFollow.update(context.deltaTime)
}
