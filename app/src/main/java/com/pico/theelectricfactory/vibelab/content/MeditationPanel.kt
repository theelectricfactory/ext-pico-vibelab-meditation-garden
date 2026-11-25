package com.pico.theelectricfactory.vibelab.content

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pico.theelectricfactory.vibelab.meditation.AppLanguage
import com.pico.theelectricfactory.vibelab.meditation.IntroTiming
import com.pico.theelectricfactory.vibelab.meditation.MeditationDemo
import com.pico.theelectricfactory.vibelab.meditation.MeditationDuration
import com.pico.theelectricfactory.vibelab.meditation.MeditationState
import com.pico.theelectricfactory.vibelab.meditation.ScriptItem
import com.pico.theelectricfactory.vibelab.meditation.TextFade
import com.pico.theelectricfactory.vibelab.meditation.Texts
import com.pico.theelectricfactory.vibelab.theme.LocalUiText
import kotlinx.coroutines.delay

/**
 * The one panel of the meditation flow: what it shows in each state.
 *
 * Content only — the look comes from `PanelStyle.kt`. The state lives in [MeditationController].
 *
 * [placed] is false from the moment a new screen or line begins until the panel has been moved to where
 * the user is looking; until then nothing is shown, so nothing is seen in the old place.
 *
 * The exit button is under every screen once the panel is placed. It only asks: [exitAsked] shows the card that
 * confirms, in place of the screen, until the user stays ([onExitStay]) or leaves ([onExitConfirm]).
 */
@Composable
fun MeditationPanel(
    state: MeditationState,
    placed: Boolean,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onSelect: (MeditationDuration) -> Unit,
    onStart: () -> Unit,
    onRestart: () -> Unit,
    onBackHome: () -> Unit,
    exitAsked: Boolean,
    onExit: () -> Unit,
    onExitStay: () -> Unit,
    onExitConfirm: () -> Unit,
) {
    val text = LocalUiText.current
    ScreenWithExit(exit = { if (placed && !exitAsked) ExitButton(text.exit, onExit) }) {
        if (exitAsked) ExitCard(onExitStay, onExitConfirm)
        else Screen(state, placed, language, onLanguage, onSelect, onStart, onRestart, onBackHome)
    }
}

/** The card that asks before leaving: stay is the quiet choice, leaving the main one. */
@Composable
private fun ExitCard(onStay: () -> Unit, onLeave: () -> Unit) {
    val text = LocalUiText.current
    MgCard {
        Lotus()
        CardHeading(title = text.exitTitle, subtitle = text.exitSubtitle)
        ActionRow {
            SecondaryButton(label = text.exitStay, onClick = onStay)
            PrimaryButton(label = text.exitConfirm, onClick = onLeave)
        }
    }
}

@Composable
private fun Screen(
    state: MeditationState,
    placed: Boolean,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onSelect: (MeditationDuration) -> Unit,
    onStart: () -> Unit,
    onRestart: () -> Unit,
    onBackHome: () -> Unit,
) {
    when (state) {
        is MeditationState.Intro -> {
            val titleAlpha by animateFloatAsState(
                targetValue = if (state.revealing) 0f else 1f,
                animationSpec = tween(IntroTiming.SKY_REVEAL_MS.toInt()), // the same time the sky takes to come in
                label = "title",
            )
            // The tip comes in under the title a little after the title can be seen.
            var tipDue by remember { mutableStateOf(false) }
            LaunchedEffect(placed) {
                if (!placed) return@LaunchedEffect
                delay(IntroTiming.TIP_DELAY_MS)
                tipDue = true
            }
            val tipAlpha by animateFloatAsState(
                targetValue = if (tipDue) 1f else 0f,
                animationSpec = tween(IntroTiming.TIP_FADE_IN_MS.toInt()),
                label = "tip in",
            )
            TitleScreen(LocalUiText.current.tip, titleAlpha = if (placed) titleAlpha else 0f, tipAlpha = if (placed) tipAlpha else 0f)
        }
        is MeditationState.Tip -> {
            // The title has gone into the sky; the tip stays where it was until the menu is ready.
            val tipAlpha by animateFloatAsState(
                targetValue = if (state.fading) 0f else 1f,
                animationSpec = tween(IntroTiming.TIP_FADE_MS.toInt()),
                label = "tip",
            )
            TitleScreen(LocalUiText.current.tip, titleAlpha = 0f, tipAlpha = tipAlpha)
        }
        is MeditationState.Menu -> AppearFade(placed) { StartCard(state.selected, language, onLanguage, onSelect, onStart) }
        is MeditationState.Running -> Script(state, placed)
        is MeditationState.Finished -> AppearFade(placed) { EndCard(state.duration, onRestart, onBackHome) }
    }
}

@Composable
private fun StartCard(
    selected: MeditationDuration,
    language: AppLanguage,
    onLanguage: (AppLanguage) -> Unit,
    onSelect: (MeditationDuration) -> Unit,
    onStart: () -> Unit,
) {
    val text = LocalUiText.current
    MgCard(corner = { LanguagePicker(AppLanguage.entries.map { it to Texts.NATIVE_NAMES.getValue(it) }, language, onLanguage) }) {
        Lotus()
        CardHeading(title = text.menuTitle, subtitle = text.menuSubtitle)
        DurationRow {
            MeditationDuration.entries.forEach { duration ->
                DurationCard(
                    tone = toneOf(duration),
                    title = text.minutes(duration),
                    subtitle = text.durationName(duration),
                    label = text.guided,
                    selected = duration == selected,
                    onClick = { onSelect(duration) },
                )
            }
        }
        PrimaryButton(label = text.start, icon = ButtonIcon.Play, onClick = onStart)
        Hint(text.hint)
    }
}

@Composable
private fun Script(state: MeditationState.Running, placed: Boolean) {
    val text = LocalUiText.current
    val event = state.currentEvent
    val line = when (val item = event?.item) {
        is ScriptItem.Line -> text.line(item)
        is ScriptItem.Breathing -> state.timeline.breathStageAt(state.elapsedMs)?.let(text::breathCue).orEmpty()
        null -> ""
    }
    val alpha =
        if (event == null) 0f
        else TextFade.alpha(
            tMs = state.elapsedMs,
            startMs = event.startMs,
            endMs = event.endMs,
            inMs = MeditationDemo.textFadeInMs,
            outMs = MeditationDemo.textFadeOutMs,
        )
    ScriptCard(
        phaseLabel = text.phaseLabel(state.phase),
        phaseIndex = state.phase.ordinal,
        line = line,
        lineAlpha = if (placed) alpha else 0f,
    )
}

@Composable
private fun EndCard(duration: MeditationDuration, onRestart: () -> Unit, onBackHome: () -> Unit) {
    val text = LocalUiText.current
    MgCard {
        Lotus()
        CardHeading(title = text.completeTitle, subtitle = text.summary(duration))
        ActionRow {
            SecondaryButton(label = text.restart, icon = ButtonIcon.Restart, onClick = onRestart)
            PrimaryButton(label = text.backHome, onClick = onBackHome)
        }
    }
}

private fun toneOf(duration: MeditationDuration) = when (duration) {
    MeditationDuration.THREE -> DurationTone.Dawn
    MeditationDuration.FIVE -> DurationTone.Night
    MeditationDuration.TEN -> DurationTone.Ember
}
