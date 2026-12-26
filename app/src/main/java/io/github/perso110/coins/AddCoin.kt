package io.github.perso110.coins

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AddCoin(onSave: (Coin) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    // The draft lives in preferences, so it survives the app being closed.
    val draft = remember { context.getSharedPreferences("draft", Context.MODE_PRIVATE) }
    fun read(key: String) = draft.getString(key, null)?.takeIf { File(it).exists() }
    var frontOriginal by remember { mutableStateOf(read("frontOriginal")) }
    var frontCrop by remember { mutableStateOf(read("frontCrop")) }
    var backOriginal by remember { mutableStateOf(read("backOriginal")) }
    var backCrop by remember { mutableStateOf(read("backCrop")) }
    var retake by rememberSaveable { mutableStateOf<String?>(null) }
    var mainIsBack by rememberSaveable { mutableStateOf(false) }

    fun put(key: String, value: String?) { draft.edit().putString(key, value).apply() }
    fun clear(delete: Boolean) {
        if (delete) listOfNotNull(frontOriginal, frontCrop, backOriginal, backCrop).forEach { File(it).delete() }
        draft.edit().clear().apply()
    }

    BackHandler { onClose() } // Keeps the draft.

    val side = retake ?: when {
        frontCrop == null -> "front"
        backCrop == null -> "back"
        else -> null
    }

    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClick = onClose) { Text("Close (keep draft)") }
            TextButton(onClick = { clear(true); onClose() }) { Text("Discard") }
        }
        AnimatedContent(side, label = "step") { current ->
            if (current != null) {
                key(current) {
                    Capture(current) { original, crop ->
                        if (current == "front") {
                            listOfNotNull(frontOriginal, frontCrop).forEach { File(it).delete() }
                            frontOriginal = original; frontCrop = crop
                        } else {
                            listOfNotNull(backOriginal, backCrop).forEach { File(it).delete() }
                            backOriginal = original; backCrop = crop
                        }
                        put("${current}Original", original); put("${current}Crop", crop)
                        retake = null
                    }
                }
            } else {
                val front = frontCrop
                val back = backCrop
                if (front != null && back != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Review", style = MaterialTheme.typography.headlineSmall)
                        Sides(front, back, mainIsBack) { mainIsBack = it }
                        Row {
                            TextButton(onClick = { retake = "front" }) { Text("Retake front") }
                            TextButton(onClick = { retake = "back" }) { Text("Retake back") }
                        }
                        var saving by remember { mutableStateOf(false) }
                        Button(enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
                            saving = true // Blocks duplicate saves.
                            val coin = Coin(frontOriginal = frontOriginal!!, frontCrop = front,
                                backOriginal = backOriginal!!, backCrop = back, mainIsBack = mainIsBack)
                            clear(false)
                            onSave(coin)
                        }) { Text("Save coin") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Capture(side: String, onDone: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = pending
        if (ok && path != null) photo = path else path?.let { File(it).delete() }
        pending = null
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) { runCatching { importPhoto(context, uri) }.getOrNull() }
            if (file != null) photo = file.absolutePath else error = "Could not import that photo."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (side == "front") "1. Front" else "2. Back", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                error = null
                val file = imageFile(context, "jpg")
                pending = file.absolutePath
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                runCatching { camera.launch(uri) }.onFailure { error = "No camera app found." }
            }) { Text("Camera") }
            OutlinedButton(onClick = {
                error = null
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Import") }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        photo?.let { path -> key(path) { Cropper(path) { crop -> onDone(path, crop) } } }
    }
}

@Composable
private fun Cropper(path: String, onNext: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var angle by rememberSaveable { mutableFloatStateOf(0f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) { runCatching { loadBitmap(path) }.getOrNull() }
        failed = bitmap == null
    }

    val image = bitmap
    if (image == null) {
        if (failed) Text("Could not open this photo. Please choose another.") else CircularProgressIndicator()
        return
    }
    Text("Drag, pinch and twist to fit the coin in the circle")
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().pointerInput(Unit) {
        detectTransformGestures { _, pan, gestureZoom, rotation ->
            zoom = (zoom * gestureZoom).coerceIn(0.5f, 10f)
            angle += rotation
            panX += pan.x / size.width
            panY += pan.y / size.width
        }
    }) {
        drawIntoCanvas {
            it.nativeCanvas.drawBitmap(image, cropMatrix(image, size.width, zoom, angle, panX, panY),
                Paint(Paint.FILTER_BITMAP_FLAG))
        }
        drawCircle(Color.White, radius = size.width * CIRCLE / 2, style = Stroke(3.dp.toPx()))
    }
    Text("Fine rotation")
    Slider(value = angle.coerceIn(-180f, 180f), onValueChange = { angle = it }, valueRange = -180f..180f)
    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
        busy = true
        scope.launch {
            val file = withContext(Dispatchers.Default) { renderCrop(context, image, zoom, angle, panX, panY) }
            onNext(file.absolutePath)
        }
    }) { Text("Next") }
}
