package com.pico.theelectricfactory.vibelab.content

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.dsl.registerSystem
import com.pico.spatial.ui.foundation.dsl.unregisterSystem
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.meditation.ButterflyFlight
import com.pico.theelectricfactory.vibelab.meditation.IntroTiming
import com.pico.theelectricfactory.vibelab.meditation.LightOrbs
import com.pico.theelectricfactory.vibelab.meditation.MeditationEvent
import com.pico.theelectricfactory.vibelab.meditation.MeditationState
import com.pico.theelectricfactory.vibelab.meditation.PanelPlacementRule
import com.pico.theelectricfactory.vibelab.meditation.PetalFlight
import com.pico.theelectricfactory.vibelab.meditation.Phase
import com.pico.theelectricfactory.vibelab.meditation.Sky
import com.pico.theelectricfactory.vibelab.meditation.Startup
import com.pico.theelectricfactory.vibelab.theme.VibeLabTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The app's only container: a full-space Stage that the app opens straight into.
 *
 * A Stage has no boundary. Its origin is re-anchored every time it opens: the centre sits at the
 * user's feet, +Y is up and **−Z is the direction the user was facing**, so positions here are
 * absolute meters in the room.
 *
 * The panel pattern: `attachments` declares each panel with an `id`, `initial` looks the same `id`
 * back up as an entity, places it, and adds it to the scene. The `id` is the only link between the
 * two lambdas. An `AttachmentPanel` declared without a `size` wraps its content.
 *
 * State lives in the [MeditationController] and the panel stays stateless. The skies are driven from
 * the same state: [Sky] decides where each layer is heading, and [SkyFadeSystem] moves it, frame by
 * frame, outside of Compose. Keep per-frame work in ECS systems rather than in recomposition.
 *
 * The intro is a small sequence across several pieces: the controller shows the title for a minimum
 * time; the [StartupRunner] reads the first sky first of all and reports when it is ready; the title screen
 * (the title and the gradient behind it) then fades into the scene, the title out and the sky in together; and
 * the effect below ends the intro when the sky is fully shown. The rest of the scene arrives after it, layer by
 * layer, in the order of [Startup].
 */
