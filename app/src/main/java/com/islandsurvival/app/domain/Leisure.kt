package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

// 競賽版 0.80.0: short things to do on the island between focus sessions — fishing, a daily
// island event, getting to know the islanders, and the guide 小燈. Each is a minute or less and
// capped per day; more casts come from focusing, so they never replace it.

// ---- Fishing --------------------------------------------------------------------------------

/** What can bite. [weight]: how often; [windowMs]: how long the bite lasts (shorter is harder). */
enum class Fish(private val labelText: Txt, val weight: Int, val windowMs: Long, val coins: Int, val diamonds: Int = 0) {
    // 0.81.3: the bites last longer (were 1.4 s down to 0.45 s), so a strike is about noticing.
    OLD_BOOT(Txt("舊靴子", "Old boot"), 8, 1_800, 2),
    SARDINE(Txt("沙丁魚", "Sardine"), 26, 1_650, 8),
    MACKEREL(Txt("鯖魚", "Mackerel"), 20, 1_550, 12),
    CLOWNFISH(Txt("小丑魚", "Clownfish"), 14, 1_450, 16),
    SQUID(Txt("魷魚", "Squid"), 12, 1_350, 20),
    PUFFER(Txt("河豚", "Pufferfish"), 9, 1_250, 28),
    TUNA(Txt("鮪魚", "Tuna"), 6, 1_150, 45),
    GOLDEN_BREAM(Txt("黃金鯛", "Golden bream"), 3, 1_050, 80),
    DIAMOND_CRAB(Txt("鑽石蟹", "Diamond crab"), 2, 950, 10, diamonds = 3),
    ;

    val label: String get() = labelText.toString()

    /** Rare enough to make a fuss about. */
    val rare: Boolean get() = weight <= 3

    /** How hard it fights on the line (0.80.2), 0 (an old boot) to 1. */
    val difficulty: Float get() = ordinal.toFloat() / (entries.size - 1)
}

/** How a cast ended: landed, struck too early or too late, or lost while reeling in (0.80.2). */
enum class CatchResult { CAUGHT, TOO_EARLY, TOO_LATE, ESCAPED }

object FishingRules {
    /**
     * After a cast ends, the cast button waits this long (0.82.1): the same button was 收線！ a
     * moment ago, and taps still coming from reeling in used to throw the next line.
     */
    const val RECAST_PAUSE_MS = 1_500L

    /** Casts a day without focusing. */
    const val FREE_CASTS = 2
    /** One more cast for every this many focused minutes today. */
    const val MINUTES_PER_CAST = 15
    const val MAX_CASTS = 10
    /** How long until a bite: between these. */
    const val WAIT_MIN_MS = 1_500L
    const val WAIT_MAX_MS = 4_500L

    /** Casts the player has today, from [focusMinutes] focused today. */
    fun casts(focusMinutes: Int): Int = (FREE_CASTS + focusMinutes.coerceAtLeast(0) / MINUTES_PER_CAST).coerceAtMost(MAX_CASTS)

    /** Focus minutes until one more cast (null at the cap). */
    fun minutesToNext(focusMinutes: Int): Int? =
        if (casts(focusMinutes) >= MAX_CASTS) null else MINUTES_PER_CAST - focusMinutes.coerceAtLeast(0) % MINUTES_PER_CAST

    /** One back-and-forth of the cast meter (0.80.2), milliseconds. */
    const val POWER_PERIOD_MS = 1_600L

    /** The cast meter [heldMs] after pressing: rises to full, falls back, and again. */
    fun power(heldMs: Long): Float {
        val t = (heldMs.coerceAtLeast(0) % POWER_PERIOD_MS).toFloat() / POWER_PERIOD_MS
        return if (t < 0.5f) t * 2 else (1 - t) * 2
    }

