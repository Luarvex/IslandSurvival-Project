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
)

/** The team's open 讀書室, as the team page shows it. */
data class TeamRoom(val code: String, val name: String, val members: Int, val focusing: Int)

data class Raid(
    val id: Long,
    val kind: RaidKind,
    val hp: Int,
    val done: Int,
    val startedMs: Long,
    val endsMs: Long,
    val won: Boolean,
    val over: Boolean,
    /** My minutes in it. */
    val mine: Int,
    /** Who started it. */
    val by: String,
    val byMe: Boolean,
) {
    val left: Int get() = (hp - done).coerceAtLeast(0)
    val progress: Float get() = if (hp <= 0) 0f else (done.toFloat() / hp).coerceIn(0f, 1f)
    fun running(nowMs: Long): Boolean = !won && !over && endsMs > nowMs
    val lost: Boolean get() = over && !won
}

/** A finished raid I helped in and haven't taken the reward of. */
data class RaidClaim(val id: Long, val kind: RaidKind, val won: Boolean, val minutes: Int)

data class Team(
    val code: String,
    val name: String,
    /** I lead it (I can remove members). */
    val mine: Boolean,
    val members: List<TeamMember>,
    val room: TeamRoom?,
    val raid: Raid?,
    val unclaimed: List<RaidClaim>,
    /** 副本券 left (each starts one limited raid). */
    val tickets: Int,
)

enum class RaidPay { COINS, DIAMONDS, TICKET }

/** A raid's reward when it is beaten; everyone who helped gets it. */
data class RaidReward(val coins: Int, val diamonds: Int, val building: BuildingType)

/**
 * The raids (keep in step with raid_spec() in teams.sql: [perMember], [hours], [pay]).
 * HP = [perMember] minutes × the members (at least 2).
 */
enum class RaidKind(
    val wire: String,
    private val labelText: Txt,
    private val storyText: Txt,
    val perMember: Int,
    val hours: Int,
    val pay: RaidPay,
    /** Coins or diamonds to start it (a 副本券 for [RaidPay.TICKET]). */
    val price: Int,
    val reward: RaidReward,
    /** Only for a while, paid on Google Play. */
    val limited: Boolean = false,
) {
    PIRATE(
        "pirate", Txt("黑帆海盜船", "Black-Sail Pirates"),
        Txt("海盜船靠岸了！全隊一起專注，把他們趕回海上。", "Pirates have landed! Focus together to drive them back to sea."),
        perMember = 40, hours = 48, pay = RaidPay.COINS, price = 800,
        reward = RaidReward(coins = 1_500, diamonds = 10, building = BuildingType.RAID_PIRATE_WHEEL),
    ),
    KRAKEN(
        "kraken", Txt("深海巨魷", "The Kraken"),
        Txt("巨魷的觸手纏住了碼頭，要撐好幾天的專注才能逼退牠。", "The Kraken has the pier in its grip; it takes days of focus to drive it off."),
        perMember = 80, hours = 96, pay = RaidPay.DIAMONDS, price = 40,
        reward = RaidReward(coins = 3_000, diamonds = 40, building = BuildingType.RAID_KRAKEN),
    ),
    GOLEM(
        "golem", Txt("古代石像", "Ancient Golem"),
        Txt("叢林深處的石像醒了。一週的長期戰，最考驗團隊的耐力。", "The jungle golem has woken. A week-long fight that tests the whole team."),
        perMember = 150, hours = 144, pay = RaidPay.COINS, price = 3_000,
        reward = RaidReward(coins = 6_000, diamonds = 25, building = BuildingType.RAID_GOLEM),
    ),
    DRAGON(
        "dragon", Txt("火山巨龍", "Volcano Dragon"),
        Txt("限定副本：火山裡的巨龍醒來了！打倒牠就能帶回一顆火龍蛋。", "Limited raid: the volcano dragon is awake! Beat it to bring home a dragon egg."),
        perMember = 200, hours = 168, pay = RaidPay.TICKET, price = 1,
        reward = RaidReward(coins = 8_000, diamonds = 120, building = BuildingType.RAID_DRAGON_EGG),
        limited = true,
    ),
    ;

    val label: String get() = labelText.toString()
    val story: String get() = storyText.toString()

    /** The raid's HP for a team of [members]. */
    fun hp(members: Int): Int = perMember * maxOf(members, 2)

    /** "800 金幣", "40 鑽石", "副本券". */
    val priceText: String
        get() = when (pay) {
            RaidPay.COINS -> tr("$price 金幣", "$price coins")
            RaidPay.DIAMONDS -> tr("$price 鑽石", "$price diamonds")
            RaidPay.TICKET -> tr("副本券 ×1", "Raid ticket ×1")
        }

    /** "2 天", "7 天". */
    val timeText: String get() = if (hours % 24 == 0) tr("${hours / 24} 天", "${hours / 24} days") else tr("$hours 小時", "$hours hours")

    companion object {
        fun of(wire: String?): RaidKind? = entries.firstOrNull { it.wire == wire }
    }
}

object Teams {
    const val MAX_MEMBERS = 10
    const val NAME_MAX = 12

    /** The 副本券 (one limited raid), a one-time Google Play product. */
    const val TICKET_PRODUCT = "raid_dragon"
    const val TICKET_PRICE_TWD = 90

    /** Most raid minutes a player can put in a day (raid_day_cap() in teams.sql). */
    const val DAY_CAP = 600

    /** The team is read again at most this often unless something changed. */
    const val REFRESH_MS = 60_000L

    /** A raid that wasn't beaten: everyone who helped still gets coins for the minutes they put in. */
    fun consolation(minutes: Int): Int = (minutes * 10).coerceIn(0, 500)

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
        "team_full" in code -> tr("團隊滿了（最多 $MAX_MEMBERS 人）", "The team is full (at most $MAX_MEMBERS)")
        "already_in_team" in code -> tr("你已經在一個團隊裡了，先離開才能加入別的", "You're already in a team; leave it first")
        "too_many_teams" in code -> tr("今天建立太多團隊了，明天再來", "You've made too many teams today. Try again tomorrow")
        "bad_team_name" in code -> tr("這個名稱不能用，換一個吧", "That name can’t be used, try another")
        "not_leader" in code -> tr("只有隊長可以請別人離開", "Only the leader can remove someone")
        "not_in_team" in code -> tr("先加入一個團隊", "Join a team first")
        "raid_running" in code -> tr("團隊已經有一個副本在打了，打完再開下一個", "Your team is already in a raid; finish it first")
        "no_raid_ticket" in code -> tr("沒有副本券了", "No raid tickets left")
        "already_claimed" in code -> tr("這個副本的獎勵已經領過了", "You've already claimed this raid's reward")
        "not_claimable" in code -> tr("這個副本還不能領獎勵", "This raid's reward can't be claimed yet")
        else -> null
    }
}
