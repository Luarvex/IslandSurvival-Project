package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    private val none = UpdatePolicy()

    @Test
    fun `below the server's minimum version, updating is required`() {
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, UpdatePolicy(minVersionCode = 95), available = null))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, UpdatePolicy(minVersionCode = 95), available = 96))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(95, UpdatePolicy(minVersionCode = 95), available = null))
    }

    @Test
    fun `a newer Play release is optional unless its priority is high`() {
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(94, none, available = 95))
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(94, none, available = 95, priority = 3))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(94, none, available = 95, priority = 4))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = 94))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = null, priority = 5))
    }

    @Test
    fun `a new A or B is required, a new C is optional`() {
        val v0605 = AppUpdateRules.versionCode("0.60.5")!!
        assertEquals(6005, v0605)
        assertEquals(10203, AppUpdateRules.versionCode("1.2.3"))
        assertEquals(null, AppUpdateRules.versionCode("0.60"))
        assertEquals(null, AppUpdateRules.versionCode("0.100.0")) // B must stay below 100
        assertEquals("0.60.5", AppUpdateRules.versionName(v0605))
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("0.60.9")))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("0.61.0")))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("1.0.0")))
        // Version names (GitHub test releases).
        assertTrue(AppUpdateRules.required("0.60.5", "0.61.0"))
        assertTrue(AppUpdateRules.required("0.60.5", "1.0.0"))
        assertFalse(AppUpdateRules.required("0.60.5", "0.60.6"))
        assertFalse(AppUpdateRules.required("0.61.0", "0.60.9")) // older
    }

    @Test
    fun `the build's versionCode follows its version name`() {
        assertEquals(
            AppUpdateRules.versionCode(com.islandsurvival.app.BuildConfig.VERSION_NAME),
            com.islandsurvival.app.BuildConfig.VERSION_CODE,
        )
    }
}
