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
enum class GiftKind(val wire: String, val label: String, val paid: Boolean) {
    COINS("coins", "金幣", false),
    DIAMONDS("diamonds", "鑽石", false),
    PACK("pack", "隨機禮包", false),
    MEMBERSHIP("membership", "島主月卡", true),
    PASS("pass", "豪華通行證", true),
    ;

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
) {
    fun lines(): List<String> = when (kind) {
        GiftKind.COINS -> listOf("金幣 ×$amount")
        GiftKind.DIAMONDS -> listOf("鑽石 ×$amount")
        GiftKind.PACK -> items.map { (item, n) -> "${item.label} ×$n" }
        GiftKind.MEMBERSHIP -> listOf("島主月卡 30 天")
        GiftKind.PASS -> listOf("豪華通行證")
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
    /** Free gifts only from accounts this many days old with an island of [FREE_MIN_LEVEL]+ (the server checks). */
    const val FREE_MIN_DAYS = 3
    const val FREE_MIN_LEVEL = 5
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
    fun message(code: String): String = when {
        code.contains("user_not_found") -> "找不到這個帳號"
        code.contains("cannot_add_self") -> "不能加自己為好友"
        code.contains("too_many_friends") -> "好友數已達上限"
        code.contains("not_friends") -> "你們還不是好友"
        code.contains("no_cloud_save") -> "對方還沒有把島嶼備份到雲端"
        code.contains("gift_limit") -> "今天的免費禮物送過了，明天再來"
        code.contains("gift_sent") -> "這份禮物已經送出了"
        code.contains("purchase_unverified") -> "付款還沒確認完成，稍後會自動再送"
        code.contains("gift_too_new") -> "註冊滿 ${GiftRules.FREE_MIN_DAYS} 天、島嶼 Lv${GiftRules.FREE_MIN_LEVEL} 以上才能送免費禮物"
        code.contains("gift_blocked") -> "這個帳號暫時不能送免費禮物"
        code.contains("bad_amount") -> "數量超過上限"
        code.contains("not_invited") -> "對方還沒有邀請你一起建造"
        code.contains("too_many_waiting") -> "對方的島上有太多還沒處理的建築，晚點再試"
        code.contains("not_signed_in") -> "請先登入"
        code.contains("not_configured") -> "雲端功能尚未設定"
        // The functions aren't on the server yet: friends.sql has not been run.
        code.contains("PGRST202") || code.contains("Could not find the function") || code.contains("http_404") ->
            "好友功能尚未啟用（伺服器還沒更新）"
        code.startsWith("network") -> "連不上伺服器，請檢查網路"
        else -> "好友功能出了點問題（$code）"
    }
}
