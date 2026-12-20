package dev.sidali.hark

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * The one place for colors, sizes, type, springs and the shared components.
 * Colors are the sidali.dev palette ("Miel du Champsaur"), seeded on Hark's own color, Gentian
 * #3F4FA3: the same gentian as the app icon, in light and dark. Screens never pick a raw color: they ask
 * Tokens.colors for a role.
 */
object Tokens {
    // 4 dp grid
    val space4 = 4.dp
    val space8 = 8.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space20 = 20.dp
    val space24 = 24.dp
    val space32 = 32.dp

    val gutter = 24.dp
    val cardRadius = 24.dp
    val cardPadding = 20.dp
    val cardGap = 14.dp
    val buttonRadius = 14.dp
    val buttonHeight = 54.dp
    val mainHeight = 72.dp
    /** How far a key travels, and how much darker its base is. */
    val keyDepth = 5.dp
    val noteDepth = 8.dp
    val smallKeyHeight = 53.dp
    const val keyShade = 0.38f

    /** The darker base under a key of this color. */
    fun shaded(cap: Color): Color = lerp(cap, Color.Black, keyShade)
    const val keyDamping = 0.38f
    const val keyStiffness = 700f
    val noteHeight = 132.dp
    val staffHeight = 62.dp
    val staffWidth = 68.dp
    const val staffAlpha = 0.55f
    val mark = 18.dp
    val progressDot = 10.dp
    val textWidth = 320.dp
    val dot = 10.dp
    val check = 28.dp
    val hairline = 1.dp
    /** Smallest height of anything tappable. */
    val touchTarget = 48.dp

    /** Tinted (secondary) buttons: the role color at 12 %. */
    const val tintAlpha = 0.12f
    /** A disabled action. */
    const val disabledAlpha = 0.38f
    /** A note button that cannot be tapped yet. */
    const val waitingAlpha = 0.6f

    const val fadeInMs = 300
    const val fadeOutMs = 200
    const val pulseMs = 1400
    const val heroLoopMs = 3600

    /** The roles the screens use. */
    val colors: Roles
        @Composable @ReadOnlyComposable get() = LocalRoles.current
}

/**
 * The palette, as plain ARGB values so a unit test can check every text and background pair against
 * WCAG AA (ContrastTest). These and the launch window colors in res/ are the only literal colors.
 */
object Palette {
    // sidali.dev family
    const val GENTIAN = 0xFF3F4FA3L
    const val HONEY = 0xFFE9A23BL
    const val INK = 0xFF1F2A22L
    const val CREAM = 0xFFFBF7EFL

    object Light {
        const val PAGE = CREAM
        const val CARD = 0xFFFFFFFFL
        const val RAISED = 0xFFF2ECE0L
        const val KEY_BASE = 0xFFC9BFAAL
        const val HAIRLINE = 0xFFE6DECFL
        const val OUTLINE = 0xFF7D8C82L
        const val TEXT = INK
        const val SECONDARY = 0xFF4A5A4FL
        const val ACCENT = GENTIAN
        const val ON_ACCENT = CREAM
        const val GOOD = 0xFF2B7A44L
        const val ON_GOOD = CREAM
        const val WARNING = 0xFF8A5100L
        const val DANGER = 0xFFB3261EL
        const val ON_DANGER = 0xFFFFFFFFL
        const val HERO_BODY = INK
    }

    object Dark {
        const val PAGE = 0xFF12201AL
        const val CARD = 0xFF1C2E26L
        const val RAISED = 0xFF263B31L
        const val KEY_BASE = 0xFF0B1511L
        const val HAIRLINE = 0xFF2E4539L
        const val OUTLINE = 0xFF7F978AL
        const val TEXT = 0xFFF3F0E8L
        const val SECONDARY = 0xFF9FB3A8L
        /** Gentian, lighter so it reads on the dark page (tone 80 of the same hue). */
        const val ACCENT = 0xFFB9C3FFL
        const val ON_ACCENT = 0xFF12201AL
        const val GOOD = 0xFF7BD69AL
        const val ON_GOOD = 0xFF12201AL
        const val WARNING = 0xFFFFB86BL
        const val DANGER = 0xFFFFB4ABL
        const val ON_DANGER = 0xFF690005L
        const val HERO_BODY = 0xFFE9E3D6L
    }
}

