package com.islandsurvival.app.domain

/**
 * 1.0.0: 團隊 and 副本 (docs/supabase/teams.sql). A team is a lasting group of up to
 * [Teams.MAX_MEMBERS]; it can open its own 讀書室, and fight 副本 together: a boss whose HP is
 * minutes of focus, beaten by every member's finished sessions before the time runs out.
 */
data class TeamMember(
    val id: String,
    val name: String,
    val username: String?,
    val me: Boolean,
    val leader: Boolean,
    /** Minutes this member put into the current raid. */
    val raidMinutes: Int,
    /** 副隊長 (a 群島月卡 team). */
    val vice: Boolean = false,
    /** Their 專注紀錄 (null: the leader keeps it to each player). */
    val focus: MemberFocus? = null,
)

/** A member's finished sessions, as the team sees them ([MemberFocus.month]: 群島月卡 only). */
data class MemberFocus(val today: Int, val week: Int, val month: Int?, val sessions: List<FocusMark>)

data class FocusMark(val atMs: Long, val minutes: Int)

/** Who may provide a raid: anyone, or the leader (and 副隊長). */
enum class RaidRule(val wire: String) {
    ALL("all"), LEADER("leader");

    companion object {
        fun of(wire: String?): RaidRule = entries.firstOrNull { it.wire == wire } ?: ALL
    }
}

/** The 群島月卡 on the team: until when, and who bought the last one. */
data class TeamCardState(
    val untilMs: Long,
    val by: String,
    /** Renewing by itself every month (a subscription nobody cancelled). */
    val auto: Boolean = false,
    /** When it renews next (with [auto]). */
    val renewsMs: Long? = null,
    /** I'm the one paying for it. */
    val payer: Boolean = false,
)

/** 1.0.1: one of my teams, for the switcher (and its raid, to settle the boss's strikes). */
data class TeamBrief(
    val code: String,
    val name: String,
    val current: Boolean,
    val members: Int,
    val card: Boolean,
    val emblem: Int,
    val raid: Raid?,
    /** A raid reward waits there. */
    val unclaimed: Boolean,
)

/** An admin stopped the team (停權). */
data class TeamSuspension(val atMs: Long, val reason: String)

/** The team's open 讀書室, as the team page shows it. */
data class TeamRoom(val code: String, val name: String, val members: Int, val focusing: Int)

enum class RaidState(val wire: String) {
    /** Paid for; whoever paid starts it when the team is ready. */
    READY("ready"), RUNNING("running"), WON("won"), LOST("lost");

    companion object {
        fun of(wire: String?): RaidState = entries.firstOrNull { it.wire == wire } ?: RUNNING
    }
}

/** The boss striking back: every few hours, or its 大招 when its rage is full. */
data class RaidEvent(val id: Long, val ult: Boolean, val atMs: Long)

data class Raid(
    val id: Long,
    val kind: RaidKind,
    val hp: Int,
    val done: Int,
    /** Null while it waits to be started ([RaidState.READY]). */
    val startedMs: Long?,
    val endsMs: Long?,
    val won: Boolean,
    val over: Boolean,
    /** My minutes in it. */
    val mine: Int,
    /** Who paid for it (and starts it). */
    val by: String,
    val byMe: Boolean,
    val state: RaidState = if (startedMs == null) RaidState.READY else if (won) RaidState.WON else if (over) RaidState.LOST else RaidState.RUNNING,
    val rage: Int = 0,
    val rageMax: Int = 0,
    val events: List<RaidEvent> = emptyList(),
    val paid: RaidPay = kind.pay,
    /** 1.0.11: I pressed 加入 (or provided it). Only those who joined hit it and get its reward. */
    val joined: Boolean = true,
    /** 1.0.11: I pressed 不參加 (I can still join later). */
    val declined: Boolean = false,
    /** 1.0.11: how many joined (the HP follows it); 0 from an older server. */
    val joinedCount: Int = 0,
) {
    val left: Int get() = (hp - done).coerceAtLeast(0)
    /** Damage I need for the full reward once it is beaten (1.0.6). */
    val need: Int get() = Teams.fullRewardNeed(hp)
    val progress: Float get() = if (hp <= 0) 0f else (done.toFloat() / hp).coerceIn(0f, 1f)
    val ready: Boolean get() = state == RaidState.READY
    fun running(nowMs: Long): Boolean = state == RaidState.RUNNING && !won && (endsMs ?: 0) > nowMs
    val lost: Boolean get() = over && !won
    val rageProgress: Float get() = if (rageMax <= 0) 0f else (rage.toFloat() / rageMax).coerceIn(0f, 1f)

    /** When it strikes back next (null: not running, or it ends first). */
    fun nextAttackMs(nowMs: Long): Long? {
        val start = startedMs ?: return null
        if (!running(nowMs)) return null
        val step = kind.attackHours * 3_600_000L
        val next = start + ((nowMs - start) / step + 1) * step
        return next.takeIf { it < (endsMs ?: 0) }
    }
}

