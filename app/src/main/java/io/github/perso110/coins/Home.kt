package io.github.perso110.coins

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val SORTS = listOf("Newest", "Oldest", "Name", "Year", "Value")

private fun number(text: String) = Regex("\\d+(\\.\\d+)?").find(text.replace(",", ""))?.value?.toDoubleOrNull()

@Composable
fun Home(all: List<Coin>, dao: CoinDao, grid: LazyGridState, add: (String?) -> Unit, open: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("Newest") }
    var list by rememberSaveable { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var bin by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var choose by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var incoming by remember { mutableStateOf<Backup?>(null) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching { exportBackup(context, uri, dao.snapshot()) }
                    .fold({ "Backup saved." }, { "Backup failed. Please try again." })
            }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { readBackup(context, uri) }.getOrNull() }
            if (result == null) message = "That file is not a valid backup." else incoming = result
        }
    }

    val active = all.filter { it.deletedAt == 0L }
    val matching = all.filter { c ->
        (c.deletedAt != 0L) == bin && (!favorites || c.favorite) &&
            (search.isBlank() || FIELDS.any { c.text(it.key).contains(search, true) })
    }
    val shown = when (sort) {
        "Oldest" -> matching.sortedBy { it.createdAt }
        "Name" -> matching.sortedBy { it.text("name").lowercase() }
        "Year" -> matching.sortedBy { number(it.text("year")) ?: Double.MAX_VALUE }
        "Value" -> matching.sortedByDescending { number(it.text("value")) ?: -1.0 }
        else -> matching.sortedByDescending { it.createdAt }
    }

    Scaffold(floatingActionButton = { if (!bin) AddButton(onTap = { add(null) }, onHold = { choose = true }) }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (bin) "Recycle bin" else "My Coins", Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineLarge)
                Box {
                    TextButton(onClick = { menu = true }) { Text("⋮", style = MaterialTheme.typography.headlineMedium) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem({ Text("Export backup") }, { menu = false; export.launch("coins-backup.zip") })
                        DropdownMenuItem({ Text("Import backup") }, { menu = false; import.launch(arrayOf("*/*")) })
                        DropdownMenuItem({ Text(if (bin) "Back to collection" else "Recycle bin") },
                            { menu = false; bin = !bin })
                    }
                }
            }
            val countries = active.map { it.text("country").trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
            Text("${active.size} coins · ${countries.size} countries · ${active.count { it.favorite }} favourites")
            OutlinedTextField(search, { search = it }, label = { Text("Search") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                FilterChip(favorites, { favorites = !favorites }, { Text("★") })
                Box {
                    TextButton(onClick = { sortMenu = true }) { Text("Sort: $sort") }
                    DropdownMenu(sortMenu, onDismissRequest = { sortMenu = false }) {
                        SORTS.forEach { s -> DropdownMenuItem({ Text(s) }, { sort = s; sortMenu = false }) }
                    }
                }
                TextButton(onClick = { list = !list }) { Text(if (list) "Gallery" else "List") }
            }
            if (shown.isEmpty()) Text(if (bin) "Nothing here." else "No coins to show. Tap + to add one.",
                Modifier.padding(top = 32.dp))
            LazyVerticalGrid(if (list) GridCells.Fixed(1) else GridCells.Adaptive(150.dp), state = grid,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)) {
                items(shown, key = { it.id }) { coin ->
                    val image = File(if (coin.mainIsBack) coin.backCrop else coin.frontCrop)
                    val title = coin.text("name").ifBlank { "Unnamed coin" }
                    Card(Modifier.clickable { open(coin.id) }) {
                        if (list) Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(image, title, Modifier.size(64.dp))
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(title, maxLines = 1)
                                Text(listOf("denomination", "year", "value").map { coin.text(it) }
                                    .filter { it.isNotBlank() }.joinToString(" · "), maxLines = 1)
                            }
                        } else {
                            AsyncImage(image, title, Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp))
                            Text((if (coin.favorite) "★ " else "") + title, Modifier.padding(12.dp), maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    fun start(source: String) {
        choose = false
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("source", source).apply()
        add(source)
    }
    if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Add coin") },
        text = { Text("Your choice is remembered for a normal tap.") },
        confirmButton = { TextButton(onClick = { start("camera") }) { Text("Camera") } },
        dismissButton = { TextButton(onClick = { start("import") }) { Text("Import") } })
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
    incoming?.let { backup ->
        val ids = all.map { it.id }.toSet()
        val fresh = backup.coins.filter { it.id !in ids }
        AlertDialog(onDismissRequest = { backup.discard(); incoming = null }, title = { Text("Import backup?") },
            text = { Text("${backup.coins.size} coins found. ${fresh.size} will be added; " +
                "${backup.coins.size - fresh.size} already exist and will be left unchanged.") },
            confirmButton = { TextButton(onClick = {
                incoming = null
                scope.launch {
                    message = withContext(Dispatchers.IO) {
                        runCatching { backup.installImages(context); fresh.forEach { dao.save(it) }; backup.discard() }
                            .fold({ "Import finished." }, { "Import failed. Please try again." })
                    }
                }
            }) { Text("Import") } },
            dismissButton = { TextButton(onClick = { backup.discard(); incoming = null }) { Text("Cancel") } })
    }
}
