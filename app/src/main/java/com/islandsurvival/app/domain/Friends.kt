package com.islandsurvival.app.domain

/**
 * Friends (0.47.0): add by username, visit each other's islands (as of the last cloud save),
 * send gifts and invite a friend to build on your island. The server side is
 * docs/supabase/friends.sql; everything here is plain data and rules.
 */
data class Friend(
    val userId: String,
    val username: String?,
    val name: String,
    val islandName: String?,
    val level: Int,
    /** "pending" or "accepted". */
    val status: String,
    /** A request they sent you, waiting for your answer. */
    val incoming: Boolean,
    /** They invited you to build on their island. */
    val iCanBuild: Boolean,
    /** You invited them to build on yours. */
    val theyCanBuild: Boolean,
    /** When their island was last saved to the cloud (null: never). */
    val saveUpdatedAt: String?,
) {
    val accepted: Boolean get() = status == "accepted"
}

/** A friend's island as shown on a visit: land and buildings, nothing else. */
data class VisitedIsland(
    val name: String,
    val islandName: String?,
    val level: Int,
    val tiles: List<WorldTile>,
    val buildings: List<PlacedBuilding>,
    val canBuild: Boolean,
)

/** What a friend can be sent. Free kinds: one a day in all; paid kinds: any number. */
enum class GiftKind(val wire: String, private val labelText: Txt, val paid: Boolean = false) {
    COINS("coins", Txt("金幣", "Coins")),
    DIAMONDS("diamonds", Txt("鑽石", "Diamonds")),
    PACK("pack", Txt("隨機禮包", "Random pack")),
    MEMBERSHIP("membership", Txt("島主月卡", "Island Owner pass"), true),
    PASS("pass", Txt("豪華通行證", "Deluxe pass"), true),
    /** 1.0.0: a diamond or coin top-up (儲值) bought for the friend; [FriendGift.packId] says which. */
    PAID_PACK("paid_pack", Txt("儲值禮物", "Top-up gift"), true),
    /** 1.0.0: a 副本 from the sender's bag ([FriendGift.raid]). */
    RAID("raid", Txt("副本", "Raid")),
    ;

    val label: String get() = labelText.toString()


    companion object {
        /** The server's kind; the old one-item gift ("item") reads as a pack. */
        fun fromWire(s: String): GiftKind? = if (s == "item") PACK else entries.firstOrNull { it.wire == s }
    }
}

/**
 * A gift, sent or waiting for the player. [amount] counts coins or diamonds; [items] is what a
 * pack holds. Gifts being sent have no [id] yet.
 */
data class FriendGift(
    val id: Long,
    val from: String,
    val kind: GiftKind,
    val amount: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    /** [GiftKind.PAID_PACK]: the top-up's id ([DiamondShop] or [CoinShop]). */
    val packId: String? = null,
    /** [GiftKind.RAID]: which one. */
    val raid: RaidKind? = null,
) {
    fun lines(): List<String> = when (kind) {
        GiftKind.COINS -> listOf(tr("金幣 ×$amount", "Coins ×$amount"))
        GiftKind.DIAMONDS -> listOf(tr("鑽石 ×$amount", "Diamonds ×$amount"))
        GiftKind.PACK -> items.map { (item, n) -> "${item.label} ×$n" }
        GiftKind.MEMBERSHIP -> listOf(tr("島主月卡 30 天", "Island Owner pass, 30 days"))
        GiftKind.PASS -> listOf(tr("豪華通行證", "Deluxe pass"))
        GiftKind.PAID_PACK -> listOfNotNull(packId?.let { TopUpGift.label(it) })
        GiftKind.RAID -> listOfNotNull(raid?.let { tr("副本「${it.label}」", "Raid: ${it.label}") })
    }
}

/** A building a friend placed on the player's island. */
data class Contribution(val id: Long, val from: String, val type: BuildingType, val x: Int, val y: Int)

/** What can be given, and how much at a time (the server checks the same limits). */
object GiftRules {
    const val MAX_COINS = 1_000
    const val MAX_DIAMONDS = 100
    /** A random pack holds this many things from the sender's bag. */
    const val PACK_SIZE = 5
    /** Free gifts (coins, diamonds, a pack) a day, to all friends together. Paid ones don't count. */
    const val FREE_PER_DAY = 1
    val COIN_STEPS = listOf(50, 100, 300, 500, 1_000)
    val DIAMOND_STEPS = listOf(5, 10, 30, 50, 100)

    /** Items a pack can hold: anything kept in the bag. */
    val ITEMS: List<ShopItem> get() = ShopItem.entries.filter { it.stored }

    /** How many things in [bag] a pack can draw from. */
    fun packable(bag: Map<ShopItem, Int>): Int = ITEMS.sumOf { (bag[it] ?: 0).coerceAtLeast(0) }