/** A finished raid I helped in and haven't taken the reward of. */
data class RaidClaim(val id: Long, val kind: RaidKind,
    /** I take the full reward: the team beat it and I dealt [need] or more (1.0.6). */
    val won: Boolean,
    val minutes: Int,
    /** The team had a 群島月卡: [Teams.CARD_COIN_BONUS]% more coins. */
    val bonus: Boolean = false,
    /** The team beat it (I may still be under [need]: then the consolation). */
    val teamWon: Boolean = won,
    /** Damage for the full reward ([Teams.fullRewardNeed]). */
    val need: Int = 0,
) {
    /** Beaten, but I dealt too little for the full reward. */
    val underNeed: Boolean get() = teamWon && !won
}

data class Team(
    val code: String,
    val name: String,
    /** I lead it (I can remove members). */
    val mine: Boolean,
    val members: List<TeamMember>,
    val room: TeamRoom?,
    val raid: Raid?,
    val unclaimed: List<RaidClaim>,
    /** 副本券 left (each opens one limited raid). */
    val tickets: Int,
    val notice: String = "",
    /** 徽章 colour, 0 to 11 ([Teams.EMBLEMS]). */
    val emblem: Int = 0,
    /** 人數上限: 10, or 20 with a 群島月卡. */
    val max: Int = Teams.MAX_MEMBERS,
    /** Members see each other's 專注紀錄. */
    val showFocus: Boolean = true,
    /** New players may join with the code. */
    val open: Boolean = true,
    val raidRule: RaidRule = RaidRule.ALL,
    val suspended: TeamSuspension? = null,
    val card: TeamCardState? = null,
    /** This month's 豪華通行證 was taken from the card ("2026-12"). */
    val passMonth: String? = null,
    /** 1.0.1: every team I'm in (this one too), for the switcher. */
    val teams: List<TeamBrief> = emptyList(),
    /** How many teams one may be in. */
    val limit: Int = Teams.TEAM_LIMIT,
    /** 1.0.5: every team study room open now (oldest first); [room] is the newest, for older code. */
    val rooms: List<TeamRoom> = listOfNotNull(room),
    /** 1.0.5: how many rooms the team may have open at once (3, or 5 with a 群島月卡). */
    val roomLimit: Int = Teams.ROOM_LIMIT,
) {
    /** One more team room may be opened. */
    val canOpenRoom: Boolean get() = rooms.size < roomLimit
    /** I may join or make one more team. */
    val canAddTeam: Boolean get() = teams.size < limit
    val me: TeamMember? get() = members.firstOrNull { it.me }
    val hasCard: Boolean get() = card != null
    /** I can change the notice and remove members: the leader, or a 副隊長. */
    val canManage: Boolean get() = mine || me?.vice == true
    /** I may provide a raid under the team's rule. */
    val canProvide: Boolean get() = suspended == null && (raidRule == RaidRule.ALL || canManage)
    val full: Boolean get() = members.size >= max
}

enum class RaidPay(val wire: String) {
    COINS("coins"), DIAMONDS("diamonds"), TICKET("ticket"),
    /** A 豪華通行證 raid: from that month's pass, then members buy it with diamonds ([RaidItems]). */
    PASS("pass");

    companion object {
        fun of(wire: String?): RaidPay? = entries.firstOrNull { it.wire == wire }
    }
}

