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
 * Google Play in-app updates. An update is required when this build is below the server's
 * minimum version, or when Google Play marks the new release with an update priority of
 * [FORCE_PRIORITY] or more (set through the Play Developer API when uploading). Any other newer
 * version on Google Play is optional.
 */
object AppUpdateRules {
    const val FORCE_PRIORITY = 4

    /** An optional update is offered at most once a day for the same version. */
    const val OPTIONAL_EVERY_MS = 24 * 3_600_000L

    /**
     * [current]: this build's versionCode. [available]: the versionCode Google Play offers, or
     * null when it offers none (or the app wasn't installed from Google Play). [priority]: that
     * release's in-app update priority (0–5).
     */
    fun need(current: Int, policy: UpdatePolicy, available: Int?, priority: Int = 0): UpdateNeed = when {
        current < policy.minVersionCode -> UpdateNeed.REQUIRED
        available == null || available <= current -> UpdateNeed.NONE
        priority >= FORCE_PRIORITY -> UpdateNeed.REQUIRED
        else -> UpdateNeed.OPTIONAL
    }

    /** Whether to offer the optional [versionCode] now, after last offering [lastOffered] at [lastOfferedMs]. */
    fun offerOptional(versionCode: Int, lastOffered: Int, lastOfferedMs: Long, nowMs: Long): Boolean =
        versionCode != lastOffered || nowMs - lastOfferedMs >= OPTIONAL_EVERY_MS || nowMs < lastOfferedMs

    const val DEFAULT_MESSAGE = "這個版本已經不能使用了，請更新到最新版本再繼續。島嶼和進度都會保留。"
}
