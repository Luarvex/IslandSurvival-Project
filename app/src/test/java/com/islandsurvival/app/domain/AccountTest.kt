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
    }

    @Test
    fun `usernames may hold dots, but not first, last or doubled`() {
        assertEquals("c.c_630", AccountRules.cleanUsername("C.C_630"))
        assertEquals("a.b.c", AccountRules.cleanUsername("a.b.c"))
        assertNull(AccountRules.cleanUsername(".abc"))
        assertNull(AccountRules.cleanUsername("abc."))
        assertNull(AccountRules.cleanUsername("a..b"))
        assertNull(AccountRules.cleanUsername("a-b"))
        assertEquals("c.c_630@users.islandsurvival.app", AccountRules.emailFor("c.c_630"))
        assertEquals("c.c_630", AccountRules.usernameOf("c.c_630@users.islandsurvival.app"))
    }

    @Test
    fun `new passwords need 8 characters with letters and digits, typed twice`() {
        assertNull(AccountRules.newPasswordProblem("newPass123", "newPass123"))
        assertEquals("密碼至少要 8 個字", AccountRules.newPasswordProblem("ab12", "ab12"))
        assertEquals("密碼要同時有英文字母和數字", AccountRules.newPasswordProblem("12345678", "12345678"))
        assertEquals("密碼要同時有英文字母和數字", AccountRules.newPasswordProblem("abcdefgh", "abcdefgh"))
        assertEquals("兩次輸入的密碼不一樣", AccountRules.newPasswordProblem("newPass123", "newPass124"))
    }

    @Test
    fun `sign-up asks for a nickname and a security question too`() {
        val q = AccountRules.SECURITY_QUESTIONS.first()
        assertNull(AccountRules.signUpProblem("ericwu", "Eric", "abc12345", "abc12345", q, "台北國小"))
        assertTrue(AccountRules.signUpProblem("e", "Eric", "abc12345", "abc12345", q, "x1")!!.startsWith("帳號要是"))
        assertEquals("請輸入暱稱", AccountRules.signUpProblem("ericwu", " ", "abc12345", "abc12345", q, "x1"))
        assertEquals("兩次輸入的密碼不一樣", AccountRules.signUpProblem("ericwu", "Eric", "abc12345", "abc1234", q, "x1"))
        assertEquals("請選一個安全提問", AccountRules.signUpProblem("ericwu", "Eric", "abc12345", "abc12345", null, "x1"))
        assertEquals("安全提問的答案至少 2 個字", AccountRules.signUpProblem("ericwu", "Eric", "abc12345", "abc12345", q, " a "))
        // Answers compare without case or extra spaces.
        assertEquals("lucky dog", AccountRules.normalizeAnswer("  Lucky   DOG "))
    }

    @Test
    fun `supabase errors read as plain words`() {
        assertEquals("帳號或密碼不對", AccountRules.message("invalid_credentials"))
        assertEquals("這個帳號已經有人用了", AccountRules.message("User already registered"))
        assertEquals("雲端有另一支手機存的島", AccountRules.message("save_conflict"))
        assertEquals("連不上網路，等一下再試", AccountRules.message("Unable to resolve host \"x.supabase.co\""))
        assertEquals("發生錯誤，請稍後再試", AccountRules.message(null))
        assertEquals("答案不對", AccountRules.message("wrong_answer"))
        assertEquals("答錯太多次了，請 15 分鐘後再試", AccountRules.message("recovery_locked"))
        assertEquals("目前的密碼不對", AccountRules.message("wrong_current_password"))
        assertEquals("新密碼不能和原本的一樣", AccountRules.message("same_password"))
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