    /**
     * How likely [fish] is for a cast at [power] (0 at the shore .. 1 far out): the further out,
     * the better the rare fish's odds (up to 3× for the rarest), the fewer old boots.
     */
    fun weight(fish: Fish, power: Float): Float {
        val p = power.coerceIn(0f, 1f)
        return if (fish == Fish.OLD_BOOT) fish.weight * (1 - 0.6f * p) else fish.weight * (1 + 2f * p * fish.difficulty)
    }

    /** What bites on cast [n] today at [power]: the same for the same day, cast and power. */
    fun bite(date: LocalDate, n: Int, salt: Long = 0, power: Float = 0f): Fish {
        val r = Random(date.toEpochDay() * 977 + n * 31 + salt)
        var roll = r.nextFloat() * Fish.entries.sumOf { weight(it, power).toDouble() }.toFloat()
        for (f in Fish.entries) {
            val w = weight(f, power)
            if (roll < w) return f
            roll -= w
        }
        return Fish.SARDINE
    }

    /** Milliseconds from the cast to the bite. */
    fun waitMs(date: LocalDate, n: Int, salt: Long = 0): Long {
        val r = Random(date.toEpochDay() * 131 + n * 7 + salt)
        return WAIT_MIN_MS + r.nextLong(WAIT_MAX_MS - WAIT_MIN_MS)
    }

    /** A pull at [pullMs] after the cast, for a bite at [biteMs] lasting [Fish.windowMs]. */
    fun judge(fish: Fish, biteMs: Long, pullMs: Long): CatchResult = when {
        pullMs < biteMs -> CatchResult.TOO_EARLY
        pullMs > biteMs + fish.windowMs -> CatchResult.TOO_LATE
        else -> CatchResult.CAUGHT
    }

    /** Coins for [fish] at [level]. */
    fun coins(fish: Fish, level: Int): Int = LevelScale.coins(fish.coins, level)

    fun key(date: LocalDate, n: Int) = "fish:$date:$n"
}

/**
 * Reeling in (0.80.16, simpler than 0.80.2's zone game): tap 收線 to pull the fish in, but not
 * while it struggles — a tap then strains the line, and too much strain snaps it. The fish
 * also creeps back out, faster while struggling, so doing nothing loses it. Harder fish need
 * more taps and struggle more often and for longer. [step] and [tap] are pure apart from
 * [random], so a seeded fight plays the same way twice.
 */
class FishFight(val fish: Fish, private val random: Random) {
    /** Catch bar gained per tap while the fish is calm. */
    val pull: Float = 0.14f - 0.05f * fish.difficulty
    /** 0..1: full is a catch. */
    var progress: Float = START; private set
    /** 0..1: full snaps the line. */
    var tension: Float = 0f; private set
    var struggling: Boolean = false; private set

    /**
     * 0.81.3: the last [WARN_MS] before a struggle: the fish shakes its head first, so a player
     * tapping away has time to stop. Taps still reel it in now.
     */
    val warning: Boolean get() = !struggling && result == null && phaseEndMs - elapsedMs <= WARN_MS
    private var elapsedMs = 0L
    private var phaseEndMs = 700L + random.nextLong(500)
    val result: CatchResult? get() = when {
        progress >= 1f -> CatchResult.CAUGHT
        tension >= 1f || progress <= 0f -> CatchResult.ESCAPED
        else -> null
    }

    fun tap() {
        if (result != null) return
        if (struggling) tension = (tension + STRAIN).coerceAtMost(1f) else progress = (progress + pull).coerceAtMost(1f)
    }

    /** [dtMs] later. */
    fun step(dtMs: Long) {
        if (result != null) return
        val ms = dtMs.coerceIn(0, 50)
        val dt = ms / 1000f
        elapsedMs += ms
        val d = fish.difficulty
        tension = (tension - RELAX * dt).coerceAtLeast(0f)
        progress = (progress - (if (struggling) 0.06f + 0.08f * d else 0.02f) * dt).coerceAtLeast(0f)
        if (elapsedMs >= phaseEndMs) {
            struggling = !struggling
            phaseEndMs = elapsedMs + if (struggling) {
                (400 + 400 * d).toLong() + random.nextLong(300)
            } else {
                (1_900 - 600 * d).toLong() + random.nextLong(600)
            }
        }
    }

