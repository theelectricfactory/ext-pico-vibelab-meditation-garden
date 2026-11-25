package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.EntityQueryCondition
import com.pico.spatial.core.ecs.SceneUpdateContext
import com.pico.spatial.core.ecs.System
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AnimationResource
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.ButterflyFlight

private const val TAG = "Butterflies"

/**
 * The butterflies, modelled and animated in Blender and exported as glTF: six rigs, each with its own wing-beat clip,
 * already eased in Blender, so it is played as it comes. The clips move only the wings; where a butterfly flies is
 * [ButterflyFlight], in code.
 */
internal const val BUTTERFLIES_ASSET = "asset://model/Butterflies_V5.glb"

/**
 * The node names the butterfly model gives us, and the clip each rig plays. **Renaming them in Blender breaks the code
 * that looks them up**.
 */
internal object ButterflyNodes {
    /** The clip each rig plays, in the order the code flies them: rig `butterfly1` plays the first, and so on. */
    val CLIPS = listOf(
        "butterfly1_Fly_Loop",
        "butterfly2_Float_Loop",
        "butterfly3_Float_Lazy8",
        "butterfly4_Float_FlapGlide",
        "butterfly5_Float_Circle",
        "butterfly6_Fly_Circle",
    )

    fun rig(index: Int) = "butterfly${index + 1}"
    fun clip(index: Int) = CLIPS[index]

    /**
     * Each rig node comes with its own rotation (Blender's axes, and how the butterfly was posed) and scale (its size),
     * which the code keeps and flies on top of. Posed that way, the head does not point along +Z but about 19° off it,
     * turned about the vertical: this is the turn about Y that brings it onto +Z. The head is the end of the body away
     * from the `tail` bone.
     */
    const val REST_HEAD_FIX_YAW_DEG = 18.96f

    /**
     * Which way the butterflies' heads point once [REST_HEAD_FIX_YAW_DEG] is applied: +1 along +Z, -1 along -Z.
     * If they fly backwards, make it -1 (it turns them all).
     */
    const val HEAD_ALONG_Z = 1f
}

/**
 * One butterfly: which it is, its skinned meshes (wings, body, antennae) with the wing-beat clip each one plays, the
 * rotation and scale its rig came with ([rest], [size]), and how long it has been called for. [calledForMs] is -1 while
 * it is put away (hidden).
 */
class ButterflyComponent(
    val index: Int,
    val clips: List<Pair<Entity, AnimationResource>>,
    val rest: Quat,
    val size: Vector3,
) : Component() {
    var calledForMs = -1f
    var beating = false

    override fun clone(): Component = this
}

/**
 * Flies every butterfly that has been called, once per frame, and hides the rest. The flight is [ButterflyFlight];
 * this only applies it: it moves the rig, turns it to face where it is going, grows it in as it wakes, and starts its
 * own wing-beat clip the first time it shows (the SDK refuses to play a clip on a switched-off entity). Clips loop by
 * themselves; putting a butterfly away stops it.
 */
