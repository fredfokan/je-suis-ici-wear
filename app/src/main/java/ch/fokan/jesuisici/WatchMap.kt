package ch.fokan.jesuisici

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** Petite vue satellite (Esri World Imagery) centrée sur la position, pour l'écran rond. Bloquant. */
object WatchMap {
    private const val TILE = 256
    private const val UA = "je-suis-ici/2.1 (Wear OS)"

    fun zoomFor(accuracy: Float?) = when (val a = accuracy ?: 0f) {
        in 0f..200f -> 17; in 200f..1000f -> 16; else -> if (a < 4000f) 15 else 14
    }

    fun render(lat: Double, lon: Double, zoom: Int, size: Int = 400): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(10, 0, 20))
        val n = 1 shl zoom
        val px = (lon + 180.0) / 360.0 * n * TILE
        val latR = lat * PI / 180.0
        val py = (1.0 - ln(tan(latR) + 1.0 / cos(latR)) / PI) / 2.0 * n * TILE
        val left = px - size / 2.0
        val top = py - size / 2.0
        for (tx in floor(left / TILE).toInt()..floor((left + size) / TILE).toInt()) {
            for (ty in floor(top / TILE).toInt()..floor((top + size) / TILE).toInt()) {
                if (ty !in 0 until n) continue
                val tile = fetch(zoom, Math.floorMod(tx, n), ty) ?: continue
                val dx = (tx * TILE - left).toInt()
                val dy = (ty * TILE - top).toInt()
                c.drawBitmap(tile, null, Rect(dx, dy, dx + TILE, dy + TILE), null)
                tile.recycle()
            }
        }
        return bmp
    }

    private fun fetch(z: Int, x: Int, y: Int): Bitmap? = runCatching {
        val url = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        (URL(url).openConnection() as HttpURLConnection).run {
            connectTimeout = 10_000; readTimeout = 10_000
            setRequestProperty("User-Agent", UA)
            try { inputStream.use { BitmapFactory.decodeStream(it) } } finally { disconnect() }
        }
    }.getOrNull()
}