/** What each color is for. */
@Immutable
class Roles(
    /** Page behind the cards. */
    val page: Color,
    /** Cards. */
    val card: Color,
    /** One step above a card: the empty thumbnail. */
    val raised: Color,
    /** Dividers. */
    val hairline: Color,
    /** Something that is off: an empty ring, a still dot. */
    val outline: Color,
    val text: Color,
    val secondaryText: Color,
    /** The one filled action per screen, links, and tinted buttons. */
    val accent: Color,
    val onAccent: Color,
    /** A right answer. */
    val success: Color,
    val onSuccess: Color,
    /** Something still needs doing. */
    val warning: Color,
    /** Destructive actions (Erase everything). */
    val danger: Color,
    val onDanger: Color,
    /** Hero: the phone body, its screen in Gentian, cream content, and one honey block. */
    val heroBody: Color,
    val heroScreen: Color,
    val onHero: Color,
    val honey: Color,
    val onHoney: Color,
    /** What a neutral key stands on. */
    val keyBase: Color,
)

private val LocalRoles = staticCompositionLocalOf<Roles> { error("HarkTheme is missing") }

private fun c(argb: Long) = Color(argb)

private fun roles(dark: Boolean): Roles = if (dark) with(Palette.Dark) {
    Roles(
        page = c(PAGE), card = c(CARD), raised = c(RAISED), hairline = c(HAIRLINE), outline = c(OUTLINE),
        text = c(TEXT), secondaryText = c(SECONDARY), accent = c(ACCENT), onAccent = c(ON_ACCENT),
        success = c(GOOD), onSuccess = c(ON_GOOD), warning = c(WARNING), danger = c(DANGER), onDanger = c(ON_DANGER),
        heroBody = c(HERO_BODY), heroScreen = c(Palette.GENTIAN), onHero = c(Palette.CREAM), honey = c(Palette.HONEY), onHoney = c(Palette.INK), keyBase = c(KEY_BASE),
    )
} else with(Palette.Light) {
    Roles(
        page = c(PAGE), card = c(CARD), raised = c(RAISED), hairline = c(HAIRLINE), outline = c(OUTLINE),
        text = c(TEXT), secondaryText = c(SECONDARY), accent = c(ACCENT), onAccent = c(ON_ACCENT),
        success = c(GOOD), onSuccess = c(ON_GOOD), warning = c(WARNING), danger = c(DANGER), onDanger = c(ON_DANGER),
        heroBody = c(HERO_BODY), heroScreen = c(Palette.GENTIAN), onHero = c(Palette.CREAM), honey = c(Palette.HONEY), onHoney = c(Palette.INK), keyBase = c(KEY_BASE),
    )
}

/** The Material scheme behind the few Material components (switch, text field), from the same roles. */
private fun scheme(r: Roles, dark: Boolean) = if (dark) darkColorScheme(
    primary = r.accent, onPrimary = r.onAccent, primaryContainer = r.raised, onPrimaryContainer = r.text,
    secondary = r.accent, onSecondary = r.onAccent, tertiary = r.honey, onTertiary = c(Palette.INK),
    background = r.page, onBackground = r.text, surface = r.page, onSurface = r.text,
    surfaceVariant = r.raised, onSurfaceVariant = r.secondaryText, surfaceContainerHighest = r.raised,
    surfaceContainer = r.card, surfaceContainerHigh = r.raised, surfaceContainerLow = r.card,
    outline = r.outline, outlineVariant = r.hairline, error = r.danger, onError = r.onDanger,
) else lightColorScheme(
    primary = r.accent, onPrimary = r.onAccent, primaryContainer = r.raised, onPrimaryContainer = r.text,
    secondary = r.accent, onSecondary = r.onAccent, tertiary = r.honey, onTertiary = c(Palette.INK),
    background = r.page, onBackground = r.text, surface = r.page, onSurface = r.text,
    surfaceVariant = r.raised, onSurfaceVariant = r.secondaryText, surfaceContainerHighest = r.raised,
    surfaceContainer = r.card, surfaceContainerHigh = r.raised, surfaceContainerLow = r.card,
    outline = r.outline, outlineVariant = r.hairline, error = r.danger, onError = r.onDanger,
)