    companion object {
        const val START = 0.3f
        /** Strain added by a tap while it struggles: four in a row snap the line (0.81.3; was three). */
        const val STRAIN = 0.3f
        /** Strain lost per second. */
        const val RELAX = 0.7f
        /** How long the fish warns before it struggles. */
        const val WARN_MS = 600L
    }
}

// ---- The island's event of the day -----------------------------------------------------------

/** How a day's island event is played (0.80.5). */
enum class EventPlay {
    /** Tap the thing a few times (shake the palm, pull the cork…). */
    TAP,
    /** One of three, face down: each hides a different prize. */
    PICK,
    /** Catch what pops up for [IslandEvent.COLLECT_MS]: more caught, more coins. */
    COLLECT,
    /**
     * 0.81.1: hold to charge the power gauge and let go inside the band, [IslandEvent.ROUNDS] times
     * (see [HoldGauge]). Took the place of 0.80.18's swinging needle, which played like the stall's serving game.
     */
    HOLD,
    /** 0.80.18: turn cards two at a time and find the [IslandEvent.ROUNDS] pairs within [IslandEvent.MEMORY_TURNS] turns. */
    MEMORY,
    /** 0.80.18: watch the lamps light up and repeat them; each round one longer. */
    SEQUENCE,
}

/** What an island event gives; coins are the Lv1 amount ([scaled] grows them with the level). */
data class EventReward(
    val coins: Int = 0,
    val diamonds: Int = 0,
    val flags: Int = 0,
    val item: ShopItem? = null,
    val itemCount: Int = 0,
) {
    fun scaled(level: Int): EventReward = copy(coins = LevelScale.coins(coins, level))

    /** "金幣 ×30、鑽石 ×2". */
    fun label(): String = listOfNotNull(
        tr("金幣 ×$coins", "$coins coins").takeIf { coins > 0 },
        tr("鑽石 ×$diamonds", "$diamonds diamonds").takeIf { diamonds > 0 },
        tr("開拓旗 ×$flags", "$flags flags").takeIf { flags > 0 },
        item?.let { tr("${it.label} ×$itemCount", "${it.label} ×$itemCount") },
    ).joinToString(tr("、", ", "))
}

/**
 * Something new on the island each day (reworked in 0.80.5): a short scene with something to
 * do — tap, pick one of three, or catch what pops up — and a reward that depends on it.
 */
