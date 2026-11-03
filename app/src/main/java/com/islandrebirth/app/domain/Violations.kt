package com.islandrebirth.app.domain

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