    /**
     * [PACK_SIZE] things drawn at random from [bag], each one in it equally likely (so plenty of
     * one item makes it likelier), grouped by item. Null when the bag holds fewer.
     */
    fun drawPack(bag: Map<ShopItem, Int>, random: kotlin.random.Random = kotlin.random.Random.Default): List<Pair<ShopItem, Int>>? {
        val left = ITEMS.associateWith { (bag[it] ?: 0).coerceAtLeast(0) }.filterValues { it > 0 }.toMutableMap()
        if (left.values.sum() < PACK_SIZE) return null
        val picked = mutableMapOf<ShopItem, Int>()
        repeat(PACK_SIZE) {
            var r = random.nextInt(left.values.sum())
            var item = left.keys.first()
            for ((k, n) in left) {
                if (r < n) { item = k; break }
                r -= n
            }
            left[item] = left.getValue(item) - 1
            if (left.getValue(item) == 0) left.remove(item)
            picked[item] = (picked[item] ?: 0) + 1
        }
        return ITEMS.mapNotNull { item -> picked[item]?.let { item to it } }
    }
}

/** Server error codes, worded for the player. */
object FriendErrors {
    fun message(code: String): String = ModerationErrors.message(code) ?: StudyRooms.error(code) ?: Teams.error(code) ?: when {
        code.contains("user_not_found") -> tr("找不到這個帳號", "No account with that ID")
        code.contains("cannot_add_self") -> tr("不能加自己為好友", "You can’t add yourself")
        code.contains("too_many_friends") -> tr("好友數已達上限", "You’ve reached the friend limit")
        code.contains("not_friends") -> tr("你們還不是好友", "You aren’t friends yet")
        code.contains("build_not_allowed") -> tr("要先經過島主同意才能幫忙蓋", "The owner has to agree before you can help build")
        code.contains("not_best_friends") -> tr("伺服器還沒更新：請管理員執行 friends_visit.sql 和 build_requests.sql", "The server needs updating (friends_visit.sql, build_requests.sql)")
        code.contains("no_cloud_save") -> tr("對方還沒有把島嶼備份到雲端", "They haven’t backed up their island to the cloud yet")
        // The server hasn't got leaderboard_land.sql yet.
        code.contains("bad_kind") -> tr("這個排行榜還沒開放，稍後再試", "This leaderboard isn’t open yet. Try again later")
        code.contains("gift_limit") -> tr("今天的免費禮物送過了，明天再來", "Today’s free gift is sent. Come back tomorrow")
        code.contains("purchase_unverified") -> tr("付款還沒確認完成，稍後會自動再送", "The payment isn’t confirmed yet; it will be sent again automatically")
        code.contains("gift_sent") -> tr("這份禮物已經送出了", "This gift has already been sent")
        // The server before gift_no_minimum.sql still had a minimum.
        code.contains("gift_too_new") -> tr("伺服器還沒更新：請管理員執行 gift_no_minimum.sql", "The server needs updating (gift_no_minimum.sql)")
        code.contains("gift_blocked") -> tr("這個帳號暫時不能送免費禮物", "This account can’t send free gifts for now")
        code.contains("bad_amount") -> tr("數量超過上限", "Over the limit")
        code.contains("not_invited") -> tr("對方還沒有邀請你一起建造", "They haven’t invited you to build yet")
        code.contains("too_many_waiting") -> tr("對方的島上有太多還沒處理的建築，晚點再試", "Their island has too many buildings waiting. Try later")
        code.contains("bond_level_low") -> tr("友誼等級還不夠", "Your friendship level isn’t there yet")
        code.contains("not_signed_in") -> tr("請先登入", "Please sign in first")
        code.contains("not_configured") -> tr("雲端功能尚未設定", "Cloud features aren’t set up")
        // The functions aren't on the server yet: friends.sql has not been run.
        code.contains("PGRST202") || code.contains("Could not find the function") || code.contains("http_404") ->
            tr("好友功能尚未啟用（伺服器還沒更新）", "Friends aren’t available yet (the server needs updating)")
        code.startsWith("network") -> tr("連不上伺服器，請檢查網路", "Can’t reach the server. Check your connection")
        else -> tr("好友功能出了點問題（$code）", "Something went wrong with friends ($code)")
    }
}

/**
 * 儲值禮物 (1.0.0): any diamond or coin top-up can be bought for a friend, at the same price and
 * with the same Google Play product as buying it for yourself. The friend gets everything the
 * pack holds, bonus included; the amount comes from the pack id, never from the sender.
 */
object TopUpGift {
    fun diamonds(id: String): DiamondPack? = DiamondShop.PACKS.firstOrNull { it.id == id }
    fun coins(id: String): CoinPack? = CoinShop.PACKS.firstOrNull { it.id == id }
    fun known(id: String): Boolean = diamonds(id) != null || coins(id) != null

    fun label(id: String): String? =
        diamonds(id)?.let { tr("鑽石 ×${it.total}", "Diamonds ×${it.total}") }
            ?: coins(id)?.let { tr("金幣 ×${"%,d".format(it.total)}", "Coins ×${"%,d".format(it.total)}") }
}