enum class IslandEvent(
    private val titleText: Txt,
    private val shortText: Txt,
    private val textText: Txt,
    private val actionText: Txt,
    val play: EventPlay,
    /** The picture: a sprite from the game. */
    val art: BuildingType,
    /** TAP: taps needed within [IslandEvent.TAP_MS]. */
    val taps: Int = 0,
    /** TAP: the reward. COLLECT: the least it gives. PICK: unused. */
    val base: EventReward = EventReward(),
    /** PICK: the three prizes (the order on screen changes every day). */
    val prizes: List<EventReward> = emptyList(),
    /** COLLECT / HOLD / MEMORY / SEQUENCE: coins for each point scored, and a bonus from [bonusAt]. */
    val perCatch: Int = 0,
    val bonusAt: Int = 0,
    val bonus: EventReward = EventReward(),
    /** MEMORY: what is on the cards (three pairs). */
    val cards: List<BuildingType> = emptyList(),
) {
    BOTTLE(
        Txt("漂流瓶被沖上岸了", "A bottle washed ashore"), Txt("漂流瓶", "Bottle"),
        Txt("瓶塞卡得好緊，裡面好像有紙條，還有金幣在叮噹響。", "The cork is stuck fast. There’s a note inside, and coins rattling."),
        Txt("6 秒內連點瓶子 16 下，把瓶塞拔出來", "Tap the bottle 16 times in 6 seconds to pull the cork"),
        EventPlay.TAP, BuildingType.BOTTLE, taps = 16, base = EventReward(coins = 40),
    ),
    TURTLE(
        Txt("海龜擱淺在沙灘上", "A sea turtle is stuck on the beach"), Txt("海龜", "Turtle"),
        Txt("退潮後牠回不去了，幫牠一把！牠游走前會留下一點謝禮。", "The tide went out and left it behind. Give it a push! It leaves a thank-you."),
        Txt("6 秒內連點海龜 20 下，把牠推回海裡", "Tap the turtle 20 times in 6 seconds to push it back to sea"),
        EventPlay.TAP, BuildingType.TURTLE, taps = 20, base = EventReward(coins = 15, diamonds = 2),
    ),
    COCONUT(
        Txt("椰子成熟了", "The coconuts are ripe"), Txt("椰子樹", "Coconuts"),
        Txt("椰子樹上掛滿了椰子，搖一搖就會掉下來，拿去市場賣吧。", "The palm is heavy with coconuts. Shake it and sell them at the market."),
        Txt("6 秒內連點椰子樹 24 下，用力搖", "Tap the palm 24 times in 6 seconds to shake it"),
        EventPlay.TAP, BuildingType.PALM, taps = 24, base = EventReward(coins = 45, item = ShopItem.RICEBALL, itemCount = 1),
    ),
    TREASURE(
        Txt("撿到一張藏寶圖", "You found a treasure map"), Txt("藏寶圖", "Treasure"),
        Txt("地圖上畫了三個叉叉，只能挖一個。寶藏會在哪裡呢？", "Three X marks, time to dig just one. Where’s the treasure?"),
        Txt("選一個地方挖", "Pick a spot to dig"),
        EventPlay.PICK, BuildingType.TREASURE_CHEST,
        prizes = listOf(EventReward(coins = 120), EventReward(coins = 30), EventReward(diamonds = 5)),
    ),
    MERCHANT(
        Txt("流浪商人來訪", "A travelling merchant stops by"), Txt("流浪商人", "Merchant"),
        Txt("商人說你的島很漂亮，要送你一個箱子當見面禮，你挑一個吧。", "The merchant likes your island and offers you a crate. Pick one."),
        Txt("選一個箱子", "Pick a crate"),
        EventPlay.PICK, BuildingType.TENT,
        prizes = listOf(EventReward(coins = 80), EventReward(diamonds = 3), EventReward(item = ShopItem.POTION_SMALL, itemCount = 2)),
    ),
    RAINBOW(
        Txt("海上出現彩虹", "A rainbow over the sea"), Txt("彩虹", "Rainbow"),
        Txt("彩虹的盡頭落在島邊，聽說那裡埋著好東西。是哪一端呢？", "The rainbow ends by the island, and something good is buried there. Which end?"),
        Txt("選一個彩虹盡頭", "Pick where it ends"),
        EventPlay.PICK, BuildingType.RAINBOW_GATE,
        prizes = listOf(EventReward(flags = 2), EventReward(flags = 1), EventReward(coins = 50)),
    ),
    STARFISH(
        Txt("海星想搬家", "A starfish wants a new home"), Txt("海星", "Starfish"),
        Txt("小海星想找個新家，幫牠挑一個，牠會把撿到的寶貝送你。", "A little starfish needs a new home. Pick one and it shares its treasures."),
        Txt("幫海星挑新家", "Pick its new home"),
        EventPlay.PICK, BuildingType.STARFISH,
        prizes = listOf(EventReward(coins = 60), EventReward(diamonds = 2), EventReward(flags = 1)),
    ),
    SHELLS(
        Txt("退潮的貝殼灘", "Shells at low tide"), Txt("貝殼灘", "Shells"),
        Txt("退潮後沙灘上冒出好多貝殼，趁海水回來前撿越多越好！", "The low tide left shells everywhere. Grab as many as you can before it comes back!"),
        Txt("貝殼冒出來就點它", "Tap the shells as they appear"),
        EventPlay.COLLECT, BuildingType.SHELL, base = EventReward(coins = 10), perCatch = 6, bonusAt = 12, bonus = EventReward(flags = 1),
    ),
    METEOR(
        Txt("今晚有流星雨", "A meteor shower tonight"), Txt("流星雨", "Meteors"),
        Txt("流星一顆顆劃過天空，接住越多，願望越容易實現！", "Shooting stars streak by. Catch enough and your wish comes true!"),
        Txt("流星出現就點它", "Tap the shooting stars"),
        EventPlay.COLLECT, BuildingType.STAR_POOL, base = EventReward(coins = 10), perCatch = 5, bonusAt = 12, bonus = EventReward(diamonds = 3),
    ),
    FESTIVAL(
        Txt("島上的燈籠祭", "Lantern night on the island"), Txt("燈籠祭", "Lanterns"),
        Txt("島民放起了燈籠，幫忙接住飄走的燈籠，大家會請你吃東西。", "The islanders are flying lanterns. Catch the strays and they’ll treat you."),
        Txt("燈籠飄過來就點它", "Tap the lanterns as they drift by"),
        EventPlay.COLLECT, BuildingType.PAPER_LANTERN, base = EventReward(coins = 10), perCatch = 5, bonusAt = 12, bonus = EventReward(item = ShopItem.RICEBALL, itemCount = 2),
    ),
    SKIP_STONES(
        Txt("海面平靜，適合打水漂", "A calm sea for skipping stones"), Txt("打水漂", "Skipping"),
        Txt("撿起扁扁的石頭，按住蓄力再甩出去。力道剛剛好，石頭會在海面上一路跳！", "Pick a flat stone, wind up and let it fly. Just the right force and it skips all the way!"),
        Txt("按住蓄力，力道到綠色區時放開，共 3 顆石頭", "Hold to wind up and let go in the green: 3 stones"),
        EventPlay.HOLD, BuildingType.ROCK, base = EventReward(coins = 10), perCatch = 15, bonusAt = 3, bonus = EventReward(diamonds = 2),
    ),
    BELL(
        Txt("鐘樓要報時了", "The bell tower strikes the hour"), Txt("鐘樓", "Bell"),
        Txt("拉住鐘繩慢慢使力，力道剛剛好再放手，鐘聲才會又響又亮。", "Pull the bell rope steadily and let go at just the right force for a loud, clear ring."),
        Txt("按住拉繩，力道到綠色區時放開，共敲 3 下", "Hold to pull and let go in the green: 3 rings"),
        EventPlay.HOLD, BuildingType.BELL_TOWER, base = EventReward(coins = 10), perCatch = 15, bonusAt = 3, bonus = EventReward(flags = 1),
    ),
    TIDE_POOL(
        Txt("潮池裡藏著小生物", "Little creatures in the tide pool"), Txt("潮池", "Tide pool"),
        Txt("石頭底下藏著成對的小生物，翻兩塊石頭，一樣的就找到了！", "Pairs of little creatures hide under the stones. Turn two; if they match, you found them!"),
        Txt("一次翻兩張，找出 3 對", "Turn two at a time and find the 3 pairs"),
        EventPlay.MEMORY, BuildingType.CORAL_REEF, base = EventReward(coins = 10), perCatch = 15, bonusAt = 3, bonus = EventReward(flags = 1),
        cards = listOf(BuildingType.SHELL, BuildingType.STARFISH, BuildingType.CRAB),
    ),
    ORCHARD(
        Txt("果園大豐收", "A bumper crop in the orchard"), Txt("果園", "Orchard"),
        Txt("籃子裡的水果混在一起了，把一樣的配成一對，幫島民分裝。", "The fruit got mixed up. Match the pairs to help the islanders pack it."),
        Txt("一次翻兩張，找出 3 對", "Turn two at a time and find the 3 pairs"),
        EventPlay.MEMORY, BuildingType.APPLE_TREE, base = EventReward(coins = 10), perCatch = 15, bonusAt = 3, bonus = EventReward(item = ShopItem.RICEBALL, itemCount = 2),
        cards = listOf(BuildingType.APPLE_TREE, BuildingType.GOLDEN_APPLE, BuildingType.PALM),
    ),
    LIGHTHOUSE(
        Txt("燈塔在打信號", "The lighthouse is signalling"), Txt("燈塔信號", "Signals"),
        Txt("露米從燈塔打了一串燈號，照著同樣的順序打回去，船就知道要靠岸了。", "Lumi flashes a signal from the lighthouse. Flash it back in the same order so the boats know to come in."),
        Txt("記住燈亮的順序，照著點一次", "Remember the order the lamps light, then tap it back"),
        EventPlay.SEQUENCE, BuildingType.LIGHTHOUSE, base = EventReward(coins = 10), perCatch = 15, bonusAt = 3, bonus = EventReward(item = ShopItem.POTION_SMALL, itemCount = 2),
    ),
    ;

    val title: String get() = titleText.toString()
    /** A word or two, for the chip on the map. */
    val short: String get() = shortText.toString()
    val text: String get() = textText.toString()
    val action: String get() = actionText.toString()

    /** PICK: the prizes in today's order on screen (the same all day). */
    fun prizesOn(date: LocalDate): List<EventReward> = prizes.shuffled(Random(date.toEpochDay() * 31 + ordinal))

    /**
     * The (Lv1) reward for [score]: TAP gives [base] once the taps are done in time (or a
     * little for the taps made when time ran out); PICK the prize
     * behind card [score]; COLLECT [base] plus [perCatch] for each caught (at most
     * [COLLECT_MAX]) and [bonus] from [bonusAt].
     */
    fun reward(date: LocalDate, score: Int): EventReward = when (play) {
        EventPlay.TAP -> if (score >= taps) base else tapConsolation(score)
        EventPlay.PICK -> prizesOn(date)[score.coerceIn(0, prizes.size - 1)]
        else -> {
            val n = score.coerceIn(0, maxScore)
            val b = if (n >= bonusAt) bonus else EventReward()
            EventReward(
                coins = base.coins + perCatch * n + b.coins,
                diamonds = b.diamonds, flags = b.flags, item = b.item, itemCount = b.itemCount,
            )
        }
    }

    /** The best score that counts (COLLECT: catches; HOLD / MEMORY / SEQUENCE: rounds). */
    val maxScore: Int get() = if (play == EventPlay.COLLECT) COLLECT_MAX else ROUNDS

    /**
     * TAP, time ran out at [score] of [taps]: a share of the coins for the taps made (at least 5),
     * nothing else.
     */
    private fun tapConsolation(score: Int): EventReward =
        EventReward(coins = maxOf(5, base.coins * score.coerceIn(0, taps) / taps / 2))

    companion object {
        /** 0.81.2: the time a TAP event allows for its taps (the clock starts on the first tap). */
        const val TAP_MS = 6_000L
        /** How long a COLLECT round lasts, and the most that count. */
        const val COLLECT_MS = 8_000L
        const val COLLECT_MAX = 15
        /** HOLD throws, MEMORY pairs, SEQUENCE rounds. */
        const val ROUNDS = 3
        /** MEMORY: turns (two cards each) to find the pairs in. */
        const val MEMORY_TURNS = 5

        /** The note in the bottle on [date]. */
        fun note(date: LocalDate): String {
            val notes = listOf(
                tr("「手機放遠一點，海就近一點。」", "“Put the phone further away and the sea comes closer.”"),
                tr("「今天專心做完一件事就很棒了。」", "“Finishing one thing with focus today is plenty.”"),
                tr("「分心不可怕，回來就好。」", "“Getting distracted is fine. Just come back.”"),
                tr("「二十五分鐘，夠蓋好一棵椰子樹。」", "“Twenty-five minutes is enough for a palm tree.”"),
                tr("「休息也是專注的一部分。」", "“Rest is part of focus too.”"),
            )
            return notes[Math.floorMod(date.toEpochDay(), notes.size.toLong()).toInt()]
        }
    }
}

