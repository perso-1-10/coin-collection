package io.github.perso110.coins

import android.graphics.Bitmap
import android.graphics.Color

class Circle(val x: Float, val y: Float, val radius: Float)

/** Finds the clearest round edge in a photo, on this device only. Null if there is none. */
fun findCoin(bitmap: Bitmap): Circle? {
    val scale = 200f / maxOf(bitmap.width, bitmap.height)
    val width = (bitmap.width * scale).toInt().coerceAtLeast(3)
    val height = (bitmap.height * scale).toInt().coerceAtLeast(3)
    val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
    val pixels = IntArray(width * height)
    small.getPixels(pixels, 0, width, 0, 0, width, height)
    val gray = IntArray(pixels.size) {
        (Color.red(pixels[it]) * 3 + Color.green(pixels[it]) * 6 + Color.blue(pixels[it])) / 10
    }
    val circle = findCircle(gray, width, height) ?: return null
    return Circle(circle.x / scale, circle.y / scale, circle.radius / scale)
}

/** Hough transform: every edge pixel votes for centres along its gradient direction. */
fun findCircle(gray: IntArray, width: Int, height: Int): Circle? {
    // Blur first, so edge directions are accurate and fine texture is ignored.
    var smooth = gray
    repeat(2) {
        val source = smooth
        smooth = IntArray(source.size) { i ->
            val x = i % width
            val y = i / width
            var sum = 0
            for (dy in -1..1) for (dx in -1..1)
                sum += source[(y + dy).coerceIn(0, height - 1) * width + (x + dx).coerceIn(0, width - 1)]
            sum / 9
        }
    }
    val points = ArrayList<FloatArray>()
    for (y in 1 until height - 1) for (x in 1 until width - 1) {
        fun at(dx: Int, dy: Int) = smooth[(y + dy) * width + x + dx]
        val gx = at(1, -1) + 2 * at(1, 0) + at(1, 1) - at(-1, -1) - 2 * at(-1, 0) - at(-1, 1)
        val gy = at(-1, 1) + 2 * at(0, 1) + at(1, 1) - at(-1, -1) - 2 * at(0, -1) - at(1, -1)
        val strength = kotlin.math.sqrt((gx * gx + gy * gy).toFloat())
        if (strength > 80f) points.add(floatArrayOf(x.toFloat(), y.toFloat(), gx / strength, gy / strength))
    }
    val side = minOf(width, height)
    val votes = IntArray(width * height)
    var best: Circle? = null
    var bestScore = 0.5f
    for (radius in (side * 0.18f).toInt()..(side * 0.55f).toInt()) {
        votes.fill(0)
        for (p in points) for (direction in intArrayOf(-1, 1)) {
            val x = (p[0] + direction * radius * p[2] + 0.5f).toInt()
            val y = (p[1] + direction * radius * p[3] + 0.5f).toInt()
            if (x in 0 until width && y in 0 until height) votes[y * width + x]++
        }
        // Add neighbouring cells, because an edge rarely lands on exactly one pixel.
        for (y in 2 until height - 2) for (x in 2 until width - 2) {
            var sum = 0
            for (dy in -2..2) for (dx in -2..2) sum += votes[(y + dy) * width + x + dx]
            val score = sum / (6.2832f * radius)
            if (score > bestScore) {
                bestScore = score
                best = Circle(x.toFloat(), y.toFloat(), radius.toFloat())
            }
        }
    }
    return best
}
