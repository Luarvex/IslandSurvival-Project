package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTest {
    @Test
    fun `player ids may hold dots, but not first, last or doubled`() {
        assertEquals("alice_01", AccountRules.cleanUsername("  Alice_01 "))
        assertEquals("c.c_630", AccountRules.cleanUsername("C.C_630"))
        assertNull(AccountRules.cleanUsername("ab"))
        assertNull(AccountRules.cleanUsername("有中文"))
        assertNull(AccountRules.cleanUsername("a".repeat(21)))
        assertNull(AccountRules.cleanUsername(".abc"))
        assertNull(AccountRules.cleanUsername("abc."))
        assertNull(AccountRules.cleanUsername("a..b"))
        // Old username accounts still show as their username; Google addresses as themselves.
        assertEquals("alice_01", AccountRules.usernameOf("alice_01@users.islandsurvival.app"))
        assertEquals("alice_01", AccountRules.usernameOf("alice_01@users.islandrebirth.app"))
        assertNull(AccountRules.usernameOf("someone@gmail.com"))
    }

    @Test
    fun `supabase errors read as plain words`() {
        assertEquals("這個玩家 ID 已經有人用了", AccountRules.message("username_taken"))
        assertEquals("玩家 ID 設定後就不能更改", AccountRules.message("username_set"))
        assertEquals("雲端有另一支手機存的島", AccountRules.message("save_conflict"))
        assertEquals("連不上網路，等一下再試", AccountRules.message("Unable to resolve host \"x.supabase.co\""))
        assertEquals("發生錯誤，請稍後再試", AccountRules.message(null))
        // Sign-in problems say where they come from, and keep the code.
        assertTrue(AccountRules.message("google: android.credentials.GetCredentialException.TYPE_NO_CREDENTIAL No credentials available").startsWith("找不到可以用的 Google 帳號"))
        assertTrue(AccountRules.message("google: TYPE_UNKNOWN [28444] Developer console is not set up correctly.").contains("簽章還沒在 Google Cloud 登記"))
        assertTrue(AccountRules.message("Unacceptable audience in id_token: [123.apps.googleusercontent.com]").contains("Client ID"))
        assertEquals("發生錯誤，請稍後再試（weird_thing）", AccountRules.message("weird_thing"))
        // A missing function elsewhere isn't blamed on reports.
        assertFalse(AccountRules.message("PGRST202 Could not find the function public.redeem_referral").contains("檢舉"))
    }

    @Test
    fun `after signing in the phone uploads, or asks whenever the account has another island`() {
        val cloud = CloudSave(revision = 4, level = 7, islandName = "海角島", updatedAt = "", data = "{}")
        assertEquals(FirstSync.UPLOAD, SyncRules.afterSignIn(0, cloud = null))
        assertEquals(FirstSync.NOTHING, SyncRules.afterSignIn(4, cloud = cloud))
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(0, cloud = cloud)) // even a brand-new island here
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(2, cloud = cloud))
    }

    @Test
    fun `an island another account owns is never copied into a new account without asking`() {
        val cloud = CloudSave(revision = 4, level = 7, islandName = "海角島", updatedAt = "", data = "{}")
        // Signed out of A, signed in as B, B has no island yet: ask (new island, or bring it in).
        assertEquals(FirstSync.ASK_FOREIGN, SyncRules.afterSignIn(0, cloud = null, islandOwner = "A", me = "B"))
        // B already has an island: the usual choice (the dialog says this phone's is someone else's).
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(0, cloud = cloud, islandOwner = "A", me = "B"))
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(4, cloud = cloud, islandOwner = "A", me = "B"))
        // A signs back in: its own island, as before.
        assertEquals(FirstSync.UPLOAD, SyncRules.afterSignIn(0, cloud = null, islandOwner = "A", me = "A"))
        assertEquals(FirstSync.NOTHING, SyncRules.afterSignIn(4, cloud = cloud, islandOwner = "A", me = "A"))
        // An island nobody signed in with (played offline from the start) goes into the account.
        assertEquals(FirstSync.UPLOAD, SyncRules.afterSignIn(0, cloud = null, islandOwner = null, me = "B"))

        assertTrue(SyncRules.foreign(islandOwner = "A", me = "B"))
        assertFalse(SyncRules.foreign(islandOwner = "A", me = "A"))
        assertFalse(SyncRules.foreign(islandOwner = null, me = "B"))
        assertFalse(SyncRules.foreign(islandOwner = "A", me = null)) // signed out: nothing to protect from
    }
}