/** A raid's reward when it is beaten; everyone who helped gets it. */
data class RaidReward(val coins: Int, val diamonds: Int, val building: BuildingType)

/**
 * One of the 50 副本 ([RaidCatalog], generated by tools/raids/gen_raids.py with the server's
 * raid_spec()). HP = [perMember] minutes × the members (at least 2). Every [attackHours] the boss
 * strikes back for [attackPercent]% of max HP (half for whoever focused since its last strike);
 * a boss with rage ([ragePerMember] > 0) uses its 大招 for [ultPercent]% each time the team's
 * minutes fill it. [member]: only a 島主月卡 member can open it; anyone in the team fights it.
 */
data class RaidKind(
    val wire: String,
    private val labelText: Txt,
    private val storyText: Txt,
    private val threatText: Txt,
    private val attackText: Txt,
    private val ultText: Txt,
    /** 1 (easy) to 5 (limited). */
    val tier: Int,
    val member: Boolean,
    val perMember: Int,
    val hours: Int,
    val pay: RaidPay,
    /** Coins or diamonds to open it (a 副本券 for [RaidPay.TICKET]). */
    val price: Int,
    val attackHours: Int,
    val attackPercent: Int,
    val ragePerMember: Int,
    val ultPercent: Int,
    val reward: RaidReward,
    /** A 豪華通行證 raid's calendar month (1–12; 0: not a pass raid). */
    val month: Int = 0,
) {
    val label: String get() = labelText.toString()
    val story: String get() = storyText.toString()
    val threat: String get() = threatText.toString()
    val attackName: String get() = attackText.toString()
    val ultName: String get() = ultText.toString()
    val hasRage: Boolean get() = ragePerMember > 0

    /** Only for a while, opened with a 副本券 from Google Play. */
    val limited: Boolean get() = pay == RaidPay.TICKET

    /** From the 豪華通行證 ([month]), and later the members' shop. */
    val pass: Boolean get() = pay == RaidPay.PASS

    /** Can be bought in the shop's 副本 page (coins, diamonds or a 副本券). */
    val inShop: Boolean get() = !pass

    /** The raid's HP for a team of [members]. */
    fun hp(members: Int): Int = perMember * maxOf(members, 2)

    /** "800 金幣", "40 鑽石", "副本券". */
    val priceText: String
        get() = when (pay) {
            RaidPay.COINS -> tr("$price 金幣", "$price coins")
            RaidPay.DIAMONDS -> tr("$price 鑽石", "$price diamonds")
            RaidPay.TICKET -> tr("副本券 ×1", "Raid ticket ×1")
            RaidPay.PASS -> tr("豪華通行證", "Deluxe pass")
        }

    /** "2 天", "7 天". */
    val timeText: String get() = if (hours % 24 == 0) tr("${hours / 24} 天", "${hours / 24} days") else tr("$hours 小時", "$hours hours")

    /** The story told when it starts, page by page. */
    fun storyPages(members: Int): List<String> = listOfNotNull(
        story,
        threat,
        tr("牠會不時用「$attackName」反擊全隊。一直有在專注的人，受的傷會比較輕。",
            "Now and then it strikes the team with $attackName. Those who keep focusing get hurt less."),
        if (hasRage) tr("牠被打得越痛越生氣，怒氣滿了就會放出大招「$ultName」！",
            "The more it hurts, the angrier it gets; when its rage is full it unleashes $ultName!") else null,
        tr("$timeText 內全隊一起專注打倒牠！", "Focus together within $timeText to beat it!"),
    )

    /**
     * The short ending told once its reward is taken: [won] or it got away. (1.0.0: the shop
     * doesn't tell the story; it starts when the raid does, and ends here.)
     */
    fun endingPages(won: Boolean): List<String> = if (won) listOf(
        tr("全隊的專注化成一道光，「$label」終於倒下了！", "The team's focus turned into a beam of light, and $label finally fell!"),
        tr("島上恢復了平靜，島民們一個個走出家門，一起收拾這場混亂。", "Peace returned to the island. One by one the islanders came out to tidy up the mess."),
        tr("你們在牠倒下的地方找到了「${reward.building.label}」，帶回島上當作勝利的紀念。", "Where it fell you found the ${reward.building.label}, and took it home to remember the win."),
    ) else listOf(
        tr("時間到了，「$label」趁亂逃回了牠來的地方。", "Time ran out, and $label slipped away to wherever it came from."),
        tr("雖然沒能打倒牠，大家一起專注的每一分鐘都沒有白費。", "It got away, but not one minute the team focused together was wasted."),
        tr("下次準備好了，再一起把牠趕走吧！", "Next time, get ready and drive it off together!"),
    )

    companion object {
        val entries: List<RaidKind> get() = RaidCatalog.ALL
        fun of(wire: String?): RaidKind? = RaidCatalog.ALL.firstOrNull { it.wire == wire }
        val PIRATE: RaidKind get() = of("pirate")!!
        val KRAKEN: RaidKind get() = of("kraken")!!
        val GOLEM: RaidKind get() = of("golem")!!
        val DRAGON: RaidKind get() = of("dragon")!!
    }
}

