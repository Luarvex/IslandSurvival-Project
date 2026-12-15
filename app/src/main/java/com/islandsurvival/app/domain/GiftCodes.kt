package com.islandsurvival.app.domain

/** What a 禮包碼 gives (docs/supabase/gift_codes.sql). Unknown items and buildings are left out. */
data class CodeReward(
    val code: String,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    val buildings: List<Pair<BuildingType, Int>> = emptyList(),
    /** The coins the player has now, times this (1.5 → half as many again). 1 = none. */
    val coinMultiplier: Double = 1.0,
    /** Hours of [BuffType.SHOP_SALE] (half price in the shop). 0 = none. */
    val shopSaleHours: Int = 0,
    /** 副本 into the bag (1.0.0). */
    val raids: List<Pair<RaidKind, Int>> = emptyList(),
    /** 島主月卡 days (1.0.0 後台贈送): added after the current membership. 0 = none. */
    val memberDays: Int = 0,
    /** 豪華通行證 months (1.0.0): this month's, or the next months without 豪華版. 0 = none. */
    val passes: Int = 0,
) {
    fun lines(): List<String> = buildList {
        if (coinMultiplier > 1.0) add(tr("現有金幣 ×${GiftCodeRules.formatMultiplier(coinMultiplier)}", "Current coins ×${GiftCodeRules.formatMultiplier(coinMultiplier)}"))
        if (shopSaleHours > 0) add(tr("商店半價 $shopSaleHours 小時", "Shop half price for $shopSaleHours hours"))
        if (coins > 0) add(tr("金幣 ×$coins", "Coins ×$coins"))
        if (diamonds > 0) add(tr("鑽石 ×$diamonds", "Diamonds ×$diamonds"))
        if (flags > 0) add(tr("開拓旗 ×$flags", "Flags ×$flags"))
        items.forEach { (item, n) -> add("${item.label} ×$n") }
        buildings.forEach { (type, n) -> add("${type.label} ×$n") }
        raids.forEach { (k, n) -> add(tr("副本「${k.label}」×$n", "Raid: ${k.label} ×$n")) }
        if (memberDays > 0) add(tr("島主月卡 $memberDays 天", "Island Owner pass, $memberDays days"))
        if (passes > 0) add(tr("豪華通行證 ×$passes", "Deluxe pass ×$passes"))
    }

    val isEmpty: Boolean get() = lines().isEmpty()
}

object GiftCodeRules {
    const val MAX_MULTIPLIER = 10.0
    const val MAX_SALE_HOURS = 24 * 30
    const val MAX_MEMBER_DAYS = 365
    const val MAX_PASSES = 12

    /** Coins added by [CodeReward.coinMultiplier] to [coins] the player has now. */
    fun multiplierBonus(coins: Int, multiplier: Double): Int =
        Math.round(coins.coerceAtLeast(0) * (multiplier.coerceIn(1.0, MAX_MULTIPLIER) - 1.0)).toInt()

    /** 1.5 → "1.5", 2.0 → "2". */
    fun formatMultiplier(m: Double): String = if (m == Math.floor(m)) m.toLong().toString() else m.toString()

    /** Letters, digits, - and _, 4–32 long (case doesn't matter). */
    fun clean(raw: String): String? = raw.trim().uppercase().takeIf { Regex("^[A-Z0-9_-]{4,32}$").matches(it) }

    fun message(code: String?): String? {
        val e = code.orEmpty()
        return when {
            "code_not_found" in e -> tr("沒有這個禮包碼", "That gift code doesn’t exist")
            "code_expired" in e -> tr("這個禮包碼不在使用期間", "That gift code isn’t active right now")
            "code_used_up" in e -> tr("這個禮包碼已經被領完了", "That gift code has run out")
            "code_already_used" in e -> tr("你已經用過這個禮包碼了", "You’ve already used this gift code")
            "code_too_many_tries" in e -> tr("輸入錯太多次了，一小時後再試", "Too many wrong tries. Try again in an hour")
            else -> null
        }
    }
}
