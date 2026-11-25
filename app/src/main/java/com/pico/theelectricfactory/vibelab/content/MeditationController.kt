package com.pico.theelectricfactory.vibelab.content

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.container.SpatialContainerStateEvent
import com.pico.spatial.core.container.SpatialContainerStateObserver
import com.pico.spatial.core.container.SpatialContainerStateOwner
import com.pico.spatial.ui.platform.LocalSpatialContainerStateOwner
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.meditation.BreathStage
import com.pico.theelectricfactory.vibelab.meditation.Cues
import com.pico.theelectricfactory.vibelab.meditation.Impact
import com.pico.theelectricfactory.vibelab.meditation.IntroTiming
import com.pico.theelectricfactory.vibelab.meditation.MeditationDemo
import com.pico.theelectricfactory.vibelab.meditation.MeditationEvent
import com.pico.theelectricfactory.vibelab.meditation.MeditationFlow
import com.pico.theelectricfactory.vibelab.meditation.MeditationState
import com.pico.theelectricfactory.vibelab.meditation.ScriptItem
import kotlinx.coroutines.delay

/** How loud the sparkle is, 0 to 1: the recording is already quieter than the gong. */
private const val SPARKLE_VOLUME = 1f

/**
 * Holds the flow and makes its state observable by Compose. Also rings the gong, plays the chimes, and speaks each
 * line: on every clock tick it asks [Cues] what was due between the previous time and the new one.
 */
@Stable
internal class MeditationController(
    private val flow: MeditationFlow,
    private val onGong: () -> Unit,
    private val onChimes: () -> Unit = {},
    private val onVoice: (ScriptItem.Line) -> Unit = {},
    private val onBreath: (BreathStage) -> Unit = {},
    private val onReset: () -> Unit = {},
    private val onPause: (Boolean) -> Unit = {},
) {

    var state: MeditationState by mutableStateOf(flow.state)
        private set

    /**
     * Whether the session is held still: while the exit card asks, the clock stops (and with it the script, the skies
     * and the cues) and the line being read pauses, so staying carries on from the same word.
     */
    var paused: Boolean = false
        private set

    fun setPaused(pause: Boolean) {
        if (pause == paused) return
        paused = pause
        onPause(pause)
    }

    fun dispatch(event: MeditationEvent) {
        val before = state
        if (!flow.dispatch(event)) return
        if (event is MeditationEvent.Tick && before is MeditationState.Running) {
            Cues.gongsBetween(before.timeline, before.elapsedMs, event.elapsedMs).forEach { _ -> onGong() }
            if (Cues.chimesBetween(before.timeline, before.elapsedMs, event.elapsedMs)) {
                onChimes()
            }
            Cues.voicesBetween(before.timeline, before.elapsedMs, event.elapsedMs).forEach(onVoice)
            Cues.breathsBetween(before.timeline, before.elapsedMs, event.elapsedMs).forEach(onBreath)
        }
        state = flow.state
        BreathSignal.running = MeditationDemo.settings.readingFor(state)
        ImpactSignal.reading = Impact.readingFor(state)
    }

    fun reset() {
        setPaused(false)
        onReset()
        flow.reset()
        state = flow.state
        BreathSignal.running = null
        ImpactSignal.clear()
    }
}

/**
 * Creates the controller and wires it to the world: the intro pause, the session clock, and
 * coming back from Home. Leaving with Home loses all progress — returning starts over at the intro.
 */
@Composable
internal fun rememberMeditationController(language: LanguageSetting): MeditationController {
    val context = LocalContext.current
    val gong = remember { OneShotSound(context, R.raw.gong, "gong") }
    val sparkle = remember { OneShotSound(context, R.raw.sparkles, "sparkles", SPARKLE_VOLUME) }
    val chimes = remember { OneShotSound(context, R.raw.chimes_soft, "chimes") }
    val voice = remember { VoiceOver(context) }
    DisposableEffect(gong, sparkle, chimes, voice) {
        onDispose {
            gong.release()
            sparkle.release()
            chimes.release()
            voice.release()
        }
    }

    // Each line stays up as long as its recording lasts, and the timeline leaves the gong and the chimes room to ring
    // out (see Cues), so no two of them are heard at once. The sparkle rings with the chimes. Leaving the session
    // (Home) silences the line being read. The voice is the one of the language the app is in; the language can only
    // be changed on the start card, so a session is heard in one language from start to end.
    val controller = remember {
        MeditationController(
            MeditationFlow { duration ->
                val spoken = language.language
                MeditationDemo.timelineFor(duration) { voice.durationMs(it, spoken) }
            },
            onGong = gong::play,
            onChimes = {
                chimes.play()
                sparkle.play()
            },
            onVoice = { voice.play(it, language.language) },
            onBreath = { voice.play(it, language.language) },
            onReset = voice::stop,
            onPause = { if (it) voice.pause() else voice.resume() },
        )
    }
    val state = controller.state

    // The intro: the title stays up for a while; once the first sky has also loaded (the Stage reports that) the
    // title screen fades into the scene — the title out and the sky in, together; the Stage ends the intro when the
    // sky is fully shown.
    val intro = state as? MeditationState.Intro
    val waitingForTitle = intro != null && !intro.titleShown
    LaunchedEffect(waitingForTitle) {
        if (!waitingForTitle) return@LaunchedEffect
        delay(IntroTiming.TITLE_MIN_MS)
        controller.dispatch(MeditationEvent.TitleShown)
    }

    // The session clock reports every frame, so the script's fades are smooth. It restarts from zero
    // whenever a session starts, including Restart (Finished → Running).
    val running = state is MeditationState.Running
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val startedAt = SystemClock.elapsedRealtime()
        // Time spent paused (the exit card) does not count: the session picks up where it was.
        var pausedFor = 0L
        var pausedAt: Long? = null
        while (true) {
            withFrameMillis { }
            val now = SystemClock.elapsedRealtime()
            if (controller.paused) {
                if (pausedAt == null) pausedAt = now
                continue
            }
            pausedAt?.let { pausedFor += now - it }
            pausedAt = null
            controller.dispatch(MeditationEvent.Tick(now - startedAt - pausedFor))
        }
    }

    // Pressing Home does not stop the activity: the container only loses focus (the docs list
    // ON_UNFOCUSED → ON_UNSTAGED for it). ON_UNSTAGED is not used because it also fires when the
    // user turns their head and the panel leaves the view.
    val stateOwner = LocalSpatialContainerStateOwner.current
    DisposableEffect(stateOwner) {
        val observer = object : SpatialContainerStateObserver {
            override fun onStateChanged(
                source: SpatialContainerStateOwner,
                event: SpatialContainerStateEvent,
            ) {
                if (event == SpatialContainerStateEvent.ON_UNFOCUSED) controller.reset()
            }
        }
        stateOwner.stateObservable.addObserver(observer)
        onDispose { stateOwner.stateObservable.removeObserver(observer) }
    }

    // Minimizing or closing the window does stop it; that also loses the progress.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) controller.reset()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return controller
}
