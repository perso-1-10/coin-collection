package io.github.perso110.coins

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import java.io.File
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        coil.Coil.setImageLoader(coil.ImageLoader.Builder(this).crossfade(true).build())
        setContent {
            val prefs = remember { getSharedPreferences("settings", Context.MODE_PRIVATE) }
            var theme by remember { mutableStateOf(prefs.getString("theme", "system")!!) }
            var accent by remember { mutableStateOf(prefs.getString("accent", "Gold")!!) }
            val dark = if (theme == "system") isSystemInDarkTheme() else theme == "dark"
            CoinTheme(dark, accent) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) {
                        App(theme, accent,
                            onTheme = { theme = it; prefs.edit().putString("theme", it).apply() },
                            onAccent = { accent = it; prefs.edit().putString("accent", it).apply() })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun App(theme: String, accent: String, onTheme: (String) -> Unit, onAccent: (String) -> Unit) {
    val context = LocalContext.current
    val dao = remember { Db.get(context).coins() }
    val coins by remember { dao.all() }.collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("home") }
    var screen by rememberSaveable { mutableStateOf("tabs") }
    var source by rememberSaveable { mutableStateOf("camera") }
    var ids by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var choose by remember { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    // Keeps search, filters and scroll position while another screen is open.
    val saved = rememberSaveableStateHolder()
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    fun add(chosen: String?) {
        if (chosen != null) prefs.edit().putString("source", chosen).apply()
        source = chosen ?: prefs.getString("source", "camera")!!
        choose = false
        screen = "add"
    }
    fun open(id: String, list: List<String>) { ids = ArrayList(list); screen = id }

    SharedTransitionLayout {
    AnimatedContent(screen, label = "screen",
        transitionSpec = { slide(forward = targetState != "tabs") }) { current ->
        CompositionLocalProvider(LocalShared provides this@SharedTransitionLayout,
            LocalScreen provides this@AnimatedContent) {
        when (current) {
            "tabs" -> Scaffold(contentWindowInsets = WindowInsets(0), bottomBar = {
                NavigationBar(windowInsets = WindowInsets(0)) {
                    @Composable
                    fun RowScope.item(key: String, icon: String, label: String) =
                        NavigationBarItem(tab == key, { tab = key }, { Text(icon, fontSize = 22.sp) },
                            label = { Text(label) })
                    item("home", "⌂", "Home")
                    Column(Modifier.weight(1f).height(80.dp).padding(top = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        AddButton(onTap = { add(null) }, onHold = { choose = true })
                        Text("Add", style = MaterialTheme.typography.labelMedium)
                    }
                    item("collection", "▦", "Collection")
                    item("settings", "⚙", "Settings")
                }
            }) { padding ->
                Box(Modifier.padding(padding)) {
                    AnimatedContent(tab, label = "tab", transitionSpec = {
                        val order = listOf("home", "collection", "settings")
                        slide(order.indexOf(targetState) > order.indexOf(initialState))
                    }) { shownTab ->
                    saved.SaveableStateProvider(shownTab) {
                        when (shownTab) {
                            "collection" -> Collection(coins, grid,
                                save = { list -> scope.launch { list.forEach { dao.save(it) } } },
                                open = ::open,
                                compare = { ids = ArrayList(it); screen = "compare" })
                            "settings" -> Settings(coins, dao, theme, onTheme, accent, onAccent, ::open)
                            else -> Dashboard(coins, add = { add(null) }, collection = { tab = "collection" },
                                open = ::open)
                        }
                    }
                    }
                }
            }
            "add" -> AddCoin(source, onSave = { coin, another ->
                scope.launch { dao.save(coin) }
                if (!another) screen = "tabs"
            }, onClose = { screen = "tabs" })
            "compare" -> Compare(coins.filter { it.id in ids }) { screen = "tabs" }
            else -> {
                // Swipe between coins in the order of the list they were opened from.
                val list = ids.mapNotNull { id -> coins.find { it.id == id } }
                if (list.isNotEmpty()) {
                    val pager = rememberPagerState(list.indexOfFirst { it.id == current }.coerceAtLeast(0)) { list.size }
                    var editing by remember { mutableStateOf(false) }
                    HorizontalPager(pager, userScrollEnabled = !editing, key = { list[it].id }) { page ->
                        Details(list[page],
                            onChange = { scope.launch { dao.save(it) } },
                            onBin = {
                                screen = "tabs"
                                scope.launch { dao.save(it.copy(deletedAt = System.currentTimeMillis())) }
                            },
                            onPurge = {
                                screen = "tabs"
                                scope.launch {
                                    dao.delete(it)
                                    it.imagePaths().forEach { path -> File(path).delete() }
                                }
                            },
                            onBack = { screen = "tabs" },
                            onEditing = { if (page == pager.currentPage) editing = it })
                    }
                }
            }
        }
    }
    }
    }
    if (choose) AlertDialog(onDismissRequest = { choose = false }, title = { Text("Add coin") },
        text = { Text("Your choice is remembered for a normal tap.") },
        confirmButton = { TextButton(onClick = { add("camera") }) { Text("Camera") } },
        dismissButton = { TextButton(onClick = { add("import") }) { Text("Import") } })
}
