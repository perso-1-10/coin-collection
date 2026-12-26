package io.github.perso110.coins

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private val PHOTO_KEYS = listOf("extra1", "extra2")
private val SAFE_NAME = Regex("[A-Za-z0-9-]+\\.(jpg|png)")

fun exportBackup(context: Context, uri: Uri, coins: List<Coin>) {
    fun name(path: String) = if (path.isEmpty()) "" else File(path).name
    val array = JSONArray()
    coins.forEach { c ->
        val extra = JSONObject(c.extra)
        PHOTO_KEYS.forEach { if (extra.has(it)) extra.put(it, name(extra.getString(it))) }
        array.put(JSONObject()
            .put("id", c.id).put("name", c.name).put("denomination", c.denomination)
            .put("country", c.country).put("currency", c.currency).put("year", c.year).put("notes", c.notes)
            .put("frontOriginal", name(c.frontOriginal)).put("frontCrop", name(c.frontCrop))
            .put("backOriginal", name(c.backOriginal)).put("backCrop", name(c.backCrop))
            .put("mainIsBack", c.mainIsBack).put("favorite", c.favorite)
            .put("createdAt", c.createdAt).put("deletedAt", c.deletedAt).put("extra", extra))
    }
    ZipOutputStream(context.contentResolver.openOutputStream(uri, "wt")!!).use { zip ->
        zip.putNextEntry(ZipEntry("backup.json"))
        zip.write(JSONObject().put("version", 1).put("coins", array).toString().toByteArray())
        coins.flatMap { it.imagePaths() }.distinct().forEach { path ->
            zip.putNextEntry(ZipEntry("images/${File(path).name}"))
            File(path).inputStream().use { it.copyTo(zip) }
        }
    }
}

class Backup(val coins: List<Coin>, private val folder: File) {
    /** Copies the photos into app storage. Existing files are never overwritten. */
    fun installImages(context: Context) {
        val images = File(context.filesDir, "images").apply { mkdirs() }
        folder.listFiles()?.forEach { if (!File(images, it.name).exists()) it.copyTo(File(images, it.name)) }
    }
    fun discard() { folder.deleteRecursively() }
}

/** Unpacks and validates a backup without changing the collection. */
fun readBackup(context: Context, uri: Uri): Backup {
    val folder = File(context.cacheDir, "import").apply { deleteRecursively(); mkdirs() }
    var json: String? = null
    ZipInputStream(context.contentResolver.openInputStream(uri)!!).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val name = entry.name.removePrefix("images/")
            if (entry.name == "backup.json") json = zip.readBytes().decodeToString()
            else if (SAFE_NAME.matches(name)) File(folder, name).outputStream().use { zip.copyTo(it) }
        }
    }
    val root = JSONObject(requireNotNull(json))
    require(root.getInt("version") == 1)
    val images = File(context.filesDir, "images")
    fun path(name: String): String {
        require(SAFE_NAME.matches(name) && File(folder, name).exists())
        return File(images, name).absolutePath
    }
    val array = root.getJSONArray("coins")
    val coins = (0 until array.length()).map { i ->
        val o = array.getJSONObject(i)
        val extra = o.getJSONObject("extra")
        PHOTO_KEYS.forEach { if (extra.optString(it).isNotEmpty()) extra.put(it, path(extra.getString(it))) }
        Coin(id = o.getString("id"), name = o.getString("name"), denomination = o.getString("denomination"),
            country = o.getString("country"), currency = o.getString("currency"), year = o.getString("year"),
            notes = o.getString("notes"), frontOriginal = path(o.getString("frontOriginal")),
            frontCrop = path(o.getString("frontCrop")), backOriginal = path(o.getString("backOriginal")),
            backCrop = path(o.getString("backCrop")), mainIsBack = o.getBoolean("mainIsBack"),
            favorite = o.getBoolean("favorite"), createdAt = o.getLong("createdAt"),
            deletedAt = o.getLong("deletedAt"), extra = extra.toString())
    }
    return Backup(coins, folder)
}
