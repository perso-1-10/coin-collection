package io.github.perso110.coins

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import java.io.File

/** Full-screen photo with pinch zoom, pan and rotation. */
@Composable
fun Viewer(photos: List<Pair<String, String>>, start: Int, onClose: () -> Unit) {
    var index by remember { mutableIntStateOf(start) }
    var zoom by remember(index) { mutableFloatStateOf(1f) }
    var angle by remember(index) { mutableFloatStateOf(0f) }
    var pan by remember(index) { mutableStateOf(Offset.Zero) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            TextButton(onClick = onClose) { Text("Close", color = Color.White) }
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(index) {
                detectTransformGestures { _, drag, pinch, twist ->
                    zoom = (zoom * pinch).coerceIn(1f, 8f)
                    angle += twist
                    pan += drag
                }
            }) {
                AsyncImage(File(photos[index].second), photos[index].first, Modifier.fillMaxSize().graphicsLayer(
                    scaleX = zoom, scaleY = zoom, rotationZ = angle, translationX = pan.x, translationY = pan.y))
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
                Arrangement.Center, Alignment.CenterVertically) {
                photos.forEachIndexed { i, photo ->
                    TextButton(onClick = { index = i }) {
                        Text(photo.first, color = if (i == index) Color.Yellow else Color.White)
                    }
                }
            }
        }
    }
}
