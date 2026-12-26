package io.github.perso110.coins

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import android.content.Context
import java.io.File
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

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
    var source by rememberSaveable { mutableStateOf("camera") }
    val grid = rememberLazyGridState()

    AnimatedContent(screen, label = "screen") { current ->
        when (current) {
            "add" -> AddCoin(source, onSave = { scope.launch { dao.save(it) }; screen = "home" },
                onClose = { screen = "home" })
            "home" -> Home(coins, dao, grid, add = { chosen ->
                source = chosen ?: context.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    .getString("source", "camera")!!
                screen = "add"
            }, open = { screen = it })
            else -> {
                val coin = coins.find { it.id == current }
                if (coin != null) Details(coin,
                    onChange = { scope.launch { dao.save(it) } },
                    onBin = {
                        screen = "home"
                        scope.launch { dao.save(it.copy(deletedAt = System.currentTimeMillis())) }
                    },
                    onPurge = {
                        screen = "home"
                        scope.launch {
                            dao.delete(it)
                            it.imagePaths().forEach { path -> File(path).delete() }
                        }
                    },
                    onBack = { screen = "home" })
            }
        }
    }
}
