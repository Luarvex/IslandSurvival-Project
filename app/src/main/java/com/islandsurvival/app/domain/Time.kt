package com.islandsurvival.app.domain

/**
 * A single reading of all clocks we care about.
 *
 * - [wallMs]: wall-clock time (System.currentTimeMillis). User-adjustable; used for
 *   UsageStats windows and for recovery after a reboot.
 * - [elapsedMs]: monotonic time since boot (SystemClock.elapsedRealtime). Authoritative
 *   for elapsed focus time while the device has not rebooted.
 * - [bootCount]: Settings.Global.BOOT_COUNT, or -1 when unknown. Used to detect reboots.
 */
data class TimeReading(
    val wallMs: Long,
    val elapsedMs: Long,
    val bootCount: Int,
)

fun interface TimeSource {
    fun now(): TimeReading
}
