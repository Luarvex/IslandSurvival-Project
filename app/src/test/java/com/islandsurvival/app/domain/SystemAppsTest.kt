package com.islandsurvival.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemAppsTest {
    @Test
    fun `helpers, stock system apps and known system parts are system apps`() {
        // Hidden from us or without a launcher icon: a helper the system brought up.
        assertTrue(SystemAppRules.isSystem("com.android.intentresolver", known = false, launchable = false, system = false, updatedSystem = false))
        assertTrue(SystemAppRules.isSystem("com.example.helper", known = true, launchable = false, system = false, updatedSystem = false))
        // Built into the phone and never updated.
        assertTrue(SystemAppRules.isSystem("com.example.camera", known = true, launchable = true, system = true, updatedSystem = false))
        // Always, whatever the flags say.
        assertTrue(SystemAppRules.isSystem("com.android.settings", known = true, launchable = true, system = false, updatedSystem = false))
    }

    @Test
    fun `apps people install or update from the store are ordinary apps`() {
        assertFalse(SystemAppRules.isSystem("com.instagram.android", known = true, launchable = true, system = false, updatedSystem = false))
        assertFalse(SystemAppRules.isSystem("com.google.android.youtube", known = true, launchable = true, system = true, updatedSystem = true))
    }
}
