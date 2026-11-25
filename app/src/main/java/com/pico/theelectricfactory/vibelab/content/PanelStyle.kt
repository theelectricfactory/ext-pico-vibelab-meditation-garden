package com.pico.theelectricfactory.vibelab.content

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.haptic.controllerHapticFeedback
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.offset as offsetZ
import com.pico.theelectricfactory.vibelab.R
import com.pico.theelectricfactory.vibelab.meditation.AppLanguage
import com.pico.theelectricfactory.vibelab.meditation.SoftShadow
import com.pico.theelectricfactory.vibelab.theme.Cream
import com.pico.theelectricfactory.vibelab.theme.LocalAppLanguage
import com.pico.theelectricfactory.vibelab.theme.sansFontFamily
import com.pico.theelectricfactory.vibelab.theme.serifFontFamily
import kotlin.math.PI
import kotlin.math.sin

/*
 * The single place the panels' look is defined — the Meditation Garden design.
 *
 * Panel files hold content and nothing else: they assemble the blocks below and pass text. Change a
 * value or a modifier chain here and every panel follows.
 *
 * Every measure is written in the design's pixels and converted with [px], so every proportion is
 * the design's. One number sets the overall size: [DESIGN_PX_TO_DP], chosen so the biggest card (the
 * start card, 1360 × 1149 px) and its shadow fit [PANEL_CANVAS_SIZE]. In the Stage 1 dp is 0.8 mm
 * (measured with LocalPhysicalLengthConverter), so the start card is about 60 × 51 cm.
 */

// ---------------------------------------------------------------------------------------------
// Tokens
// ---------------------------------------------------------------------------------------------

private const val DESIGN_PX_TO_DP = 0.55f

/** A length in the design's pixels. */
internal fun px(value: Float): Dp = (value * DESIGN_PX_TO_DP).dp

/** A text size or letter spacing in the design's pixels. */
private fun pxSp(value: Float): TextUnit = (value * DESIGN_PX_TO_DP).sp

private val Ink = Color(0xFF15132E)
private val Gold = Color(0xFFFFCF8A)

/** The accent of each phase, in phase order: label, glow and progress dots. */
internal val PHASE_ACCENTS = listOf(Color(0xFFF4B6CF), Color(0xFFA9B8FF), Gold)

private val CARD_TOP = Color(42, 37, 96).copy(alpha = 0.92f)
private val CARD_BOTTOM = Color(21, 19, 46).copy(alpha = 0.95f)

/** Real depth: tappable things sit proud of the card they are on. */
private val FLOATING_Z_OFFSET = 16.dp

/**
 * The panel's fixed size, 16:9. Measured: the panel lays its content out at whatever
 * size it is given, but the system only shows a 16:9 band of it (about 1394 × 760 dp when asked for
 * 1394 × 1214) and cuts the rest — undocumented. Staying 16:9 keeps everything visible; every screen
 * is centred in it.
 */
internal val PANEL_CANVAS_SIZE = DpSize(1333.dp, 750.dp)

/** The look of one duration card. Panel files pick one per duration. */
internal enum class DurationTone(val top: Color, val bottom: Color) {
    /** A soft moon in a pink halo. */
    Dawn(Color(0xFFEBA7C3), Color(0xFF6B58B6)),

    /** A light inside four rings. */
    Night(Color(0xFF5A6CCB), Color(0xFF262567)),

    /** A tall candle flame in a warm glow. */
    Ember(Color(0xFF6E52C2), Color(0xFFEBA66C)),
}

/** Which button image goes before a label. */
internal enum class ButtonIcon(@DrawableRes val res: Int) {
    Play(R.drawable.mg_icon_play),
    Restart(R.drawable.mg_icon_restart),
}

/**
 * The serif of titles and the script: Fraunces, or in Chinese Noto Serif SC (no italic: Chinese has none). Named
 * after the design's font, whichever font the language puts in its place.
 */
