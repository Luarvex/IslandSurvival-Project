package com.islandrebirth.app.ui

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.islandrebirth.app.data.GameDatabase
import com.islandrebirth.app.domain.BuildingType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Build mode's 上一步 / 下一步, driven through the ViewModel like the map would. */
@RunWith(RobolectricTestRunner::class)
class BuildUndoRedoTest {
    private lateinit var app: Application
    private lateinit var vm: GameViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        GameDatabase.resetForTests()
        app.deleteDatabase("island.db")
        app.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().clear().putBoolean("onboarded", true).commit()
        vm = GameViewModel(app)
        until { vm.ready }
    }

    /** Lets the main looper and Room's background threads run until [cond] holds. */
    private fun until(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!cond()) {
            check(System.currentTimeMillis() < deadline) { "timed out" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private val dao get() = GameDatabase.get(app).dao()
    private fun coins() = runBlocking { dao.player()!!.coins }
    private fun bag(t: BuildingType) = runBlocking { dao.inventory(t.name)?.count ?: 0 }
    private fun at(x: Int, y: Int) = vm.buildings.value.firstOrNull { it.x == x && it.y == y }

    /** Owned, undamaged tiles with nothing on them (the start island already has a few buildings). */
    private fun freeTiles(): List<Pair<Int, Int>> = runBlocking {
        val taken = dao.buildings().map { it.x to it.y }.toSet()
        dao.tiles().filter { it.owned && !it.damaged && (it.x to it.y) !in taken }.map { it.x to it.y }.sortedWith(compareBy({ it.second }, { it.first }))
    }

    @Test
    fun `placing can be undone and redone`() {
        val (x, y) = freeTiles().first()
        val start = coins()
        vm.enterBuildMode()
        vm.selectBuilding(BuildingType.PALM, fromBag = false)
        vm.onTileTap(x, y)
        until { at(x, y) != null }
        assertEquals(start - BuildingType.PALM.cost, coins())
        assertTrue(vm.canUndo)
        assertFalse(vm.canRedo)

        vm.undo() // 上一步: the palm goes, the coins come back
        until { at(x, y) == null && vm.canRedo }
        assertEquals(start, coins())
        assertFalse(vm.canUndo)

        vm.redo() // 下一步: placed again
        until { at(x, y) != null && vm.canUndo }
        assertEquals(start - BuildingType.PALM.cost, coins())
        assertFalse(vm.canRedo)
    }

    @Test
    fun `undoing a placement from the bag puts it back in the bag, not into coins`() {
        runBlocking { dao.updatePlayer(dao.player()!!.copy(coins = 100)) }
        vm.buyBuilding(BuildingType.PALM)
        until { bag(BuildingType.PALM) == 1 && vm.inventory.value[BuildingType.PALM] == 1 }
        val coins = coins()
        val (x, y) = freeTiles().first()
        vm.enterBuildMode()
        vm.selectBuilding(BuildingType.PALM, fromBag = true)
        vm.onTileTap(x, y)
        until { at(x, y) != null }
        assertEquals(0, bag(BuildingType.PALM))

        vm.undo()
        until { at(x, y) == null && vm.canRedo }
        assertEquals(1, bag(BuildingType.PALM))
        assertEquals(coins, coins()) // no refund: it is back in the bag instead

        vm.redo()
        until { at(x, y) != null && vm.canUndo }
        assertEquals(0, bag(BuildingType.PALM))
        assertEquals(coins, coins())
    }

    @Test
    fun `moving and removing step back and forth, and a new step clears 下一步`() {
        val free = freeTiles()
        val (ax, ay) = free[0]
        val (bx, by) = free[1]
        val (cx, cy) = free[2]
        vm.enterBuildMode()
        vm.selectBuilding(BuildingType.ROCK, fromBag = false)
        vm.onTileTap(ax, ay)
        until { at(ax, ay) != null }
        val id = at(ax, ay)!!.id

        vm.selectTool(BuildTool.MOVE)
        vm.onTileTap(ax, ay)
        until { vm.movingId == id }
        vm.onTileTap(bx, by)
        until { at(bx, by) != null }
        vm.undo()
        until { at(ax, ay) != null && vm.canRedo }
        vm.redo()
        until { at(bx, by) != null && !vm.canRedo }

        vm.selectTool(BuildTool.REMOVE)
        vm.onTileTap(bx, by)
        until { at(bx, by) == null }
        vm.undo()
        until { at(bx, by) != null && vm.canRedo }
        vm.redo()
        until { at(bx, by) == null && !vm.canRedo }

        // Undo, then a new placement: the redo history is gone.
        vm.undo()
        until { at(bx, by) != null && vm.canRedo }
        vm.selectTool(BuildTool.PLACE)
        vm.onTileTap(cx, cy)
        until { at(cx, cy) != null }
        assertFalse(vm.canRedo)

        // Leaving build mode forgets both.
        vm.exitBuildMode()
        assertFalse(vm.canUndo)
        assertFalse(vm.canRedo)
    }
}
