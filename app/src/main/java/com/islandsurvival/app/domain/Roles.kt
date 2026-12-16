package com.islandsurvival.app.domain

/**
 * Account roles (身份組), set on the server in profiles.role; players can't change their own.
 * - [ADMIN]: posts announcements, unlimited resources, 豪華通行證 every month.
 * - [GLORY]: 豪華通行證 every month for free, a 榮譽紀念碑 every 30 days ([GloryRules]), and a
 *   badge by their name that other players see when they switch it on (設定 → 帳號; glory.sql).
 * - [DEFAULT]: everyone else (and anyone not signed in).
 */
enum class Role(val key: String, private val labelText: Txt) {
    ADMIN("admin", Txt("Admin", "Admin")),
    GLORY("glory", Txt("Glory", "Glory")),
    DEFAULT("default", Txt("一般", "Regular")),
    ;

    val label: String get() = labelText.toString()

    /** 豪華通行證 comes with the role. */
    val freePremiumPass: Boolean get() = this == ADMIN || this == GLORY

    val unlimited: Boolean get() = this == ADMIN

    /** Admins aren't ranked on the leaderboard. */
    val unranked: Boolean get() = this == ADMIN

    val canAnnounce: Boolean get() = this == ADMIN

    /** 1.0.0: the badge by the name and the 榮譽紀念碑. */
    val glory: Boolean get() = this == GLORY


    companion object {
        fun from(key: String?): Role = entries.firstOrNull { it.key == key?.trim()?.lowercase() } ?: DEFAULT
    }
}

/** 1.0.0: 榮譽紀念碑, one when the account is made 榮譽 and one every 30 days after, finer the longer. */
object GloryRules {
    const val PERIOD_DAYS = 30
    private const val PERIOD_MS = PERIOD_DAYS * 86_400_000L

    /** Monuments due by [nowMs] for 榮譽 since [sinceMs]. */
    fun monumentsDue(sinceMs: Long, nowMs: Long): Int = if (nowMs <= sinceMs) 1 else ((nowMs - sinceMs) / PERIOD_MS).toInt() + 1

    /** The [n]th monument (1 = the first): stone, then bronze (2–3), silver (4–6), gold (7–12), diamond. */
    fun monument(n: Int): BuildingType = when {
        n <= 1 -> BuildingType.GLORY_MONUMENT
        n <= 3 -> BuildingType.GLORY_MONUMENT_BRONZE
        n <= 6 -> BuildingType.GLORY_MONUMENT_SILVER
        n <= 12 -> BuildingType.GLORY_MONUMENT_GOLD
        else -> BuildingType.GLORY_MONUMENT_DIAMOND
    }

    fun key(n: Int): String = if (n <= 1) "glory-monument" else "glory-monument:$n"

    /** When the next one comes: 30 days after the last. */
    fun nextAtMs(sinceMs: Long, nowMs: Long): Long = sinceMs + monumentsDue(sinceMs, nowMs) * PERIOD_MS
}

/**
 * 1.0.0 會員勳章 by the name: players subscribed to 島主月卡 now, finer the more months they've
 * paid (glory.sql member_medal): 1 bronze, 3 silver, 6 gold, 12 platinum, 24 diamond.
 */
object MemberMedal {
    val MONTHS = listOf(1, 3, 6, 12, 24)
    private val NAMES = listOf(Txt("銅", "Bronze"), Txt("銀", "Silver"), Txt("金", "Gold"), Txt("白金", "Platinum"), Txt("鑽石", "Diamond"))

    /** 0 = none. */
    fun tier(months: Int): Int = MONTHS.count { months >= it }

    fun label(tier: Int): String = NAMES.getOrNull(tier - 1)?.let { tr("${it}會員勳章", "$it member medal") } ?: ""

    /** Months still to go to the next tier, and that tier; null at the top. */
    fun next(months: Int): Pair<Int, Int>? = MONTHS.firstOrNull { it > months }?.let { (it - months) to (MONTHS.indexOf(it) + 1) }
}

