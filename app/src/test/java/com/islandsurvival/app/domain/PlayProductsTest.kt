package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlayProductsTest {
    @Test
    fun `discounted products have their own ids`() {
        assertEquals("diamonds_330", PlayProducts.id("diamonds_330", 100))
        assertEquals("diamonds_330_off75", PlayProducts.id("diamonds_330", 75))
        assertEquals("diamonds_330" to 75, PlayProducts.parse("diamonds_330_off75"))
        assertEquals("island_membership" to 100, PlayProducts.parse("island_membership"))
        // Every product can be told apart and Play accepts the ids (a–z, 0–9, _ and ., ≤ 40).
        val all = PlayProducts.all()
        assertEquals(all.size, all.map { it.first }.distinct().size)
        all.forEach { (id, price) ->
            assertTrue(id, Regex("^[a-z0-9][a-z0-9_.]{0,39}$").matches(id))
            assertTrue("$id costs NT$$price, below the NT$${PlayProducts.MIN_PRICE_TWD} minimum", price >= PlayProducts.MIN_PRICE_TWD)
        }
        // The subscription has no discounted copies (its first-month offer lives inside it).
        assertEquals((PlayProducts.catalog.size - PlayProducts.SUBSCRIPTIONS.size) * 3 + PlayProducts.SUBSCRIPTIONS.size, all.size)
        assertTrue(PlayProducts.all().none { it.first.startsWith(PlayProducts.MEMBERSHIP + "_off") })
        assertEquals(188, PlayProducts.welcomePrice(Subscription.PRICE_TWD))
        assertTrue(PlayProducts.isSubscription(PlayProducts.MEMBERSHIP) && !PlayProducts.isSubscription(PlayProducts.GIFT_MEMBERSHIP))
    }

    /**
     * The server checks purchases against the same price list (docs/supabase/functions/
     * verify-purchase/catalog.json). Run with PLAY_CATALOG_OUT=1 to write it again.
     */
    @Test
    fun `the server's price list matches the app's`() {
        val file = File("../docs/supabase/functions/verify-purchase/catalog.json")
        val json = buildString {
            appendLine("{")
            appendLine(PlayProducts.catalog.entries.joinToString(",\n") { (id, price) -> "  \"$id\": $price" })
            appendLine("}")
        }
        if (System.getenv("PLAY_CATALOG_OUT") != null) {
            file.writeText(json)
            File("../docs/play/products.md").writeText(productsTable())
        }
        assertEquals("docs/supabase/functions/verify-purchase/catalog.json is out of date (PLAY_CATALOG_OUT=1)", json, file.readText())
    }

    private fun productsTable(): String = buildString {
        appendLine("# Google Play 商品清單")
        appendLine()
        appendLine("由 `PlayProductsTest` 自動產生（`PLAY_CATALOG_OUT=1`）。")
        appendLine()
        appendLine("## 訂閱（Play Console → 營利 → 產品 → **訂閱**）")
        appendLine()
        appendLine("| 訂閱 ID | 基本方案 ID | 價格 | 優惠 |")
        appendLine("| --- | --- | --- | --- |")
        PlayProducts.SUBSCRIPTIONS.forEach { id ->
            val price = PlayProducts.catalog.getValue(id)
            val name = if (id == PlayProducts.MEMBERSHIP) "島主月卡" else "群島月卡"
            val offer = if (id == PlayProducts.MEMBERSHIP) "`${PlayProducts.WELCOME_OFFER}`：新訂閱者第一個月 NT$${PlayProducts.welcomePrice(price)}（資格：從未訂閱過）" else "不用建優惠"
            appendLine("| `$id`（$name） | `${PlayProducts.BASE_PLAN}`（每月自動續訂） | NT$$price / 月 | $offer |")
        }
        appendLine()
        appendLine("詳細設定步驟見 [billing.md](billing.md) 的「島主月卡訂閱」和「群島月卡訂閱」。")
        appendLine()
        appendLine("## 應用程式內產品（Play Console → 營利 → 產品 → **應用程式內產品**）")
        appendLine()
        appendLine("全部都是「一次性、消耗型」商品。價格要和下表**完全一樣**（新台幣）；`_off75`、`_off80` 是首購 75 折、第二次 8 折或島主月卡儲值 8 折用的同一商品。")
        appendLine()
        appendLine("| 商品 ID | 價格（NT$） |")
        appendLine("| --- | --- |")
        PlayProducts.oneTime().forEach { (id, price) -> appendLine("| `$id` | $price |") }
    }
}