/** One of the day's island events: number [n] that day, out from [atMinute] (minutes after midnight). */
data class EventSlot(val n: Int, val atMinute: Int, val event: IslandEvent)

/**
 * 0.80.18: the island has 3–5 events a day, at random times (the same for everyone that day),
 * all different. The first is out at midnight, the rest between 09:00 and 22:00, at least an
 * hour apart. Each is played once.
 *
 * 0.81.6: they don't pile up any more. Each is out only until the next one comes out (the last
 * until midnight); missed by then, it's gone.
 */
object EventSchedule {
    const val MIN = 3
    const val MAX = 5

    fun slots(date: LocalDate): List<EventSlot> {
        val r = Random(date.toEpochDay() * 7919 + 17)
        val count = MIN + r.nextInt(MAX - MIN + 1)
        val events = IslandEvent.entries.shuffled(r).take(count)
        // Later ones: 09:00–22:00, spread out (one per stretch of the window, jittered).
        val later = count - 1
        val span = (22 - 9) * 60
        val times = listOf(0) + (0 until later).map { i ->
            val from = 9 * 60 + span * i / later
            val to = 9 * 60 + span * (i + 1) / later - 60
            from + r.nextInt((to - from).coerceAtLeast(1))
        }
        return events.mapIndexed { i, e -> EventSlot(i, times[i], e) }
    }

