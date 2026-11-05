package com.islandsurvival.app.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Production: every stall (攤位) on the island earns coins while the player focuses. Only
 * completed focus minutes count; the takings wait in a till until collected, and the till of
 * each stall holds at most [CAP_PER_STALL].
 */
object HarvestRules {
    const val COINS_PER_HOUR_PER_STALL = 12
    const val CAP_PER_STALL = 60

    fun capacity(stalls: Int): Int = stalls.coerceAtLeast(0) * CAP_PER_STALL

    /** The till after [minutes] of completed focus with [stalls] stalls on the island. */
    fun after(till: Int, minutes: Int, stalls: Int): Int {
        if (stalls <= 0 || minutes <= 0) return till.coerceAtMost(capacity(stalls).coerceAtLeast(till))
        val produced = minutes * stalls * COINS_PER_HOUR_PER_STALL / 60
        return (till + produced).coerceAtMost(capacity(stalls)).coerceAtLeast(till)
    }

    fun key(nowMs: Long) = "harvest:$nowMs"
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