/** What goes by a player's name: the 榮譽 badge, and the 會員勳章 tier (0 = none). */
data class NameBadge(val glory: Boolean, val medal: Int)

/** "Unlimited" for admins: coins, diamonds and flags are topped up to this, items to [ITEMS]. */
object AdminRules {
    /** 1.0.8: 無限資源 also keeps the 島主月卡 this many days ahead. */
    const val MEMBER_DAYS = 30

    const val AMOUNT = 999_999
    const val ITEMS = 99

    /** 1.0.10 免費取得: daily counts (ad chests, help building…) that never run out. */
    const val NO_LIMIT = 99
}

/**
 * 0.85.2: an admin's balances just before 無限資源 was switched on (管理後台 → App 設定), put
 * back when it's switched off, so the admin can play with the real amounts again.
 */
data class UnlimitedSnapshot(
    val coins: Int,
    val diamonds: Int,
    val flags: Int,
    val restTickets: Int,
    val items: Map<ShopItem, Int>,
    /** 1.0.8: the real 島主月卡 end before it was on; -1: not noted (an older snapshot), left as it is. */
    val memberUntilMs: Long = -1,
) {
    /** "coins|diamonds|flags|rest|ITEM:n,ITEM:n|memberUntil" (kept in the ui prefs, so it travels with the save). */
    fun encode(): String = listOf(coins, diamonds, flags, restTickets).joinToString("|") + "|" +
        items.entries.joinToString(",") { "${it.key.name}:${it.value}" } + "|" + memberUntilMs

    companion object {
        fun decode(s: String): UnlimitedSnapshot? {
            val f = s.split('|')
            if (f.size != 5 && f.size != 6) return null
            val n = f.take(4).map { it.toIntOrNull() ?: return null }
            val items = f[4].split(',').filter { it.isNotBlank() }.mapNotNull { e ->
                val (k, v) = e.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val item = runCatching { ShopItem.valueOf(k) }.getOrNull() ?: return@mapNotNull null
                item to (v.toIntOrNull() ?: return@mapNotNull null)
            }.toMap()
            val memberUntil = if (f.size == 6) f[5].toLongOrNull() ?: return null else -1L
            return UnlimitedSnapshot(n[0], n[1], n[2], n[3], items, memberUntil)
        }
    }
}

/** A message from an admin, shown to everyone on the 今日 page. */
data class Announcement(
    val id: Long,
    val title: String,
    val body: String,
    val createdAt: String,
    /** When it goes out (docs/supabase/announcements_schedule.sql); null from a server without it = when it was made. */
    val publishAt: String? = null,
    /** Last edit of the title or text (docs/supabase/announcements_admin.sql); null = never edited. */
    val updatedAt: String? = null,
    /** Taken back (only admins get these rows). */
    val retracted: Boolean = false,
    /** 下架時間 (docs/supabase/announcements_expire.sql): from then on players don't get it; null = stays up. */
    val expireAt: String? = null,
) {
    /** The moment players get it. */
    val shownAt: String get() = publishAt ?: createdAt

    /** "2026-11-05" out of Supabase's timestamp. */
    val date: String get() = shownAt.take(10)

    /** Out by [nowMs]: players see it (only admins get the scheduled ones from the server). */
    fun isOut(nowMs: Long): Boolean = Inbox.timeOf(shownAt, 0L) <= nowMs

    /** When it comes down, in ms; null = it stays up (an unreadable time counts as that too). */
    val expireAtMs: Long? get() = expireAt?.let { Inbox.timeOf(it, Long.MAX_VALUE) }?.takeIf { it != Long.MAX_VALUE }

    /** Past its 下架時間: gone from the popups and the 信箱 (only admins still get the row). */
    fun isExpired(nowMs: Long): Boolean = expireAtMs?.let { it <= nowMs } ?: false

    /** Players see it now: out, not expired, not taken back. */
    fun isLive(nowMs: Long): Boolean = isOut(nowMs) && !isExpired(nowMs) && !retracted
}

