package io.github.perso110.coins

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
val LocalScreen = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Lets a coin photo fly between the collection and its detail page. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedCoin(id: String): Modifier {
    val shared = LocalShared.current ?: return this
    val screen = LocalScreen.current ?: return this
    return with(shared) {
        this@sharedCoin.sharedElement(rememberSharedContentState("coin-$id"), screen)
    }
}

/** Gentle springy shrink while a finger is down. */
@Composable
fun Modifier.pressScale(): Modifier {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "press")
    return this.graphicsLayer { scaleX = scale; scaleY = scale }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            pressed = true
            waitForUpOrCancellation()
            pressed = false
        }
    }
}

/** Staggered fade and rise, played once per visit. */
@Composable
fun Modifier.enter(index: Int): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress by animateFloatAsState(if (shown) 1f else 0f,
        tween(320, delayMillis = index * 50), label = "enter")
    LaunchedEffect(Unit) { shown = true }
    return graphicsLayer { alpha = progress; translationY = (1f - progress) * 48f }
}

fun slide(forward: Boolean): ContentTransform {
    val motion = spring<IntOffset>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
    val direction = if (forward) 1 else -1
    return (slideInHorizontally(motion) { direction * it / 5 } + fadeIn(tween(220))) togetherWith
        (slideOutHorizontally(motion) { -direction * it / 8 } + fadeOut(tween(160)))
}
