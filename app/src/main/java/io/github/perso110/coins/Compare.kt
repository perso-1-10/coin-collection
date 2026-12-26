package io.github.perso110.coins

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

private val ROWS = listOf("name", "year", "denomination", "material", "weight", "diameter", "condition",
    "faceValue", "value", "paid")

@Composable
fun Compare(coins: List<Coin>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    // One zoom and position shared by every photo keeps them synchronized.
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var angle by remember { mutableFloatStateOf(0f) }
    val column = 160.dp
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row {
            TextButton(onClick = onBack) { Text("‹ Back") }
            TextButton(onClick = { zoom = 1f; pan = Offset.Zero; angle = 0f }) { Text("Reset zoom") }
        }
        Text("Pinch a photo to zoom all of them. Swipe the table sideways for more.")
        Slider(angle, { angle = it }, valueRange = -180f..180f)
        Column(Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
            listOf(false, true).forEach { back ->
                Text(if (back) "Back" else "Front", style = MaterialTheme.typography.titleMedium)
                Row {
                    coins.forEachIndexed { i, coin ->
                        Box(Modifier.size(column).padding(4.dp).clipToBounds().pointerInput(Unit) {
                            detectTransformGestures { _, drag, pinch, _ ->
                                zoom = (zoom * pinch).coerceIn(1f, 8f)
                                pan = if (zoom > 1f) pan + drag else Offset.Zero
                            }
                        }) {
                            // Rotation aligns the other coins against the first one.
                            AsyncImage(File(if (back) coin.backCrop else coin.frontCrop), coin.text("name"),
                                Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom,
                                    translationX = pan.x, translationY = pan.y, rotationZ = if (i == 0) 0f else angle))
                        }
                    }
                }
            }
            ROWS.forEach { key ->
                val field = FIELDS.first { it.key == key }
                val differs = coins.map { it.text(key).trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size > 1
                Text(field.label + if (differs) "  •  differs" else "", style = MaterialTheme.typography.labelMedium)
                Row(if (differs) Modifier.background(MaterialTheme.colorScheme.tertiaryContainer) else Modifier) {
                    coins.forEach { Text(it.text(key).ifBlank { "—" }, Modifier.width(column).padding(4.dp)) }
                }
            }
        }
    }
}
