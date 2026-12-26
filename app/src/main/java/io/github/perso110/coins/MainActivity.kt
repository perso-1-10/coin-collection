package io.github.perso110.coins

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) { App() }
                }
            }
        }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val dao = remember { Db.get(context).coins() }
    val coins by remember { dao.all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var screen by rememberSaveable { mutableStateOf("home") }
    var search by rememberSaveable { mutableStateOf("") }
    val grid = rememberLazyGridState()

    AnimatedContent(screen, label = "screen") { current ->
        when (current) {
            "add" -> AddCoin(onSave = { scope.launch { dao.save(it) }; screen = "home" }, onClose = { screen = "home" })
            "home" -> Home(coins, search, { search = it }, grid, { screen = it })
            else -> {
                val coin = coins.find { it.id == current }
                if (coin != null) Details(coin,
                    onChange = { scope.launch { dao.save(it) } },
                    onDelete = {
                        screen = "home"
                        scope.launch {
                            dao.delete(it)
                            listOf(it.frontOriginal, it.frontCrop, it.backOriginal, it.backCrop)
                                .forEach { path -> File(path).delete() }
                        }
                    },
                    onBack = { screen = "home" })
            }
        }
    }
}

@Composable
private fun Home(coins: List<Coin>, search: String, onSearch: (String) -> Unit,
                 grid: LazyGridState, open: (String) -> Unit) {
    val shown = coins.filter { c ->
        listOf(c.name, c.denomination, c.country, c.currency, c.year, c.notes).any { it.contains(search, true) }
    }
    Scaffold(floatingActionButton = {
        ExtendedFloatingActionButton(onClick = { open("add") }) { Text("+ Add coin") }
    }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            Text("My Coins", style = MaterialTheme.typography.headlineLarge)
            Text("${coins.size} coins · ${coins.map { it.country.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().size} countries")
            OutlinedTextField(search, onSearch, label = { Text("Search") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            if (shown.isEmpty()) Text(if (coins.isEmpty()) "No coins yet. Tap Add coin." else "No matches.",
                Modifier.padding(top = 32.dp))
            LazyVerticalGrid(GridCells.Adaptive(150.dp), state = grid,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)) {
                items(shown, key = { it.id }) { coin ->
                    Card(Modifier.clickable { open(coin.id) }) {
                        AsyncImage(File(if (coin.mainIsBack) coin.backCrop else coin.frontCrop), coin.name,
                            Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp))
                        Text((if (coin.favorite) "★ " else "") + coin.name.ifBlank { "Unnamed coin" },
                            Modifier.padding(12.dp), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun Sides(front: String, back: String, mainIsBack: Boolean, onMain: (Boolean) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(false to front, true to back).forEach { (isBack, path) ->
                val label = if (isBack) "Back" else "Front"
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(File(path), label, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(label)
                    if (isBack == mainIsBack) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("Main") }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Front")
            Switch(checked = mainIsBack, onCheckedChange = onMain)
            Text("Back")
        }
    }
}

@Composable
private fun Details(coin: Coin, onChange: (Coin) -> Unit, onDelete: (Coin) -> Unit, onBack: () -> Unit) {
    // Edits stay local until saved, so typing is never overwritten by the database.
    var edit by remember(coin.id) { mutableStateOf(coin) }
    var confirm by remember { mutableStateOf(false) }
    fun now(change: (Coin) -> Coin) { edit = change(edit); onChange(edit) }
    BackHandler { onChange(edit); onBack() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton(onClick = { onChange(edit); onBack() }) { Text("Save and back") }
            TextButton(onClick = { now { it.copy(favorite = !it.favorite) } }) {
                Text(if (edit.favorite) "★ Favorite" else "☆ Favorite")
            }
        }
        Sides(edit.frontCrop, edit.backCrop, edit.mainIsBack) { back -> now { it.copy(mainIsBack = back) } }
        @Composable
        fun field(label: String, value: String, change: (String) -> Coin) =
            OutlinedTextField(value, { edit = change(it) }, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
        field("Name", edit.name) { edit.copy(name = it) }
        field("Denomination", edit.denomination) { edit.copy(denomination = it) }
        field("Country", edit.country) { edit.copy(country = it) }
        field("Currency", edit.currency) { edit.copy(currency = it) }
        field("Mint year", edit.year) { edit.copy(year = it) }
        field("Notes", edit.notes) { edit.copy(notes = it) }
        TextButton(onClick = { confirm = true }) { Text("Delete coin", color = MaterialTheme.colorScheme.error) }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Delete this coin?") },
        text = { Text("Its photos are removed permanently.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete(edit) }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}
