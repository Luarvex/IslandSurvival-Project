package com.islandsurvival.app.domain

/**
 * What the server says about updates (docs/supabase/app_update.sql): builds below
 * [minVersionCode] must update before they can be used; [message] is shown on that screen.
 */
data class UpdatePolicy(val minVersionCode: Int = 0, val message: String? = null)

/** What this build has to do about an update. */
enum class UpdateNeed {
    NONE,
    /** A newer version is out: download it in the background, restart when it's ready. */
    OPTIONAL,
    /** This build is too old: nothing else until it is updated. */
    REQUIRED,
}

/**
 * Google Play in-app updates. Versions are A.B.C and the versionCode is A×10000 + B×100 + C
 * ([versionCode]). 0.85.3: an update is required only when this build is below the minimum the
 * admins set (管理後台 → App 設定 → 強制更新). A newer version on Google Play is optional
 * whatever its number or Play priority: the app doesn't prompt for it, and 設定 → 關於 → 檢查更新
 * still downloads it.
 */
object AppUpdateRules {
    /**
     * [current]: this build's versionCode. [available]: the versionCode Google Play offers, or
     * null when it offers none (or the app wasn't installed from Google Play).
     */
    fun need(current: Int, policy: UpdatePolicy, available: Int?): UpdateNeed = when {
        current < policy.minVersionCode -> UpdateNeed.REQUIRED
        available == null || available <= current -> UpdateNeed.NONE
        else -> UpdateNeed.OPTIONAL
    }

    /** "A.B.C" → A×10000 + B×100 + C (the build's versionCode); null when it isn't one. */
    fun versionCode(name: String): Int? {
        val p = name.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
        if (p.size != 3 || p.any { it < 0 } || p[1] > 99 || p[2] > 99) return null
        return p[0] * 10_000 + p[1] * 100 + p[2]
    }

    /** 6005 → "0.60.5". */
    fun versionName(code: Int): String = "${code / 10_000}.${code / 100 % 100}.${code % 100}"

    val DEFAULT_MESSAGE: String get() = tr(
        "這個版本已經不能使用了，請更新到最新版本再繼續。島嶼和進度都會保留。",
        "This version can no longer be used. Please update to the latest version to continue. Your island and progress are kept.",
    )
}