@Composable
@ReadOnlyComposable
private fun fraunces(sizePx: Float, weight: FontWeight, italic: Boolean = false): TextStyle {
    val language = LocalAppLanguage.current
    return TextStyle(
        fontFamily = serifFontFamily(language),
        fontWeight = weight,
        fontStyle = if (italic && language == AppLanguage.EN) FontStyle.Italic else FontStyle.Normal,
        fontSize = pxSp(sizePx),
        color = Cream,
        // Noto Serif SC spaces its lines 1.44 em apart, Fraunces 1.23: two lines of Chinese overflowed the box the
        // script is laid out for (two lines of Fraunces) and the second one was cut off. In Chinese the lines are set
        // as far apart as Fraunces', each centred in its line.
        lineHeight = if (language == AppLanguage.ZH) SERIF_LINE_HEIGHT_EM.em else TextUnit.Unspecified,
        lineHeightStyle = if (language == AppLanguage.ZH) LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None) else null,
    )
}

/** The space between lines of the serif, in ems: Fraunces' own (1.233), used for Noto Serif SC too. */
private const val SERIF_LINE_HEIGHT_EM = 1.233f

/**
 * The sans of everything else: Manrope, or in Chinese Noto Sans SC. The tracking the design gives the Latin capitals
 * (GUIDED, the phase labels) is kept at a third in Chinese: Chinese characters are square and spaced already. The small
 * sizes are a little bigger in Chinese ([ZH_SMALL_TEXT_SCALE]): a dense character at the size of a Latin caption is hard
 * to read at the panel's distance.
 */
@Composable
@ReadOnlyComposable
private fun manrope(sizePx: Float, weight: FontWeight, color: Color, trackingPx: Float = 0f): TextStyle =
    manrope(sizePx, weight, color, trackingPx, LocalAppLanguage.current)

private fun manrope(sizePx: Float, weight: FontWeight, color: Color, trackingPx: Float, language: AppLanguage) =
    TextStyle(
        fontFamily = sansFontFamily(language),
        fontWeight = weight,
        fontSize = pxSp(if (language == AppLanguage.ZH && sizePx <= ZH_SMALL_TEXT_PX) sizePx * ZH_SMALL_TEXT_SCALE else sizePx),
        letterSpacing = pxSp(if (language == AppLanguage.ZH) trackingPx / 3f else trackingPx),
        color = color,
    )

/** In Chinese, sans text this size or smaller, in design pixels, is drawn [ZH_SMALL_TEXT_SCALE] bigger. */
private const val ZH_SMALL_TEXT_PX = 24f
private const val ZH_SMALL_TEXT_SCALE = 1.2f

/** A drop shadow or glow from the design: colour, blur, corner radius and vertical offset, in px. */
internal data class ShadowSpec(val color: Color, val blurPx: Float, val cornerPx: Float, val offsetYPx: Float = 0f)

private val CARD_SHADOW = ShadowSpec(Color.Black.copy(alpha = 0.45f), blurPx = 80f, cornerPx = 64f, offsetYPx = 30f)
private val SELECTED_GLOW = ShadowSpec(Cream.copy(alpha = 0.45f), blurPx = 56f, cornerPx = 40f)
/** The glow of a card that is not selected: the same shape with nothing to show, so the card's structure never changes. */
private val NO_GLOW = SELECTED_GLOW.copy(color = Color.Transparent)
private val PRIMARY_GLOW = ShadowSpec(Color(0xFFFFE3B0).copy(alpha = 0.3f), blurPx = 12f, cornerPx = 52f, offsetYPx = 6f)

