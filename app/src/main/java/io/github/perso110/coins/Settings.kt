package io.github.perso110.coins

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Settings(all: List<Coin>, dao: CoinDao, theme: String, onTheme: (String) -> Unit,
             accent: String, onAccent: (String) -> Unit,
             open: (String, List<String>) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var importFirst by remember { mutableStateOf(prefs.getString("source", "camera") == "import") }
    var message by remember { mutableStateOf<String?>(null) }
    var incoming by remember { mutableStateOf<Backup?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf("…") }
    LaunchedEffect(all) {
        storage = withContext(Dispatchers.IO) {
            val bytes = File(context.filesDir, "images").listFiles()?.sumOf { it.length() } ?: 0
            "%.1f MB".format(bytes / 1_048_576.0)
        }
    }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            message = withContext(Dispatchers.IO) {
                runCatching { exportBackup(context, uri, dao.snapshot()) }.fold({
                    prefs.edit().putLong("lastBackup", System.currentTimeMillis()).apply()
                    "Backup saved."
                }, { "Backup failed. Please try again." })
            }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { readBackup(context, uri) }.getOrNull() }
            if (result == null) message = "Choose a backup file, or a PDF exported with import turned on." else incoming = result
        }
    }
    @Composable
    fun row(title: String, action: () -> Unit) =
        Card(Modifier.fillMaxWidth().pressScale().clickable(onClick = action)) { Text(title, Modifier.padding(16.dp)) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        Text("Theme")
        Row {
            listOf("system", "light", "dark").forEach {
                FilterChip(theme == it, { onTheme(it) }, { Text(it) }, Modifier.padding(end = 8.dp))
            }
        }
        Text("Colour")
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            ACCENTS.forEach { option ->
                Box(Modifier.size(44.dp).pressScale().clip(CircleShape)
                    .background(if (dark) option.dark else option.light)
                    .clickable(onClickLabel = "Use ${option.name}") { onAccent(option.name) }
                    .semantics { contentDescription = option.name }, Alignment.Center) {
                    if (accent == option.name) Text("✓", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        Text("Normal tap on Add opens")
        Segmented("Camera", "Import", importFirst) {
            importFirst = it
            prefs.edit().putString("source", if (it) "import" else "camera").apply()
        }
        row("Back up everything") { export.launch("coins-backup.zip") }
        row("Import backup or PDF") { import.launch(arrayOf("*/*")) }
        row("Export PDF, CSV or JSON") { exporting = true }
        Text("Photo storage used: $storage")
        row("Remove unused photos") {
            scope.launch {
                message = withContext(Dispatchers.IO) {
                    runCatching {
                        // Keep everything a coin or the unfinished draft still points to.
                        val draft = context.getSharedPreferences("draft", Context.MODE_PRIVATE).all.values
                            .filterIsInstance<String>()
                        val used = (dao.snapshot().flatMap { it.imagePaths() } + draft)
                            .map { File(it).name }.toSet()
                        val unused = File(context.filesDir, "images").listFiles().orEmpty()
                            .filter { it.name !in used }
                        val size = unused.sumOf { it.length() }
                        unused.forEach { it.delete() }
                        "Removed %d files (%.1f MB).".format(unused.size, size / 1_048_576.0)
                    }.getOrDefault("Could not clean up. Nothing important was changed.")
                }
                storage = withContext(Dispatchers.IO) {
                    "%.1f MB".format((File(context.filesDir, "images").listFiles()?.sumOf { it.length() } ?: 0) / 1_048_576.0)
                }
            }
        }
        val bin = all.filter { it.deletedAt != 0L }
        Text("Recycle bin (${bin.size})", style = MaterialTheme.typography.titleMedium)
        bin.forEach { coin -> row(coin.text("name").ifBlank { "Unnamed coin" }) { open(coin.id, listOf(coin.id)) } }
    }

    if (exporting) ExportDialog(all.filter { it.deletedAt == 0L }) { exporting = false }
    message?.let { text ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(text) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
    incoming?.let { backup ->
        val ids = all.map { it.id }.toSet()
        val fresh = backup.coins.filter { it.id !in ids }
        AlertDialog(onDismissRequest = { backup.discard(); incoming = null }, title = { Text("Import backup?") },
            text = { Text("${backup.coins.size} coins found. ${fresh.size} will be added; " +
                "${backup.coins.size - fresh.size} already exist and will be left unchanged. " +
                "Replace instead overwrites matching coins and moves all others to the recycle bin.") },
            confirmButton = { TextButton(onClick = {
                incoming = null
                scope.launch {
                    message = withContext(Dispatchers.IO) {
                        runCatching { backup.installImages(context); fresh.forEach { dao.save(it) }; backup.discard() }
                            .fold({ "Import finished." }, { "Import failed. Please try again." })
                    }
                }
            }) { Text("Import") } },
            dismissButton = { Row {
                TextButton(onClick = { backup.discard(); incoming = null }) { Text("Cancel") }
                TextButton(onClick = {
                    incoming = null
                    scope.launch {
                        message = withContext(Dispatchers.IO) {
                            runCatching {
                                backup.installImages(context)
                                val kept = backup.coins.map { it.id }.toSet()
                                val now = System.currentTimeMillis()
                                dao.snapshot().filter { it.id !in kept && it.deletedAt == 0L }
                                    .forEach { dao.save(it.copy(deletedAt = now)) }
                                backup.coins.forEach { dao.save(it) }
                                backup.discard()
                            }.fold({ "Collection replaced. Other coins are in the recycle bin." },
                                { "Import failed. Please try again." })
                        }
                    }
                }) { Text("Replace") }
            } })
    }
}