/*
 * Type: Bricolage Grotesque for titles (700, tracking -2 %), Figtree for everything else. Both are
 * variable fonts under the SIL Open Font License, bundled in res/font (licenses in assets/licenses).
 * Sizes are in sp, so the system text size is respected.
 */
@OptIn(ExperimentalTextApi::class)
private fun bricolage(opticalSize: Float) = FontFamily(
    Font(
        R.font.bricolage_grotesque, FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontWeight.Bold, FontStyle.Normal, FontVariation.Setting("opsz", opticalSize), FontVariation.width(100f),
        ),
    ),
)

private val Display = bricolage(48f)
private val Title = bricolage(18f)

@OptIn(ExperimentalTextApi::class)
private fun figtree(w: FontWeight) = Font(R.font.figtree, w, variationSettings = FontVariation.Settings(w, FontStyle.Normal))
private val Body = FontFamily(figtree(FontWeight.Normal), figtree(FontWeight.Medium), figtree(FontWeight.SemiBold), figtree(FontWeight.Bold))

private val TitleTracking = (-0.02).em

private val HarkType = Typography(
    displaySmall = TextStyle(fontFamily = Display, fontSize = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = TitleTracking, lineHeight = 46.sp),
    headlineLarge = TextStyle(fontFamily = Display, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = TitleTracking, lineHeight = 40.sp),
    headlineSmall = TextStyle(fontFamily = Title, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = TitleTracking, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Title, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = TitleTracking, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = Body, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Body, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = Body, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = Body, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.06.em),
)

@Composable
fun HarkTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val r = remember(dark) { roles(dark) }
    val s = remember(r, dark) { scheme(r, dark) }
    val shapes = Shapes(large = RoundedCornerShape(Tokens.cardRadius))
    CompositionLocalProvider(LocalRoles provides r) {
        MaterialTheme(colorScheme = s, typography = HarkType, shapes = shapes) {
            Surface(color = r.page, contentColor = r.text, content = content)
        }
    }
}

/**
 * An arcade key: a cap standing on a darker base. It sinks to the base under the finger, from the first
 * frame, and springs back up. [down] keeps it sunk: chosen already, or not to be pressed yet.
 * The view's haptics click on the way down and on the way up (so the system setting is respected).
 */
@Composable
fun Key(
    cap: Color,
    modifier: Modifier = Modifier,
    radius: Dp = Tokens.buttonRadius,
    depth: Dp = Tokens.keyDepth,
    down: Boolean = false,
    enabled: Boolean = true,
    base: Color = Tokens.shaded(cap),
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val view = LocalView.current
    val rest by rememberUpdatedState(if (down) 1f else 0f)
    val sunk = remember { Animatable(rest) }
    val up = spring<Float>(Tokens.keyDamping, Tokens.keyStiffness)
    LaunchedEffect(down) { sunk.animateTo(rest, up) }
    LaunchedEffect(src) {
        var push: Job? = null
        src.interactions.collect { i ->
            if (i is PressInteraction.Press) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                push = launch { sunk.animateTo(1f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessHigh)) }
            } else if (i is PressInteraction.Release || i is PressInteraction.Cancel) {
                // Even the shortest tap goes all the way down first.
                launch { push?.join(); view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE); sunk.animateTo(rest, up) }
            }
        }
    }
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .drawBehind {
                val d = depth.toPx()
                drawRoundRect(base, Offset(0f, d), Size(size.width, size.height - d), CornerRadius(radius.toPx()))
            }
            .padding(bottom = depth)
            .graphicsLayer { translationY = sunk.value * depth.toPx() }
            .clip(shape).background(cap),
        contentAlignment = Alignment.Center,
        propagateMinConstraints = false,
        content = content,
    )
}

