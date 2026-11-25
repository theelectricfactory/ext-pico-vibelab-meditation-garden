package com.pico.theelectricfactory.vibelab.content

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pico.spatial.core.container.SpatialContainerStateEvent
import com.pico.spatial.core.container.SpatialContainerStateObserver
import com.pico.spatial.core.container.SpatialContainerStateOwner
import com.pico.spatial.ui.platform.LocalSpatialContainerStateOwner
import com.pico.theelectricfactory.vibelab.meditation.AppLanguage
import com.pico.theelectricfactory.vibelab.meditation.BreathStage
import com.pico.theelectricfactory.vibelab.meditation.MeditationScript
import com.pico.theelectricfactory.vibelab.meditation.ScriptItem
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "Sound"

/** Whether the app makes any sound at all: off, nothing plays — the music, the gong, the sparkle or the voice. */
internal const val SOUND_ON = true

/** How loud the background music is, 0 to 1. Low on purpose: it is there to be felt, not listened to. */
internal const val MUSIC_VOLUME = 0.25f

/**
 * A short, non-spatial effect from `res/raw/`, played through Android's SoundPool — the SDK's audio guide
 * recommends it for exactly that. Loaded once up front so the first play is not late; [release] must be
 * called when the Stage goes away.
 */
internal class OneShotSound(context: Context, @RawRes resId: Int, private val name: String, private val volume: Float = 1f) {
    private val pool =
        SoundPool.Builder()
            .setMaxStreams(2) // one can still be sounding when the next starts
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()

    private var loaded = false
    private val soundId: Int

    init {
        pool.setOnLoadCompleteListener { _, _, status ->
            loaded = status == 0
        }
        soundId = pool.load(context, resId, 1)
    }

    fun play() {
        if (!SOUND_ON) return
        if (!loaded) {
            Log.w(TAG, "$name not loaded yet, skipped")
            return
        }
        pool.play(soundId, volume, volume, 1, 0, 1f)
    }

    fun release() = pool.release()
}

/**
 * The music under everything: one long track from `res/raw/`, looping quietly from the moment the app opens.
 * It is a [MediaPlayer] rather than a SoundPool, because it is long (it is streamed, not held in memory) and
 * has to loop. It is prepared in the background, so the app does not wait for it, and starts itself once it
 * is ready if it was asked to play before that. [pause] and [resume] follow whether the user is in the app;
 * [release] must be called when the Stage goes away.
 */
internal class BackgroundMusic(context: Context, @RawRes resId: Int, private val volume: Float = MUSIC_VOLUME) {
    private var player: MediaPlayer? = null
    private var ready = false
    private var wanted = false

    init {
        try {
            val file = context.resources.openRawResourceFd(resId)
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                setDataSource(file.fileDescriptor, file.startOffset, file.length)
                isLooping = true
                setVolume(volume, volume)
                setOnPreparedListener {
                    ready = true
                    if (wanted) it.start()
                }
                setOnErrorListener { _, what, extra ->
                    Log.w(TAG, "music error $what/$extra")
                    ready = false
                    true
                }
                prepareAsync()
            }
            file.close()
        } catch (e: Exception) {
            Log.w(TAG, "music could not start: ${e.message}")
        }
    }

    fun resume() {
        if (!SOUND_ON) return
        wanted = true
        val p = player ?: return
        if (ready && !p.isPlaying) {
            p.start()
        }
    }

    fun pause() {
        wanted = false
        val p = player ?: return
        if (ready && p.isPlaying) {
            p.pause()
        }
    }

    fun release() {
        player?.release()
        player = null
        ready = false
    }
}

/**
 * The guided voice: one recording per line of the script, `res/raw/voice_NN.mp3` (see [MeditationScript.voiceOf]),
 * and one per spoken moment of the guided breathing ([BreathStage.voice]). In Chinese the same names end in `_zh`
 * (`voice_zh_NN.mp3`, `breathe_in_zh.mp3`…); a recording that is missing is not heard, and its line stays up for
 * [Timeline.DEFAULT_LINE_MS].
 *
 * How long each recording lasts is read in the background as soon as this is created, so the timeline can keep each
 * line on screen exactly while it is heard ([durationMs]; null until it is known, or if the file is missing). A line
 * is played with a [MediaPlayer] of its own, made when it is due and released when it ends; [stop] silences it, and
 * [release] must be called when the Stage goes away.
 */
internal class VoiceOver(private val context: Context) {
    private val durations = ConcurrentHashMap<Pair<AppLanguage, Int>, Long>()
    private var playing: MediaPlayer? = null

