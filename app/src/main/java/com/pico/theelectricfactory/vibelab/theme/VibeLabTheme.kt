package com.pico.theelectricfactory.vibelab.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Typography
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.meditation.AppLanguage
import com.pico.theelectricfactory.vibelab.meditation.Texts

/*
 * The Meditation Garden type: Fraunces for titles and the script, Manrope for everything else. Both
 * are variable fonts from Google Fonts (SIL Open Font License, see assets/licenses/).
 *
 * In Chinese, Noto Serif SC takes Fraunces' place and Noto Sans SC Manrope's, at the same weights. They are cut
 * down to the characters the app writes, so they weigh about 250 KB together.
 */

/** The language the panel is written in. Changing it rewrites every text at once. */
val LocalAppLanguage = compositionLocalOf { AppLanguage.DEFAULT }

/** Every text of the panel, in [LocalAppLanguage]. */
val LocalUiText = compositionLocalOf { Texts.of(AppLanguage.DEFAULT) }

/** The cream every text in the design is written in. */
internal val Cream = Color(0xFFFFF4E2)

/**
 * Fraunces with the axes the design uses: SOFT 0 and WONK 1. Optical size is fixed for display
 * sizes, which is all the design uses it for.
 */
@OptIn(ExperimentalTextApi::class)
private fun fraunces(weight: FontWeight, wght: Int, italic: Boolean = false): Font =
    Font(
        resId = if (italic) R.font.fraunces_italic else R.font.fraunces,
        weight = weight,
        style = if (italic) FontStyle.Italic else FontStyle.Normal,
        variationSettings =
            FontVariation.Settings(
                FontVariation.weight(wght),
                FontVariation.Setting("SOFT", 0f),
                FontVariation.Setting("WONK", 1f),
                FontVariation.Setting("opsz", 72f),
            ),
    )

@OptIn(ExperimentalTextApi::class)
private fun manrope(weight: FontWeight, wght: Int): Font =
    Font(
        resId = R.font.manrope,
        weight = weight,
        variationSettings = FontVariation.Settings(FontVariation.weight(wght)),
    )

internal val FrauncesFontFamily =
    FontFamily(
        fraunces(FontWeight.Light, 300),
        fraunces(FontWeight.Normal, 400),
        fraunces(FontWeight.Light, 300, italic = true),
    )

internal val ManropeFontFamily =
    FontFamily(
        manrope(FontWeight.Normal, 400),
        manrope(FontWeight.Medium, 500),
        manrope(FontWeight.SemiBold, 600),
        manrope(FontWeight.Bold, 700),
    )

@OptIn(ExperimentalTextApi::class)
private fun variable(resId: Int, weight: FontWeight, wght: Int): Font =
    Font(resId = resId, weight = weight, variationSettings = FontVariation.Settings(FontVariation.weight(wght)))

/** Fraunces' place in Chinese: the titles and the script. */
internal val NotoSerifScFontFamily =
    FontFamily(
        variable(R.font.noto_serif_sc, FontWeight.Light, 300),
        variable(R.font.noto_serif_sc, FontWeight.Normal, 400),
    )

/** Manrope's place in Chinese: everything else. */
internal val NotoSansScFontFamily =
    FontFamily(
        variable(R.font.noto_sans_sc, FontWeight.Normal, 400),
        variable(R.font.noto_sans_sc, FontWeight.Medium, 500),
        variable(R.font.noto_sans_sc, FontWeight.SemiBold, 600),
        variable(R.font.noto_sans_sc, FontWeight.Bold, 700),
    )

/** The type of titles and the script in [language]. */
internal fun serifFontFamily(language: AppLanguage): FontFamily = when (language) {
    AppLanguage.EN -> FrauncesFontFamily
    AppLanguage.ZH -> NotoSerifScFontFamily
}

/** The type of everything else in [language]. */
internal fun sansFontFamily(language: AppLanguage): FontFamily = when (language) {
    AppLanguage.EN -> ManropeFontFamily
    AppLanguage.ZH -> NotoSansScFontFamily
}

@Composable
fun VibeLabTheme(language: AppLanguage = AppLanguage.DEFAULT, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppLanguage provides language, LocalUiText provides Texts.of(language)) {
        PicoTheme(
            colorScheme =
                PicoTheme.colorScheme.copy(
                    labelPrimary = Cream,
                    labelSecondary = Cream.copy(alpha = 0.70f),
                ),
            typography = PicoTheme.typography.withFontFamily(sansFontFamily(language)),
            content = content,
        )
    }
}

private fun Typography.withFontFamily(fontFamily: FontFamily): Typography =
    copy(
        bodyLarge = bodyLarge.copy(fontFamily = fontFamily),
        bodyLargeMultiline = bodyLargeMultiline.copy(fontFamily = fontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = fontFamily),
        bodyMediumMultiline = bodyMediumMultiline.copy(fontFamily = fontFamily),
        bodySmall = bodySmall.copy(fontFamily = fontFamily),
        bodyTiny = bodyTiny.copy(fontFamily = fontFamily),
        displayLarge = displayLarge.copy(fontFamily = fontFamily),
        displayMedium = displayMedium.copy(fontFamily = fontFamily),
        displaySmall = displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = headlineSmall.copy(fontFamily = fontFamily),
        labelLarge = labelLarge.copy(fontFamily = fontFamily),
        labelMedium = labelMedium.copy(fontFamily = fontFamily),
        labelSmall = labelSmall.copy(fontFamily = fontFamily),
        titleLarge = titleLarge.copy(fontFamily = fontFamily),
        titleMedium = titleMedium.copy(fontFamily = fontFamily),
        titleSmall = titleSmall.copy(fontFamily = fontFamily),
    )