/**
 * A drop shadow or glow painted as the background of the container, from the design's values.
 *
 * It is drawn by the container itself, on the panel's plane, and adds no element next to the card:
 * a blurred sibling next to a raised (z-offset) card made the system lose the card's position and
 * draw it at the panel's corner. And it cannot go on the raised card either, whose own layer cuts
 * off anything outside its bounds.
 *
 * The soft edge is made of a stack of plain rounded rectangles, each a little bigger and a little more transparent
 * than the last ([SoftShadow]), not of the platform's shadow layer: that one once drew a hard black band across the
 * whole panel, at the foot of the card, the first time the selection changed. The design's blur value is about twice the
 * platform's shadow radius, so the width of the soft edge is worked out from half of it.
 */
private fun Modifier.dropShadow(spec: ShadowSpec): Modifier = drawBehind {
    if (spec.color.alpha == 0f) return@drawBehind // nothing to paint (see NO_GLOW)
    val sigma = SoftShadow.sigmaOf(px(spec.blurPx).toPx() / 2)
    val corner = px(spec.cornerPx).toPx()
    val dy = px(spec.offsetYPx).toPx()
    for (layer in SoftShadow.layers(spec.color.alpha)) {
        val grow = layer.grow * sigma
        val width = size.width + 2 * grow
        val height = size.height + 2 * grow
        if (width <= 0f || height <= 0f || layer.alpha <= 0f) continue
        drawRoundRect(
            color = spec.color.copy(alpha = layer.alpha),
            topLeft = Offset(-grow, dy - grow),
            size = Size(width, height),
            cornerRadius = CornerRadius((corner + grow).coerceAtLeast(0f)),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Cards
// ---------------------------------------------------------------------------------------------

/** The panel's surface: fixed at [PANEL_CANVAS_SIZE], with the current screen centred in it. */
@Composable
internal fun PanelCanvas(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

/**
 * The dark card the start and end screens are built on. [corner], if given, sits in its top right corner, over the
 * card and outside the flow of its content, so it takes no height from it.
 */
@Composable
internal fun MgCard(
    modifier: Modifier = Modifier,
    corner: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(px(64f))
    Box(modifier = modifier.dropShadow(CARD_SHADOW)) {
        MgCardSurface(shape, corner, content)
    }
}

/** How far the [MgCard] corner sits from the card's top and right edges, in design pixels. */
private const val CARD_CORNER_INSET_PX = 52f

@Composable
private fun MgCardSurface(shape: RoundedCornerShape, corner: (@Composable () -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(Brush.verticalGradient(listOf(CARD_TOP, CARD_BOTTOM)))
                .border(px(1.5f), Color.White.copy(alpha = 0.16f), shape),
    ) {
        Column(
            modifier = Modifier.padding(px(72f)),
            verticalArrangement = Arrangement.spacedBy(px(40f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
        if (corner != null) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(top = px(CARD_CORNER_INSET_PX), end = px(CARD_CORNER_INSET_PX))) {
                corner()
            }
        }
    }
}

/**
 * The language picker: a small pill of segments, one per language, each written in its own language and its own
 * type ("English" in Manrope, "中文" in Noto Sans SC), whatever the panel is in. The chosen one is cream with dark text,
 * like the primary button; the others are see-through. It behaves as a radio group.
 */
@Composable
internal fun LanguagePicker(options: List<Pair<AppLanguage, String>>, selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    val shape = RoundedCornerShape(px(34f))
    Row(
        modifier =
            Modifier.height(px(68f))
                .clip(shape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(px(1.5f), Cream.copy(alpha = 0.25f), shape)
                .padding(px(6f)),
        horizontalArrangement = Arrangement.spacedBy(px(4f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (option, label) ->
            val chosen = option == selected
            val segment = RoundedCornerShape(px(28f))
            Box(
                modifier =
                    Modifier.height(px(56f))
                        .tappable(
                            shape = segment,
                            role = Role.RadioButton,
                            background = if (chosen) Modifier.background(Brush.verticalGradient(listOf(Color.White, Cream))) else Modifier,
                            onClick = { onSelect(option) },
                        )
                        .padding(horizontal = px(26f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = manrope(24f, FontWeight.Bold, if (chosen) Ink else Cream.copy(alpha = 0.8f), 0.24f, option),
                )
            }
        }
    }
}

/** The lotus mark at the top of a card. */
@Composable
internal fun Lotus() {
    Image(
        painter = painterResource(R.drawable.mg_lotus),
        contentDescription = null,
        modifier = Modifier.size(px(96f), px(60f)),
    )
}

/** How wide the logo is, in design pixels. */
private const val LOGO_WIDTH_PX = 1100f

/** How far right of the logo's centre the tip under it sits, in design pixels: by eye, for the logo's visual weight. */
private const val TIP_NUDGE_PX = 40f

/** The Meditation Garden logo, with [TitleSparkles] twinkling round it. */
@Composable
internal fun Logo(alpha: Float = 1f) {
    Box(modifier = Modifier.size(px(LOGO_WIDTH_PX), px(LOGO_WIDTH_PX * 869f / 1810f)).alpha(alpha)) {
        Image(
            painter = painterResource(R.drawable.mg_logo),
            contentDescription = "Meditation Garden",
            modifier = Modifier.fillMaxSize(),
        )
        TitleSparkles(Modifier.matchParentSize())
    }
}

/**
 * The intro screen: the logo, and under it the tip. Each has its own [titleAlpha] and [tipAlpha], since the tip comes
 * in after the title and stays on when the title has gone; the layout does not change, so neither moves.
 */
@Composable
internal fun TitleScreen(tip: String, titleAlpha: Float, tipAlpha: Float) {
    Column(
        verticalArrangement = Arrangement.spacedBy(px(48f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(alpha = titleAlpha)
        // As wide as the logo, with the text centred in it and then nudged a little to the right: "Garden", the line just
        // above it, sits right of the logo's centre, so a tip on the exact centre looks off to the left.
        Box(
            modifier = Modifier.width(px(LOGO_WIDTH_PX)).offset(x = px(TIP_NUDGE_PX)),
            contentAlignment = Alignment.Center,
        ) {
            Tip(tip, tipAlpha)
        }
    }
}

/** One sparkle by the title: where (a fraction of the logo's width and height), how big in design pixels, and when it twinkles (0 to 1 of the cycle). */
private data class Sparkle(val x: Float, val y: Float, val sizePx: Float, val phase: Float)

/** The sparkles round the title: at the tips of its letters and in the space round them, out of step with each other. */
private val TITLE_SPARKLES = listOf(
    Sparkle(0.07f, 0.10f, 34f, 0.00f),
    Sparkle(0.45f, 0.10f, 22f, 0.55f),
    Sparkle(0.62f, 0.03f, 28f, 0.25f),
    Sparkle(0.95f, 0.20f, 36f, 0.70f),
    Sparkle(0.98f, 0.62f, 20f, 0.40f),
    Sparkle(0.90f, 0.90f, 30f, 0.10f),
    Sparkle(0.20f, 0.88f, 26f, 0.85f),
    Sparkle(0.02f, 0.52f, 22f, 0.60f),
)

/** How long one sparkle takes to twinkle, in milliseconds. */
private const val SPARKLE_PERIOD_MS = 2_600

/** Little four-pointed stars that twinkle by the title: each swells and brightens, with a soft glow, then fades. */
@Composable
private fun TitleSparkles(modifier: Modifier) {
    val cycle by rememberInfiniteTransition(label = "sparkles").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SPARKLE_PERIOD_MS, easing = LinearEasing)),
        label = "sparkle cycle",
    )
    val pxToPx = with(LocalDensity.current) { px(1f).toPx() }
    Canvas(modifier) {
        TITLE_SPARKLES.forEach { sparkle ->
            val wave = (sin(2 * PI * (cycle + sparkle.phase)).toFloat() + 1f) / 2f
            val glow = wave * wave
            val radius = sparkle.sizePx * pxToPx * (0.55f + 0.45f * glow)
            val centre = Offset(size.width * sparkle.x, size.height * sparkle.y)
            drawCircle(
                brush = Brush.radialGradient(listOf(Cream.copy(alpha = 0.45f * glow), Color.Transparent), centre, radius * 1.6f),
                radius = radius * 1.6f,
                center = centre,
            )
            val waist = radius * 0.16f
            val star = Path().apply {
                moveTo(centre.x, centre.y - radius)
                lineTo(centre.x + waist, centre.y - waist)
                lineTo(centre.x + radius, centre.y)
                lineTo(centre.x + waist, centre.y + waist)
                lineTo(centre.x, centre.y + radius)
                lineTo(centre.x - waist, centre.y + waist)
                lineTo(centre.x - radius, centre.y)
                lineTo(centre.x - waist, centre.y - waist)
                close()
            }
            drawPath(star, Color.White.copy(alpha = 0.25f + 0.75f * glow))
        }
    }
}

/** A card's title with the line under it. */
@Composable
internal fun CardHeading(title: String, subtitle: String) {
    Column(
        verticalArrangement = Arrangement.spacedBy(px(12f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = fraunces(88f, FontWeight.Light))
        Text(text = subtitle, style = manrope(32f, FontWeight.Medium, Cream.copy(alpha = 0.7f)))
    }
}

/**
 * A short instruction on its own, straight over the sky like the script — no card behind it. It is set in the type of
 * the start button (Manrope, bold, the same size and tracking), in cream. [alpha] fades it in and out.
 */
@Composable
internal fun Tip(text: String, alpha: Float) {
    Text(
        text = text,
        style = manrope(32f, FontWeight.Bold, Cream, trackingPx = 0.32f),
        textAlign = TextAlign.Center,
        modifier = Modifier.alpha(alpha),
    )
}

/** The small instruction at the bottom of the start card. */
@Composable
internal fun Hint(text: String) {
    Text(text = text, style = manrope(24f, FontWeight.Medium, Cream.copy(alpha = 0.45f), trackingPx = 0.48f))
}

/** A row of duration cards. */
@Composable
internal fun DurationRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(px(36f)), content = content)
}

/** A row of buttons. */
@Composable
internal fun ActionRow(content: @Composable RowScope.() -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(px(48f)), verticalAlignment = Alignment.CenterVertically, content = content)
}

// ---------------------------------------------------------------------------------------------
// Tappable things
// ---------------------------------------------------------------------------------------------

/**
 * The recipe every tappable thing repeats: `clip` first so the [background] and
 * the hover highlight follow the rounded corners, then the background, then [spatialHoverEffect]
 * before `clickable` so the highlight covers the area the click does, then the controller haptic.
 * The hover highlight is the system's default one.
 */
@Composable
private fun Modifier.tappable(
    shape: androidx.compose.ui.graphics.Shape,
    role: Role,
    background: Modifier,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this
        .offsetZ(z = FLOATING_Z_OFFSET)
        .clip(shape)
        .then(background)
        .spatialHoverEffect()
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = role,
            onClick = onClick,
        )
        .controllerHapticFeedback(interactionSource = interactionSource)
}

/** One of the three duration cards. Selection behaves as a radio group. */
@Composable
internal fun DurationCard(
    tone: DurationTone,
    title: String,
    subtitle: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(px(40f))
    // The glow is always on the card, and only its colour changes with the selection. Adding it to one card and taking
    // it off another, on the container of a card raised in depth, made a black rectangle flash the first time the
    // selection moved.
    Box(modifier = Modifier.size(px(340f), px(480f)).dropShadow(if (selected) SELECTED_GLOW else NO_GLOW)) {
        DurationCardFace(tone, title, subtitle, label, selected, shape, onClick)
    }
}

@Composable
private fun BoxScope.DurationCardFace(
    tone: DurationTone,
    title: String,
    subtitle: String,
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier.matchParentSize()
                .tappable(
                    shape = shape,
                    role = Role.RadioButton,
                    background =
                        Modifier.background(Brush.verticalGradient(listOf(tone.top, tone.bottom)))
                            .border(
                                width = if (selected) px(4f) else px(1.5f),
                                color = if (selected) Cream else Color.White.copy(alpha = 0.14f),
                                shape = shape,
                            ),
                    onClick = onClick,
                ),
    ) {
        // Sheen: light at the top, clear in the middle, a touch of shade at the bottom.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (selected) 0.18f else 0.10f),
                    0.45f to Color.White.copy(alpha = 0f),
                    1f to Color.Black.copy(alpha = 0.18f),
                ),
            ),
        )
        Motif(tone, Modifier.offset(px(8.5f), px(48.5f)).size(px(320f), px(420f)))
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = px(30.5f)),
            verticalArrangement = Arrangement.spacedBy(px(8f)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, style = fraunces(68f, FontWeight.Normal))
            Text(text = subtitle, style = manrope(24f, FontWeight.SemiBold, Cream.copy(alpha = 0.95f), trackingPx = 0.24f))
        }
        Text(
            text = label,
            style = manrope(18f, FontWeight.Bold, Cream.copy(alpha = 0.85f), trackingPx = 3.96f),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = px(417.5f)),
        )
        if (selected) {
            Box(
                modifier = Modifier.offset(px(272f), px(16f)).size(px(44f)).clip(CircleShape).background(Cream),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.mg_icon_check),
                    contentDescription = null,
                    modifier = Modifier.size(px(24f)),
                )
            }
        }
    }
}

