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
 * Not a test: builds a showcase save (Lv100, plenty of everything, a 31×31 island laid out as a
 * town) through the real repository, so every rule and every column is right, then exports it
 * with [Backup] and takes a picture of the island.
 *
 *     TOWN_SAVE_OUT=/some/dir ./gradlew :app:testDebugUnitTest --tests '*TownSaveGenerator*'
 *
 * Skipped unless TOWN_SAVE_OUT is set.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class TownSaveGenerator {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    /** Centre of the town: the owner's hut. */
    private val c = IslandRules.HUT_START
    /** Half the side of the town: 31×31 tiles, a street every [STREET] tiles. */
    private val r = 15
    private val STREET = 5

    /** Shop buildings of a category that anyone can buy any time of year, best (latest) first. */
    private fun pool(category: BuildingCategory): List<BuildingType> = BuildingType.entries
        .filter {
            BuildingCategory.of(it) == category && it.purchasable && !it.premium &&
                !it.subscriberOnly && it.season == null && it.removable
        }
        .sortedByDescending { it.unlockLevel }

    private class Cycler(private val items: List<BuildingType>) {
        private var i = 0
        fun next(): BuildingType = items[i++ % items.size]
    }

    @Test
    fun generate() {
        val out = System.getenv("TOWN_SAVE_OUT")
        assumeTrue("set TOWN_SAVE_OUT to generate the town save", out != null)
        val dir = File(out!!).apply { mkdirs() }
        val now = System.currentTimeMillis()
        val today = LocalDate.now()

        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
        val db = GameDatabase.get(ctx)
        val repo = GameRepository(db)
        val dao = db.dao()
        val placed = mutableMapOf<String, Int>()

        runBlocking {
            repo.ensureInitialized(now)
            repo.setLevel(Progression.MAX_LEVEL)
            // Enough to buy and claim the whole town; the final balance is set at the end.
            dao.updatePlayer(dao.player()!!.toDomain().copy(coins = 1_500_000_000, flags = 10_000, diamonds = 0).toEntity())

            // ---- Territory: a 31×31 square around the hut, claimed outward from the start.
            val target = (c.x - r..c.x + r).flatMap { x -> (c.y - r..c.y + r).map { y -> Tile(x, y) } }
                .sortedBy { max(abs(it.x - c.x), abs(it.y - c.y)) * 1000 + abs(it.x - c.x) + abs(it.y - c.y) }
            val owned = dao.tiles().filter { it.owned }.map { Tile(it.x, it.y) }.toMutableSet()
            var pending = target.filter { it !in owned }
            while (pending.isNotEmpty()) {
                val next = pending.filter { t -> listOf(Tile(t.x + 1, t.y), Tile(t.x - 1, t.y), Tile(t.x, t.y + 1), Tile(t.x, t.y - 1)).any { it in owned } }
                check(next.isNotEmpty()) { "territory got stuck" }
                for (t in next) {
                    val res = repo.claimTile(t.x, t.y, now)
                    check(res.check == com.islandsurvival.app.domain.ClaimCheck.OK) { "claim $t: ${res.check}" }
                    owned += t
                }
                pending = pending.filter { it !in owned }
            }

            suspend fun put(type: BuildingType, x: Int, y: Int) {
                val res = repo.place(type, x, y, now)
                if (res.check == PlaceCheck.OK) placed[type.label] = (placed[type.label] ?: 0) + 1
                else error("place ${type.name} at $x,$y: ${res.check}")
            }

            val houses = Cycler(pool(BuildingCategory.HOUSE))
            val stalls = Cycler(pool(BuildingCategory.STALL))
            val plants = Cycler(pool(BuildingCategory.PLANT))
            val decor = Cycler(pool(BuildingCategory.DECOR) + pool(BuildingCategory.FURNITURE))
            val lights = Cycler(pool(BuildingCategory.LIGHT))
            val statues = Cycler(pool(BuildingCategory.STATUE))
            val towers = Cycler(pool(BuildingCategory.TOWER))
            val water = Cycler(pool(BuildingCategory.WATER))
            val gates = Cycler(pool(BuildingCategory.GATE))
            val banners = Cycler(pool(BuildingCategory.BANNER))
            val gems = Cycler(pool(BuildingCategory.GEM))
            val floors = pool(BuildingCategory.FLOOR)
            val avenueFloor = BuildingType.BLUESTONE_FLOOR
            val streetFloor = BuildingType.PATH
            val plazaFloor = floors.first { it != avenueFloor && it != streetFloor }
            val gardenFloor = floors.firstOrNull { "GRASS" in it.name || "草" in it.label } ?: BuildingType.GRASS_MAT

            // Streets every STREET tiles cut the town into 4×4 blocks. Each block holds only a
            // few buildings; the rest is lawn or the island's own ground, so nothing is crowded.
            for (t in target) {
                val dx = t.x - c.x
                val dy = t.y - c.y
                val ax = abs(dx)
                val ay = abs(dy)
                val ring = max(ax, ay)
                val onAxis = dx == 0 || dy == 0
                val street = ax % STREET == 0 || ay % STREET == 0
                // Position inside the 4×4 block, 0..3 from the street nearer the centre.
                val bx = (ax - 1).mod(STREET)
                val by = (ay - 1).mod(STREET)
                val block = (ax / STREET) + (ay / STREET) * 3 // which block of the quarter, 0..8
                when {
                    // Town wall: a fence all the way round, with a gate where each avenue leaves town.
                    ring == r -> {
                        if (onAxis) {
                            put(avenueFloor, t.x, t.y)
                            put(gates.next(), t.x, t.y)
                        } else {
                            val fence = when {
                                dx == -r && dy == -r -> BuildingType.FENCE_CORNER_TOP
                                dx == r && dy == r -> BuildingType.FENCE_CORNER_BOTTOM
                                dx == r && dy == -r -> BuildingType.FENCE_CORNER_RIGHT
                                dx == -r && dy == r -> BuildingType.FENCE_CORNER_LEFT
                                ay == r -> BuildingType.FENCE
                                else -> BuildingType.FENCE_Y
                            }
                            put(fence, t.x, t.y)
                        }
                    }
                    // Town square around the hut: paved, a fountain on each corner, open in between.
                    ring <= 2 -> {
                        put(plazaFloor, t.x, t.y)
                        if (ax == 2 && ay == 2) put(water.next(), t.x, t.y)
                    }
                    // The two avenues: wide open, paved.
                    onAxis -> put(avenueFloor, t.x, t.y)
                    // Side streets: paved, a lamp at each crossing.
                    street -> {
                        put(streetFloor, t.x, t.y)
                        if (ax % STREET == 0 && ay % STREET == 0) put(lights.next(), t.x, t.y)
                    }
                    // Districts, one per quarter, a few buildings per block.
                    dx > 0 && dy < 0 -> { // residential: a house on each corner, a tree in the middle
                        when {
                            (bx == 0 || bx == 3) && (by == 0 || by == 3) && (bx + by + block) % 2 == 0 -> put(houses.next(), t.x, t.y)
                            bx == 1 && by == 2 -> put(plants.next(), t.x, t.y)
                            bx == 2 && by == 1 && block % 2 == 0 -> put(decor.next(), t.x, t.y)
                        }
                    }
                    dx < 0 && dy < 0 -> { // market: a paved yard with stalls along the street side
                        put(streetFloor, t.x, t.y)
                        when {
                            by == 0 && (bx == 0 || bx == 2) -> put(stalls.next(), t.x, t.y)
                            by == 3 && bx == 1 -> put(stalls.next(), t.x, t.y)
                            bx == 3 && by == 2 -> put(decor.next(), t.x, t.y)
                            bx == 1 && by == 1 && block % 3 == 0 -> put(banners.next(), t.x, t.y)
                        }
                    }
                    dx > 0 && dy > 0 -> { // park: lawn, a pond or gem now and then, trees spread out
                        put(gardenFloor, t.x, t.y)
                        when {
                            bx == 1 && by == 1 -> put(if (block % 2 == 0) water.next() else gems.next(), t.x, t.y)
                            (bx == 3 && by == 0) || (bx == 0 && by == 3) -> put(plants.next(), t.x, t.y)
                            bx == 2 && by == 2 && block % 3 == 1 -> put(decor.next(), t.x, t.y)
                        }
                    }
                    else -> { // old town: one landmark per block, a house or two around it
                        when {
                            bx == 1 && by == 1 -> put(if (block % 2 == 0) towers.next() else statues.next(), t.x, t.y)
                            bx == 3 && by == 3 -> put(houses.next(), t.x, t.y)
                            bx == 0 && by == 3 && block % 2 == 1 -> put(houses.next(), t.x, t.y)
                            bx == 3 && by == 0 -> put(plants.next(), t.x, t.y)
                        }
                    }
                }
            }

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

        // The whole story has been seen, the island has a name, no tour.
        ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit()
            .putString("island_name", "晨光港")
            .putStringSet("story_seen", StoryChapter.entries.map { it.name }.toSet())
            .putBoolean("tutorial_done", true)
            .putBoolean("onboarded", true)
            .commit()

        val p = runBlocking { repo.currentPlayer()!! }
        assertEquals(Progression.MAX_LEVEL, Progression.levelFor(p.xp))
        val json = Backup.export(db, ctx, com.islandsurvival.app.BuildConfig.VERSION_NAME, now)
        File(dir, "island-survival-lv100-town.json").writeText(json)
        File(dir, "town-summary.txt").writeText(
            "tiles=${(2 * r + 1) * (2 * r + 1)}\nbuildings=${placed.values.sum()}\n" +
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
                File(dir, "town-default.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
                File(dir, "town-zoomed-in.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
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
                File(dir, "town.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }
}