/**
 * 1.0.0: 副本 are items. Bought (or won, given, gifted) into the bag, they stay there until whoever
 * holds one provides it to the team. The stock is kept in the ledger ([CURRENCY], reason = the
 * raid's wire, delta ±1), so it is in saves and backups like everything else.
 *
 * Each month's 豪華通行證 gives one pass raid at tier [PASS_TIER] (the admin site can pick which,
 * [MonthTheme.raid]; otherwise the one for that calendar month). Once its month is over, members
 * buy it in the 會員專區 with diamonds ([RaidKind.price]), except in a month that gives it again.
 */
object RaidItems {
    const val CURRENCY = "RAID_ITEM"
    /** 副本券 in the bag: bought on Google Play, each one redeems for one limited raid. */
    const val TICKET_CURRENCY = "RAID_TICKET"
    const val PASS_TIER = 40

    val PASS_KINDS: List<RaidKind> get() = RaidKind.entries.filter { it.pass }

    /** The pass raid [month] gives: the admin's choice, or the one for that calendar month. */
    fun forMonth(month: java.time.YearMonth): RaidKind? =
        PassThemes.overrides[month]?.raid ?: PASS_KINDS.firstOrNull { it.month == month.monthValue }

    /** The first month [k] was in the pass, before [before]. */
    fun firstShown(k: RaidKind, before: java.time.YearMonth): java.time.YearMonth? =
        generateSequence(PassThemes.FIRST_MONTH) { it.plusMonths(1) }.takeWhile { it < before }.firstOrNull { forMonth(it) == k }

    /** Members can buy [k] now: its month has been, and this month's pass isn't giving it. */
    fun buyable(k: RaidKind, today: java.time.LocalDate): Boolean {
        val now = java.time.YearMonth.from(today)
        return k.pass && forMonth(now) != k && firstShown(k, now) != null
    }

    /** The bag's raids, most valuable first (pass, limited, members', then by tier). */
    fun sorted(stock: Map<RaidKind, Int>): List<Pair<RaidKind, Int>> =
        stock.filterValues { it > 0 }.toList().sortedWith(compareByDescending<Pair<RaidKind, Int>> { it.first.tier }.thenBy { RaidKind.entries.indexOf(it.first) })
}

/**
 * 防禦值 = the island's 繁榮度 ([Prosperity.score]; 1.0.14, before it was the land that wasn't
 * burnt). Every [PER_PERCENT] of it takes 1% off every HP loss, up to [MAX_PERCENT]%: a raid
 * boss's strikes and giving up a focus session cost less ([reduce]), and starving ticks come less
 * often ([slowed]).
 */
object Defense {
    /** 25 繁榮度 = 1% (5 land, as before); 60% at 1,500 (市集小鎮). */
    const val PER_PERCENT = 25
    const val MAX_PERCENT = 60

    fun percent(defense: Int): Int = (defense.coerceAtLeast(0) / PER_PERCENT).coerceAtMost(MAX_PERCENT)

    /** [dmg] after [percent]% off (a strike that hits still takes at least 1). */
    fun reduce(dmg: Int, percent: Int): Int =
        if (dmg <= 0) 0 else (dmg - dmg * percent.coerceIn(0, MAX_PERCENT) / 100).coerceAtLeast(1)