class ButterflySystem : System() {
    override fun update(context: SceneUpdateContext) {
        val butterflies = context.scene.queryEntity(EntityQueryCondition.hasComponent(ButterflyComponent::class.java))
        for (rig in butterflies) {
            val b = rig.components[ButterflyComponent::class.java] ?: continue
            if (b.calledForMs < 0f) {
                if (b.beating) {
                    b.clips.forEach { (mesh, _) -> mesh.stopAllAnimations() }
                    b.beating = false
                }
                if (rig.enabled) rig.enabled = false
                continue
            }
            b.calledForMs += context.deltaTime * 1000f
            val pose = ButterflyFlight.pose(b.index, b.calledForMs)
            if (!pose.visible) {
                // Not awake yet, or gone: hidden, and its wings still.
                if (b.beating && rig.enabled) {
                    b.clips.forEach { (mesh, _) -> mesh.stopAllAnimations() }
                    b.beating = false
                }
                if (rig.enabled) rig.enabled = false
                continue
            }
            rig.components[TransformComponent::class.java]?.apply {
                position = Vector3(pose.x, pose.y, pose.z)
                // First the pose it came with, turned about the vertical so its head lies along +Z or -Z
                // (ButterflyNodes.REST_HEAD_FIX_YAW_DEG, HEAD_ALONG_Z). Then turned so the head points where it is going:
                // a yaw turns -Z towards the heading, so +Z needs half a turn more. Then leaning into its turns (about the
                // body, Z) and tipping its head up as it climbs (about X); both signs follow the way the head points.
                val head = ButterflyNodes.HEAD_ALONG_Z
                val yaw = pose.headingYawDeg + (if (head > 0f) 180f else 0f)
                setQuaternion(
                    EulerAngles(0f, yaw, 0f).toQuat() *
                        EulerAngles(0f, 0f, pose.bankDeg * head).toQuat() *
                        EulerAngles(-pose.pitchDeg * head, 0f, 0f).toQuat() *
                        EulerAngles(0f, ButterflyNodes.REST_HEAD_FIX_YAW_DEG, 0f).toQuat() *
                        b.rest,
                )
                // Its own size, grown in and out by the flight.
                setScaleVector(Vector3(b.size.x * pose.scale, b.size.y * pose.scale, b.size.z * pose.scale))
            }
            if (!rig.enabled) rig.enabled = true
            if (!b.beating && b.clips.isNotEmpty()) {
                // Each butterfly at its own pace and from its own point in the beat, so no two beat together; all the
                // meshes of one butterfly (wings, body, antennae) at the same pace and point, so they move as one.
                for ((mesh, clip) in b.clips) {
                    mesh.playAnimation(clip).apply {
                        setSpeed(ButterflyFlight.wingSpeed(b.index))
                        setTime(ButterflyFlight.wingStartS(b.index) % getDuration().coerceAtLeast(0.01f))
                    }
                }
                b.beating = true
            }
        }
    }
}

/**
 * The butterflies: the six rigs of the model, each taken out and flown by code ([ButterflySystem]) while it plays its
 * own wing-beat clip. They are hidden until called with [setFlying], which can be called before the model is loaded:
 * it is remembered.
 */
class ButterflyFlock {
    private val rigs = mutableListOf<Entity>()
    private var flying = false

    /** Finds the rigs in the butterfly [model], hidden, with their meshes and clips. Call once the model is loaded. */
    fun attachTo(model: Entity) {
        model.setName("butterflies")
        model.ignoreEnvironmentLight()
        for (index in 0 until ButterflyFlight.COUNT) {
            val name = ButterflyNodes.rig(index)
            val rig = model.findEntity(name)
            if (rig == null) {
                Log.w(TAG, "'$name' not found in the model, skipped")
                continue
            }
            val wanted = ButterflyNodes.clip(index)
            val meshes = rig.findSkinnedMeshEntity(includeDisabled = true).toList()
            val clips = meshes.mapNotNull { mesh ->
                val all = mesh.getAnimationResources().toList()
                val clip = all.firstOrNull { it.getName() == wanted } ?: all.singleOrNull()
                if (clip == null) Log.w(TAG, "'$name' mesh '${mesh.getName()}' has no clip '$wanted' (it has ${all.map { it.getName() }})")
                clip?.let { mesh to it }
            }
            val transform = rig.components[TransformComponent::class.java]
            val rest = transform?.quaternion ?: EulerAngles(0f, 0f, 0f).toQuat()
            val size = transform?.scaleVector ?: Vector3(1f)
            rig.components.set(ButterflyComponent(index, clips, rest, size))
            rig.enabled = false
            rigs += rig
        }
        setFlying(flying)
    }

    /** Wakes the butterflies, or puts them away again for a new session. */
    fun setFlying(fly: Boolean) {
        flying = fly
        rigs.forEach { rig ->
            val b = rig.components[ButterflyComponent::class.java] ?: return@forEach
            if (fly && b.calledForMs < 0f) b.calledForMs = 0f
            if (!fly) b.calledForMs = -1f
        }
    }
}

/** Reads the butterfly model from the assets. Slow, so it is asked of the [LoadQueue], which runs it off the main thread. */
internal fun readButterflyModel(): Entity = Entity.load(BUTTERFLIES_ASSET)
