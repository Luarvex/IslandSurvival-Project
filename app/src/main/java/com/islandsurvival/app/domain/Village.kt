package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Stalls (攤位, 競賽版): each stall on the island has its own progress bar, filled by completed
 * focus minutes. A full bar is one round of business (a short mini-game, [StallGame]) that
 * pays the stall's coins; the bar then starts over. A full bar waits for the player and holds
 * no more than one round.
 *
 * Stalls unlocked later take longer to fill but pay more, per round and per minute. How many
 * stalls do business at once grows with the island ([slots]); the others rest.
 */
object StallRules {
    /** The first stall (帳篷, Lv4) fills in 30 focused minutes. */
    const val BASE_MINUTES = 30
    const val FIRST_UNLOCK = 4
    /** One more stall in business for every this many tiles of land; at most [MAX_SLOTS]. */
    const val TILES_PER_SLOT = 12
    const val MAX_SLOTS = 12

    /** How hard a stall is, 0 (the first) to 1 (the last, unlocked at Lv98). */
    fun difficulty(type: BuildingType): Float = ((type.unlockLevel - FIRST_UNLOCK) / 94f).coerceIn(0f, 1f)

    /** Focused minutes to fill [type]'s bar: 30 for the first stall, up to 145 (rounded to 5). */
    fun minutesToFill(type: BuildingType): Int {
        val raw = BASE_MINUTES + (type.unlockLevel - FIRST_UNLOCK).coerceAtLeast(0) * 1.5
        return (Math.round(raw / 5.0) * 5).toInt()
    }

    /** Coins a full bar pays before the mini-game bonus: the minutes times a rate that grows with the stall. */
    fun reward(type: BuildingType): Int {
        val perMinute = 1.0 + (type.unlockLevel - FIRST_UNLOCK).coerceAtLeast(0) * 0.03
        return Math.round(minutesToFill(type) * perMinute).toInt()
    }

    /** Stalls in business at once for [land] tiles: 25 tiles (the first island) → 2, 144+ → 12. */
    fun slots(land: Int): Int = (land / TILES_PER_SLOT).coerceIn(1, MAX_SLOTS)

    /** Tiles needed for one more stall in business. */
    fun landForNextSlot(land: Int): Int? =
        if (slots(land) >= MAX_SLOTS) null else (slots(land) + 1) * TILES_PER_SLOT - land

    /** Progress: [minutes] focused since the bar last started, capped at a full bar. */
    fun progress(type: BuildingType, minutes: Int): Float = (minutes.toFloat() / minutesToFill(type)).coerceIn(0f, 1f)

    fun ready(type: BuildingType, minutes: Int): Boolean = minutes >= minutesToFill(type)

    /** Ledger key of one round of business at stall [id] (its time is the bar's new start). */
    fun key(id: Long, nowMs: Long) = "stall:$id:$nowMs"
}

/** How well one dish came out in [StallGame]. */
enum class ServeGrade(val label: String, val bonusPercent: Int) {
    PERFECT("完美", 15),
    GOOD("不錯", 8),
    OK("還可以", 0),
}

/**
 * The round of business when a bar is full: [ROUNDS] customers order something from the stall's
 * menu; a marker sweeps back and forth over a bar and the player taps 出餐 while it is in the
 * "just right" zone. The coins are always paid; good timing adds a tip (up to +45%). Harder
 * stalls (unlocked later) have a faster marker and a narrower zone.
 */
object StallGame {
    const val ROUNDS = 3
    val MAX_BONUS: Int get() = ServeGrade.PERFECT.bonusPercent * ROUNDS

    /** Half the width of the "just right" zone (the bar is 0..1): narrower for harder stalls and later rounds. */
    fun zoneHalf(type: BuildingType, round: Int): Float =
        (0.16f - 0.06f * StallRules.difficulty(type) - 0.01f * round).coerceAtLeast(0.06f)

    /** Sweeps (one way across the bar) per second: faster for harder stalls and later rounds. */
    fun speed(type: BuildingType, round: Int): Float = 0.7f + 0.6f * StallRules.difficulty(type) + 0.15f * round

