package com.islandsurvival.app.domain

// ---- 競賽版 0.85.2: 限時活動、停權、系統信件 (docs/supabase/ops.sql) ---------------------------

/** What a 限時活動 does: more coins or XP from focus, or the shop at half price. */
enum class LiveEventKind(val wire: String) {
    COINS("coins"), XP("xp"), SHOP_SALE("shop_sale");

    companion object {
        fun of(wire: String): LiveEventKind? = entries.firstOrNull { it.wire == wire }
    }
}

/** An event the admins switched on for everyone, from [startsMs] until [endsMs]. */
data class LiveEvent(
    val id: Long,
    val kind: LiveEventKind,
    /** For [LiveEventKind.COINS] and [LiveEventKind.XP]: +this many percent (100 = double). */
    val percent: Int,
    val title: String,
    val startsMs: Long,
    val endsMs: Long,
) {
    fun on(nowMs: Long): Boolean = nowMs in startsMs until endsMs

    /** "金幣 ×2", "經驗 +50%", "商店半價". */
    val effect: String
        get() = when (kind) {
            LiveEventKind.SHOP_SALE -> tr("商店半價", "Shop half price")
            LiveEventKind.COINS -> tr("專注金幣", "Focus coins") + LiveOps.boostText(percent)
            LiveEventKind.XP -> tr("專注經驗", "Focus XP") + LiveOps.boostText(percent)
        }
}

/** The extra coins and XP the events on now add to a focus session. */
data class LiveBoost(val coinPercent: Int = 0, val xpPercent: Int = 0, val titles: List<String> = emptyList()) {
    val none: Boolean get() = coinPercent <= 0 && xpPercent <= 0
}

object LiveOps {
    /** Several events at once add up, to at most this. */
    const val MAX_PERCENT = 400

    fun active(events: List<LiveEvent>, nowMs: Long): List<LiveEvent> = events.filter { it.on(nowMs) }.sortedBy { it.endsMs }

    fun boost(events: List<LiveEvent>, nowMs: Long): LiveBoost {
        val on = active(events, nowMs)
        val coins = on.filter { it.kind == LiveEventKind.COINS }
        val xp = on.filter { it.kind == LiveEventKind.XP }
        return LiveBoost(
            coinPercent = coins.sumOf { it.percent }.coerceIn(0, MAX_PERCENT),
            xpPercent = xp.sumOf { it.percent }.coerceIn(0, MAX_PERCENT),
            titles = (coins + xp).map { it.title }.distinct(),
        )
    }

    /** +100% reads as ×2, +50% as +50%. */
    fun boostText(percent: Int): String = if (percent % 100 == 0) " ×${1 + percent / 100}" else " +$percent%"

    /** The HUD pill for the events on now, or null. */
    fun pill(events: List<LiveEvent>, nowMs: Long): String? {
        val on = active(events, nowMs)
        if (on.isEmpty()) return null
        return tr("活動・", "Event · ") + if (on.size == 1) on[0].effect else tr("${on.size} 個活動中", "${on.size} on now")
    }

    /** What tapping the pill says: each event, its effect and when it ends. */
    fun describe(events: List<LiveEvent>, nowMs: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
        active(events, nowMs).joinToString("\n") { e ->
            (if (e.title == e.effect) e.title else "${e.title}：${e.effect}") + tr("，到 ", ", until ") + endText(e.endsMs, zone)
        }

    fun endText(ms: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
        java.time.Instant.ofEpochMilli(ms).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("M/d HH:mm"))

    /** The ledger key that turns a 商店半價 event into the shop-sale buff once per event. */
    fun saleKey(id: Long) = "livesale:$id"
}

// ---- 停權 -----------------------------------------------------------------------------------

enum class BanKind(val wire: String) {
    /** No friends, gifts, messages, reports, building together or focusing together. */
    SOCIAL("social"),

    /** The island can't be uploaded either; the app shows the ban and nothing else. */
    FULL("full");

    companion object {
        fun of(wire: String): BanKind? = entries.firstOrNull { it.wire == wire }
    }
}

data class AccountBan(val kind: BanKind, val reason: String, val untilMs: Long?) {
    fun active(nowMs: Long): Boolean = untilMs == null || nowMs < untilMs

    val untilText: String
        get() = untilMs?.let { tr("到 ", "Until ") + LiveOps.endText(it) } ?: tr("永久", "Permanent")

    val title: String
        get() = when (kind) {
            BanKind.SOCIAL -> tr("你的帳號暫時不能使用社交功能", "Your account can’t use social features for now")
            BanKind.FULL -> tr("你的帳號已被停權", "Your account has been suspended")
        }

    val body: String
        get() = buildString {
            append(
                when (kind) {
                    BanKind.SOCIAL -> tr("期間不能加好友、送禮、留言、檢舉、一起專注或幫忙蓋，也不會出現在排行榜。專注和島上的一切照常。", "Until then you can’t add friends, send gifts, leave messages, report, focus together or help build, and you’re off the leaderboard. Focus and your island work as usual.")
                    BanKind.FULL -> tr("期間不能使用這個帳號，島嶼也不會備份到雲端。", "You can’t use this account until then, and your island isn’t backed up to the cloud.")
                },
            )
            append("\n\n")
            append(tr("期限：", "Ends: ") + untilText)
            if (reason.isNotBlank()) append("\n" + tr("原因：", "Reason: ") + reason)
            append("\n\n" + tr("有疑問的話，請到「我的 → 問題回報」告訴我們。", "If you think this is a mistake, tell us in Me → Report a problem."))
        }
}

// ---- 系統信件 ---------------------------------------------------------------------------------

/** A letter from the admins, to this player or to everyone, maybe with a gift. */
data class AdminMail(
    val id: Long,
    val title: String,
    val body: String,
    /** The gift (null: just a letter). */
    val reward: CodeReward?,
    val createdAt: String,
    /** Taken back or expired: it leaves the 信箱 (a gift already taken stays). */
    val retracted: Boolean,
)

object AdminMailRules {
    fun inboxId(id: Long) = "mail:$id"

    fun key(id: Long) = "adminmail:$id"

    fun inbox(m: AdminMail, nowMs: Long): InboxMessage {
        val gift = m.reward?.takeIf { !it.isEmpty }?.lines()
        return InboxMessage(
            inboxId(m.id),
            if (gift != null) InboxKind.GIFT else InboxKind.ANNOUNCEMENT,
            m.title,
            m.body + (gift?.let { "\n\n" + tr("附上：", "Enclosed: ") + it.joinToString(tr("、", ", ")) } ?: ""),
            Inbox.timeOf(m.createdAt, nowMs),
        )
    }
}
