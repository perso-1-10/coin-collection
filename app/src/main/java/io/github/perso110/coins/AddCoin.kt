package io.github.perso110.coins

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

@Composable
fun AddCoin(source: String, onSave: (Coin, Boolean) -> Unit, onClose: () -> Unit) {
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

    var askDraft by rememberSaveable { mutableStateOf(frontCrop != null || backCrop != null) }
    if (askDraft) AlertDialog(onDismissRequest = { askDraft = false },
        title = { Text("Unfinished coin") },
        text = { Text("Continue where you left off, or start again with the front?") },
        confirmButton = { TextButton(onClick = { askDraft = false }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = {
            clear(true)
            frontOriginal = null; frontCrop = null; backOriginal = null; backCrop = null
            mainIsBack = false; retake = null; askDraft = false
        }) { Text("Start new") } })

    val side = retake ?: when {
        frontCrop == null -> "front"
        backCrop == null -> "back"
        else -> null
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
    Column(Modifier.weight(1f).fillMaxWidth().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClick = onClose) { Text("Close (keep draft)") }
            TextButton(onClick = { clear(true); onClose() }) { Text("Discard") }
        }
        if (side != null) Text(if (side == "front") "Photograph the front" else "Photograph the back",
            style = MaterialTheme.typography.headlineSmall)
        key(side) {
            val current = side
            if (current != null) {
                key(current) {
                    Capture(current, source) { original, crop ->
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
                        var saving by remember { mutableStateOf(false) }
                        Button(enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
                            saving = true // Blocks duplicate saves.
                            val coin = Coin(frontOriginal = frontOriginal!!, frontCrop = front,
                                backOriginal = backOriginal!!, backCrop = back, mainIsBack = mainIsBack)
                            clear(false)
                            onSave(coin, false)
                        }) { Text("Save coin") }
                        OutlinedButton(enabled = !saving, modifier = Modifier.fillMaxWidth(), onClick = {
                            val coin = Coin(frontOriginal = frontOriginal!!, frontCrop = front,
                                backOriginal = backOriginal!!, backCrop = back, mainIsBack = mainIsBack)
                            clear(false)
                            onSave(coin, true)
                            // Reset for the next coin in a batch.
                            frontOriginal = null; frontCrop = null; backOriginal = null; backCrop = null
                            mainIsBack = false
                        }) { Text("Save and add next coin") }
                        Row {
                            TextButton(onClick = { retake = "front" }) { Text("Retake front") }
                            TextButton(onClick = { retake = "back" }) { Text("Retake back") }
                        }
                    }
                }
            }
        }
    }
    if (side != null) Segmented("Front", "Back", side == "back") { back -> retake = if (back) "back" else "front" }
    }
}

@Composable
private fun Capture(side: String, source: String, onDone: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photo by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) { runCatching { importPhoto(context, uri) }.getOrNull() }
            if (file != null) photo = file.absolutePath else error = "Could not import that photo."
        }
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    LaunchedEffect(Unit) { if (source == "import" && !opened) { opened = true; pick() } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val path = photo
        if (path != null) {
            key(path) { Cropper(path) { crop -> onDone(path, crop) } }
            TextButton(onClick = { File(path).delete(); photo = null }) { Text("Retake") }
        } else if (source == "import") {
            Button(onClick = { pick() }) { Text("Choose $side photo") }
        } else {
            Camera { photo = it }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun Camera(onPhoto: (String) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) { if (!allowed) ask.launch(Manifest.permission.CAMERA) }
    if (!allowed) {
        Text("Camera access is needed to photograph coins. You can also allow it in phone Settings.")
        Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
        return
    }
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            imageCaptureResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY).build()
        }
    }
    DisposableEffect(owner) {
        controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clipToBounds()) {
        AndroidView(factory = {
            PreviewView(it).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                this.controller = controller
            }
        }, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White, radius = size.width * CIRCLE / 2, style = Stroke(3.dp.toPx()))
        }
    }
    if (failed) Text("Could not take the photo. Try again.", color = MaterialTheme.colorScheme.error)
    FilledIconButton(enabled = !busy, modifier = Modifier.size(72.dp), onClick = {
        busy = true
        failed = false
        val file = imageFile(context, "jpg")
        runCatching {
            controller.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(),
                ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                        busy = false
                        onPhoto(file.absolutePath)
                    }
                    override fun onError(exception: ImageCaptureException) {
                        busy = false
                        failed = true
                        file.delete()
                    }
                })
        }.onFailure { busy = false; failed = true }
    }) { Text("●", fontSize = 32.sp) }
}

@Composable
private fun Cropper(path: String, onNext: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var angle by rememberSaveable { mutableFloatStateOf(0f) }
    var fine by rememberSaveable { mutableFloatStateOf(0f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var notFound by remember { mutableStateOf(false) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    // A smaller copy keeps gestures smooth. The full photo is only loaded when saving.
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) { runCatching { loadBitmap(path, 1600) }.getOrNull() }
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
            it.nativeCanvas.drawBitmap(image,
                cropMatrix(image, size.width, zoom, angle + fine, panX, panY), paint)
        }
        drawCircle(Color.White, radius = size.width * CIRCLE / 2, style = Stroke(2.dp.toPx()))
    }
    if (saveFailed) Text("Could not save the photo. Please try again.", color = MaterialTheme.colorScheme.error)
    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
        busy = true
        saveFailed = false
        scope.launch {
            val file = withContext(Dispatchers.Default) {
                runCatching { renderCrop(context, loadBitmap(path, 4096)!!, zoom, angle + fine, panX, panY) }
                    .getOrNull()
            }
            if (file != null) onNext(file.absolutePath) else { saveFailed = true; busy = false }
        }
    }) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("  Saving photo")
        } else Text("Next")
    }
    OutlinedButton(enabled = !busy, onClick = {
        scope.launch {
            val circle = withContext(Dispatchers.Default) { findCoin(image) }
            if (circle == null) notFound = true else {
                notFound = false
                angle = 0f; fine = 0f
                val side = minOf(image.width, image.height)
                zoom = (CIRCLE * side / (2f * circle.radius)).coerceIn(0.5f, 10f)
                panX = -(circle.x - image.width / 2f) * zoom / side
                panY = -(circle.y - image.height / 2f) * zoom / side
            }
        }
    }) { Text("Auto-fit coin") }
    if (notFound) Text("No clear coin edge found. Please adjust by hand.")
    // The size slider is logarithmic, so small and large sizes are equally easy to set.
    Text("Size ${(zoom * 100).roundToInt()}%")
    Slider(value = ln(zoom), onValueChange = { zoom = exp(it) }, valueRange = ln(0.5f)..ln(10f),
        enabled = !busy)
    Text("Fine rotation %.1f°".format(fine))
    Slider(value = fine, onValueChange = { fine = it }, valueRange = -15f..15f, enabled = !busy)
    Row {
        TextButton(enabled = !busy, onClick = { angle += 90f }) { Text("Turn 90°") }
        TextButton(enabled = !busy, onClick = { zoom = 1f; angle = 0f; fine = 0f; panX = 0f; panY = 0f }) {
            Text("Reset")
        }
    }
}