    /** The one out at [minute]: from its time until the next one's (the last until midnight). */
    fun current(date: LocalDate, minute: Int): EventSlot? = slots(date).lastOrNull { it.atMinute <= minute }

    /** Until when (minutes after midnight) [slot] is out. */
    fun endsAt(date: LocalDate, slot: EventSlot): Int = slots(date).firstOrNull { it.atMinute > slot.atMinute }?.atMinute ?: 24 * 60

    /** What can be played at [minute]: the one out now, if not [played] yet (none or one). */
    fun waiting(date: LocalDate, minute: Int, played: Set<Int>): List<EventSlot> =
        listOfNotNull(current(date, minute)?.takeIf { it.n !in played })

    /** The next one still to come out after [minute], if any today. */
    fun next(date: LocalDate, minute: Int): EventSlot? = slots(date).firstOrNull { it.atMinute > minute }

    fun key(date: LocalDate, n: Int) = "event:$date:$n"

    /** "15:30". */
    fun clock(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)
}

// ---- Getting to know the islanders ----------------------------------------------------------

/** How well the player knows an islander: one heart for every [REQUESTS_PER_HEART] requests done. */
object Affection {
    const val REQUESTS_PER_HEART = 3
    const val MAX_HEARTS = 5

    fun hearts(requestsDone: Int): Int = (requestsDone / REQUESTS_PER_HEART).coerceIn(0, MAX_HEARTS)