    /** The 繁榮度 needed for [percent]% off. */
    fun scoreFor(percent: Int): Int = percent.coerceIn(0, MAX_PERCENT) * PER_PERCENT

    /** 防禦值 of an island: its 繁榮度. */
    fun of(buildings: List<BuildingType>, ownedTiles: Int): Int = Prosperity.score(buildings, ownedTiles)
    /** For HP lost over time (hunger): the same loss, spread over a longer [intervalMs]. */
    fun slowed(intervalMs: Long, percent: Int): Long = intervalMs * 100 / (100 - percent.coerceIn(0, MAX_PERCENT))
}

/** Today's strikes on me, settled tomorrow: how many, how many were 大招, the HP they'll take. */
data class RaidPending(val kind: RaidKind, val strikes: Int, val ults: Int, val hp: Int)

/** The boss's hits on this player, worked out in the app (HP is kept on the phone). */
object RaidDamage {
    /** A strike for [percent]% of [maxHp], halved when [guarded]; at least 1, and never down to 0 HP. */
    fun damage(maxHp: Int, percent: Int, guarded: Boolean): Int {
        val raw = Math.round(maxHp * percent / 100.0).toInt().coerceAtLeast(1)
        return if (guarded) (raw + 1) / 2 else raw
    }

    /** What is left after [dmg] (1.0.0 first draft: never below 1; the daily settlement can reach 0). */
    fun after(hp: Int, dmg: Int): Int = (hp - dmg).coerceAtLeast(minOf(hp, 1))
}

object Teams {
    const val MAX_MEMBERS = 10
    /** With a 群島月卡. */
    const val CARD_MAX_MEMBERS = 20

    /** 1.0.1: teams one player may be in at once (team_limit on the server). */
    const val TEAM_LIMIT = 3
    /** 1.0.5: team study rooms open at once: free, and with a 群島月卡 (the server's team_room_limit). */
    const val ROOM_LIMIT = 3
    const val CARD_ROOM_LIMIT = 5

    /**
     * 群島月卡 (1.0.1): an auto-renewing monthly Google Play subscription (base plan "monthly") for
     * the whole team. It stops renewing when the payer leaves the team (the server cancels it) and
     * lasts to the end of the paid month. 1.0.0's one-time "team_card" is no longer sold.
     */
    const val CARD_PRODUCT = "archipelago_card"
    const val CARD_PRICE_TWD = 400
    const val CARD_DAYS = 30
    const val CARD_COIN_BONUS = 20
    const val CARD_EXTRA_HOURS = 24
    const val NOTICE_MAX = 60
    const val MAX_VICE = 2

    /** The 12 徽章 colours. */
    val EMBLEMS: List<Long> = listOf(
        0xFF2E7D6BL, 0xFF3D6FD8L, 0xFF8E44ADL, 0xFFD8435EL, 0xFFE8730CL, 0xFFC9A227L,
        0xFF5B8C2AL, 0xFF1C9BB0L, 0xFF6D4C41L, 0xFF455A64L, 0xFFE05FA6L, 0xFF222222L,
    )

    /** What a 群島月卡 adds, as the team page lists it. */
    fun cardPerks(): List<String> = listOf(
        tr("人數上限 $MAX_MEMBERS → $CARD_MAX_MEMBERS 人，讀書室同時 $ROOM_LIMIT → $CARD_ROOM_LIMIT 間", "Up to $CARD_MAX_MEMBERS members (instead of $MAX_MEMBERS) and $CARD_ROOM_LIMIT rooms at once (instead of $ROOM_LIMIT)"),
        tr("全員都有當月的豪華通行證（不含特殊通行證）", "This month's deluxe pass for everyone (not special passes)"),
        tr("副本時間多 $CARD_EXTRA_HOURS 小時、金幣獎勵 +$CARD_COIN_BONUS%", "Raids last $CARD_EXTRA_HOURS h longer and pay +$CARD_COIN_BONUS% coins"),
        tr("最多 $MAX_VICE 位副隊長（可以請人離開、改公告、提供副本）", "Up to $MAX_VICE vice leaders (remove members, edit the notice, provide raids)"),
        tr("團隊公告和團隊徽章顏色", "A team notice and emblem colour"),
        tr("30 天專注紀錄（免費 7 天）和本月排行", "30 days of focus records (7 free) and the month's ranking"),
    )

