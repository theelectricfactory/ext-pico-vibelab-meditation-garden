package com.pico.theelectricfactory.vibelab.content

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import com.pico.theelectricfactory.vibelab.meditation.IntroTiming
import com.pico.theelectricfactory.vibelab.meditation.MeditationDemo
import com.pico.theelectricfactory.vibelab.meditation.MeditationEvent
import com.pico.theelectricfactory.vibelab.meditation.Phase
import com.pico.theelectricfactory.vibelab.meditation.SkyProp
import com.pico.theelectricfactory.vibelab.meditation.SkyProps
import com.pico.theelectricfactory.vibelab.meditation.Startup
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "Startup"

/**
 * Loads and shows the app's things in the order of [Startup], each layer fading in softly as it arrives so the user has
 * time to take it in while the next is being made:
 *
 * 1. The first sky is read first of all, in the background, and the moment it is ready the title screen fades into it.
 * 2. The clouds in front of it come one group at a time, then the balls of light, then — last, because nobody looks at
 *    the floor at first — the garden. When the garden is in, [onSceneReady] lets the choice of meditation appear.
 * 3. All that later phases use is made afterwards, a little at a time: the second phase's sky and pieces, then the
 *    third's, and last the little lights.
 *
 * What is slow — reading the pictures and the model — runs beside the main thread in a [LoadQueue], asked for in
 * the order it will be needed; what must run on the main thread (making entities) is done in small pieces with a pause
 * between them.
 */
internal class StartupRunner(
    private val meditation: MeditationController,
    private val sky: SkyLayers,
    private val skyProps: SkyPropsLayer,
    private val orbs: OrbCloud,
    private val sparks: SparkCloud,
    private val petals: PetalFlock,
    private val butterflies: ButterflyFlock,
    private val clips: SkeletalClips,
    private val onSceneReady: () -> Unit,
) {
    /**
     * Runs the whole sequence. [addEntity] puts an entity into the scene; [addToGarden] puts it in the garden, the part of
     * the scene that is laid out round the user ([GardenAnchor]). Returns when everything is loaded.
     */
    suspend fun run(addEntity: (Entity) -> Unit, addToGarden: (Entity) -> Unit) = coroutineScope {
        val queue = LoadQueue(this)
        val eyes = Vector3(0f, EYE_HEIGHT_M, 0f)

        // Ask at once for what the first screen needs, in the order it will be needed: the sky, then its clouds, in the
        // picture lane; and the garden, which is slow, in a lane of its own so that it is read beside them.
        val firstGroups = Startup.groups(SkyProps.forPhase(Phase.GROUNDING))
        val sky1 = queue.texture(skyTexturePath(Phase.GROUNDING))
        skyProps.prefetch(queue, firstGroups.map { it.first().sprite })
        val garden = queue.request("the garden model", LoadQueue.Lane.MODEL) { readPlatformModel() }
        // The butterflies are read after it in the same lane: they are not needed until the second phase.
        val butterflyModel = queue.request("the butterfly model", LoadQueue.Lane.MODEL) { readButterflyModel() }

        // The first sky. The moment it is added the title screen starts to fade into it.
        sky.create(Phase.GROUNDING, sky1, IntroTiming.SKY_REVEAL_MS, MeditationDemo.skyFadeMs)?.let(addEntity)
        meditation.dispatch(MeditationEvent.SkyReady)
        awaitSkyIn()

        // The clouds in front of it, a group at a time.
        for (group in firstGroups) {
            addProps(group, Phase.GROUNDING, queue, eyes, addToGarden, fadeInMs = Startup.LAYER_FADE_MS, fadeOutMs = MeditationDemo.skyFadeMs)
            delay(Startup.STAGGER_MS)
        }

        // The balls of light.
        val cloud = orbs.build()
        sky.followGrounding(cloud, Startup.LAYER_FADE_MS, IntroTiming.SKY_REVEAL_MS)
        orbs.applyPending()
        addToGarden(cloud)
        delay(Startup.STAGGER_MS)

        // The garden, last of all that the first phase shows.
        val model = garden.await()
        if (model != null) {
            val platform = preparePlatform(model)
            sky.followGrounding(platform, Startup.LAYER_FADE_MS, IntroTiming.SKY_REVEAL_MS)
            addToGarden(platform)
            clips.attach(platform)
            petals.attachTo(platform)
            startPetalSway(platform)
            addEntity(createGardenLight())
            addEntity(createGardenFillLight())
            addEntity(createGardenUnderLight())
            // Its clips start once it is switched on, which the fade does as soon as it begins: the SDK refuses to play
            // a clip on a switched-off entity. They loop by themselves from there.
            val on = withTimeoutOrNull(Startup.GARDEN_WAIT_MS) {
                while (!clips.ready()) delay(50)
                true
            }
            if (on != true) Log.w("SkeletalClips", "the garden did not switch on in time; trying anyway")
            clips.start()
            delay(Startup.LAYER_FADE_MS)
        } else {
            Log.w(TAG, "the garden model could not be read; the scene goes on without it")
        }
        onSceneReady()

        // The butterflies, hidden until the script wakes them.
        val flock = butterflyModel.await()
        if (flock != null) {
            butterflies.attachTo(flock)
            addToGarden(flock)
        } else {
            Log.w(TAG, "the butterfly model could not be read; the meditation goes on without them")
        }

        // Everything later phases use, a little at a time: the second phase first, then the third.
        for (phase in listOf(Phase.SYNCING, Phase.AWAKENING)) {
            val groups = Startup.groups(SkyProps.forPhase(phase))
            val texture = queue.texture(skyTexturePath(phase))
            skyProps.prefetch(queue, groups.map { it.first().sprite })
            sky.create(phase, texture, IntroTiming.SKY_REVEAL_MS, MeditationDemo.skyFadeMs)?.let(addEntity)
            delay(Startup.STAGGER_MS)
            for (group in groups) {
                addProps(group, phase, queue, eyes, addToGarden, fadeInMs = MeditationDemo.skyFadeMs, fadeOutMs = MeditationDemo.skyFadeMs)
                delay(Startup.STAGGER_MS)
            }
        }

        // The little lights of the third phase, in batches.
        val sparkCloud = sparks.build()
        sky.followGrounding(sparkCloud, Startup.LAYER_FADE_MS, IntroTiming.SKY_REVEAL_MS)
        addToGarden(sparkCloud)
        sparks.populate()
    }

    /**
     * Waits for the first sky to be fully in — the title screen has finished fading into it — before the rest begins.
     * It gives up after a while, so that a sky that never comes cannot hold everything else back.
     */
    private suspend fun awaitSkyIn() {
        val in3 = withTimeoutOrNull(IntroTiming.SKY_REVEAL_MS * 3) {
            while (sky.progressOf(Phase.GROUNDING) < 1f) delay(50)
            true
        }
        if (in3 != true) Log.w(TAG, "the first sky did not finish fading in; going on anyway")
    }

    private suspend fun addProps(
        group: List<SkyProp>,
        phase: Phase,
        queue: LoadQueue,
        eyes: Vector3,
        addEntity: (Entity) -> Unit,
        fadeInMs: Long,
        fadeOutMs: Long,
    ) {
        val props = skyProps.build(group, eyes, queue)
        sky.followPhase(props, phase, fadeInMs, fadeOutMs)
        addEntity(props)
    }
}
