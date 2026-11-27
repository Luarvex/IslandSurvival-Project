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
    fun `a newer Play release is optional`() {
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(94, none, available = 95))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = 94))
        assertEquals(UpdateNeed.NONE, AppUpdateRules.need(94, none, available = null))
    }

    @Test
    fun `only the admins' minimum forces an update, whatever the new version number`() {
        val v0605 = AppUpdateRules.versionCode("0.60.5")!!
        assertEquals(6005, v0605)
        assertEquals(10203, AppUpdateRules.versionCode("1.2.3"))
        assertEquals(null, AppUpdateRules.versionCode("0.60"))
        assertEquals(null, AppUpdateRules.versionCode("0.100.0")) // B must stay below 100
        assertEquals("0.60.5", AppUpdateRules.versionName(v0605))
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("0.60.9")))
        // 0.85.3: a new A or B is optional too, until the admins raise the minimum.
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("0.61.0")))
        assertEquals(UpdateNeed.OPTIONAL, AppUpdateRules.need(v0605, none, AppUpdateRules.versionCode("1.0.0")))
        assertEquals(UpdateNeed.REQUIRED, AppUpdateRules.need(v0605, UpdatePolicy(minVersionCode = 6100), AppUpdateRules.versionCode("0.61.0")))
    }

    @Test
    fun `the build's versionCode follows its version name`() {
        assertEquals(
            AppUpdateRules.versionCode(com.islandsurvival.app.BuildConfig.VERSION_NAME),
            com.islandsurvival.app.BuildConfig.VERSION_CODE,
        )
    }
}
