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

    /** 1.0.0: each more stall of the same kind on the island adds this much to every one of them. */
    const val SAME_KIND_PERCENT = 20
    const val SAME_KIND_MAX_PERCENT = 100

    /** 同款加成: [sameKind] stalls of one kind on the island → +20% per extra one, up to +100% (6 of them). */
    fun sameKindPercent(sameKind: Int): Int = ((sameKind - 1).coerceAtLeast(0) * SAME_KIND_PERCENT).coerceAtMost(SAME_KIND_MAX_PERCENT)

    /** [type]'s round of business with [sameKind] stalls of its kind on the island. */
    fun reward(type: BuildingType, sameKind: Int): Int = reward(type) * (100 + sameKindPercent(sameKind)) / 100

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
enum class ServeGrade(private val labelText: Txt, val bonusPercent: Int) {
    PERFECT(Txt("完美", "Perfect"), 15),
    GOOD(Txt("不錯", "Good"), 8),
    OK(Txt("還可以", "Okay"), 0),
    ;

    val label: String get() = labelText.toString()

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
            "SEAFOOD" in n -> listOf(tr("烤魷魚", "Grilled squid"), tr("鮮蝦串", "Shrimp skewers"), tr("海鮮粥", "Seafood congee"))
            "HONEY" in n -> listOf(tr("蜂蜜檸檬", "Honey lemon"), tr("蜂蜜蛋糕", "Honey cake"), tr("蜂蜜鬆餅", "Honey pancakes"))
            "COCOA" in n -> listOf(tr("熱可可", "Hot cocoa"), tr("棉花糖可可", "Marshmallow cocoa"), tr("可可餅乾", "Cocoa cookies"))
            "ICE_CREAM" in n -> listOf(tr("香草冰淇淋", "Vanilla ice cream"), tr("芒果雪酪", "Mango sorbet"), tr("巧克力甜筒", "Chocolate cone"))
            "CHESTNUT" in n -> listOf(tr("糖炒栗子", "Sugared chestnuts"), tr("栗子蛋糕", "Chestnut cake"), tr("烤栗子", "Roast chestnuts"))
            "HOTPOT" in n -> listOf(tr("小火鍋", "Mini hotpot"), tr("關東煮", "Oden"), tr("熱湯圓", "Sweet rice balls"))
            "DESERT" in n -> listOf(tr("椰棗茶", "Date tea"), tr("仙人掌果汁", "Cactus juice"), tr("烤餅", "Flatbread"))
            "TENT" in n -> listOf(tr("椰子水", "Coconut water"), tr("烤棉花糖", "Toasted marshmallows"), tr("熱茶", "Hot tea"))
            "CART" in n -> listOf(tr("烤香腸", "Grilled sausage"), tr("爆米花", "Popcorn"), tr("雞蛋糕", "Egg waffles"))
            else -> listOf(tr("飯糰", "Rice ball"), tr("烤玉米", "Grilled corn"), tr("鮮榨果汁", "Fresh juice"))
        }
    }

    private val MENUS: Map<BuildingType, List<String>> get() = mapOf(
        BuildingType.WINTER_COCOA_STALL to listOf(tr("熱巧克力", "Hot chocolate"), tr("薑餅人", "Gingerbread man"), tr("肉桂捲", "Cinnamon roll")),
        BuildingType.LEMONADE_STAND to listOf(tr("檸檬水", "Lemonade"), tr("蜂蜜檸檬汁", "Honey lemonade"), tr("檸檬塔", "Lemon tart")),
        BuildingType.NOODLE_STALL to listOf(tr("豚骨拉麵", "Tonkotsu ramen"), tr("味噌拉麵", "Miso ramen"), tr("煎餃", "Pan-fried dumplings")),
        BuildingType.TAKOYAKI_STALL to listOf(tr("章魚燒", "Takoyaki"), tr("大阪燒", "Okonomiyaki"), tr("炒麵麵包", "Yakisoba bun")),
        BuildingType.BOBA_STALL to listOf(tr("珍珠奶茶", "Bubble tea"), tr("黑糖鮮奶", "Brown sugar milk"), tr("芋圓冰", "Taro ball ice")),
        BuildingType.FLOWER_STALL to listOf(tr("玫瑰花束", "Rose bouquet"), tr("向日葵", "Sunflowers"), tr("滿天星", "Baby’s breath")),
        BuildingType.BBQ_STALL to listOf(tr("烤肉串", "Meat skewers"), tr("烤玉米", "Grilled corn"), tr("烤香菇", "Grilled mushrooms")),
        BuildingType.TEA_HOUSE_STALL to listOf(tr("抹茶", "Matcha"), tr("烏龍茶", "Oolong tea"), tr("糰子", "Dango")),
        BuildingType.SPICE_BAZAAR to listOf(tr("咖哩飯", "Curry rice"), tr("香料奶茶", "Masala chai"), tr("烤餅", "Flatbread")),
        BuildingType.CANDY_FLOSS_CART to listOf(tr("粉紅棉花糖", "Pink candy floss"), tr("彩虹棉花糖", "Rainbow candy floss"), tr("焦糖蘋果", "Caramel apple")),
        BuildingType.PASTRY_STALL to listOf(tr("草莓蛋糕", "Strawberry cake"), tr("可頌", "Croissant"), tr("馬卡龍", "Macaron")),
        BuildingType.STARGAZE_CAFE to listOf(tr("星空拿鐵", "Starry latte"), tr("流星鬆餅", "Shooting-star pancakes"), tr("銀河氣泡飲", "Galaxy soda")),
        BuildingType.GOLDEN_FEAST_STALL to listOf(tr("黃金烤雞", "Golden roast chicken"), tr("龍蝦湯", "Lobster bisque"), tr("皇家布丁", "Royal pudding")),
    )

    /** What each grade gets from the customer. */
    fun reaction(grade: ServeGrade): String = when (grade) {
        ServeGrade.PERFECT -> tr("「剛剛好！太好吃了，這是小費！」", "“Just right! Delicious, here’s a tip!”")
        ServeGrade.GOOD -> tr("「好吃！多給你一點。」", "“Tasty! Have a little extra.”")
        ServeGrade.OK -> tr("「謝謝，下次再來。」", "“Thanks, see you again.”")
    }
}

