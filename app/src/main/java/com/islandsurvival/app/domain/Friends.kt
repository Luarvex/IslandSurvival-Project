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

/** A gift waiting for the player: coins or an item. */
data class FriendGift(val id: Long, val from: String, val coins: Int, val item: ShopItem?, val amount: Int)

/** A building a friend placed on the player's island. */
data class Contribution(val id: Long, val from: String, val type: BuildingType, val x: Int, val y: Int)

/** What can be given, and how much at a time (the server checks the same limits). */
object GiftRules {
    const val MAX_COINS = 1_000
    const val MAX_ITEMS = 10
    const val PER_DAY = 10
    val COIN_STEPS = listOf(50, 100, 300, 500, 1_000)

    /** Items worth giving: anything kept in the bag. */
    val ITEMS: List<ShopItem> get() = ShopItem.entries.filter { it.stored }
}

/** Server error codes, worded for the player. */
object FriendErrors {
    fun message(code: String): String = when {
        code.contains("user_not_found") -> "找不到這個帳號"
        code.contains("cannot_add_self") -> "不能加自己為好友"
        code.contains("too_many_friends") -> "好友數已達上限"
        code.contains("not_friends") -> "你們還不是好友"
        code.contains("no_cloud_save") -> "對方還沒有把島嶼備份到雲端"
        code.contains("gift_limit") -> "今天送禮的次數用完了，明天再來"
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
