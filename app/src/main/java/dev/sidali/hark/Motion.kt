package dev.sidali.hark

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Every movement of the app, all springs: they start from where things are, and can be interrupted.
 * With system animations off, Compose jumps straight to the end of each one.
 */
object Motion {
    /** Lively, with a visible bounce: an answer, a mark, a dot. */
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.42f, stiffness = 420f)

    /** Settles quickly, a hint of bounce: text and numbers that change. */
    fun <T> soft(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.75f, stiffness = 380f)

    /** Colors: no bounce. */
    fun <T> tint(): FiniteAnimationSpec<T> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    const val STAGGER_MS = 28L
    const val ENTER_SCALE = 0.7f
    const val POP_VELOCITY = 4.2f
    const val SHAKE_VELOCITY = 2600f
    const val HOP_VELOCITY = 26f
}

/** Pops in when it first appears, [index] steps after the others. [key] plays it again. */
@Composable
fun Modifier.enter(key: Any?, index: Int): Modifier {
    val scale = remember(key) { Animatable(Motion.ENTER_SCALE) }
    LaunchedEffect(key) {
        delay(index * Motion.STAGGER_MS)
        scale.animateTo(1f, Motion.bouncy())
    }
    return graphicsLayer {
        scaleX = scale.value; scaleY = scale.value
        alpha = ((scale.value - Motion.ENTER_SCALE) / (1f - Motion.ENTER_SCALE)).coerceIn(0f, 1f)
    }
}

/** The reaction of a note button: right swells and settles, wrong shakes its head. */
@Composable
fun Modifier.react(right: Boolean, wrong: Boolean): Modifier {
    val scale = remember { Animatable(1f) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(right, wrong) {
        if (right) launch { scale.animateTo(1f, Motion.bouncy(), Motion.POP_VELOCITY) }
        if (wrong) launch { shake.animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 1200f), Motion.SHAKE_VELOCITY) }
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value; translationX = shake.value }
}

/** A hop, in staff gaps, each time [active] turns on. */
@Composable
fun hop(active: Boolean): () -> Float {
    val y = remember { Animatable(0f) }
    LaunchedEffect(active) { if (active) y.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 260f), Motion.HOP_VELOCITY) }
    return { y.value }
}

/** Content that slides and fades from one value to the next. */
@Composable
fun <T> Swap(value: T, modifier: Modifier = Modifier, up: Boolean = true, content: @Composable (T) -> Unit) {
    AnimatedContent(
        value, modifier, contentAlignment = Alignment.Center, label = "swap",
        transitionSpec = {
            val d = if (up) 1 else -1
            (fadeIn(Motion.soft()) + slideInVertically(Motion.soft()) { d * it / 2 } + scaleIn(Motion.soft(), 0.92f)) togetherWith
                (fadeOut(Motion.tint()) + slideOutVertically(Motion.soft()) { -d * it / 2 }) using SizeTransform(clip = false) { _, _ -> Motion.soft() }
        },
    ) { content(it) }
}

/** Content that pops from one value to the next, in place. */
@Composable
fun <T> Pop(value: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    AnimatedContent(
        value, modifier, contentAlignment = Alignment.Center, label = "pop",
        transitionSpec = {
            (fadeIn(Motion.tint()) + scaleIn(Motion.bouncy(), 0.3f)) togetherWith (fadeOut(Motion.tint()) + scaleOut(Motion.soft(), 0.6f)) using
                SizeTransform(clip = false) { _, _ -> Motion.soft() }
        },
    ) { content(it) }
}
