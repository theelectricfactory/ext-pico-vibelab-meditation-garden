package com.pico.theelectricfactory.vibelab.content

import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.theelectricfactory.vibelab.meditation.Gaze

/**
 * Where the user's head is and where it points, in the Stage's own coordinates (meters, +Y up, −Z the
 * way the user faced when the app opened). Written once per frame by [HeadPoseSystem]; read by whatever
 * has to follow or face the user. Until the SDK gives a reading it holds a plausible standing pose, so
 * nothing has to wait for it.
 */
object HeadPose {
    @Volatile var position: Vector3 = Vector3(0f, EYE_HEIGHT_M, 0f)
        private set

    @Volatile var forward: Vector3 = Vector3(0f, 0f, -1f)
        private set

    /** False until the SDK has given a reading. */
    @Volatile var tracked: Boolean = false
        private set

    /** Which way the head is turned about the vertical, in degrees: 0 straight ahead (−Z), positive to the left. */
    val yawDeg: Float get() = Gaze.yawDeg(forward.x, forward.z)

    /** How far the head is tilted up (positive) or down, in degrees. */
    val pitchDeg: Float get() = Gaze.pitchDeg(forward.x, forward.y, forward.z)

    internal fun update(head: Vector3, forward: Vector3) {
        this.position = head
        this.forward = forward
        tracked = true
    }

    internal fun lost() {
        tracked = false
    }
}

/**
 * Owns the SDK's head tracking for as long as the Stage is on screen. The SDK hands over the head in
 * the Stage's coordinates; [frame] is an entity at the origin of the scene, used to convert them.
 */
internal object HeadTracker {
    private var provider: HMDTrackingProvider? = null
    var frame: Entity? = null
        private set

    fun start(frame: Entity) {
        this.frame = frame
        val tracking = HMDTrackingProvider()
        tracking.start()
        provider = tracking
    }

    fun stop() {
        provider?.stop()
        provider = null
        frame = null
        HeadPose.lost()
    }

    /** The latest reading, or null when the SDK cannot give one (not in full space, no device, no reading yet). */
    fun latest(): com.pico.spatial.tracking.hmd.HMDPose? {
        val tracking = provider ?: return null
        if (tracking.supportState != DataProvider.SupportState.SUPPORTED) return null
        val pose = tracking.latestData.hmdPose
        // Before its first real reading the SDK reports a pose of exactly zero: not a head at the floor.
        val p = pose.position
        return if (p.x == 0f && p.y == 0f && p.z == 0f) null else pose
    }
}

/** Marks an entity that stays centred on the user's head (its position follows, its rotation does not). */
class FollowsHeadComponent : Component() {
    override fun clone(): Component = FollowsHeadComponent()
}

/**
 * Marks an entity laid out at standing eye height ([EYE_HEIGHT_M]) that rises and sinks with the user's head: when they
 * sit down it comes down with them, so the horizon stays at their eyes. Only its height follows, and slowly
 * ([HEIGHT_FOLLOW_S]); it does not move sideways, so it keeps its parallax.
 */
class FollowsHeadHeightComponent : Component() {
    override fun clone(): Component = FollowsHeadHeightComponent()
}

/** How quickly what follows the head's height catches up with it: about two thirds of the way in this many seconds. */
private const val HEIGHT_FOLLOW_S = 0.8f

/**
 * Reads the head every frame, publishes it as [HeadPose], moves everything that [FollowsHeadComponent] marks, and
 * raises or lowers everything that [FollowsHeadHeightComponent] marks.
 */
class HeadPoseSystem : System() {
    private var height: Float? = null

    override fun update(context: SceneUpdateContext) {
        val frame = HeadTracker.frame ?: return
        val pose = HeadTracker.latest()
        if (pose == null) {
            HeadPose.lost()
            return
        }
        val position = frame.convertPositionFrom(pose.position, null)
        val forward = frame.convertRotationFrom(pose.rotation, null).rotateVector(Vector3(0f, 0f, -1f))
        HeadPose.update(position, forward)

        val followers = context.scene.queryEntity(EntityQueryCondition.hasComponent(FollowsHeadComponent::class.java))
        for (entity in followers) entity.components[TransformComponent::class.java]?.position = position

        val eased = height?.let { it + (position.y - it) * (1f - kotlin.math.exp(-context.deltaTime / HEIGHT_FOLLOW_S)) } ?: position.y
        height = eased
        val risers = context.scene.queryEntity(EntityQueryCondition.hasComponent(FollowsHeadHeightComponent::class.java))
        for (entity in risers) entity.components[TransformComponent::class.java]?.position = Vector3(0f, eased - EYE_HEIGHT_M, 0f)

    }
}
