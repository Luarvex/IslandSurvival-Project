package com.islandsurvival.app.domain

/**
 * System apps are never sealed (neither by sleep mode nor by a focus session): the share sheet
 * (IntentResolver), the permission dialogs, settings, the camera, the file picker and the like
 * must keep working, or the phone becomes unusable.
 *
 * What counts as a system app:
 * - anything without a launcher icon: the player can't open it directly, so it is a helper the
 *   system or another app brought up (IntentResolver, DocumentsUI, the permission controller);
 * - anything built into the phone's system image that was never updated from the store
 *   (Settings, Camera, the stock dialer...).
 *
 * Preinstalled apps that are updated from the store (YouTube, Chrome on many phones) are
 * ordinary apps here: they are exactly the ones people seal.
 */
object SystemAppRules {
    /** Packages that are always system parts, whatever their flags say. */
    val ALWAYS = setOf(
        "android",
        "com.android.systemui",
        "com.android.intentresolver",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.documentsui",
        "com.google.android.documentsui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher3",
    )

    /**
     * [known]: the package could be looked up at all (apps without a launcher icon are hidden
     * from this app by Android's package visibility); [launchable]: it has a launcher icon;
     * [system] / [updatedSystem]: ApplicationInfo.FLAG_SYSTEM / FLAG_UPDATED_SYSTEM_APP.
     */
    fun isSystem(pkg: String, known: Boolean, launchable: Boolean, system: Boolean, updatedSystem: Boolean): Boolean = when {
        pkg in ALWAYS -> true
        !known || !launchable -> true
        system && !updatedSystem -> true
        else -> false
    }
}