/**
 * The picture on a duration card, drawn from the design's own vectors (`Motif`, 320 × 420): the same
 * shapes, gradients and colours. The SVG's blurs and glows cannot be expressed as an Android vector,
 * so they are rebuilt as soft radial falloffs.
 */
@Composable
private fun Motif(tone: DurationTone, modifier: Modifier) {
    Canvas(modifier) {
        val k = size.width / 320f // design units → pixels
        fun o(x: Float, y: Float) = Offset(x * k, y * k)
        fun circle(cx: Float, cy: Float, r: Float, vararg stops: Pair<Float, Color>) =
            drawCircle(Brush.radialGradient(*stops, center = o(cx, cy), radius = r * k), radius = r * k, center = o(cx, cy))

        when (tone) {
            DurationTone.Dawn -> {
                circle(160f, 230f, 100f, 0f to Cream.copy(alpha = 0.55f), 0.5f to Color(0xFFFFD9E6).copy(alpha = 0.18f), 1f to Color(0xFFFFD9E6).copy(alpha = 0f))
                // The moon's glow: the SVG's drop shadow (spread 4, blur 20, cream 80 %).
                circle(160f, 230f, 76f, 0f to Cream.copy(alpha = 0.8f), 0.47f to Cream.copy(alpha = 0.55f), 1f to Cream.copy(alpha = 0f))
                circle(160f, 230f, 32f, 0f to Color.White, 0.7f to Cream, 1f to Color(0xFFFFE3EE).copy(alpha = 0.9f))
            }
            DurationTone.Night -> {
                val ring = Color(0xFFDCE4FF)
                listOf(Triple(107.5f, 5f, 0.14f), Triple(84f, 4f, 0.30f), Triple(62.5f, 3f, 0.46f), Triple(43f, 2f, 0.62f)).forEach { (r, w, a) ->
                    drawCircle(ring.copy(alpha = a), radius = r * k, center = o(160f, 230f), style = Stroke(width = w * k))
                }
                // The core's glow: the SVG's drop shadow (spread 2, blur 14, pale blue 90 %).
                val glow = Color(0xFFC9D5FF)
                circle(160f, 230f, 50f, 0f to glow.copy(alpha = 0.9f), 0.44f to glow.copy(alpha = 0.6f), 1f to glow.copy(alpha = 0f))
                circle(160f, 230f, 20f, 0f to Color.White, 1f to glow.copy(alpha = 0.9f))
            }
            DurationTone.Ember -> {
                circle(160f, 270f, 120f, 0f to Color(0xFFFFC98A).copy(alpha = 0.5f), 1f to Color(0xFFFFC98A).copy(alpha = 0f))
                val flame = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0f),
                    0.35f to Cream,
                    1f to Color(0xFFFFD08F).copy(alpha = 0.2f),
                    startY = 140f * k,
                    endY = 290f * k,
                )
                // The light, softened like the SVG's blur (4): a wider faint pass under the sharp one.
                drawOval(flame, topLeft = o(160f - 21f, 215f - 79f), size = Size(42f * k, 158f * k), alpha = 0.35f)
                drawOval(flame, topLeft = o(160f - 17f, 215f - 75f), size = Size(34f * k, 150f * k))
                drawOval(Color.White, topLeft = o(160f - 7f, 225f - 35f), size = Size(14f * k, 70f * k))
            }
        }
    }
}

