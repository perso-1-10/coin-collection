package io.github.perso110.coins

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Sides(front: String, back: String, mainIsBack: Boolean, sharedId: String? = null, onMain: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(false to front, true to back).forEach { (isBack, path) ->
                val label = if (isBack) "Back" else "Front"
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(File(path), label,
                        (if (sharedId != null && isBack == mainIsBack) Modifier.sharedCoin(sharedId) else Modifier)
                            .fillMaxWidth().aspectRatio(1f))
                    Text(label)
                    if (isBack == mainIsBack) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("Main") }
                }
            }
        }
        Text("Main photo", Modifier.padding(8.dp))
        Segmented("Front", "Back", mainIsBack, onMain)
    }
}

@Composable
fun Details(coin: Coin, onChange: (Coin) -> Unit, onBin: (Coin) -> Unit, onPurge: (Coin) -> Unit, onBack: () -> Unit,
            onEditing: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by remember(coin.id) { mutableStateOf(coin) }
    var help by remember { mutableStateOf<Field?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var slot by rememberSaveable { mutableStateOf("extra1") }
    var menu by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(editing) { onEditing(editing) }
    var download by rememberSaveable { mutableStateOf("") }
    val savePng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null && download.isNotEmpty()) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                        File(download).inputStream().use { it.copyTo(out) }
                    }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) "PNG saved" else "Could not save the PNG", Toast.LENGTH_SHORT).show()
        }
    }
    val view = if (editing) draft else coin

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) { runCatching { importPhoto(context, uri) }.getOrNull() }
            // Extra photos are saved at once, so an imported file is never orphaned.
            if (file != null) {
                draft = draft.set(slot, file.absolutePath)
                onChange(coin.set(slot, file.absolutePath))
            }
        }
    }
    BackHandler(editing) { editing = false }
    // The page shrinks with the back gesture and springs back if it is cancelled.
    var backProgress by remember { mutableFloatStateOf(0f) }
    PredictiveBackHandler(!editing) { events ->
        try {
            events.collect { backProgress = it.progress }
            onBack()
        } catch (cancelled: CancellationException) {
            backProgress = 0f
            throw cancelled
        }
    }

    Box(Modifier.fillMaxSize().graphicsLayer {
        val scale = 1f - backProgress * 0.08f
        scaleX = scale; scaleY = scale
    }) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClick = { if (editing) editing = false else onBack() }) {
                Text(if (editing) "Cancel" else "‹ Back")
            }
            TextButton(onClick = {
                val changed = view.copy(favorite = !view.favorite)
                draft = changed
                onChange(coin.copy(favorite = changed.favorite))
            }) { Text(if (view.favorite) "★ Favourite" else "☆ Favourite") }
            Box {
                TextButton(onClick = { menu = true }) { Text("⋮", style = MaterialTheme.typography.headlineMedium) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    listOf("front" to coin.frontCrop, "back" to coin.backCrop).forEach { (side, path) ->
                        DropdownMenuItem({ Text("Download $side PNG") }, {
                            menu = false
                            download = path
                            savePng.launch("coin-$side-${coin.id.take(8)}.png")
                        })
                    }
                    if (coin.deletedAt == 0L) DropdownMenuItem({ Text("Delete") }, { menu = false; onBin(coin) })
                    else {
                        DropdownMenuItem({ Text("Restore") },
                            { menu = false; onChange(coin.copy(deletedAt = 0)); onBack() })
                        DropdownMenuItem({ Text("Delete forever") }, { menu = false; confirm = true })
                    }
                }
            }
        }
        val photos = listOf("Front" to view.frontCrop, "Back" to view.backCrop,
            "Extra 1" to view.get("extra1"), "Extra 2" to view.get("extra2"),
            "Original front" to view.frontOriginal, "Original back" to view.backOriginal)
            .filter { it.second.isNotEmpty() }
        OutlinedButton(onClick = { viewing = 0 }) { Text("Full screen and zoom") }
        viewing?.let { Viewer(photos, it) { viewing = null } }
        Sides(view.frontCrop, view.backCrop, view.mainIsBack, coin.id) { back ->
            draft = draft.copy(mainIsBack = back)
            onChange(coin.copy(mainIsBack = back))
        }
        listOf("extra1", "extra2").forEachIndexed { index, key ->
            val path = view.get(key)
            if (path.isNotEmpty()) AsyncImage(File(path), "Extra photo ${index + 1}",
                Modifier.fillMaxWidth().height(200.dp))
            if (editing) OutlinedButton(onClick = {
                slot = key
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text("Choose extra photo ${index + 1}") }
        }
        FIELDS.forEach { field ->
            val value = view.get(field.key)
            val dim = Modifier.alpha(if (isSkipped(value)) 0.35f else 1f)
            val info: @Composable () -> Unit = { TextButton(onClick = { help = field }) { Text("ⓘ") } }
            if (editing) OutlinedTextField(value, { draft = draft.set(field.key, it) },
                label = { Text(field.label) }, placeholder = { Text(field.hint) }, trailingIcon = info,
                modifier = Modifier.fillMaxWidth().then(dim))
            else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).then(dim)) {
                    Text(field.label, style = MaterialTheme.typography.labelMedium)
                    if (value.isBlank()) Text(field.hint, color = MaterialTheme.colorScheme.outline)
                    else Text(value)
                }
                info()
            }
        }
        Spacer(Modifier.height(88.dp))
    }
    FloatingActionButton(onClick = {
        if (editing) onChange(draft) else draft = coin
        editing = !editing
    }, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).pressScale()) {
        Text(if (editing) "✓" else "✎", style = MaterialTheme.typography.headlineMedium)
    }
    }
    help?.let { field ->
        AlertDialog(onDismissRequest = { help = null }, title = { Text(field.label) },
            text = { Text(field.help + "\n\nType only - if it does not apply. The field will be dimmed.") },
            confirmButton = { TextButton(onClick = { help = null }) { Text("OK") } })
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete forever?") },
        text = { Text("The coin and its photos cannot be recovered.") },
        confirmButton = { TextButton(onClick = { confirm = false; onPurge(coin) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}
