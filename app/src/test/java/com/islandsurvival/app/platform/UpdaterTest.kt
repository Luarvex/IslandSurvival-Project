package com.islandsurvival.app.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.MessageDigest

/** The updater's rules and its GitHub client, against a fake HTTP layer (org.json needs Robolectric). */
@RunWith(RobolectricTestRunner::class)
class UpdaterTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private val apkBytes = ByteArray(200_000) { (it % 251).toByte() }
    private val apkHash = MessageDigest.getInstance("SHA-256").digest(apkBytes).joinToString("") { "%02x".format(it) }

    private fun release(tag: String, apkId: Long, draft: Boolean = false, withApk: Boolean = true) = """
        {"tag_name":"$tag","draft":$draft,"prerelease":true,"body":"## 孤島求生 $tag\n- 修正",
         "assets":[${if (withApk) """{"id":$apkId,"name":"island-survival-${tag.substringAfterLast('v')}.apk","size":${apkBytes.size}},""" else ""}
                   {"id":${apkId + 1},"name":"SHA256SUMS.txt","size":90}]}
    """.trimIndent()

    private val json = "[" + listOf(
        release("competition-v0.31.0", 10),
        release("competition-v0.32.0", 20, draft = true),
        release("competition-v0.30.9", 30),
        release("competition-v0.33.0", 40, withApk = false),
        release("not-a-version", 50),
        release("v0.99.0", 60), // the full version (with paid features): never offered here
    ).joinToString(",") + "]"

    @Test
    fun `versions compare by number, not text`() {
        assertTrue(AppVersion.parse("v0.30.10")!! > AppVersion.parse("0.30.9")!!)
        assertTrue(AppVersion.parse("1.0")!! > AppVersion.parse("0.99.99")!!)
        assertEquals(0, AppVersion.parse("0.30")!!.compareTo(AppVersion.parse("0.30.0")!!))
        assertNull(AppVersion.parse("v0.30-beta"))
    }

    @Test
    fun `the newest published release with an apk wins`() {
        val list = UpdateRules.parseReleases(json)
        // No drafts, no apk-less or odd tags, and none of the full version's.
        assertEquals(listOf("competition-v0.31.0", "competition-v0.30.9"), list.map { it.tag })
        assertEquals("competition-v0.31.0", UpdateRules.newer(list, AppVersion.parse("0.30.3")!!)?.tag)
        assertNull(UpdateRules.newer(list, AppVersion.parse("0.31.0")!!))
        assertEquals(11L, list.first().sumsAssetId)
    }

    @Test
    fun `hashes are read from sha256sum output`() {
        val sums = "$apkHash  island-survival-0.31.0.apk\nabc *other.apk\n"
        assertEquals(apkHash, UpdateRules.sha256For(sums, "island-survival-0.31.0.apk"))
        assertEquals("abc", UpdateRules.sha256For(sums, "other.apk"))
        assertNull(UpdateRules.sha256For(sums, "missing.apk"))
    }

    @Test
    fun `every return to the app checks, but not twice within a minute`() {
        val min = 60_000L
        assertTrue(UpdateRules.shouldAutoCheck(0, 10 * min)) // never checked
        assertFalse(UpdateRules.shouldAutoCheck(10 * min, 10 * min + 30_000)) // back from a settings page
        assertTrue(UpdateRules.shouldAutoCheck(10 * min, 11 * min))
        assertTrue(UpdateRules.shouldAutoCheck(10 * min, 5 * min)) // the clock went back
    }

    /** Fake GitHub: the API needs the token; asset downloads redirect to storage that must not get it. */
    private inner class FakeGitHub(private val sums: String = "$apkHash  island-survival-0.31.0.apk\n", private val status: Int = 200) : HttpGet {
        val calls = mutableListOf<Pair<String, Map<String, String>>>()
        override fun open(url: String, headers: Map<String, String>): HttpReply {
            calls += url to headers
            if (status != 200) return HttpReply(status, null, 0, { "".byteInputStream() })
            return when {
                url.endsWith("/releases?per_page=20") -> HttpReply(200, null, -1, { json.byteInputStream() })
                url.contains("/releases/assets/") -> {
                    assertEquals("Bearer t0ken", headers["Authorization"])
                    HttpReply(302, "https://storage.example/" + url.substringAfterLast('/'), 0, { "".byteInputStream() })
                }
                url.startsWith("https://storage.example/") -> {
                    assertNull("storage must not get the token", headers["Authorization"])
                    if (url.endsWith("/11")) HttpReply(200, null, -1, { sums.byteInputStream() })
                    else HttpReply(200, null, apkBytes.size.toLong(), { apkBytes.inputStream() })
                }
                else -> HttpReply(404, null, 0, { "".byteInputStream() })
            }
        }
    }

    @Test
    fun `downloads the apk, following the redirect without the token, and checks its hash`() {
        val http = FakeGitHub()
        val gh = GitHubReleases("owner/game", "t0ken", http)
        val newest = UpdateRules.newer(gh.releases(), AppVersion.parse("0.30.3")!!)!!
        val progress = mutableListOf<Float>()
        val file = gh.download(newest, tmp.newFolder("updates")) { progress += it }
        assertTrue(file.readBytes().contentEquals(apkBytes))
        assertEquals(1f, progress.last())
        assertTrue(progress.zipWithNext().all { (a, b) -> b >= a })
        assertEquals("Bearer t0ken", http.calls.first().second["Authorization"])
    }

    @Test
    fun `a file that doesn't match its hash is thrown away`() {
        val gh = GitHubReleases("owner/game", "t0ken", FakeGitHub(sums = "${"0".repeat(64)}  island-survival-0.31.0.apk\n"))
        val newest = UpdateRules.newer(gh.releases(), AppVersion.parse("0.30.3")!!)!!
        val dir = tmp.newFolder("updates")
        try {
            gh.download(newest, dir) {}
            fail("expected a hash mismatch")
        } catch (e: UpdateException) {
            assertTrue(e.message!!.contains("驗證失敗"))
        }
        assertTrue(dir.listFiles().isNullOrEmpty())
    }

    @Test
    fun `a bad token says so`() {
        val gh = GitHubReleases("owner/game", "t0ken", FakeGitHub(status = 401))
        try {
            gh.releases()
            fail("expected an error")
        } catch (e: UpdateException) {
            assertTrue(e.message!!.contains("Token 無效"))
        }
    }

    @Test
    fun `the token is kept on the phone and can be removed`() {
        val store = UpdateStore(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        store.token = "  github_pat_x  "
        assertEquals("github_pat_x", store.token)
        store.token = null
        assertNull(store.token)
    }
}
