package com.islandsurvival.app.domain

/**
 * 友誼等級 (競賽版 0.80.10): two friends share one 友誼值, raised by what they do for each other,
 * and each level gives both a gift and, at a few levels, something more. The server counts it
 * (docs/supabase/bonds.sql, with the same numbers); this is the table the app shows.
 */
data class Bond(
    val friendId: String,
    val points: Int,
    /** 友誼值 the pair got today (Taipei date); at most [BondRules.DAILY_CAP]. */
    val today: Int,
    /** Levels whose gift this player already took. */
    val claimed: Set<Int>,
) {
    val level: Int get() = BondRules.level(points)

    /** Levels reached whose gift is still waiting, lowest first. */
    val unclaimed: List<Int> get() = (2..level).filter { it !in claimed }

    /** How far into the current level, 0..1 (1 at the top level). */
    val progress: Float get() {
        val next = BondRules.pointsFor(level + 1) ?: return 1f
        val from = BondRules.pointsFor(level) ?: 0
        return ((points - from).toFloat() / (next - from)).coerceIn(0f, 1f)
    }

    /** 友誼值 still needed for the next level, null at the top. */
    val toNext: Int? get() = BondRules.pointsFor(level + 1)?.let { it - points }

    val todayLeft: Int get() = (BondRules.DAILY_CAP - today).coerceAtLeast(0)
}

/** One way to raise it (the server's bond_events kinds). */
enum class BondSource(private val labelText: Txt, val points: Int, private val noteText: Txt) {
    /** 0.81.7: focus sessions that overlapped by 20+ minutes (docs/supabase/cofocus.sql). */
    TOGETHER(Txt("同一段時間一起專注 20 分鐘以上", "Focus at the same time for 20+ minutes"), 10, Txt("每天一次，兩人都有獎勵", "Once a day, both get a reward")),
    COFOCUS(Txt("同一天都專注 25 分鐘以上", "Both focus 25+ minutes on the same day"), 6, Txt("每天一次", "Once a day")),
    GIFT(Txt("送對方免費禮物", "Send them a free gift"), 10, Txt("每天全部好友合計 1 份", "One a day across all friends")),
    HELP(Txt("幫摯友蓋建築", "Build on a best friend’s island"), 4, Txt("每蓋一棟", "Per building")),
    BOARD(Txt("在對方的留言板留言", "Write on their message board"), 3, Txt("每天一次", "Once a day")),
    VISIT(Txt("參觀對方的島", "Visit their island"), 2, Txt("每天一次", "Once a day")),
    ;

    val label: String get() = labelText.toString()
    val note: String get() = noteText.toString()
}

/** What reaching a level gives each of the two friends. */
data class BondReward(
    val coins: Int = 0,
    val diamonds: Int = 0,
    val building: BuildingType? = null,
    /** 0.80.20: items too (開拓旗 go to the player, the rest into the bag). */
    val items: List<Pair<ShopItem, Int>> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        if (coins > 0) add(tr("金幣 ×$coins", "Coins ×$coins"))
        if (diamonds > 0) add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
        items.forEach { (item, n) -> add(tr("${item.label} ×$n", "${item.label} ×$n")) }
        building?.let { add(tr("專屬建築「${it.label}」", "the exclusive “${it.label}”")) }
    }
}

/**
 * 友誼加成 (0.80.20): lasting bonuses from the player's closest friendship (the highest level
 * among their friends). Both friends share a level, so both get it; unfriending takes it away.
 */
data class BondBuff(val coinPercent: Int = 0, val xpPercent: Int = 0, val extraCasts: Int = 0) {
    val none: Boolean get() = coinPercent == 0 && xpPercent == 0 && extraCasts == 0

    fun lines(): List<String> = buildList {
        if (coinPercent > 0) add(tr("專注金幣 +$coinPercent%", "Focus coins +$coinPercent%"))
        if (xpPercent > 0) add(tr("專注經驗 +$xpPercent%", "Focus XP +$xpPercent%"))
        if (extraCasts > 0) add(tr("每天釣魚 +$extraCasts 次", "+$extraCasts fishing casts a day"))
    }
}

object BondRules {
    /** 友誼值 a pair can get in one day (the server caps the same). */
    const val DAILY_CAP = 30

    /** 友誼值 needed for Lv1..Lv10. */
    val THRESHOLDS = listOf(0, 20, 60, 120, 200, 300, 420, 560, 720, 900)
    val MAX_LEVEL: Int get() = THRESHOLDS.size

