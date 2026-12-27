package io.github.perso110.coins

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap

/** Two-choice selector with a rectangle that slides to the chosen side. */
@Composable
fun Segmented(first: String, second: String, isSecond: Boolean, onChange: (Boolean) -> Unit) {
    val half = 110.dp
    val offset by animateDpAsState(if (isSecond) half else 0.dp, spring(dampingRatio = 0.8f), label = "slide")
    val haptics = LocalHapticFeedback.current
    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        Box(Modifier.offset(x = offset).size(half, 40.dp).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary))
        Row {
            listOf(first, second).forEachIndexed { index, label ->
                val selected = (index == 1) == isSecond
                Box(Modifier.size(half, 40.dp).clickable(role = Role.Tab) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChange(index == 1)
                }, Alignment.Center) {
                    Text(label, color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Tap for the last used method; hold for 0.8 seconds to choose. */
@Composable
fun AddButton(onTap: () -> Unit, onHold: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.pressScale().size(width = 64.dp, height = 32.dp)
            .semantics {
                onClick("Add coin") { tap(); true }
                onLongClick("Choose camera or import") { hold(); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    var released = false
                    val finished = withTimeoutOrNull(800) {
                        released = waitForUpOrCancellation() != null
                        true
                    }
                    if (finished == null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        hold()
                        waitForUpOrCancellation()
                    } else if (released) tap()
                }
            }) {
        // Drawn rather than typed, so the plus is exactly centred.
        val ink = MaterialTheme.colorScheme.onPrimary
        Canvas(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp)) {
            val width = 2.5.dp.toPx()
            drawLine(ink, Offset(0f, center.y), Offset(size.width, center.y), width, StrokeCap.Round)
            drawLine(ink, Offset(center.x, 0f), Offset(center.x, size.height), width, StrokeCap.Round)
        }
    }
}