    init {
        Thread({
            for (language in AppLanguage.entries) {
                for (voice in 1..MeditationScript.lines.size) {
                    val resId = resIdOf(lineName(voice, language), quiet = true) ?: continue
                    try {
                        val file = context.resources.openRawResourceFd(resId)
                        val retriever = MediaMetadataRetriever()
                        retriever.setDataSource(file.fileDescriptor, file.startOffset, file.length)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                            durations[language to voice] = it
                        }
                        retriever.release()
                        file.close()
                    } catch (e: Exception) {
                        Log.w(TAG, "voice $voice ($language): could not read its length: ${e.message}")
                    }
                }
            }
        }, "VoiceOverLengths").start()
    }

    /**
     * How long [line] lasts as it is heard in [language], in milliseconds: its recording played at
     * [MeditationScript.VOICE_SPEED]. Null when it is not known (yet), or there is no recording.
     */
    fun durationMs(line: ScriptItem.Line, language: AppLanguage): Long? =
        durations[language to MeditationScript.voiceOf(line)]?.let(MeditationScript::spokenMs)

    fun play(line: ScriptItem.Line, language: AppLanguage) {
        val voice = MeditationScript.voiceOf(line)
        play(resIdOf(lineName(voice, language)) ?: return, "voice $voice ($language): \"${line.text}\"")
    }

    /** Says a moment of the guided breathing: "Breathe in…", "Hold…", "Breathe out…" ([BreathStage.voice]). */
    fun play(stage: BreathStage, language: AppLanguage) {
        val name = stage.voice ?: return
        play(resIdOf(name + suffixOf(language)) ?: return, "breath ($language): \"${stage.cue}\"")
    }

    private fun play(resId: Int, what: String) {
        if (!SOUND_ON) return
        stop()
        val player = MediaPlayer.create(context, resId) ?: run {
            Log.w(TAG, "$what could not be played")
            return
        }
        playing = player
        player.setOnCompletionListener {
            it.release()
            if (playing === it) playing = null
        }
        // Slower than recorded, at the same pitch (MeditationScript.VOICE_SPEED). Setting a speed starts a prepared
        // player, so start() after it only makes sure.
        try {
            player.playbackParams = player.playbackParams.setSpeed(MeditationScript.VOICE_SPEED).setPitch(1f)
        } catch (e: Exception) {
            Log.w(TAG, "$what: could not slow it down, played as recorded: ${e.message}")
        }
        player.start()
    }

    fun stop() {
        playing?.release()
        playing = null
        held = false
    }

    /** Whether the line being read was paused by [pause], so [resume] carries on with it. */
    private var held = false

    /** Pauses the line being read, if one is. */
    fun pause() {
        val player = playing ?: return
        if (player.isPlaying) {
            player.pause()
            held = true
        }
    }

    /** Carries on with the line [pause] stopped, from where it was. */
    fun resume() {
        if (held) playing?.start()
        held = false
    }

    fun release() = stop()

    /** `voice_07` in English, `voice_zh_07` in Chinese. */
    private fun lineName(voice: Int, language: AppLanguage) = "voice${suffixOf(language)}_%02d".format(voice)

    /** What the names of a language's recordings carry: nothing in English, the language's tag in the others. */
    private fun suffixOf(language: AppLanguage) = if (language == AppLanguage.EN) "" else "_${language.tag}"

    private fun resIdOf(name: String, quiet: Boolean = false): Int? {
        val id = context.resources.getIdentifier(name, "raw", context.packageName)
        if (id == 0 && !quiet) Log.w(TAG, "$name is missing from res/raw")
        return id.takeIf { it != 0 }
    }
}

/**
 * Starts the music with the Stage and keeps it in step with the user: it pauses when they press Home or the
 * window stops, and carries on from where it was when they come back.
 */
@Composable
internal fun rememberBackgroundMusic(resId: Int): BackgroundMusic {
    val context = LocalContext.current
    val music = remember { BackgroundMusic(context, resId).also { it.resume() } }

    val stateOwner = LocalSpatialContainerStateOwner.current
    DisposableEffect(stateOwner, music) {
        val observer = object : SpatialContainerStateObserver {
            override fun onStateChanged(source: SpatialContainerStateOwner, event: SpatialContainerStateEvent) {
                when (event) {
                    SpatialContainerStateEvent.ON_UNFOCUSED -> music.pause()
                    SpatialContainerStateEvent.ON_FOCUSED -> music.resume()
                    else -> Unit
                }
            }
        }
        stateOwner.stateObservable.addObserver(observer)
        onDispose { stateOwner.stateObservable.removeObserver(observer) }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, music) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> music.pause()
                Lifecycle.Event.ON_START -> music.resume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(music) { onDispose { music.release() } }
    return music
}