    private val TITLES = listOf(
        Txt("漂流相遇", "Castaways"),
        Txt("點頭之交", "Nodding terms"),
        Txt("熟面孔", "Familiar faces"),
        Txt("好鄰居", "Good neighbours"),
        Txt("老朋友", "Old friends"),
        Txt("好夥伴", "Partners"),
        Txt("知己", "Kindred spirits"),
        Txt("同舟共濟", "Same boat"),
        Txt("莫逆之交", "Inseparable"),
        Txt("一生摯友", "Friends for life"),
    )

    fun level(points: Int): Int = THRESHOLDS.indexOfLast { points >= it } + 1

    /** 友誼值 needed for [level], null past the top. */
    fun pointsFor(level: Int): Int? = THRESHOLDS.getOrNull(level - 1)

    fun title(level: Int): String = TITLES[(level - 1).coerceIn(0, TITLES.lastIndex)].toString()

    /** Buildings a day a 摯友 can place on the other's island: 3, 4 from Lv3, 5 from Lv6. */
    fun helpPerDay(level: Int): Int = BestFriendRules.HELP_PER_DAY + when {
        level >= 6 -> 2
        level >= 3 -> 1
        else -> 0
    }

    /** What reaching [level] gives (Lv2..Lv10; raised in 0.80.20). */
    fun reward(level: Int): BondReward = when (level) {
        2 -> BondReward(coins = 200, items = listOf(ShopItem.RICEBALL to 2))
        3 -> BondReward(coins = 400, items = listOf(ShopItem.POTION_SMALL to 2))
        4 -> BondReward(diamonds = 10, items = listOf(ShopItem.FOCUS_TEA to 1))
        5 -> BondReward(coins = 600, building = BuildingType.FRIEND_BENCH, items = listOf(ShopItem.COIN_MAGNET to 1))
        6 -> BondReward(diamonds = 20, items = listOf(ShopItem.XP_BOOK to 1))
        7 -> BondReward(coins = 1_000, items = listOf(ShopItem.FLAG to 3))
        8 -> BondReward(diamonds = 30, items = listOf(ShopItem.LUCKY_CLOVER to 1, ShopItem.CAKE to 2))
        9 -> BondReward(coins = 1_500, items = listOf(ShopItem.FLAG to 5))
        10 -> BondReward(diamonds = 50, building = BuildingType.FRIEND_TREE, items = listOf(ShopItem.COIN_BOOST to 3))
        else -> BondReward()
    }

    /** 友誼加成 at [level] (the player's highest friendship level); grows level by level. */
    fun buff(level: Int): BondBuff = when {
        level >= 10 -> BondBuff(coinPercent = 15, xpPercent = 15, extraCasts = 3)
        level >= 9 -> BondBuff(coinPercent = 12, xpPercent = 12, extraCasts = 2)
        level >= 8 -> BondBuff(coinPercent = 10, xpPercent = 10, extraCasts = 2)
        level >= 7 -> BondBuff(coinPercent = 8, xpPercent = 10, extraCasts = 1)
        level >= 6 -> BondBuff(coinPercent = 8, xpPercent = 5, extraCasts = 1)
        level >= 5 -> BondBuff(coinPercent = 5, xpPercent = 5, extraCasts = 1)
        level >= 4 -> BondBuff(coinPercent = 5, xpPercent = 5)
        level >= 3 -> BondBuff(coinPercent = 5)
        level >= 2 -> BondBuff(coinPercent = 3)
        else -> BondBuff()
    }

    /** What else [level] unlocks, beyond its gift (null when nothing). */
    fun perk(level: Int): String? = listOfNotNull(
        when (level) {
            3 -> tr("摯友每天可以幫對方蓋 4 棟（原本 3 棟）", "Best friends can build 4 a day on each other’s island (from 3)")
            6 -> tr("摯友每天可以幫對方蓋 5 棟", "Best friends can build 5 a day on each other’s island")
            else -> null
        },
        buff(level).takeIf { it != buff(level - 1) }?.let { tr("友誼加成：", "Friendship bonus: ") + it.lines().joinToString(tr("、", ", ")) },
    ).joinToString(tr("；", "; ")).ifEmpty { null }

    /** The buildings only friendship gives. */
    val BUILDINGS: Set<BuildingType> get() = (2..10).mapNotNull { reward(it).building }.toSet()

    /** The level whose gift is [type], or null. */
    fun levelOf(type: BuildingType): Int? = (2..10).firstOrNull { reward(it).building == type }

    /** The ledger key for [level]'s gift from [friendId] (paid once on this island). */
    fun key(friendId: String, level: Int) = "bond:$friendId:$level"
}