/** Rounded card, no shadow. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Tokens.cardRadius)).background(Tokens.colors.card).padding(Tokens.cardPadding),
        content = content,
    )
}

/** Small uppercase label at the top of a card. */
@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = Tokens.colors.secondaryText)
}

/** Large filled action, in honey: one per screen. */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Tokens.colors
    Key(
        c.honey, modifier.fillMaxWidth().height(Tokens.mainHeight), Tokens.cardRadius, Tokens.noteDepth,
        down = !enabled, enabled = enabled, onClick = onClick,
    ) { Swap(text) { Text(it, color = c.onHoney, style = MaterialTheme.typography.headlineSmall) } }
}

/** Small key with a word or two, for an action inside a row. */
@Composable
fun Capsule(text: String, onClick: () -> Unit) {
    val c = Tokens.colors
    Key(c.raised, Modifier.height(Tokens.smallKeyHeight), base = c.keyBase, onClick = onClick) {
        Text(text, color = c.accent, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = Tokens.space16))
    }
}

/** Switch in the accent, with a tick as it flips. */
@Composable
fun AccentSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?) {
    val view = LocalView.current
    Switch(
        checked = checked,
        onCheckedChange = onChange?.let { f -> { v: Boolean -> toggleHaptic(view, v); f(v) } },
        colors = SwitchDefaults.colors(
            checkedTrackColor = Tokens.colors.accent, checkedThumbColor = Tokens.colors.onAccent,
            checkedIconColor = Tokens.colors.accent, checkedBorderColor = Color.Transparent,
            uncheckedTrackColor = Tokens.colors.raised, uncheckedThumbColor = Tokens.colors.outline,
            uncheckedBorderColor = Tokens.colors.outline,
        ),
    )
}

/** Toggle feel: distinct on and off ticks where the system has them. */
fun toggleHaptic(view: android.view.View, on: Boolean) {
    view.performHapticFeedback(
        when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> HapticFeedbackConstants.CLOCK_TICK
            on -> HapticFeedbackConstants.TOGGLE_ON
            else -> HapticFeedbackConstants.TOGGLE_OFF
        },
    )
}

/** Status dot, pulsing when [live]. */
@Composable
fun StatusDot(color: Color, live: Boolean) {
    val t = rememberInfiniteTransition(label = "dot")
    val a by t.animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(Tokens.pulseMs, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a",
    )
    Box(Modifier.size(Tokens.dot).clip(CircleShape).background(if (live) color.copy(alpha = a) else color))
}

/** A check or a cross, in [color]: right or wrong is never told by color alone. */
@Composable
fun Mark(right: Boolean, color: Color) {
    Canvas(Modifier.size(Tokens.mark)) {
        val u = size.minDimension / 24f
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 3.4f * u, StrokeCap.Round)
        if (right) { line(4f, 13f, 9.5f, 18.5f); line(9.5f, 18.5f, 20f, 6f) } else { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
    }
}

/** Round check, in the accent. */
@Composable
fun Check() {
    val bg = Tokens.colors.accent
    val ink = Tokens.colors.onAccent
    Canvas(Modifier.size(Tokens.check)) {
        drawCircle(bg)
        val u = size.minDimension / 28f
        drawLine(ink, Offset(8 * u, 14.5f * u), Offset(12.5f * u, 19 * u), 3f * u, StrokeCap.Round)
        drawLine(ink, Offset(12.5f * u, 19 * u), Offset(20 * u, 9.5f * u), 3f * u, StrokeCap.Round)
    }
}

/** Empty ring, same size as [Check]: something that is off. */
@Composable
fun EmptyCheck() {
    val ring = Tokens.colors.outline
    Canvas(Modifier.size(Tokens.check)) {
        val w = 2f * size.minDimension / 28f
        drawCircle(ring, radius = (size.minDimension - w) / 2, style = Stroke(w))
    }
}