/** Admins: how many confirmed an announcement (announcements_admin.sql). */
data class AnnouncementStats(
    val confirmed: Int,
    /** Of [confirmed], the signed-in accounts. */
    val confirmedSignedIn: Int,
    /** Signed-in players who have been on since it went out (their cloud save was updated after it). */
    val activeSince: Int,
) {
    /** Signed-in confirmations over signed-in players on since, in percent; null when nobody has been on yet. */
    val rate: Double? get() = if (activeSince <= 0) null else 100.0 * minOf(confirmedSignedIn, activeSince) / activeSince

    /** "67.67%": two decimal places, rounded half up; null when nobody has been on yet. */
    val ratePercent: String?
        get() = rate?.let { java.math.BigDecimal(it).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + "%" }
}

object AnnouncementRules {
    const val TITLE_MAX = 40
    /** Long announcements are fine (docs/supabase/announcements_md.sql raises the server's limit to match). */
    const val BODY_MAX = 10_000

    /** How far ahead an announcement can be scheduled. */
    const val SCHEDULE_MAX_DAYS = 366

    /** Null when [atMs] works as a publish time, otherwise what to fix. */
    fun scheduleProblem(atMs: Long, nowMs: Long): String? = when {
        atMs <= nowMs + 60_000L -> tr("發布時間要晚於現在", "Pick a time in the future")
        atMs > nowMs + SCHEDULE_MAX_DAYS * 86_400_000L -> tr("最多只能排程一年內", "Schedule at most a year ahead")
        else -> null
    }

    /** The shortest time an announcement can stay up. */
    const val MIN_UP_MS = 10 * 60_000L

    /**
     * Null when [expireAtMs] works as a 下架時間 for one going out at [publishAtMs] (null = now),
     * otherwise what to fix.
     */
    fun expireProblem(expireAtMs: Long, publishAtMs: Long?, nowMs: Long): String? {
        val from = maxOf(publishAtMs ?: nowMs, nowMs)
        return when {
            expireAtMs <= nowMs -> tr("下架時間要晚於現在", "The take-down time must be in the future")
            expireAtMs < from + MIN_UP_MS -> tr("下架時間要比發布時間晚至少 ${MIN_UP_MS / 60_000} 分鐘", "Keep it up at least ${MIN_UP_MS / 60_000} minutes after it goes out")
            expireAtMs > from + SCHEDULE_MAX_DAYS * 86_400_000L -> tr("最多只能張貼一年", "It can stay up at most a year")
            else -> null
        }
    }

    /**
     * An edit's 下架時間 ([newExpireMs], null = 不下架): checked when it changed, or when the
     * announcement is still scheduled and goes out at [newPublishMs] (its take-down time must stay
     * after that; the server refuses it otherwise). Null when it works.
     */
    fun editExpireProblem(newExpireMs: Long?, oldExpireMs: Long?, newPublishMs: Long?, nowMs: Long): String? {
        if (newExpireMs == null) return null
        if (newExpireMs == oldExpireMs && newPublishMs == null) return null
        return expireProblem(newExpireMs, newPublishMs, nowMs)
    }

    /** Null when it can be posted, otherwise what to fix. */
    fun problem(title: String, body: String): String? = when {
        title.isBlank() -> tr("請輸入標題", "Enter a title")
        body.isBlank() -> tr("請輸入內容", "Enter the text")
        title.trim().length > TITLE_MAX -> tr("標題最多 $TITLE_MAX 個字", "The title can be at most $TITLE_MAX characters")
        body.trim().length > BODY_MAX -> tr("內容最多 $BODY_MAX 個字", "The text can be at most $BODY_MAX characters")
        else -> null
    }
}