    /** Requests until the next heart (null at the top). */
    fun toNext(requestsDone: Int): Int? =
        if (hearts(requestsDone) >= MAX_HEARTS) null else REQUESTS_PER_HEART - requestsDone % REQUESTS_PER_HEART

    /** Reaching [heart] pays this many coins (scaled by level) and, at the top, diamonds. */
    fun coins(heart: Int): Int = 40 * heart
    fun diamonds(heart: Int): Int = if (heart >= MAX_HEARTS) 10 else 0

    fun key(who: Islander, heart: Int) = "affection:${who.name}:$heart"

    /** What [who] says, by how well the player knows them. */
    fun line(who: Islander, hearts: Int, date: LocalDate): String {
        val byHearts = when {
            hearts >= 4 -> listOf(
                tr("有你在這座島真好。今天也一起加油吧！", "I’m glad you’re on this island. Let’s do our best today!"),
                tr("我跟大家說，島主是最認真的人。", "I keep telling everyone you’re the hardest worker here."),
            )
            hearts >= 2 -> listOf(
                tr("最近島上越來越熱鬧了呢。", "The island’s getting livelier lately."),
                tr("你專注的時候，島上特別安靜，我很喜歡。", "It gets so quiet when you focus. I like it."),
            )
            else -> listOf(
                tr("你好，島主。有空幫我一個忙嗎？", "Hello there. Could you help me with something?"),
                tr("我剛搬來，還在習慣這裡的海風。", "I’ve just moved in. Still getting used to the sea breeze."),
            )
        }
        val own = when (who) {
            Islander.FISHER -> tr("今天的魚好像特別多，要不要去釣釣看？", "Lots of fish about today. Fancy a cast?")
            Islander.BAKER -> tr("麵包剛出爐，專注完來吃一塊吧。", "Fresh bread’s out. Have some after you focus.")
            Islander.CARPENTER -> tr("房子蓋越多，搬來的人就越多。", "The more houses, the more people move in.")
            Islander.FLORIST -> tr("花田要每天照顧，跟專注一樣。", "A flower field needs care every day, just like focus.")
            Islander.CAPTAIN -> tr("年輕時我航過很多海，最難的是專心掌舵。", "I’ve sailed many seas. Holding the wheel steady was the hardest part.")
            Islander.PAINTER -> tr("我想把這座島畫下來，等它再大一點。", "I want to paint this island once it’s a little bigger.")
        }
        val all = byHearts + own
        return all[Math.floorMod(date.toEpochDay() + who.ordinal, all.size.toLong()).toInt()]
    }
}

