package io.github.perso110.coins

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

private val FILTERS = listOf("country", "currency", "material", "condition", "rarity", "category", "album", "tags")
private val RANGES = listOf("yearFrom" to "Year from", "yearTo" to "Year to", "valueFrom" to "Value from",
    "valueTo" to "Value to")

private fun matches(coin: Coin, filters: Map<String, String>): Boolean {
    if (FILTERS.any { key -> !filters[key].isNullOrBlank() && !coin.text(key).contains(filters[key]!!, true) })
        return false
    fun within(key: String, from: String, to: String): Boolean {
        val low = number(filters[from].orEmpty())
        val high = number(filters[to].orEmpty())
        if (low == null && high == null) return true
        val value = number(coin.text(key)) ?: return false
        return (low == null || value >= low) && (high == null || value <= high)
    }
    if (!within("year", "yearFrom", "yearTo") || !within("value", "valueFrom", "valueTo")) return false
    return filters["missing"] != "yes" ||
        listOf("name", "country", "year", "denomination").any { coin.get(it).isBlank() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Collection(all: List<Coin>, grid: LazyGridState, save: (List<Coin>) -> Unit,
               open: (String, List<String>) -> Unit, compare: (List<String>) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("Newest") }
    var reverse by rememberSaveable { mutableStateOf(false) }
    var list by rememberSaveable { mutableStateOf(false) }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var filters by rememberSaveable { mutableStateOf(HashMap<String, String>()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    var deleted by remember { mutableStateOf<List<Coin>>(emptyList()) }

    LaunchedEffect(deleted) {
        if (deleted.isNotEmpty()) {
            val result = snackbar.showSnackbar("${deleted.size} moved to recycle bin", "Undo",
                duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) save(deleted.map { it.copy(deletedAt = 0) })
            deleted = emptyList()
        }
    }

    val shown = sortCoins(all.filter { c ->
        c.deletedAt == 0L && (!favorites || c.favorite) && matches(c, filters) &&
            (search.isBlank() || FIELDS.any { c.text(it.key).contains(search, true) })
    }, sort, reverse)
    val picked = shown.filter { it.id in selected }
    BackHandler(selected.isNotEmpty()) { selected = emptySet() }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = WindowInsets(0)) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            if (selected.isEmpty()) {
                Text("Collection", style = MaterialTheme.typography.headlineLarge)
                OutlinedTextField(search, { search = it }, label = { Text("Search all fields") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(favorites, { favorites = !favorites }, { Text("★") })
                    TextButton(onClick = { dialog = "filter" }) {
                        Text("Filter" + filters.values.count { it.isNotBlank() }.let { if (it > 0) " ($it)" else "" })
                    }
                    Box {
                        TextButton(onClick = { sortMenu = true }) { Text(sort) }
                        DropdownMenu(sortMenu, onDismissRequest = { sortMenu = false }) {
                            SORTS.forEach { s -> DropdownMenuItem({ Text(s) }, { sort = s; sortMenu = false }) }
                        }
                    }
                    TextButton(onClick = { reverse = !reverse }) { Text(if (reverse) "↑↓ Reversed" else "↑↓") }
                    TextButton(onClick = { list = !list }) { Text(if (list) "Gallery" else "List") }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { selected = emptySet() }) { Text("✕") }
                    Text("${picked.size} selected", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(enabled = picked.size >= 2, onClick = { compare(picked.map { it.id }) }) {
                        Text("Compare")
                    }
                    Box {
                        TextButton(onClick = { moreMenu = true }) {
                            Text("⋮", style = MaterialTheme.typography.headlineMedium)
                        }
                        DropdownMenu(moreMenu, onDismissRequest = { moreMenu = false }) {
                            DropdownMenuItem({ Text("Select all") },
                                { moreMenu = false; selected = shown.map { it.id }.toSet() })
                            DropdownMenuItem({ Text("Edit values") }, { moreMenu = false; dialog = "bulk" })
                            DropdownMenuItem({ Text("Favourite") },
                                { moreMenu = false; save(picked.map { it.copy(favorite = true) }) })
                            DropdownMenuItem({ Text("Export") }, { moreMenu = false; dialog = "export" })
                            DropdownMenuItem({ Text("Delete") }, {
                                moreMenu = false
                                val now = System.currentTimeMillis()
                                deleted = picked
                                save(picked.map { it.copy(deletedAt = now) })
                                selected = emptySet()
                            })
                        }
                    }
                }
            }
            if (shown.isEmpty()) Text("No coins to show.", Modifier.padding(top = 32.dp))
            LazyVerticalGrid(if (list) GridCells.Fixed(1) else GridCells.Adaptive(150.dp), state = grid,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                items(shown, key = { it.id }) { coin ->
                    val image = File(if (coin.mainIsBack) coin.backCrop else coin.frontCrop)
                    val title = (if (coin.favorite) "★ " else "") + coin.text("name").ifBlank { "Unnamed coin" }
                    fun toggle() { selected = if (coin.id in selected) selected - coin.id else selected + coin.id }
                    Card(
                        modifier = Modifier.animateItem().pressScale().combinedClickable(
                            onClick = { if (selected.isEmpty()) open(coin.id, shown.map { it.id }) else toggle() },
                            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); toggle() }),
                        colors = if (coin.id in selected) CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors()) {
                        if (list) Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(image, title, Modifier.sharedCoin(coin.id).size(64.dp))
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(title, maxLines = 1)
                                Text(listOf("denomination", "year", "value").map { coin.text(it) }
                                    .filter { it.isNotBlank() }.joinToString(" · "), maxLines = 1)
                            }
                        } else {
                            AsyncImage(image, title, Modifier.sharedCoin(coin.id).fillMaxWidth().aspectRatio(1f).padding(8.dp))
                            Text(title, Modifier.padding(12.dp), maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        "export" -> ExportDialog(picked) { dialog = null }
        "bulk" -> {
            var field by remember { mutableStateOf(FIELDS.first { it.key == "country" }) }
            var value by remember { mutableStateOf("") }
            var menu by remember { mutableStateOf(false) }
            AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Edit ${picked.size} coins") },
                text = {
                    Column {
                        Box {
                            OutlinedButton(onClick = { menu = true }) { Text("Field: ${field.label}") }
                            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                                FIELDS.forEach { f -> DropdownMenuItem({ Text(f.label) }, { field = f; menu = false }) }
                            }
                        }
                        OutlinedTextField(value, { value = it }, placeholder = { Text(field.hint) })
                        Text("This replaces the current value in every selected coin.")
                    }
                },
                confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = {
                    save(picked.map { it.set(field.key, value) }); dialog = null
                }) { Text("Apply") } },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } })
        }
        "filter" -> AlertDialog(onDismissRequest = { dialog = null }, title = { Text("Filter") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    (FILTERS.map { key -> key to FIELDS.first { it.key == key }.label } + RANGES).forEach { (key, label) ->
                        OutlinedTextField(filters[key].orEmpty(), { filters = HashMap(filters + (key to it)) },
                            label = { Text(label) }, singleLine = true)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(filters["missing"] == "yes",
                            { filters = HashMap(filters + ("missing" to if (it) "yes" else "")) })
                        Text("Only coins with missing details")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { filters = HashMap(); dialog = null }) { Text("Clear") } })
    }
}