@Composable
internal fun MeditationStage(language: LanguageSetting) {
    val meditation = rememberMeditationController(language)
    // The exit card: asked for by the exit button, always on the panel; while it is up the session holds still.
    var exitAsked by remember { mutableStateOf(false) }
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val askExit = {
        exitAsked = true
        meditation.setPaused(true)
    }
    val leave = {
        meditation.reset()
        scope.launch { leaveApp(navigator, context) }
        Unit
    }
    // Coming back from Home starts over at the intro, with the card put away.
    val atIntro = meditation.state is MeditationState.Intro
    LaunchedEffect(atIntro) { if (atIntro) exitAsked = false }
    // The music under everything: it loops quietly from the start and follows the user in and out of the app.
    rememberBackgroundMusic(R.raw.awesome_music_zen_main)
    val sky = remember { SkyLayers() }
    val skyProps = remember { SkyPropsLayer() }
    val backdrop = remember { SkyBackdrop() }
    val petals = remember { PetalFlock() }
    val butterflies = remember { ButterflyFlock() }
    val garden = remember { GardenAnchor() }
    val orbs = remember { OrbCloud() }
    val sparks = remember { SparkCloud() }
    val clips = remember { SkeletalClips() }
    // True once everything the first screen has (the sky, its clouds, the lights and the garden) is in; the choice of
    // meditation does not appear before. It stays true when the user comes back from Home: nothing is loaded twice.
    var sceneReady by remember { mutableStateOf(false) }
    val placer = remember { PanelPlacer() }
    // The panel's size in pixels (AttachmentPanel takes an IntSize). Fixed and 16:9, see
    // PANEL_CANVAS_SIZE: left to wrap its content, the panel cut the tall start card off.
    val panelSize = with(LocalDensity.current) {
        IntSize(PANEL_CANVAS_SIZE.width.roundToPx(), PANEL_CANVAS_SIZE.height.roundToPx())
    }

    // Only changes when the sky should, not on every tick of the session clock.
    val skyTargets by remember { derivedStateOf { Sky.targetsFor(meditation.state) } }

    // Tell the sky layers where to head as soon as the state asks for it. Not in the SpatialView's
    // `update` block: that block does not run until `initial` has finished, and `initial` keeps
    // loading the later skies for several seconds.
    LaunchedEffect(skyTargets) { sky.applyTargets(skyTargets) }

    // The intro hands over to the tip only once the first sky has really finished fading in (the title screen fades
    // into it), not after a fixed time. The timeout is a safety net so a failure can never trap the user on an empty
    // screen.
    val skyShowing = (meditation.state as? MeditationState.Intro)?.skyShowing == true
    LaunchedEffect(skyShowing) {
        if (!skyShowing) return@LaunchedEffect
        // The garden is not showing yet: put it under the user's feet, turned the way they face, before it comes in.
        withTimeoutOrNull(HEAD_READING_WAIT_MS) { while (!HeadPose.tracked) withFrameMillis { } }
        garden.centreOnUser()
        val done = withTimeoutOrNull(IntroTiming.SKY_REVEAL_MS * 3) {
            while (sky.progressOf(Phase.GROUNDING) < 1f) withFrameMillis { }
            true
        }
        meditation.dispatch(MeditationEvent.IntroFinished)
    }

    // The petals lift off when the script calls them, and land again for a new session.
    val petalsFly by remember { derivedStateOf { PetalFlight.shouldFly(meditation.state) } }
    LaunchedEffect(petalsFly) { petals.setFlying(petalsFly) }
    // More of them rise as each line about the petals begins.
    val session = (meditation.state as? MeditationState.Running)?.timeline
    LaunchedEffect(session) { if (session != null) PetalBursts.timesMs = PetalFlight.burstTimesMs(session) }

    // The butterflies wake when the script names them, and are put away again for a new session.
    val butterfliesFly by remember { derivedStateOf { ButterflyFlight.shouldFly(meditation.state) } }
    LaunchedEffect(butterfliesFly) { butterflies.setFlying(butterfliesFly) }

    // The balls of light follow the phase: few and pink, then more and blue, then many and gold.
    val orbLevel by remember { derivedStateOf { LightOrbs.levelFor(meditation.state) } }
    LaunchedEffect(orbLevel) { orbs.setLevel(orbLevel) }

    // Each time a new screen appears the panel is put in front of where the user is looking, and stays there; the
    // script then follows the gaze, slowly, round the user and up and down. It waits a moment for the head tracking
    // to have a reading.
    val placementKey by remember { derivedStateOf { PanelPlacementRule.keyFor(meditation.state) } }
    val followsGaze by remember { derivedStateOf { PanelPlacementRule.followsGaze(meditation.state) } }
    LaunchedEffect(followsGaze) { PanelFollow.active = followsGaze }
    // What is shown stays invisible until the panel has been moved to its new place, however long that
    // takes (the main thread can be busy loading the skies), so nothing is ever seen in the old place.
    var placedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(placementKey) {
        withTimeoutOrNull(HEAD_READING_WAIT_MS) { while (!HeadPose.tracked) withFrameMillis { } }
        placer.place(meditation.state)
        placedKey = placementKey
    }

    // The tip stays up for its time counted from when the user can actually see it (once the panel has been put in
    // front of them) and until the scene is complete, then fades out; when it is gone the menu appears.
    val tip = meditation.state as? MeditationState.Tip
    val tipVisible = tip != null && !tip.fading && placedKey == placementKey
    LaunchedEffect(tipVisible) {
        if (!tipVisible) return@LaunchedEffect
        delay(IntroTiming.TIP_MS)
        // The menu does not appear until the first screen is complete: the tip stays up for it instead of leaving a
        // gap. The timeout is a safety net, so that something that fails to load cannot keep the user from starting.
        withTimeoutOrNull(Startup.READY_TIMEOUT_MS) {
            while (!sceneReady) delay(100)
        }
        meditation.dispatch(MeditationEvent.TipHeld)
    }
    val tipFading = tip?.fading == true
    LaunchedEffect(tipFading) {
        if (!tipFading) return@LaunchedEffect
        delay(IntroTiming.TIP_FADE_MS)
        meditation.dispatch(MeditationEvent.TipFaded)
    }

    DisposableEffect(Unit) {
        registerSystem<HeadPoseSystem>()
        registerSystem<FlameFlickerSystem>()
        registerSystem<PetalSwaySystem>()
        registerSystem<SkyFadeSystem>()
        registerSystem<GardenLightSystem>()
        registerSystem<PetalFlightSystem>()
        registerSystem<ButterflySystem>()
        registerSystem<OrbSystem>()
        registerSystem<SparkSystem>()
        registerSystem<PanelFollowSystem>()
        registerSystem<TwinkleSystem>()
        onDispose {
            unregisterSystem<TwinkleSystem>()
            unregisterSystem<PanelFollowSystem>()
            PanelFollow.active = false
            unregisterSystem<SparkSystem>()
            unregisterSystem<OrbSystem>()
            unregisterSystem<ButterflySystem>()
            unregisterSystem<PetalFlightSystem>()
            unregisterSystem<GardenLightSystem>()
            unregisterSystem<SkyFadeSystem>()
            unregisterSystem<PetalSwaySystem>()
            unregisterSystem<FlameFlickerSystem>()
            unregisterSystem<HeadPoseSystem>()
            HeadTracker.stop()
            clips.stop()
            sky.close()
            skyProps.close()
            backdrop.close()
        }
    }

    SpatialView(
        initial = { content, attachments ->
            // An entity at the origin: the head tracking reports in the Stage's coordinates and is converted through it.
            val headFrame = Entity().also { content.addEntity(it) }
            HeadTracker.start(headFrame)
            // First of all, the gradient the intro is shown over, instead of the black of an empty Full space.
            content.addEntity(backdrop.build())
            content.addEntity(garden.entity)
            attachments.entity(id = MEDITATION_PANEL_ID)?.apply {
                components[TransformComponent::class.java]?.setScaleVector(Vector3(PANEL_SCALE))
                content.addEntity(this)
                placer.attach(this)
            }
            // The rest, layer by layer and in order (see Startup): the first sky, which the title screen fades into, then
            // its clouds, the balls of light and the garden, and afterwards all that later phases use.
            StartupRunner(
                meditation = meditation,
                sky = sky,
                skyProps = skyProps,
                orbs = orbs,
                sparks = sparks,
                petals = petals,
                butterflies = butterflies,
                clips = clips,
                onSceneReady = { sceneReady = true },
            ).run(addEntity = { content.addEntity(it) }, addToGarden = garden::add)
        },
        attachments = {
            AttachmentPanel(id = MEDITATION_PANEL_ID, size = panelSize) {
                // The panel is a composition of its own, so it is given the theme (and with it the language) again.
                VibeLabTheme(language.language) {
                    PanelCanvas {
                        MeditationPanel(
                            state = meditation.state,
                            placed = placedKey == placementKey,
                            language = language.language,
                            onLanguage = language::choose,
                            onSelect = { meditation.dispatch(MeditationEvent.Select(it)) },
                            onStart = { meditation.dispatch(MeditationEvent.Start) },
                            onRestart = { meditation.dispatch(MeditationEvent.Restart) },
                            onBackHome = { meditation.dispatch(MeditationEvent.BackHome) },
                            exitAsked = exitAsked,
                            onExit = askExit,
                            onExitStay = {
                                exitAsked = false
                                meditation.setPaused(false)
                            },
                            onExitConfirm = leave,
                        )
                    }
                }
            }
        },
    )
}

private const val MEDITATION_PANEL_ID = "meditation_panel"

/**
 * Leaves the app: closes the Stage, the app's only container, which ends it. Should the system refuse, the activity is
 * finished instead, so the exit button always leaves.
 */
private suspend fun leaveApp(navigator: SpatialNavigator, context: Context) {
    try {
        navigator.closeStage()
    } catch (e: Exception) {
        Log.w("Meditation", "closeStage failed (${e.message}); finishing the activity")
        (context as? Activity)?.finishAndRemoveTask()
    }
}

/** How long to wait for the first head reading before placing the panel anyway, in milliseconds. */
private const val HEAD_READING_WAIT_MS = 1_500L

/**
 * How much bigger the panel is shown than the size it is laid out at, on top of being closer. The
 * layout (`PANEL_CANVAS_SIZE`) is untouched, so the proportions are the design's.
 */
private const val PANEL_SCALE = 1.4f