/** Someone who moves to the island once there are enough houses. [art] is a 12×12 portrait. */
enum class Islander(private val labelText: Txt, private val roleText: Txt, val houses: Int, val coins: Int, val flags: Int, val art: List<String>) {
    FISHER(
        Txt("海翔", "Kai"), Txt("漁夫", "fisher"), 1, 30, 0,
        listOf(
            "...BBBBBB...", "..BBBBBBBB..", ".bbbbbbbbbb.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "..oWWooWWo..", "...WWWWWW...",
            "....WWWW....", "..BBBBBBBB..", ".BBbBBBBbBB.", ".BBBBBBBBBB.",
        ),
    ),
    BAKER(
        Txt("麥穗", "Maisie"), Txt("麵包師", "baker"), 2, 35, 0,
        listOf(
            "..VVV..VVV..", ".VVVVVVVVVV.", ".VVVVVVVVVV.", "..vvvvvvvv..",
            "..oooooooo..", "..okoooook..", "..roooooor..", "...oorroo...",
            "....oooo....", "..VVVVVVVV..", ".VVVeVVeVVV.", ".VVVVVVVVVV.",
        ),
    ),
    CARPENTER(
        Txt("森野", "Rowan"), Txt("木匠", "carpenter"), 4, 40, 1,
        listOf(
            "..GGGGGGGG..", ".GGgGGGGgGGG", ".DDDDDDDDDD.", "..oooooooo..",
            "..okkookko..", "..oooooooo..", "...oossoo...", "....oooo....",
            "..TTTTTTTT..", ".TTtTTTTtTT.", ".TTTTSSTTTT.", ".TTTTTTTTTT.",
        ),
    ),
    FLORIST(
        Txt("向晴", "Sunny"), Txt("花農", "florist"), 6, 45, 0,
        listOf(
            "..hhhhhhYY..", ".hhhhhhhYyY.", ".hhhhhhhhYh.", ".hoooooooohh",
            ".hokooookoh.", ".hoooooooohh", ".hrooRRoorh.", "..hoooooo...",
            "....oooo....", "..ZZZZZZZZ..", ".ZZzZPPZzZZ.", ".ZZZZZZZZZZ.",
        ),
    ),
    CAPTAIN(
        Txt("遠帆", "Captain Sail"), Txt("船長", "captain"), 9, 55, 1,
        listOf(
            "...NNNNNN...", "..NNNAANNN..", ".kkkkkkkkkk.", "..oooooooo..",
            "..okooooko..", "..oooooooo..", ".VVoVVVVoVV.", ".VVVVVVVVVV.",
            "..VVVVVVVV..", "..NNNNNNNN..", ".NNANNNNANN.", ".NNNNNNNNNN.",
        ),
    ),
    PAINTER(
        Txt("虹音", "Iris"), Txt("畫家", "painter"), 12, 60, 1,
        listOf(
            "....MMMM....", "..MMMMMMMm..", ".MMMMMMMMMM.", "..DDoooooD..",
            "..DkkooookD.", "..DooooooD..", "..DooRRooD..", "...oooooo...",
            "..RRRRRRRR..", ".qqRqqqqRqq.", ".qqqqCqqqqq.", ".qqqqqqqqqq.",
        ),
    ),
    ;

    val label: String get() = labelText.toString()
    val role: String get() = roleText.toString()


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
