package io.github.perso110.coins

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import java.io.ByteArrayOutputStream
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun write(context: Context, uri: Uri, text: String) =
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }

fun exportCsv(context: Context, uri: Uri, coins: List<Coin>) {
    val header = FIELDS.joinToString(",") { csvCell(it.label) }
    val rows = coins.map { c -> FIELDS.joinToString(",") { csvCell(c.text(it.key)) } }
    write(context, uri, "\uFEFF" + (listOf(header) + rows).joinToString("\r\n"))
}

fun exportJson(context: Context, uri: Uri, coins: List<Coin>) {
    val array = JSONArray()
    coins.forEach { c ->
        val o = JSONObject().put("id", c.id).put("mainImage", if (c.mainIsBack) "back" else "front")
        FIELDS.forEach { o.put(it.key, c.text(it.key)) }
        array.put(o)
    }
    write(context, uri, array.toString(2))
}

private class Pages(val doc: PdfDocument, val width: Int, val height: Int) {
    private var page: PdfDocument.Page? = null
    private var number = 0
    var y = 40f
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun next() {
        finish()
        page = doc.startPage(PdfDocument.PageInfo.Builder(width, height, ++number).create())
        y = 40f
    }
    fun canvas(): Canvas = page!!.canvas
    fun finish() { page?.let { doc.finishPage(it) }; page = null }

    fun text(value: String, size: Float = 11f, bold: Boolean = false) {
        paint.textSize = size
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        // Draw one line at a time so long notes can continue onto the next page.
        val layout = StaticLayout.Builder.obtain(value, 0, value.length, paint, width - 80).build()
        for (line in 0 until layout.lineCount) {
            if (y + size * 1.4f > height - 40) next()
            y += size * 1.4f
            page!!.canvas.drawText(value.substring(layout.getLineStart(line), layout.getLineEnd(line)).trimEnd(),
                40f, y, paint)
        }
    }

    fun photos(items: List<Pair<String, String>>) {
        val box = (width - 100) / 2f
        items.chunked(2).forEach { row ->
            if (y + box + 30 > height - 40) next()
            row.forEachIndexed { i, (label, path) ->
                val left = 40f + i * (box + 20)
                loadBitmap(path, 1000)?.let { bitmap ->
                    val scale = box / maxOf(bitmap.width, bitmap.height)
                    val target = RectF(left, y + 8, left + bitmap.width * scale, y + 8 + bitmap.height * scale)
                    page!!.canvas.drawBitmap(bitmap, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
                }
                paint.textSize = 10f
                page!!.canvas.drawText(label, left, y + box + 22, paint)
            }
            y += box + 30
        }
    }
}

/** Twelve main photos per page, labelled with a number or the name. */
private fun Pages.grid(coins: List<Coin>, numbered: Boolean) {
    val cellWidth = (width - 80) / 3f
    val cellHeight = (height - 80) / 4f
    val photo = minOf(cellWidth - 16, cellHeight - 40)
    val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; textAlign = Paint.Align.CENTER }
    coins.chunked(12).forEachIndexed { pageIndex, group ->
        next()
        group.forEachIndexed { i, coin ->
            val centre = 40 + (i % 3) * cellWidth + cellWidth / 2
            val top = 40 + (i / 3) * cellHeight
            loadBitmap(if (coin.mainIsBack) coin.backCrop else coin.frontCrop, 700)?.let {
                val target = RectF(centre - photo / 2, top, centre + photo / 2, top + photo)
                canvas().drawBitmap(it, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            val text = if (numbered) "${pageIndex * 12 + i + 1}"
                else coin.text("name").ifBlank { "Unnamed coin" }
            val fitted = TextUtils.ellipsize(text, label, cellWidth - 8, TextUtils.TruncateAt.END)
            canvas().drawText(fitted.toString(), centre, top + photo + 16, label)
        }
    }
}

fun exportPdf(context: Context, uri: Uri, coins: List<Coin>, letter: Boolean,
              details: Boolean, numbered: Boolean, restorable: Boolean) {
    val doc = PdfDocument()
    try {
        val pages = Pages(doc, if (letter) 612 else 595, if (letter) 792 else 842)
        if (details) {
            pages.next()
            pages.y = 200f
            pages.text("Coin Collection", 30f, true)
            pages.text("${coins.size} coins", 14f)
            pages.text("${coins.map { it.text("country").lowercase() }.filter { it.isNotBlank() }.distinct().size} countries", 14f)
            totals(coins.map { it.text("value") to (it.text("quantity").toIntOrNull() ?: 1) })
                .forEach { (currency, sum) -> pages.text("Estimated value: %.2f %s".format(sum, currency), 14f) }
            pages.next()
            pages.text("Index", 18f, true)
            coins.forEachIndexed { i, c -> pages.text("${i + 1}. ${c.text("name").ifBlank { "Unnamed coin" }}") }
            coins.forEachIndexed { i, c ->
                pages.next()
                pages.text("${i + 1}. ${c.text("name").ifBlank { "Unnamed coin" }}", 18f, true)
                val photos = mutableListOf(
                    (if (c.mainIsBack) "Front" else "Front (Main)") to c.frontCrop,
                    (if (c.mainIsBack) "Back (Main)" else "Back") to c.backCrop)
                listOf("extra1", "extra2").forEach { if (c.get(it).isNotEmpty()) photos.add("Extra" to c.get(it)) }
                pages.photos(photos)
                FIELDS.filter { c.text(it.key).isNotBlank() }.forEach { pages.text("${it.label}: ${c.text(it.key)}") }
            }
        } else {
            pages.grid(coins, numbered)
            if (numbered) {
                pages.next()
                pages.text("Coin names", 18f, true)
                coins.forEachIndexed { i, c -> pages.text("${i + 1}. ${c.text("name").ifBlank { "Unnamed coin" }}") }
            }
        }
        pages.finish()
        context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
            if (restorable) {
                val bytes = ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray()
                appendBackup(bytes, out, coins)
            } else doc.writeTo(out)
        }
    } finally {
        doc.close()
    }
}

@Composable
fun ExportDialog(coins: List<Coin>, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var letter by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(true) }
    var numbered by remember { mutableStateOf(false) }
    var restorable by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun run(action: () -> Unit) {
        busy = true
        scope.launch {
            status = withContext(Dispatchers.IO) {
                runCatching(action).fold({ "Export saved." }, { "Export failed. Please try again." })
            }
            busy = false
        }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) run { exportPdf(context, uri, coins, letter, details, numbered, restorable) }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) run { exportCsv(context, uri, coins) }
    }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) run { exportJson(context, uri, coins) }
    }
    AlertDialog(onDismissRequest = { if (!busy) onClose() }, title = { Text("Export ${coins.size} coins") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text("PDF contents")
                Segmented("Names", "Details", details) { details = it }
                if (!details) {
                    Text("Under each coin")
                    Segmented("Name", "Number", numbered) { numbered = it }
                    if (numbered) Text("The last page lists every number with its name.")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(restorable, { restorable = it })
                    Text("Can be imported back. The file then holds all details and original photos, " +
                        "so turn this off before sharing.", Modifier.weight(1f))
                }
                Text("PDF page size")
                Segmented("A4", "Letter", letter) { letter = it }
                TextButton(enabled = !busy, onClick = { pdf.launch("coins.pdf") }) { Text("Save as PDF") }
                TextButton(enabled = !busy, onClick = { csv.launch("coins.csv") }) { Text("Save as CSV") }
                TextButton(enabled = !busy, onClick = { json.launch("coins.json") }) { Text("Save as JSON") }
                if (busy) CircularProgressIndicator()
                status?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Close") } })
}
