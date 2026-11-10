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
 * ([versionCode]). An update is required when:
 * - the new version changes A or B (0.60.x → 0.61.0, 0.x → 1.0): [sameSeries] is false;
 * - this build is below the server's minimum version;
 * - Google Play marks the release with an update priority of [FORCE_PRIORITY] or more.
 * A newer C only (0.60.5 → 0.60.6) is optional.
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
        !sameSeries(current, available) -> UpdateNeed.REQUIRED
        priority >= FORCE_PRIORITY -> UpdateNeed.REQUIRED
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

    /** Same A.B (only C differs): 6005 and 6012 are, 6005 and 6100 aren't. */
    fun sameSeries(a: Int, b: Int): Boolean = a / 100 == b / 100

    /** For version names (the GitHub test builds): a newer [available] that changes A or B is required. */
    fun required(current: String, available: String): Boolean {
        val c = versionCode(current) ?: return false
        val a = versionCode(available) ?: return false
        return a > c && !sameSeries(c, a)
    }

    /** Whether to offer the optional [versionCode] now, after last offering [lastOffered] at [lastOfferedMs]. */
    fun offerOptional(versionCode: Int, lastOffered: Int, lastOfferedMs: Long, nowMs: Long): Boolean =
        versionCode != lastOffered || nowMs - lastOfferedMs >= OPTIONAL_EVERY_MS || nowMs < lastOfferedMs

    const val DEFAULT_MESSAGE = "這個版本已經不能使用了，請更新到最新版本再繼續。島嶼和進度都會保留。"

    /** Shown when the update is required because A or B changed. */
    fun seriesMessage(available: String) = "新版本 $available 有重要更新，請更新後再繼續。島嶼和進度都會保留。"
}