    /** Where the marker is at [ms] into the round: back and forth between 0 and 1. */
    fun marker(ms: Long, sweepsPerSecond: Float): Float {
        val t = (ms / 1000f * sweepsPerSecond) % 2f
        return if (t <= 1f) t else 2f - t
    }

    /** How a tap at [marker] went, for a zone centred on [center]. */
    fun grade(marker: Float, center: Float, half: Float): ServeGrade {
        val off = kotlin.math.abs(marker - center)
        return when {
            off <= half * 0.35f -> ServeGrade.PERFECT
            off <= half -> ServeGrade.GOOD
            else -> ServeGrade.OK
        }
    }

    fun bonusPercent(grades: List<ServeGrade>): Int = grades.take(ROUNDS).sumOf { it.bonusPercent }.coerceIn(0, MAX_BONUS)

    fun total(base: Int, bonusPercent: Int): Int = base + base * bonusPercent.coerceIn(0, MAX_BONUS) / 100

    /** What a stall sells, by its kind. */
    fun menu(stall: BuildingType): List<String> {
        MENUS[stall]?.let { return it }
        val n = stall.name
        return when {
            "SEAFOOD" in n -> listOf("烤魷魚", "鮮蝦串", "海鮮粥")
            "HONEY" in n -> listOf("蜂蜜檸檬", "蜂蜜蛋糕", "蜂蜜鬆餅")
            "COCOA" in n -> listOf("熱可可", "棉花糖可可", "可可餅乾")
            "ICE_CREAM" in n -> listOf("香草冰淇淋", "芒果雪酪", "巧克力甜筒")
            "CHESTNUT" in n -> listOf("糖炒栗子", "栗子蛋糕", "烤栗子")
            "HOTPOT" in n -> listOf("小火鍋", "關東煮", "熱湯圓")
            "DESERT" in n -> listOf("椰棗茶", "仙人掌果汁", "烤餅")
            "TENT" in n -> listOf("椰子水", "烤棉花糖", "熱茶")
            "CART" in n -> listOf("烤香腸", "爆米花", "雞蛋糕")
            else -> listOf("飯糰", "烤玉米", "鮮榨果汁")
        }
    }

    private val MENUS: Map<BuildingType, List<String>> = mapOf(
        BuildingType.WINTER_COCOA_STALL to listOf("熱巧克力", "薑餅人", "肉桂捲"),
        BuildingType.LEMONADE_STAND to listOf("檸檬水", "蜂蜜檸檬汁", "檸檬塔"),
        BuildingType.NOODLE_STALL to listOf("豚骨拉麵", "味噌拉麵", "煎餃"),
        BuildingType.TAKOYAKI_STALL to listOf("章魚燒", "大阪燒", "炒麵麵包"),
        BuildingType.BOBA_STALL to listOf("珍珠奶茶", "黑糖鮮奶", "芋圓冰"),
        BuildingType.FLOWER_STALL to listOf("玫瑰花束", "向日葵", "滿天星"),
        BuildingType.BBQ_STALL to listOf("烤肉串", "烤玉米", "烤香菇"),
        BuildingType.TEA_HOUSE_STALL to listOf("抹茶", "烏龍茶", "糰子"),
        BuildingType.SPICE_BAZAAR to listOf("咖哩飯", "香料奶茶", "烤餅"),
        BuildingType.CANDY_FLOSS_CART to listOf("粉紅棉花糖", "彩虹棉花糖", "焦糖蘋果"),
        BuildingType.PASTRY_STALL to listOf("草莓蛋糕", "可頌", "馬卡龍"),
        BuildingType.STARGAZE_CAFE to listOf("星空拿鐵", "流星鬆餅", "銀河氣泡飲"),
        BuildingType.GOLDEN_FEAST_STALL to listOf("黃金烤雞", "龍蝦湯", "皇家布丁"),
    )

