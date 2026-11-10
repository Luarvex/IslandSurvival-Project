package com.islandsurvival.app.platform

import android.content.Context
import android.content.pm.ApplicationInfo
import com.islandsurvival.app.domain.SystemAppRules
import java.util.concurrent.ConcurrentHashMap

/** Whether a package is a system app that must never be sealed ([SystemAppRules]). Cached: the guard asks often. */
object SystemApps {
    private val cache = ConcurrentHashMap<String, Boolean>()

    fun isSystem(context: Context, pkg: String): Boolean = cache.getOrPut(pkg) { lookUp(context, pkg) }

    /** Forget what was looked up (an app was installed, updated or removed). */
    fun clear() = cache.clear()

    private fun lookUp(context: Context, pkg: String): Boolean {
        if (pkg in SystemAppRules.ALWAYS) return true
        val pm = context.packageManager
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val launchable = info != null && runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() != null
        val flags = info?.flags ?: 0
        return SystemAppRules.isSystem(
            pkg = pkg,
            known = info != null,
            launchable = launchable,
            system = flags and ApplicationInfo.FLAG_SYSTEM != 0,
            updatedSystem = flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
        )
    }
}
