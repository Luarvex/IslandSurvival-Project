package com.islandsurvival.app.platform

import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import com.islandsurvival.app.domain.SleepRules
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Sleep-mode settings and per-night state, readable instantly by the overlay guard. */
class SleepStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sleep", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(v) { prefs.edit().putBoolean("enabled", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    var startMin: Int
        get() = prefs.getInt("start", 23 * 60)
        set(v) { prefs.edit().putInt("start", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    var endMin: Int
        get() = prefs.getInt("end", 7 * 60)
        set(v) { prefs.edit().putInt("end", v).putLong("enabledAt", System.currentTimeMillis()).apply() }

    /** Last time sleep mode was turned on or its hours changed; a night only counts if it began after this. */
    val enabledAtMs: Long get() = prefs.getLong("enabledAt", 0)

    var bypassUntilMs: Long
        get() = prefs.getLong("bypassUntil", 0)
        set(v) { prefs.edit().putLong("bypassUntil", v).apply() }

    fun isBroken(night: LocalDate): Boolean = night.toString() in prefs.getStringSet("broken", emptySet()).orEmpty()

    fun markBroken(night: LocalDate) {
        val keep = prefs.getStringSet("broken", emptySet()).orEmpty()
            .filter { runCatching { LocalDate.parse(it) }.getOrNull()?.isAfter(night.minusDays(14)) == true }
        prefs.edit().putStringSet("broken", (keep + night.toString()).toSet()).apply()
    }

    val streak: Int get() = prefs.getInt("streak", 0)
    val lastRewardNight: LocalDate? get() = prefs.getString("lastReward", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun recordReward(night: LocalDate, streak: Int) {
        prefs.edit().putInt("streak", streak).putString("lastReward", night.toString()).apply()
    }
}

/** What the Today tab shows about last night. */
data class SleepNight(val night: LocalDate, val eligible: Boolean, val broken: Boolean, val reward: Int, val streakBefore: Int)

object SleepMode {
    private val CLOCKS = setOf(
        "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.coloros.alarmclock", "com.android.alarmclock", "com.miui.clock",
    )
    private val PHONE = setOf(
        "com.android.phone", "com.android.server.telecom", "com.android.dialer", "com.google.android.dialer",
        "com.samsung.android.dialer", "com.android.emergency", "com.android.settings", "com.android.permissioncontroller",
    )

    fun now(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime = LocalDateTime.now(zone)

    fun asleepNow(store: SleepStore, t: LocalDateTime = now()): Boolean =
        store.enabled && SleepRules.isAsleep(t.hour * 60 + t.minute, store.startMin, store.endMin)

    fun currentNight(store: SleepStore, t: LocalDateTime = now()): LocalDate = SleepRules.nightOf(t, store.startMin, store.endMin)

    /** The home screen, phone, clock/alarms, settings and every system app stay usable during sleep. */
    fun isAllowed(context: Context, pkg: String): Boolean {
        if (pkg == context.packageName || pkg in CLOCKS || pkg in PHONE) return true
        if (SystemApps.isSystem(context, pkg)) return true
        val pm = context.packageManager
        val homes = runCatching {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).map { it.activityInfo.packageName }
        }.getOrDefault(emptyList())
        if (pkg in homes) return true
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
        return pkg == dialer
    }

    fun shouldBlock(context: Context, store: SleepStore, pkg: String): Boolean =
        asleepNow(store) && store.bypassUntilMs < System.currentTimeMillis() && !isAllowed(context, pkg)

    /** "Use anyway" on the sleep shield: tonight's reward is gone, the phone is free for a while. No penalty. */
    fun bypass(store: SleepStore) {
        store.markBroken(currentNight(store))
        store.bypassUntilMs = System.currentTimeMillis() + SleepRules.BYPASS_MINUTES * 60_000L
    }

    /** The night that can be claimed now: last night once its wake time has passed. */
    fun claimableNight(store: SleepStore, t: LocalDateTime = now(), zone: ZoneId = ZoneId.systemDefault()): SleepNight {
        val todayEnd = SleepRules.nightEnd(t.toLocalDate(), store.endMin)
        val night = if (!t.isBefore(todayEnd)) t.toLocalDate() else t.toLocalDate().minusDays(1)
        val began = SleepRules.nightStart(night, store.startMin, store.endMin).atZone(zone).toInstant().toEpochMilli()
        val streakBefore = if (store.lastRewardNight == night.minusDays(1)) store.streak else 0
        val eligible = store.enabled && store.enabledAtMs in 1..began && !store.isBroken(night) && !asleepNow(store, t)
        return SleepNight(night, eligible, store.isBroken(night), SleepRules.reward(store.startMin, store.endMin, streakBefore), streakBefore)
    }
}