    /** What each grade gets from the customer. */
    fun reaction(grade: ServeGrade): String = when (grade) {
        ServeGrade.PERFECT -> "「剛剛好！太好吃了，這是小費！」"
        ServeGrade.GOOD -> "「好吃！多給你一點。」"
        ServeGrade.OK -> "「謝謝，下次再來。」"
    }
}

/** Someone who moves to the island once there are enough houses. [art] is a 12×12 portrait. */
enum class Islander(val label: String, val role: String, val houses: Int, val coins: Int, val flags: Int, val art: List<String>) {
    FISHER(
        "阿海", "漁夫", 1, 30, 0,
        listOf(
            "...BBBBBB...", "..BBBBBBBB..", ".bbbbbbbbbb.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "..oWWooWWo..", "...WWWWWW...",
            "....WWWW....", "..BBBBBBBB..", ".BBbBBBBbBB.", ".BBBBBBBBBB.",
        ),
    ),
    BAKER(
        "小麥", "麵包師", 2, 35, 0,
        listOf(
            "..VVV..VVV..", ".VVVVVVVVVV.", ".VVVVVVVVVV.", "..vvvvvvvv..",
            "..oooooooo..", "..okoooook..", "..roooooor..", "...oorroo...",
            "....oooo....", "..VVVVVVVV..", ".VVVeVVeVVV.", ".VVVVVVVVVV.",
        ),
    ),
    CARPENTER(
        "阿杉", "木匠", 4, 40, 1,
        listOf(
            "..GGGGGGGG..", ".GGgGGGGgGGG", ".DDDDDDDDDD.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "...oossoo...", "....oooo....",
            "..TTTTTTTT..", ".TTtTTTTtTT.", ".TTTTSSTTTT.", ".TTTTTTTTTT.",
        ),
    ),
    FLORIST(
        "小葵", "花農", 6, 45, 0,
        listOf(
            "..hhhhhhYY..", ".hhhhhhhYyY.", ".hhhhhhhhYh.", ".hoooooooohh",
            ".hokooookoh.", ".hoooooooohh", ".hrooRRoorh.", "..hoooooo...",
            "....oooo....", "..ZZZZZZZZ..", ".ZZzZPPZzZZ.", ".ZZZZZZZZZZ.",
        ),
    ),
    CAPTAIN(
        "老船長", "船長", 9, 55, 1,
        listOf(
            "...NNNNNN...", "..NNNAANNN..", ".kkkkkkkkkk.", "..oooooooo..",
            "..okooooko..", "..oooooooo..", ".VVoVVVVoVV.", ".VVVVVVVVVV.",
            "..VVVVVVVV..", "..NNNNNNNN..", ".NNANNNNANN.", ".NNNNNNNNNN.",
        ),
    ),
    PAINTER(
        "小彩", "畫家", 12, 60, 1,
        listOf(
            "....MMMM....", "..MMMMMMMm..", ".MMMMMMMMMM.", "..DDoooooD..",
            "..DkkooookD.", "..DooooooD..", "..DooRRooD..", "...oooooo...",
            "..RRRRRRRR..", ".qqRqqqqRqq.", ".qqqqCqqqqq.", ".qqqqqqqqqq.",
        ),
    ),
    ;

    companion object {
        /** Houses on the island (the hut counts) → who lives there. */
        fun livingWith(houses: Int): List<Islander> = entries.filter { houses >= it.houses }

        fun next(houses: Int): Islander? = entries.firstOrNull { houses < it.houses }

        /**
         * Each islander asks for one thing a day, never one of today's daily quests, and the
         * same for everyone on that date.
         */
        fun requestFor(who: Islander, date: LocalDate): QuestType {
            val taken = DailyQuests.forDate(date).toSet()
            val pool = QuestType.entries.filter { it !in taken }.ifEmpty { QuestType.entries }
            return pool[Random(date.toEpochDay() * 131 + who.ordinal * 7 + 3).nextInt(pool.size)]
        }

        fun key(who: Islander, date: LocalDate) = "islander:$date:${who.name}"
    }
}
