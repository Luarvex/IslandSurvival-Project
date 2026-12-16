package com.islandsurvival.app.domain

import java.time.LocalDate

/**
 * 一起專注 (競賽版 0.81.7): two friends whose focus sessions overlapped by [CoFocusRules.MIN_OVERLAP]
 * minutes or more focused together. The server finds the overlaps (docs/supabase/cofocus.sql)
 * from the sessions each app uploads; each friend then takes a reward once per friend and day.
 */
data class CoFocus(
    val friendId: String,
    /** The Taipei date it happened on. */
    val day: LocalDate,
    /** The longest overlap that day, in minutes. */
    val minutes: Int,
    /** This player already took the reward. */
    val claimed: Boolean,
)

/** A co-focus just paid: shown once as a card. */
data class CoFocusNews(val friendName: String, val friendId: String, val minutes: Int, val reward: EventReward, val bond: Int)

object CoFocusRules {
    /** Minutes of overlap that count (the server checks the same). */
    const val MIN_OVERLAP = 20
    /** Friends a day whose co-focus pays (the server checks the same). */
    const val MAX_FRIENDS_A_DAY = 3
    /** 友誼值 for the pair, once a day. */
    const val BOND = 10
    /** What each friend gets (Lv1 coins; they grow with the level). */
    val REWARD = EventReward(coins = 50, diamonds = 1)
    /** Sessions uploaded: the ones started in the last this many hours. */
    const val UPLOAD_HOURS = 48L
    /** At most this many in one upload (the server takes 30). */
    const val UPLOAD_MAX = 30
    /** Admin tag uploads: the last week, so tests from before 1.0.10 can still be cleared. */
    const val TAG_DAYS = 7L
    const val TAG_MAX = 200

    /** The sessions to upload: (start in epoch ms, focused minutes) of completed ones, newest first. */
    fun uploads(records: List<SessionRecord>, nowMs: Long): List<Pair<Long, Int>> =
        records.asSequence()
            .filter { it.completed && it.minutes > 0 && it.startMs >= nowMs - UPLOAD_HOURS * 3_600_000L && it.startMs <= nowMs }
            .sortedByDescending { it.startMs }
            .take(UPLOAD_MAX)
            .map { it.startMs to it.minutes.coerceAtMost(240) }
            .toList()

    /** An admin's recent sessions with their label key ("OTHER/測試"), so the admin site can clear test focus (1.0.10). */
    fun tagUploads(records: List<SessionRecord>, nowMs: Long): List<Pair<Long, String>> =
        records.asSequence()
            .filter { it.completed && it.minutes > 0 && it.tag != null && it.startMs >= nowMs - TAG_DAYS * 86_400_000L && it.startMs <= nowMs }
            .sortedByDescending { it.startMs }
            .take(TAG_MAX)
            .map { it.startMs to FocusLabel(it.tag!!, it.sub).key }
            .toList()

    fun key(friendId: String, day: LocalDate) = "cofocus:$friendId:$day"
}
