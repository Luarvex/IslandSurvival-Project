package com.islandsurvival.app.domain

enum class UsageEventType { FOREGROUND, BACKGROUND }

/** A raw app foreground/background event as reported by UsageStatsManager. */
data class UsageSample(val packageName: String, val type: UsageEventType, val timeMs: Long)

enum class Confidence {
    /** Both the foreground and background events were observed inside the session. */
    HIGH,

    /** One side of the interval was missing; recorded for transparency, never penalised. */
    LOW,
}

data class Violation(
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    val confidence: Confidence,
) {
    val durationMs: Long get() = endMs - startMs
}

/**
 * Retrospective violation detection: after a session ends we query UsageStats for the
 * session window once, instead of polling in the background during the session.
 */
object ViolationJudge {
    /** Shorter foreground stints are ignored (accidental taps, notification previews...). */
    const val GRACE_MS = 8_000L

    /** Activity switches inside one app produce a short pause/resume gap; merge across it. */
    const val MERGE_GAP_MS = 3_000L

    fun judge(
        samples: List<UsageSample>,
        blocked: Set<String>,
        windowStartMs: Long,
        windowEndMs: Long,
        excluded: List<PauseInterval> = emptyList(),
    ): List<Violation> {
        if (blocked.isEmpty() || windowEndMs <= windowStartMs) return emptyList()

        val raw = mutableListOf<Violation>()
        val open = HashMap<String, Long>()
        for (e in samples.filter { it.packageName in blocked }.sortedBy { it.timeMs }) {
            when (e.type) {
                UsageEventType.FOREGROUND -> open.putIfAbsent(e.packageName, e.timeMs)
                UsageEventType.BACKGROUND -> {
                    val start = open.remove(e.packageName)
                    if (start != null) {
                        raw += Violation(e.packageName, start, e.timeMs, Confidence.HIGH)
                    } else if (e.timeMs > windowStartMs) {
                        raw += Violation(e.packageName, windowStartMs, e.timeMs, Confidence.LOW)
                    }
                }
            }
        }
        for ((pkg, start) in open) {
            raw += Violation(pkg, start, maxOf(start, windowEndMs), Confidence.LOW)
        }

        val clipped = raw.mapNotNull { v ->
            val s = maxOf(v.startMs, windowStartMs)
            val e = minOf(v.endMs, windowEndMs)
            if (e > s) v.copy(startMs = s, endMs = e) else null
        }

        return merge(clipped)
            .flatMap { subtract(it, excluded) }
            .filter { it.durationMs >= GRACE_MS }
            .sortedWith(compareBy({ it.startMs }, { it.packageName }))
    }

    private fun merge(list: List<Violation>): List<Violation> =
        list.groupBy { it.packageName }.values.flatMap { group ->
            val sorted = group.sortedBy { it.startMs }
            val out = mutableListOf<Violation>()
            for (v in sorted) {
                val last = out.lastOrNull()
                if (last != null && v.startMs - last.endMs <= MERGE_GAP_MS) {
                    out[out.size - 1] = last.copy(
                        endMs = maxOf(last.endMs, v.endMs),
                        confidence = if (last.confidence == Confidence.HIGH && v.confidence == Confidence.HIGH) {
                            Confidence.HIGH
                        } else {
                            Confidence.LOW
                        },
                    )
                } else {
                    out += v
                }
            }
            out
        }

    private fun subtract(v: Violation, excluded: List<PauseInterval>): List<Violation> {
        var pieces = listOf(v)
        for (p in excluded) {
            pieces = pieces.flatMap { piece ->
                if (p.endWallMs <= piece.startMs || p.startWallMs >= piece.endMs) {
                    listOf(piece)
                } else {
                    listOfNotNull(
                        piece.copy(endMs = p.startWallMs).takeIf { p.startWallMs > piece.startMs },
                        piece.copy(startMs = p.endWallMs).takeIf { p.endWallMs < piece.endMs },
                    )
                }
            }
        }
        return pieces
    }
}

/**
 * Appeals (申訴) against a penalised violation. There is no one to review them offline, so the
 * game trusts the player but keeps it rare: [PER_WEEK] appeals in any 7 days, each one returning
 * the HP that violation cost (never above the island's max).
 */
object AppealRules {
    const val PER_WEEK = 2
    const val WINDOW_MS = 7 * 24 * 3_600_000L
    const val LEDGER_REASON = "APPEAL"

    enum class Reason(private val labelText: Txt) {
        NOT_ME(Txt("不是我在用（家人、朋友借用）", "It wasn’t me (family or a friend used it)")),
        WRONG(Txt("紀錄有誤（我沒有打開它）", "The record is wrong (I didn’t open it)")),
        URGENT(Txt("有急事必須使用", "I had an emergency")),
    ;

    val label: String get() = labelText.toString()

    }

    fun key(eventId: Long) = "appeal:$eventId"

    /** What `focus_event.details` holds once appealed. */
    fun details(reason: Reason) = "appeal:${reason.name}"

    fun reasonOf(details: String?): Reason? =
        details?.removePrefix("appeal:")?.takeIf { details.startsWith("appeal:") }?.let { r -> Reason.entries.firstOrNull { it.name == r } }

    fun canAppeal(usedInWindow: Int): Boolean = usedInWindow < PER_WEEK

    /** HP returned for the [k]-th penalised violation of a session (k from 1). */
    fun refund(k: Int, hp: Int, maxHp: Int): Int = HpRules.violationCost(k).coerceAtMost((maxHp - hp).coerceAtLeast(0))
}

enum class AppealCheck(private val messageText: Txt) {
    OK(Txt("申訴成立，退回了這次扣的 HP", "Appeal accepted: the HP taken is back")),
    NOT_PENALIZED(Txt("這筆紀錄沒有扣 HP，不需要申訴", "This record took no HP, nothing to appeal")),
    ALREADY(Txt("這筆紀錄已經申訴過了", "This record was already appealed")),
    LIMIT(Txt("7 天內只能申訴 ${AppealRules.PER_WEEK} 次，過幾天再試", "Only ${AppealRules.PER_WEEK} appeals in 7 days. Try again in a few days")),
    ;

    val message: String get() = messageText.toString()

}
