package com.islandsurvival.app.tools

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.MainActivity
import com.islandsurvival.app.data.Backup
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import com.islandsurvival.app.data.InventoryEntity
import com.islandsurvival.app.data.toDomain
import com.islandsurvival.app.data.toEntity
import com.islandsurvival.app.domain.BuildingCategory
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.HungerState
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.PlaceCheck
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.StoryChapter
import com.islandsurvival.app.domain.Streak
import com.islandsurvival.app.domain.Tile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max

/**
 * Not a test: builds a showcase save from a hand-designed layout (a JSON file of the land, the
 * floors and the buildings, relative to the owner's hut) through the real repository, so every
 * rule and every column is right, then exports it with [Backup] and takes pictures.
 *
 *     ISLAND_LAYOUT=$PWD/docs/saves/dragon-layout.json ./gradlew :app:testDebugUnitTest --tests '*LayoutSaveGenerator*'
 *
 * The save and pictures go next to the layout (or to ISLAND_SAVE_OUT); the island's name is the
 * layout's "name".
 *
 * The layout comes from tools/dragon_island.py. Skipped unless ISLAND_LAYOUT is set.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LayoutSaveGenerator {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun generate() {
        val layoutPath = System.getenv("ISLAND_LAYOUT")
        assumeTrue("set ISLAND_LAYOUT to generate a save from a layout", layoutPath != null)
        val layout = org.json.JSONObject(File(layoutPath!!).readText())
        val islandName = layout.optString("name").ifBlank { "示範島" }
        val name = File(layoutPath).nameWithoutExtension.removeSuffix("-layout")
        val dir = File(System.getenv("ISLAND_SAVE_OUT") ?: File(layoutPath).parent).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val c = IslandRules.HUT_START
        fun cells(key: String): List<Triple<Int, Int, String>> {
            val a = layout.getJSONArray(key)
            return (0 until a.length()).map { i ->
                val r = a.getJSONArray(i)
                Triple(c.x + r.getInt(0), c.y + r.getInt(1), if (r.length() > 2) r.getString(2) else "")
            }
        }

        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
        val db = GameDatabase.get(ctx)
        val repo = GameRepository(db)
        val dao = db.dao()
        val placed = mutableMapOf<String, Int>()

        runBlocking {
            repo.ensureInitialized(now)
            repo.setLevel(Progression.MAX_LEVEL)
            // Enough to buy and claim everything; the final balance is set at the end.
            dao.updatePlayer(dao.player()!!.toDomain().copy(coins = 1_500_000_000, flags = 10_000, diamonds = 1_000_000).toEntity())

            // ---- Land: claimed outward from what is owned, one ring of neighbours at a time.
            val target = cells("land").map { Tile(it.first, it.second) }.toSet()
            val owned = dao.tiles().filter { it.owned }.map { Tile(it.x, it.y) }.toMutableSet()
            var pending = target.filter { it !in owned }
            while (pending.isNotEmpty()) {
                val next = pending.filter { t -> listOf(Tile(t.x + 1, t.y), Tile(t.x - 1, t.y), Tile(t.x, t.y + 1), Tile(t.x, t.y - 1)).any { it in owned } }
                check(next.isNotEmpty()) { "land is not in one piece: ${pending.take(5)}" }
                for (t in next) {
                    val res = repo.claimTile(t.x, t.y, now)
                    check(res.check == com.islandsurvival.app.domain.ClaimCheck.OK) { "claim $t: ${res.check}" }
                    owned += t
                }
                pending = pending.filter { it !in owned }
            }

            suspend fun put(type: String, x: Int, y: Int) {
                val t = BuildingType.valueOf(type)
                val res = repo.place(t, x, y, now)
                check(res.check == PlaceCheck.OK) { "place $type at ${x - c.x},${y - c.y}: ${res.check}" }
                placed[t.label] = (placed[t.label] ?: 0) + 1
            }
            for ((x, y, t) in cells("floors")) put(t, x, y)
            for ((x, y, t) in cells("objects")) put(t, x, y)

            // ---- Plenty of everything for the player to keep going.
            val p = dao.player()!!.toDomain()
            dao.updatePlayer(
                p.copy(
                    coins = 999_999,
                    diamonds = 9_999,
                    flags = 50,
                    hp = HpRules.max(Progression.MAX_LEVEL),
                    hunger = HungerState(0, now),
                    streak = Streak(count = 100, best = 100, restTickets = 10, lastDate = today),
                    focusMinutesToday = 0,
                ).toEntity(),
            )
            for (item in ShopItem.entries) dao.upsertInventory(InventoryEntity(item.key, 20, 20))
        }

        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putString("island_name", islandName)
            .putStringSet("story_seen", StoryChapter.entries.map { it.name }.toSet())
            .putBoolean("tutorial_done", true)
            .putBoolean("onboarded", true)
            .commit()

        val p = runBlocking { repo.currentPlayer()!! }
        assertEquals(Progression.MAX_LEVEL, Progression.levelFor(p.xp))
        val json = Backup.export(db, ctx, com.islandsurvival.app.BuildConfig.VERSION_NAME, now)
        File(dir, "island-survival-$name.json").writeText(json)
        File(dir, "$name-summary.txt").writeText(
            "tiles=${cells("land").size}\nbuildings=${placed.values.sum()}\n" +
                placed.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.key} ×${it.value}" },
        )

        // A picture of the town, zoomed out. The "dev" prefs are never exported, so skipping the
        // sign-in page here doesn't end up in the save.
        ctx.getSharedPreferences("dev", Context.MODE_PRIVATE).edit().putBoolean("skip_login", true).commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("island-map")).fetchSemanticsNodes().isNotEmpty() }
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            scenario.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(android.graphics.Canvas(bmp))
                File(dir, "$name-default.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            // Zoomed right in: past what fits in one texture, so the tiles on screen are drawn live.
            repeat(4) {
                runCatching { compose.onNodeWithContentDescription("放大地圖").performClick() }
                compose.mainClock.advanceTimeBy(400)
            }
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            scenario.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(android.graphics.Canvas(bmp))
                File(dir, "$name-zoomed-in.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            repeat(4) {
                runCatching { compose.onNodeWithContentDescription("縮小地圖").performClick() }
                compose.mainClock.advanceTimeBy(400)
            }
            repeat(3) {
                runCatching { compose.onNodeWithContentDescription("縮小地圖").performClick() }
                compose.mainClock.advanceTimeBy(400)
            }
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
            scenario.onActivity { a ->
                val v = a.window.decorView
                val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
                v.draw(android.graphics.Canvas(bmp))
                File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