/** The main action: a cream pill with dark text. */
@Composable
internal fun PrimaryButton(label: String, icon: ButtonIcon? = null, onClick: () -> Unit) {
    PillButton(
        label = label,
        icon = icon,
        textColor = Ink,
        background = Modifier.background(Brush.verticalGradient(listOf(Color.White, Cream))),
        shadow = PRIMARY_GLOW,
        onClick = onClick,
    )
}

/** A secondary action: an outlined, see-through pill with cream text. */
@Composable
internal fun SecondaryButton(label: String, icon: ButtonIcon? = null, onClick: () -> Unit) {
    PillButton(
        label = label,
        icon = icon,
        textColor = Cream,
        background =
            Modifier.background(Color.White.copy(alpha = 0.08f))
                .border(px(2f), Cream.copy(alpha = 0.3f), RoundedCornerShape(px(52f))),
        onClick = onClick,
    )
}

@Composable
private fun PillButton(
    label: String,
    icon: ButtonIcon?,
    textColor: Color,
    background: Modifier,
    onClick: () -> Unit,
    shadow: ShadowSpec? = null,
) {
    Box(modifier = if (shadow != null) Modifier.dropShadow(shadow) else Modifier) {
        Row(
            modifier =
                Modifier.height(px(104f))
                    .tappable(RoundedCornerShape(px(52f)), Role.Button, background, onClick)
                    .padding(start = px(52f), end = px(56f)),
            horizontalArrangement = Arrangement.spacedBy(px(16f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Image(painter = painterResource(icon.res), contentDescription = null, modifier = Modifier.size(px(30f)))
            }
            Text(text = label, style = manrope(32f, FontWeight.Bold, textColor, trackingPx = 0.32f))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The script
// ---------------------------------------------------------------------------------------------

/** The height of the strip above the line (the phase label) and of the one below it (the dots). Equal on purpose. */
private const val SCRIPT_EDGE_PX = 40f

/**
 * The room the label's letters leave under them: the label is capitals, so under its glyphs there is
 * the font's descent, about 0.19 em of its 24 px. The dots get the same room above them, so the gap
 * from the label to the line and from the line to the dots look equal.
 */
private const val SCRIPT_LABEL_DESCENT_PX = 5f

/**
 * The floating message the meditation is read on: a phase label, the current line and three
 * progress dots, straight over the sky — no card, no halo, no shadow behind the text. All of it fades
 * together ([lineAlpha]): the panel is moved to where the user looks while it is invisible, so the label
 * and the dots must not be left showing in the old place.
 *
 * The line is centred, in the card and so on the panel, because everything around it is symmetric: the
 * label and the dots sit in strips of the same height, with the same margin above and below. The line
 * area keeps room for two lines so nothing moves when a line wraps.
 */
@Composable
internal fun ScriptCard(phaseLabel: String, phaseIndex: Int, line: String, lineAlpha: Float) {
    val accent = PHASE_ACCENTS[phaseIndex]
    Column(
        modifier =
            Modifier.width(px(1040f))
                .alpha(lineAlpha)
                .padding(horizontal = px(64f), vertical = px(46f)),
        verticalArrangement = Arrangement.spacedBy(px(24f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(px(SCRIPT_EDGE_PX)), contentAlignment = Alignment.BottomCenter) {
            Text(text = phaseLabel, style = manrope(24f, FontWeight.Bold, accent, trackingPx = 5.76f))
        }
        Box(modifier = Modifier.fillMaxWidth().height(px(190f)), contentAlignment = Alignment.Center) {
            Text(
                text = line,
                style = fraunces(76f, FontWeight.Light),
                textAlign = TextAlign.Center,
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(px(SCRIPT_EDGE_PX)), contentAlignment = Alignment.TopCenter) {
            Row(
                modifier = Modifier.padding(top = px(SCRIPT_LABEL_DESCENT_PX)),
                horizontalArrangement = Arrangement.spacedBy(px(10f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in PHASE_ACCENTS.indices) {
                    val current = i == phaseIndex
                    Box(
                        Modifier.size(width = if (current) px(48f) else px(14f), height = px(14f))
                            .clip(RoundedCornerShape(px(7f)))
                            .background(if (i <= phaseIndex) accent else Cream.copy(alpha = 0.25f)),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Leaving
// ---------------------------------------------------------------------------------------------

/** How far the exit button sits from the bottom of the panel, in design pixels. */
private const val EXIT_BOTTOM_PX = 16f

/**
 * A screen with the exit button under it: [content] centred on the panel as always, and [exit] at the bottom centre,
 * in the band the biggest card leaves free (the start card is 1149 of the canvas' 1364 px), so it never covers a screen.
 */
@Composable
internal fun ScreenWithExit(exit: @Composable () -> Unit, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.align(Alignment.Center)) { content() }
        Box(modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = px(EXIT_BOTTOM_PX))) { exit() }
    }
}

/**
 * The way out, always on the panel: a small pill with a cross and its label, quieter than the screen's own buttons so
 * it never competes with them. Its ground is the cards' dark ink, half see-through: it is read over the sky and over the
 * pale garden floor alike (cream on a see-through ground disappeared on the floor). It only asks; leaving happens on
 * the card it opens.
 */
@Composable
internal fun ExitButton(label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(px(32f))
    Row(
        modifier =
            Modifier.height(px(64f))
                .tappable(
                    shape = shape,
                    role = Role.Button,
                    background = Modifier.background(CARD_BOTTOM.copy(alpha = 0.7f)).border(px(1.5f), Cream.copy(alpha = 0.3f), shape),
                    onClick = onClick,
                )
                .padding(start = px(26f), end = px(30f)),
        horizontalArrangement = Arrangement.spacedBy(px(12f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(px(18f))) {
            val stroke = px(3f).toPx()
            drawLine(Cream, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
            drawLine(Cream, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
        }
        Text(text = label, style = manrope(24f, FontWeight.SemiBold, Cream.copy(alpha = 0.9f), trackingPx = 0.48f))
    }
}

/** How long a screen takes to fade in when it appears, in milliseconds. */
private const val APPEAR_FADE_MS = 400

/**
 * Fades its content in from nothing once the panel has been put in front of where the user is looking
 * ([placed]); until then it shows nothing, so the move to the new place is never seen.
 */
@Composable
internal fun AppearFade(placed: Boolean, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(placed) { if (placed) alpha.animateTo(1f, tween(APPEAR_FADE_MS)) }
    Box(modifier = Modifier.alpha(alpha.value)) { content() }
}
