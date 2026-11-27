package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.tr
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Shares a picture of the island through the phone's share sheet (no network of our own). */
object IslandShare {
    private const val DIR = "shared"

    /**
     * Adds a caption strip under [map] and writes it to the app's cache, then opens the share
     * sheet. Returns false when the picture couldn't be written.
     */
    suspend fun share(context: Context, map: Bitmap, caption: String, text: String): Boolean {
        val file = withContext(Dispatchers.IO) {
            runCatching {
                val out = captioned(map, caption)
                val dir = File(context.cacheDir, DIR).apply { mkdirs() }
                val f = File(dir, "island.png")
                f.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
                f
            }.getOrNull()
        } ?: return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, tr("分享我的島嶼", "Share my island"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching { context.startActivity(chooser) }.isSuccess
    }

    /** The map with a dark strip below it carrying [caption]. */
    fun captioned(map: Bitmap, caption: String): Bitmap {
        val strip = (map.width * 0.12f).toInt().coerceAtLeast(64)
        val out = Bitmap.createBitmap(map.width, map.height + strip, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(0xFF0E3A5B.toInt())
        c.drawBitmap(map, 0f, 0f, null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = strip * 0.38f
            typeface = Typeface.DEFAULT_BOLD
        }
        val y = map.height + strip / 2f - (paint.descent() + paint.ascent()) / 2f
        c.drawText(caption, strip * 0.3f, y, paint)
        return out
    }
}