    /** Raid reward coins with the card's bonus. */
    fun raidCoins(base: Int, bonus: Boolean): Int = if (bonus) base + base * CARD_COIN_BONUS / 100 else base
    const val NAME_MAX = 12

    /** The 副本券 (one limited raid), a one-time Google Play product. */
    const val TICKET_PRODUCT = "raid_ticket"
    const val TICKET_PRICE_TWD = 90

    /** Most raid minutes a player can put in a day (raid_day_cap() in teams.sql). */
    const val DAY_CAP = 600

    /** The team is read again at most this often unless something changed. */
    const val REFRESH_MS = 60_000L

    /** A raid that wasn't beaten: everyone who helped still gets coins for the minutes they put in. */
    /**
     * 連續天數 (the daily-goal streak) bends raid damage a little; the server's raid_streak_pct:
     * broken −10%, 1–2 days ±0, 3+ +5%, 7+ +10%, 14+ +15%, 30+ +20%.
     */
    fun streakPercent(streak: Int): Int = when {
        streak <= 0 -> 90
        streak < 3 -> 100
        streak < 7 -> 105
        streak < 14 -> 110
        streak < 30 -> 115
        else -> 120
    }

    /** Damage [minutes] of focus does at [streak] days (server: raid_damage). */
    fun raidDamage(minutes: Int, streak: Int): Int = (minutes.coerceAtLeast(0) * streakPercent(streak) / 100).coerceAtMost(240)

    /** "連續 7 天：傷害 +10%" / "斷了：傷害 −10%" / "連續 1 天：傷害不變". */
    fun streakDamageText(streak: Int): String {
        val pct = streakPercent(streak) - 100
        val head = if (streak <= 0) tr("連續天數斷了", "Streak broken") else tr("連續 $streak 天", "$streak-day streak")
        val tail = when {
            pct > 0 -> tr("傷害提升", "damage up")
            pct < 0 -> tr("傷害降低", "damage down")
            else -> tr("再連續幾天傷害就會提升", "keep it going for more damage")
        }
        return head + tr("：", ": ") + tail
    }

    /**
     * A raid that got away, or one I dealt under [fullRewardNeed] in: 2 coins a minute, up to a
     * quarter of its reward's coins (1.0.6: it was 10 a minute up to 500, more than a small raid paid).
     */
    fun consolation(kind: RaidKind, minutes: Int): Int = (minutes * 2).coerceIn(0, kind.reward.coins / 4)

    /** 1.0.6: the full reward of a beaten raid needs this % of its HP dealt; less gets [consolation]. */
    const val FULL_REWARD_PERCENT = 5

    /** Damage for the full reward (the server's raid_full_need). */
    fun fullRewardNeed(hp: Int): Int = maxOf(1, Math.ceil(hp.coerceAtLeast(0) * FULL_REWARD_PERCENT / 100.0).toInt())

    /** "剩 1 天 4 小時", "剩 35 分". */
    fun timeLeft(endsMs: Long, nowMs: Long): String {
        val min = ((endsMs - nowMs) / 60_000L).coerceAtLeast(0)
        val d = min / 1440
        val h = (min % 1440) / 60
        return when {
            d > 0 -> tr("剩 $d 天 $h 小時", "${d}d ${h}h left")
            h > 0 -> tr("剩 $h 小時 ${min % 60} 分", "${h}h ${min % 60}m left")
            else -> tr("剩 $min 分", "$min min left")
        }
    }

