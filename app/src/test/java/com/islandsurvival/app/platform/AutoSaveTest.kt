package com.islandsurvival.app.platform

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.islandsurvival.app.data.GameDatabase
import com.islandsurvival.app.data.GameRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AutoSaveRulesTest {
    @Test
    fun `the fingerprint ignores when the save was written`() {
        val a = """{"app":"islandsurvival","exportedAtMs":1,"tables":{"player":[{"coins":5}]}}"""
        val b = """{"app":"islandsurvival","exportedAtMs":999,"tables":{"player":[{"coins":5}]}}"""
        val c = """{"app":"islandsurvival","exportedAtMs":1,"tables":{"player":[{"coins":6}]}}"""
        assertEquals(AutoSaveRules.fingerprint(a), AutoSaveRules.fingerprint(b))
        assertNotEquals(AutoSaveRules.fingerprint(a), AutoSaveRules.fingerprint(c))
    }

    @Test
    fun `network failures are retried, conflicts and signing out are not`() {
        assertTrue(AutoSaveRules.retryLater("network: timeout"))
        assertTrue(AutoSaveRules.retryLater("http_503"))
        assertFalse(AutoSaveRules.retryLater("save_conflict"))
        assertFalse(AutoSaveRules.retryLater("not_signed_in"))
        assertEquals(5 * 60_000L, AutoSaveRules.INTERVAL_MS)
        // 0.84.2: too large stays too large; the backup page says so instead.
        assertFalse(AutoSaveRules.retryLater("save_too_large"))
    }

    @Test
    fun `a save refused as too large isn't sent again until it shrinks`() {
        assertFalse(AutoSaveRules.skipTooLarge(0, 3_000_000)) // never refused
        assertTrue(AutoSaveRules.skipTooLarge(2_100_000, 2_100_000))
        assertTrue(AutoSaveRules.skipTooLarge(2_100_000, 2_200_000))
        assertFalse(AutoSaveRules.skipTooLarge(2_100_000, 1_900_000))
    }

    @Test
    fun `the size is counted the way the server prints the JSON`() {
        // Postgres prints {"a":1,"b":[1,2]} as {"a": 1, "b": [1, 2]}: a space after each ':' and ','.
        val json = """{"a":1,"b":[1,2]}"""
        assertEquals("{\"a\": 1, \"b\": [1, 2]}".length.toLong(), AutoSaveRules.serverBytes(json))
        assertEquals(8L, AutoSaveRules.serverBytes("\"島嶼\"")) // 3 UTF-8 bytes a character, plus the quotes
        assertEquals("0.43 MB", AutoSaveRules.megabytes(450_000))
        assertTrue(AutoSaveRules.WARN_BYTES < AutoSaveRules.MAX_BYTES)
        assertEquals(30_000L, AutoSaveRules.UPLOAD_SOON_MS)
        assertEquals(15 * 60_000L, AutoSaveRules.INTERVAL_MS * AutoSaveRules.UPLOAD_EVERY_TICKS)
    }
}

@RunWith(RobolectricTestRunner::class)
class AutoSaveTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        GameDatabase.resetForTests()
        ctx.deleteDatabase("island.db")
        CloudStore(ctx).clear()
        ctx.getSharedPreferences(CloudStore.ISLAND_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `the island is saved to a local file, and nothing waits for upload when signed out`() = runBlocking {
        GameRepository(GameDatabase.get(ctx)).ensureInitialized(System.currentTimeMillis())
        val save = AutoSave(ctx)
        val json = save.saveLocal(1_234L)
        assertTrue(save.file.exists())
        assertEquals(json, save.file.readText())
        assertEquals(1_234L, save.lastLocalMs)
        assertFalse(save.pending)
        assertEquals(UploadResult.SIGNED_OUT, save.upload())
    }

    @Test
    fun `another account's island is never uploaded, even by the background job`() = runBlocking {
        GameRepository(GameDatabase.get(ctx)).ensureInitialized(System.currentTimeMillis())
        val store = CloudStore(ctx)
        // Signed in as B on a phone whose island belongs to A. The check comes before any network
        // call, so no server is needed.
        store.refreshToken = "r"
        store.userId = "B"
        store.islandOwner = "A"
        assertEquals(UploadResult.FOREIGN_ISLAND, AutoSave(ctx).upload())
        assertEquals(UploadResult.FOREIGN_ISLAND, AutoSave(ctx).upload(force = true))
    }

    @Test
    fun `whose island it is lives in island xml, and 0_60_23's place in cloud xml still counts`() {
        ctx.getSharedPreferences(CloudStore.ISLAND_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        // 0.60.23 kept the owner in cloud.xml.
        ctx.getSharedPreferences("cloud", Context.MODE_PRIVATE).edit().putString("island_owner", "A").commit()
        val store = CloudStore(ctx)
        assertEquals("A", store.islandOwner)
        store.clear() // signing out moves it out of cloud.xml instead of losing it
        assertEquals("A", store.islandOwner)
        assertEquals("A", ctx.getSharedPreferences(CloudStore.ISLAND_PREFS, Context.MODE_PRIVATE).getString("owner", null))
        assertEquals(null, ctx.getSharedPreferences("cloud", Context.MODE_PRIVATE).getString("island_owner", null))
    }

    @Test
    fun `android backup carries whose island it is together with the island`() {
        // Without island.xml a restored island (reinstalling the app) would look like nobody's,
        // and any account signing in could take it. Both rule files, every section.
        for (name in listOf("backup_rules.xml", "data_extraction_rules.xml")) {
            val xml = java.io.File("src/main/res/xml/$name").readText()
            val sections = Regex("<(full-backup-content|cloud-backup|device-transfer)>(.*?)</\\1>", RegexOption.DOT_MATCHES_ALL).findAll(xml).toList()
            assertTrue(name, sections.isNotEmpty())
            for (sec in sections) {
                val body = sec.groupValues[2]
                assertTrue("$name ${sec.groupValues[1]}", "domain=\"database\"" in body)
                assertTrue("$name ${sec.groupValues[1]} must include island.xml", "path=\"${CloudStore.ISLAND_PREFS}.xml\"" in body)
            }
        }
    }

    @Test
    fun `after the server refused it as too large, the same save isn't uploaded again`() = runBlocking {
        GameRepository(GameDatabase.get(ctx)).ensureInitialized(System.currentTimeMillis())
        val save = AutoSave(ctx)
        save.saveLocal(1_000L)
        assertTrue(save.saveBytes > 0)
        val store = CloudStore(ctx)
        store.refreshToken = "r"
        store.userId = "A"
        store.islandOwner = "A"
        // As if the server had refused this size: no network call, no background retry.
        ctx.getSharedPreferences("autosave", Context.MODE_PRIVATE).edit().putLong("too_large_at", 1).commit()
        assertEquals(UploadResult.TOO_LARGE, save.upload())
        // Signing out forgets it (another account's save starts afresh).
        save.forgetUploads()
        assertEquals(0L, save.tooLargeAt)
    }

    @Test
    fun `signing out keeps whose island this is`() {
        val store = CloudStore(ctx)
        store.refreshToken = "r"
        store.userId = "A"
        store.islandOwner = "A"
        store.clear()
        assertFalse(store.signedIn)
        assertEquals("A", store.islandOwner)
    }
}
