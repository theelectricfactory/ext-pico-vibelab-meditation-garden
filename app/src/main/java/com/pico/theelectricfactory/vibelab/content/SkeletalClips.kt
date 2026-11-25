package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.animation.AnimationPlaybackController
import com.pico.spatial.core.ecs.resource.AnimationResource

private const val TAG = "SkeletalClips"

/**
 * The three animated meshes of the garden and the clip each one plays: the cattails sway, the flowers
 * breathe and the candle flames flicker. Each mesh is found by the name of its node.
 */
private val CLIPS = mapOf(
    "Cattails" to "Cattails_Sway",
    "Flowers_Base" to "Flowers_Breathe",
    "Candle_Flames" to "Flames_Flicker",
)

/**
 * Plays the skeletal animations of the garden. They loop by themselves — the SDK plays the clips of
 * `getAnimationResources()` in an endless loop unless told otherwise — so they are only started here and
 * stopped when the Stage goes away. Everything is on the main thread, as the SDK asks.
 */
class SkeletalClips {
    private val meshes = mutableListOf<Entity>()
    private val controllers = mutableListOf<AnimationPlaybackController>()

    private var garden: Entity? = null

    /** Remembers the garden whose clips will be played. It can be switched off still: [start] is what matters. */
    fun attach(garden: Entity) {
        this.garden = garden
    }

    /** Whether the animated meshes of the garden are switched on: the SDK refuses to play a clip on one that is not. */
    fun ready(): Boolean {
        val meshes = garden?.findSkinnedMeshEntity(includeDisabled = true) ?: return false
        return meshes.isNotEmpty() && meshes.all { it.enabled }
    }

    /** Starts the clips of every skinned mesh of the garden. Call it once [ready] says they are switched on. */
    fun start() {
        val garden = garden ?: return
        stop() // a second start never doubles the clips
        // Found including the disabled ones, in case the garden has not switched on yet.
        val skinned = garden.findSkinnedMeshEntity(includeDisabled = true).toList()
        for (mesh in skinned) {
            val name = mesh.getName()
            val wanted = CLIPS[name]
            val clips = mesh.getAnimationResources().toList()
            val clip = pick(clips, wanted)
            if (clip == null) {
                Log.w(TAG, "'$name' has no clip to play (wanted ${wanted ?: "none"}; it has ${clips.map { it.getName() }})")
                continue
            }
            val controller = mesh.playAnimation(clip)
            meshes += mesh
            controllers += controller
        }
    }

    /** The clip called [wanted], or the only clip the mesh has if it has just one; null if there is no way to tell. */
    private fun pick(clips: List<AnimationResource>, wanted: String?): AnimationResource? =
        clips.firstOrNull { wanted != null && it.getName() == wanted } ?: clips.singleOrNull()

    /** Stops every clip. The clips themselves are not closed: the SDK manages them, and the garden may be played again. */
    fun stop() {
        meshes.forEach { it.stopAllAnimations() }
        meshes.clear()
        controllers.clear()
    }
}
