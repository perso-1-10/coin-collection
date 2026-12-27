package io.github.perso110.coins

import android.content.Context
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

@Composable
private fun Stat(label: String, count: Int, modifier: Modifier) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(count) { target = count }
    val shown by animateIntAsState(target, tween(600), label = label)
    Card(modifier.pressScale()) {
        Column(Modifier.padding(16.dp)) {
            Text("$shown", style = MaterialTheme.typography.headlineMedium)
            Text(label)
        }
    }
}

@Composable
fun Dashboard(all: List<Coin>, add: () -> Unit, collection: () -> Unit, open: (String, List<String>) -> Unit) {
    val context = LocalContext.current
    val coins = all.filter { it.deletedAt == 0L }
    val countries = coins.groupBy { it.text("country").trim() }.filterKeys { it.isNotEmpty() }
    val lastBackup = context.getSharedPreferences("settings", Context.MODE_PRIVATE).getLong("lastBackup", 0)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("My Coins", style = MaterialTheme.typography.headlineLarge)
        if (coins.isNotEmpty() && System.currentTimeMillis() - lastBackup > 14L * 86_400_000)
            Card { Text("Back up your collection from Settings.", Modifier.padding(16.dp).fillMaxWidth()) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Coins", coins.size, Modifier.weight(1f).enter(0))
            Stat("Countries", countries.size, Modifier.weight(1f).enter(1))
            Stat("Favourites", coins.count { it.favorite }, Modifier.weight(1f).enter(2))
        }
        Card(Modifier.fillMaxWidth().enter(3)) {
            Column(Modifier.padding(16.dp)) {
                Text("Estimated value", style = MaterialTheme.typography.titleMedium)
                val values = totals(coins.map { it.text("value") to (it.text("quantity").toIntOrNull() ?: 1) })
                if (values.isEmpty()) Text("Enter values like 250 INR to see totals.")
                values.forEach { (currency, sum) -> Text("%.2f %s".format(sum, currency)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = add, modifier = Modifier.weight(1f)) { Text("Add coin") }
            OutlinedButton(onClick = collection, modifier = Modifier.weight(1f)) { Text("Collection") }
        }
        Text("Recently added", style = MaterialTheme.typography.titleMedium)
        val recent = coins.take(10)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recent, key = { it.id }) { coin ->
                Column(Modifier.width(100.dp).clickable { open(coin.id, recent.map { it.id }) },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    AsyncImage(File(if (coin.mainIsBack) coin.backCrop else coin.frontCrop), coin.text("name"),
                        Modifier.size(100.dp))
                    Text(coin.text("name").ifBlank { "Unnamed" }, maxLines = 1)
                }
            }
        }
        if (countries.isNotEmpty()) Text("By country", style = MaterialTheme.typography.titleMedium)
        countries.entries.sortedByDescending { it.value.size }.forEach { Text("${it.key}: ${it.value.size}") }
    }
}