    /** The server's error codes in words. */
    fun error(code: String): String? = when {
        "team_not_found" in code -> tr("找不到這個團隊，確認一下代碼", "No team with that code. Check it and try again")
        "team_full" in code -> tr("團隊滿了（免費團隊最多 $MAX_MEMBERS 人，有群島月卡最多 $CARD_MAX_MEMBERS 人）", "The team is full ($MAX_MEMBERS, or $CARD_MAX_MEMBERS with an archipelago card)")
        "team_suspended" in code -> tr("這個團隊被停權了，暫時不能使用", "This team is suspended")
        "team_not_open" in code -> tr("這個團隊目前不開放加入", "This team isn't taking new members")
        "leader_only_raid" in code -> tr("隊長設定只有隊長（和副隊長）能提供副本", "The leader set raids to be provided by the leader (and vice leaders) only")
        "needs_team_card" in code -> tr("這是群島月卡的功能", "That needs an archipelago card")
        "too_many_vice" in code -> tr("最多 $MAX_VICE 位副隊長", "At most $MAX_VICE vice leaders")
        "bad_team_notice" in code -> tr("公告裡有不能用的字，改一下吧", "The notice has words that can't be used")
        "no_team_card" in code -> tr("團隊現在沒有群島月卡", "Your team has no archipelago card on")
        "team_card_full" in code -> tr("這張群島月卡的通行證名額（$CARD_MAX_MEMBERS 人）用完了", "This archipelago card's $CARD_MAX_MEMBERS passes are used up")
        "team_rooms_full" in code -> tr("團隊的讀書室開滿了（免費最多 $ROOM_LIMIT 間，有群島月卡最多 $CARD_ROOM_LIMIT 間），先加入其中一間吧", "The team has as many rooms open as it can ($ROOM_LIMIT, or $CARD_ROOM_LIMIT with an archipelago card); join one of them")
        "team_limit" in code -> tr("最多同時參加 $TEAM_LIMIT 個團隊，先離開一個才能再加入", "You can be in $TEAM_LIMIT teams at most; leave one first")
        "already_in_team" in code -> tr("你已經在一個團隊裡了，先離開才能加入別的", "You're already in a team; leave it first")
        "too_many_teams" in code -> tr("今天建立太多團隊了，明天再來", "You've made too many teams today. Try again tomorrow")
        "bad_team_name" in code -> tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
        "not_leader" in code -> tr("只有隊長（或副隊長）可以這樣做", "Only the leader (or a vice leader) can do that")
        "not_in_team" in code -> tr("先加入一個團隊", "Join a team first")
        "raid_running" in code -> tr("團隊已經有一個副本在打了，打完再開下一個", "Your team is already in a raid; finish it first")
        "no_raid_ticket" in code -> tr("沒有副本券了", "No raid tickets left")
        "already_claimed" in code -> tr("這個副本的獎勵已經領過了", "You've already claimed this raid's reward")
        "members_only" in code -> tr("這是會員限定副本：要島主月卡會員才能開（大家都能一起打）", "Members-only raid: only an island member can open it (anyone can fight it)")
        "not_raid_owner" in code -> tr("只有提供這個副本的人可以開始或取消", "Only whoever provided this raid can start or cancel it")
        "no_raid" in code -> tr("團隊現在沒有準備中的副本", "Your team has no raid waiting to start")
        "not_claimable" in code -> tr("這個副本還不能領獎勵", "This raid's reward can't be claimed yet")
        "raid_not_giftable" in code -> tr("副本不能送給朋友", "Raids can't be given to friends")
        else -> null
    }
}

/**
 * 1.0.0: what isn't out yet stays out of sight: a later month's pass raid or pass building is not
 * shown anywhere (shop, 圖鑑) until its month comes, so the app gives nothing away ahead of time.
 */
object Reveal {
    /** [k] is out: not a pass raid, or its month has come. */
    fun raid(k: RaidKind, today: java.time.LocalDate = PassThemes.today()): Boolean =
        !k.pass || RaidItems.firstShown(k, java.time.YearMonth.from(today).plusMonths(1)) != null

    /** [b] is out: not from a later month's pass (as a pass building or a pass raid's prize). */
    fun building(b: BuildingType, today: java.time.LocalDate = PassThemes.today()): Boolean {
        val next = java.time.YearMonth.from(today).plusMonths(1)
        if (b in PassThemes.ALL && PassThemes.firstShown(b, next) == null) return false
        val k = RaidItems.PASS_KINDS.firstOrNull { it.reward.building == b } ?: return true
        return raid(k, today)
    }
}
