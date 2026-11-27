package com.islandsurvival.app.tools

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.R
import com.islandsurvival.app.data.Backup
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.toDomain
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.Critter
import com.islandsurvival.app.domain.DayPhase
import com.islandsurvival.app.domain.I18n
import com.islandsurvival.app.domain.Islander
import com.islandsurvival.app.domain.Lang
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.ui.Badge
import com.islandsurvival.app.ui.Sprites
import com.islandsurvival.app.ui.critterWalker
import com.islandsurvival.app.ui.drawWalker
import com.islandsurvival.app.ui.islanderWalker
import com.islandsurvival.app.ui.itemBadge
import com.islandsurvival.app.ui.ownerWalker
import com.islandsurvival.app.ui.villagerWalker
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * Not a test: exports the game's art for the promo video and the Google Play listing, drawn by
 * the game's own code (everything is pixel art drawn in code, so there are no image files):
 *
 *   logo/        the launcher icon (Play's 512 px icon, 1024 px, round, its two layers)
 *   images/buildings/<category>/   every building and animal, transparent, 512 px
 *   images/icons/                  every item / badge icon, transparent, 256 px
 *   images/characters/             islanders, villagers, critters and the player, two walking frames
 *   images/island/                 the Lv100 showcase island (docs/saves) at every time of day
 *
 *     ASSET_OUT=/some/dir ./gradlew :app:testDebugUnitTest --tests '*AssetExporter*'
 *
 * Skipped unless ASSET_OUT is set. tools/export_assets.py runs it and builds the rest of assets/.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AssetExporter {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun out(): File {
        val dir = System.getenv("ASSET_OUT")
        assumeTrue("set ASSET_OUT to export the art", dir != null)
        return File(dir!!)
    }

    private fun png(bmp: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Draws with Compose's DrawScope onto a transparent [w]×[h] bitmap. */
    private fun draw(w: Int, h: Int, block: DrawScope.() -> Unit): Bitmap {
        val image = androidx.compose.ui.graphics.ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) { block() }
        return image.asAndroidBitmap()
    }

    /** Both languages of a label, for the index files. */
    private fun both(label: () -> String): Pair<String, String> {
        val was = I18n.lang
        I18n.lang = Lang.ZH
        val zh = label()
        I18n.lang = Lang.EN
        val en = label()
        I18n.lang = was
        return zh to en
    }

    private fun csv(vararg cells: Any?) = cells.joinToString(",") { c -> "\"" + c.toString().replace("\"", "\"\"") + "\"" }

    @Test
    fun logo() {
        val dir = File(out(), "logo")
        val bg = ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_background)!!
        val fg = ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_foreground)!!
        fun layers(size: Int, withBg: Boolean, withFg: Boolean): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            if (withBg) { bg.setBounds(0, 0, size, size); bg.draw(c) }
            if (withFg) { fg.setBounds(0, 0, size, size); fg.draw(c) }
            return bmp
        }
        // The adaptive icon is 108 dp with the middle 72 dp showing: the store icon is that middle.
        val full = layers(1536, withBg = true, withFg = true)
        val shown = Bitmap.createBitmap(full, 256, 256, 1024, 1024)
        png(shown, File(dir, "icon-1024.png"))
        png(Bitmap.createScaledBitmap(shown, 512, 512, true), File(dir, "icon-512-google-play.png"))
        png(Bitmap.createScaledBitmap(shown, 192, 192, true), File(dir, "icon-192.png"))
        val round = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(round).apply {
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            drawCircle(512f, 512f, 512f, p)
            p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
            drawBitmap(shown, 0f, 0f, p)
        }
        png(round, File(dir, "icon-round-1024.png"))
        png(layers(1080, withBg = false, withFg = true), File(dir, "adaptive-foreground-1080.png"))
        png(layers(1080, withBg = true, withFg = false), File(dir, "adaptive-background-1080.png"))
    }

    @Test
    fun buildings() {
        val root = File(out(), "images/buildings")
        val index = StringBuilder(csv("file", "id", "名稱", "name", "分類", "category", "解鎖等級", "金幣", "鑽石") + "\n")
        for (t in BuildingType.entries) {
            val cat = BuildingCategory.of(t)
            val file = "${cat.name.lowercase()}/${t.name.lowercase()}.png"
            png(draw(512, 512) { with(Sprites) { drawSprite(t, Offset.Zero, 512f) } }, File(root, file))
            val (zh, en) = both { t.label }
            val (czh, cen) = both { cat.label }
            index.append(csv(file, t.name, zh, en, czh, cen, t.unlockLevel, t.cost, t.diamondCost)).append('\n')
        }
        File(root, "index.csv").writeText("﻿" + index)
    }

    @Test
    fun icons() {
        val root = File(out(), "images/icons")
        fun badge(b: Badge, size: Int) = draw(size, size) {
            val px = size / 12f
            b.grid.forEachIndexed { y, row ->
                row.forEachIndexed { x, c ->
                    val color = Badge.palette[c] ?: return@forEachIndexed
                    drawRect(color, Offset(x * px, y * px), Size(px + 0.5f, px + 0.5f))
                }
            }
        }
        for (b in Badge.entries) png(badge(b, 256), File(root, "badge_${b.name.lowercase()}.png"))
        val index = StringBuilder(csv("file", "id", "道具", "item") + "\n")
        for (item in ShopItem.entries) {
            val b = itemBadge(item)
            val (zh, en) = both { item.label }
            index.append(csv("badge_${b.name.lowercase()}.png", item.name, zh, en)).append('\n')
        }
        File(root, "items.csv").writeText("﻿" + index)
    }

    @Test
    fun characters() {
        val root = File(out(), "images/characters")
        val index = StringBuilder(csv("file", "角色", "who") + "\n")
        fun save(name: String, rows: List<String>, label: Pair<String, String>) {
            val px = 24f
            val w = rows.maxOf { it.length }
            val bmp = draw(((w + 2) * px).toInt(), ((rows.size + 2) * px).toInt()) {
                drawWalker(rows, Offset(size.width / 2f, size.height - px), px, facingRight = true)
            }
            png(bmp, File(root, "$name.png"))
            index.append(csv("$name.png", label.first, label.second)).append('\n')
        }
        for (who in Islander.entries) {
            val w = islanderWalker(who)
            val label = both { who.label }
            save("islander_${who.name.lowercase()}_1", w.frameA, label)
            save("islander_${who.name.lowercase()}_2", w.frameB, label)
        }
        for (i in 0 until 10) {
            val w = villagerWalker(i)
            save("villager_${i + 1}_1", w.frameA, "島民 ${i + 1}" to "Villager ${i + 1}")
            save("villager_${i + 1}_2", w.frameB, "島民 ${i + 1}" to "Villager ${i + 1}")
        }
        for (c in Critter.entries) {
            val w = critterWalker(c)
            val label = both { c.label }
            save("critter_${c.name.lowercase()}_1", w.frameA, label)
            save("critter_${c.name.lowercase()}_2", w.frameB, label)
        }
        val me = ownerWalker(com.islandsurvival.app.domain.Avatar())
        save("player_1", me.frameA, "玩家（預設造型）" to "Player (default look)")
        save("player_2", me.frameB, "玩家（預設造型）" to "Player (default look)")
        File(root, "index.csv").writeText("﻿" + index)
    }

    @Test
    fun islandAtEveryTimeOfDay() {
        val dir = File(out(), "images/island")
        val save = File("../docs/saves/island-survival-lv100-town.json").takeIf { it.exists() }
            ?: File("docs/saves/island-survival-lv100-town.json")
        assumeTrue("the showcase save is in docs/saves", save.exists())
        // Room won't run a transaction on the main thread (the test thread here).
        val result = java.util.concurrent.Executors.newSingleThreadExecutor()
            .submit<Backup.ImportResult> { Backup.import(GameDatabase.get(ctx), ctx, save.readText()) }.get()
        assumeTrue("the showcase save imports: $result", result is Backup.ImportResult.Ok)
        // For the pictures: full HP and a fed island (the saved one is starving, which shows smoke
        // and a warning over the map).
        java.util.concurrent.Executors.newSingleThreadExecutor().submit {
            kotlinx.coroutines.runBlocking {
                val dao = GameDatabase.get(ctx).dao()
                val p = dao.player()!!
                val maxHp = p.toDomain().maxHp()
                dao.updatePlayer(p.copy(hp = maxHp, hunger = 0, hungerAtMs = System.currentTimeMillis(), starveCarryMs = 0, restUntilMs = System.currentTimeMillis() + 7L * 24 * 3_600_000))
            }
        }.get()
        ctx.getSharedPreferences("dev", Context.MODE_PRIVATE).edit().putBoolean("skip_login", true).commit()
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("onboarded", true).putBoolean("tutorial_done", true).commit()
        val utcHour = Instant.now().atZone(ZoneOffset.UTC).hour
        val original = TimeZone.getDefault()
        try {
            for (phase in DayPhase.entries) {
                // Shift the time zone so the phone's clock reads the middle of [phase].
                val target = if (phase.startHour < phase.endHour) (phase.startHour + phase.endHour) / 2 else 2
                var shift = target - utcHour
                if (shift > 14) shift -= 24
                if (shift < -12) shift += 24
                TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofHours(shift)))
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("island-map")).fetchSemanticsNodes().isNotEmpty() }
                    fun shot(name: String) {
                        compose.mainClock.advanceTimeBy(1_500)
                        compose.waitForIdle()
                        scenario.onActivity { a ->
                            val v = a.window.decorView
                            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                            v.draw(android.graphics.Canvas(bmp))
                            png(bmp, File(dir, name))
                        }
                    }
                    val p = phase.name.lowercase()
                    shot("island_${p}_default.png")
                    repeat(3) {
                        runCatching { compose.onNodeWithContentDescription("放大地圖").performClick() }
                        compose.mainClock.advanceTimeBy(400)
                    }
                    shot("island_${p}_close.png")
                    repeat(6) {
                        runCatching { compose.onNodeWithContentDescription("縮小地圖").performClick() }
                        compose.mainClock.advanceTimeBy(400)
                    }
                    shot("island_${p}_whole.png")
                }
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
