package io.github.perso110.coins

import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

const val CIRCLE = 0.9f

fun imageFile(context: Context, ext: String): File =
    File(File(context.filesDir, "images").apply { mkdirs() }, "${UUID.randomUUID()}.$ext")

/** Copies an imported photo byte for byte, so the original is preserved. */
fun importPhoto(context: Context, uri: Uri): File {
    val file = imageFile(context, "jpg")
    context.contentResolver.openInputStream(uri)!!.use { input ->
        file.outputStream().use { input.copyTo(it) }
    }
    return file
}

/** Downsampled, upright bitmap for editing. The file itself is never changed. */
fun loadBitmap(path: String, maxSize: Int = 2048): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSize) sample *= 2
    val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return null
    val exif = ExifInterface(path)
    val matrix = Matrix()
    if (exif.isFlipped) matrix.postScale(-1f, 1f)
    matrix.postRotate(exif.rotationDegrees.toFloat())
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

/** Shared by the preview and the export, so what you see is what gets saved. */
fun cropMatrix(bitmap: Bitmap, view: Float, zoom: Float, angle: Float, panX: Float, panY: Float) =
    Matrix().apply {
        val scale = view / minOf(bitmap.width, bitmap.height) * zoom
        postTranslate(-bitmap.width / 2f, -bitmap.height / 2f)
        postScale(scale, scale)
        postRotate(angle)
        // Pan is stored as a fraction of the view size.
        postTranslate(view / 2f + panX * view, view / 2f + panY * view)
    }

fun renderCrop(context: Context, bitmap: Bitmap, zoom: Float, angle: Float, panX: Float, panY: Float): File {
    // Keep the detail that is really inside the circle, within a memory-safe limit.
    val size = (minOf(bitmap.width, bitmap.height) * CIRCLE / zoom).toInt().coerceIn(1200, 2400)
    val view = size / CIRCLE
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    canvas.clipPath(Path().apply { addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW) })
    val matrix = cropMatrix(bitmap, view, zoom, angle, panX, panY)
    matrix.postTranslate((size - view) / 2f, (size - view) / 2f)
    canvas.drawBitmap(bitmap, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    val file = imageFile(context, "png")
    file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    return file
}
