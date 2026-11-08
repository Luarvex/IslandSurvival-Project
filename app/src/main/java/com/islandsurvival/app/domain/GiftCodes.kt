package com.islandsurvival.app.domain

/** What a 禮包碼 gives (docs/supabase/gift_codes.sql). Unknown items and buildings are left out. */
data class CodeReward(
    val code: String,
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val items: List<Pair<ShopItem, Int>> = emptyList(),
    val buildings: List<Pair<BuildingType, Int>> = emptyList(),
) {
    fun lines(): List<String> = buildList {
        if (coins > 0) add("金幣 ×$coins")
        if (diamonds > 0) add("鑽石 ×$diamonds")
        if (flags > 0) add("開拓旗 ×$flags")
        items.forEach { (item, n) -> add("${item.label} ×$n") }
        buildings.forEach { (type, n) -> add("${type.label} ×$n") }
    }

    val isEmpty: Boolean get() = lines().isEmpty()
}

object GiftCodeRules {
    /** Letters, digits, - and _, 4–32 long (case doesn't matter). */
    fun clean(raw: String): String? = raw.trim().uppercase().takeIf { Regex("^[A-Z0-9_-]{4,32}$").matches(it) }

    fun message(code: String?): String? {
        val e = code.orEmpty()
        return when {
            "code_not_found" in e -> "沒有這個禮包碼"
            "code_expired" in e -> "這個禮包碼不在使用期間"
            "code_used_up" in e -> "這個禮包碼已經被領完了"
            "code_already_used" in e -> "你已經用過這個禮包碼了"
            "code_too_many_tries" in e -> "輸入錯太多次了，一小時後再試"
            else -> null
        }
    }
}