// ---- 小燈, the guide ---------------------------------------------------------------------------

/** The lighthouse keeper who walks new players through the island and stays around after. */
object Guide {
    val name: String get() = tr("露米", "Lumi")
    val role: String get() = tr("燈塔守護者", "lighthouse keeper")

    /** 12×12 portrait, sprite palette: a red cap, a yellow raincoat. */
    val art = listOf(
        "...RRRRRR...", "..RRRRRRRR..", ".RRRRRRRRRR.", "..oooooooo..",
        "..okkookko..", "..oooooooo..", "..roorroor..", "...oooooo...",
        "..YYYYYYYY..", ".YYyYYYYyYY.", ".YYYYkkYYYY.", ".YYYYYYYYYY.",
    )

    /** Today's greeting. */
    fun greeting(date: LocalDate): String {
        val lines = listOf(
            tr("早安！燈塔今天也亮著，你專注的時候我會幫你看著島。", "Morning! The lighthouse is on. I’ll watch the island while you focus."),
            tr("一次專注不用很長，25 分鐘就能讓島吃飽。", "A session needn’t be long. 25 minutes keeps the island fed."),
            tr("累了就去釣個魚、看看鄰居，再回來專注。", "Tired? Go fishing, visit the neighbours, then come back to focus."),
            tr("每天回來看看，島上總會有新鮮事。", "Come back every day. Something new always turns up."),
        )
        return lines[Math.floorMod(date.toEpochDay(), lines.size.toLong()).toInt()]
    }
}

/**
 * 0.81.1: the HOLD event play. Holding fills the gauge from 0 to 1 in [fillMs]; letting go inside
 * the band scores, too early is a miss, and holding until it is full overshoots (also a miss).
 * Each round fills faster, and the band is narrower and somewhere new.
 */
object HoldGauge {
    fun fillMs(round: Int): Long = 1_500L - 250L * round

    fun width(round: Int): Float = 0.24f - 0.05f * round

    /** Where the band starts: random, always above 0.40 and ending by 0.92 (so a full gauge is never in it). */
    fun bandStart(round: Int, rnd: Random): Float = 0.40f + rnd.nextFloat() * (0.92f - width(round) - 0.40f)

    fun level(heldMs: Long, round: Int): Float = (heldMs.toFloat() / fillMs(round)).coerceIn(0f, 1f)

    fun hit(level: Float, start: Float, round: Int): Boolean = level < 1f && level >= start && level <= start + width(round)
}
