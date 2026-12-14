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
    suspend fun share(context: Context, map: Bitmap, caption: String, text: String): Boolean =
        shareImage(context, captioned(map, caption), "island.png", text, tr("分享我的島嶼", "Share my island"))

    /** Writes [image] to the app's cache as [name] and opens the share sheet with [text]. */
    suspend fun shareImage(context: Context, image: Bitmap, name: String, text: String, title: String): Boolean {
        val file = withContext(Dispatchers.IO) {
            runCatching {
                val out = image
                val dir = File(context.cacheDir, DIR).apply { mkdirs() }
                val f = File(dir, name)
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
        val chooser = Intent.createChooser(send, title)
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

/** 1.0.0: the weekly recap as a 1080×1350 picture for the share sheet. */
object RecapImage {
    const val W = 1080
    const val H = 1350

    fun render(r: com.islandsurvival.app.domain.WeeklyRecap, islandName: String): Bitmap {
        val out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        // Sky to sea.
        val bg = Paint().apply {
            shader = android.graphics.LinearGradient(0f, 0f, 0f, H.toFloat(), 0xFF0E3A5B.toInt(), 0xFF1F6F8B.toInt(), android.graphics.Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bg)
        val sand = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8C26A.toInt() }
        c.drawOval(android.graphics.RectF(W * 0.18f, H - 210f, W * 0.82f, H - 110f), sand)
        val grass = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4CAF50.toInt() }
        c.drawOval(android.graphics.RectF(W * 0.25f, H - 235f, W * 0.75f, H - 150f), grass)
        // A palm and a hut, in the app's pixel style.
        val fill = Paint()
        fun px(x: Float, y: Float, w: Float, h: Float, color: Int) { fill.color = color; c.drawRect(x, y, x + w, y + h, fill) }
        val bx = W * 0.38f
        val by = H - 190f
        px(bx, by - 96f, 14f, 96f, 0xFF8D5A2B.toInt())
        px(bx - 52f, by - 112f, 118f, 20f, 0xFF2E7D32.toInt())
        px(bx - 72f, by - 92f, 40f, 16f, 0xFF2E7D32.toInt())
        px(bx + 46f, by - 92f, 40f, 16f, 0xFF2E7D32.toInt())
        val hx = W * 0.54f
        px(hx, by - 70f, 100f, 70f, 0xFFFFF3E0.toInt())
        px(hx - 14f, by - 100f, 128f, 34f, 0xFFE05A47.toInt())
        px(hx + 38f, by - 40f, 24f, 40f, 0xFF6D4C41.toInt())
        px(hx + 72f, by - 58f, 16f, 16f, 0xFF81D4FA.toInt())

        fun text(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        val pad = 90f
        val white = 0xFFFFFFFF.toInt()
        val soft = 0xCCFFFFFF.toInt()
        val gold = 0xFFFFD166.toInt()
        c.drawText(tr("專注週報", "Weekly focus recap"), pad, 170f, text(64f, white, true))
        c.drawText("${r.range}・$islandName", pad, 240f, text(40f, soft))
        c.drawText(r.hoursText, pad, 420f, text(130f, gold, true))
        c.drawText(tr("專注時間", "of focus"), pad, 490f, text(42f, soft))
        val headline = text(46f, white, true)
        var y = 600f
        wrap(r.headline, headline, W - pad * 2).forEach { c.drawText(it, pad, y, headline); y += 62f }

        val rows = buildList {
            add(tr("完成專注", "Sessions") to tr("${r.sessions} 次", "${r.sessions}"))
            add(tr("專注天數", "Focus days") to tr("${r.focusDays} / 7 天", "${r.focusDays} / 7"))
            r.bestDay?.let { add(tr("最認真的一天", "Best day") to "${com.islandsurvival.app.domain.WeeklyRecaps.dayName(it)}・${com.islandsurvival.app.domain.WeeklyRecaps.hours(r.bestMinutes)}") }
            if (r.placed > 0) add(tr("島上新蓋", "Built") to tr("${r.placed} 樣", "${r.placed}"))
        }
        val label = text(40f, soft)
        val value = text(44f, white, true)
        y += 40f
        val line = Paint().apply { color = 0x33FFFFFF; strokeWidth = 2f }
        rows.forEach { (k, v) ->
            c.drawLine(pad, y - 50f, W - pad, y - 50f, line)
            c.drawText(k, pad, y + 10f, label)
            c.drawText(v, W - pad - value.measureText(v), y + 10f, value)
            y += 100f
        }
        val brand = text(36f, soft)
        val name = tr("孤島求生", "Island Survival")
        c.drawText(name, (W - brand.measureText(name)) / 2f, H - 50f, brand)
        return out
    }

    /** Splits [s] into lines no wider than [width] (character by character, fine for Chinese). */
    private fun wrap(s: String, p: Paint, width: Float): List<String> {
        val lines = mutableListOf<String>()
        var cur = StringBuilder()
        s.forEach { ch ->
            if (p.measureText(cur.toString() + ch) > width && cur.isNotEmpty()) {
                val at = cur.lastIndexOf(" ")
                if (at > 0) {
                    lines += cur.substring(0, at); cur = StringBuilder(cur.substring(at + 1))
                } else {
                    lines += cur.toString(); cur = StringBuilder()
                }
            }
            cur.append(ch)
        }
        if (cur.isNotEmpty()) lines += cur.toString()
        return lines
    }
}
