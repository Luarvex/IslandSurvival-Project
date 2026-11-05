package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTest {
    @Test
    fun `usernames map to a fixed address and back`() {
        assertEquals("alice_01", AccountRules.cleanUsername("  Alice_01 "))
        assertNull(AccountRules.cleanUsername("ab"))
        assertNull(AccountRules.cleanUsername("有中文"))
        assertNull(AccountRules.cleanUsername("a".repeat(21)))
        assertEquals("alice_01@users.islandsurvival.app", AccountRules.emailFor("alice_01"))
        assertEquals("alice_01", AccountRules.usernameOf("alice_01@users.islandsurvival.app"))
        // Accounts from before the rename still read as their username.
        assertEquals("alice_01@users.islandrebirth.app", AccountRules.legacyEmailFor("alice_01"))
        assertEquals("alice_01", AccountRules.usernameOf("alice_01@users.islandrebirth.app"))
        assertNull(AccountRules.usernameOf("someone@gmail.com"))
        assertTrue(AccountRules.passwordOk("123456"))
        assertFalse(AccountRules.passwordOk("12345"))
    }

    @Test
    fun `supabase errors read as plain words`() {
        assertEquals("帳號或密碼不對", AccountRules.message("invalid_credentials"))
        assertEquals("這個帳號已經有人用了", AccountRules.message("User already registered"))
        assertEquals("雲端有另一支手機存的島", AccountRules.message("save_conflict"))
        assertEquals("連不上網路，等一下再試", AccountRules.message("Unable to resolve host \"x.supabase.co\""))
        assertEquals("發生錯誤，請稍後再試", AccountRules.message(null))
    }

    @Test
    fun `after signing in the phone uploads, or asks whenever the account has another island`() {
        val cloud = CloudSave(revision = 4, level = 7, islandName = "海角島", updatedAt = "", data = "{}")
        assertEquals(FirstSync.UPLOAD, SyncRules.afterSignIn(0, cloud = null))
        assertEquals(FirstSync.NOTHING, SyncRules.afterSignIn(4, cloud = cloud))
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(0, cloud = cloud)) // even a brand-new island here
        assertEquals(FirstSync.ASK, SyncRules.afterSignIn(2, cloud = cloud))
    }
}
