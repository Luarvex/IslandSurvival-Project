package com.islandsurvival.app.tools

import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.DailyQuests
import com.islandsurvival.app.domain.FocusSession
import com.islandsurvival.app.domain.FocusStatus
import com.islandsurvival.app.domain.HungerState
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.LevelRewards
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.PlayerState
import com.islandsurvival.app.domain.Progression
import com.islandsurvival.app.domain.QuestType
import com.islandsurvival.app.domain.Settlement
import com.islandsurvival.app.domain.ShopItem
import com.islandsurvival.app.domain.WeeklyGoals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * Economy check (0.54.0): plays three kinds of players day by day with the game's own rules
 * (Settlement for every session, level-up gifts, daily quests and the free monthly pass) and
 * compares what they earn with what things cost. With ECONOMY_OUT set it writes the report as
 * Markdown (docs/economy-report.md); otherwise it only checks a few sanity bounds.
 *
 * Simplified on purpose: every session is completed, all three quests are done every day, the
 * free pass track is claimed, nothing is bought (so coins add up), no buffs, no member bonus.
 */
class EconomyReport {

    data class Profile(val name: String, val sessions: List<Int>, val member: Boolean = false)

    private val profiles = listOf(
        Profile("輕度（每天 25 分）", listOf(25)),
        Profile("一般（每天 60 分）", listOf(30, 30)),
        Profile("重度（每天 135 分）", listOf(45, 45, 45)),
    )

    private val milestones = listOf(5, 10, 20, 30, 40, 50, 60, 75, 90, 100)
    private val zone: ZoneId = ZoneId.of("Asia/Taipei")
    private val start: LocalDate = LocalDate.of(2027, 1, 4) // a Monday
    private val maxDays = 365 * 6

    data class Milestone(val level: Int, val day: Int, val coins: Long, val diamonds: Long, val coinsPerDay: Int)

    data class Run(val profile: Profile, val milestones: List<Milestone>, val days: Int, val finalLevel: Int)

    private fun simulate(profile: Profile): Run {
        var p = PlayerState.new(start.atStartOfDay(zone).toInstant().toEpochMilli()).copy(hunger = HungerState())
        var coinsTotal = p.coins.toLong()
        var diamondsTotal = p.diamonds.toLong()
        val reached = mutableListOf<Milestone>()
        var passPoints = 0
        var passTierPaid = 0
        val recentCoins = ArrayDeque<Int>()
        var day = 0
        var sessionId = 1L
        while (day < maxDays && Progression.levelFor(p.xp) < 100) {
            val date = start.plusDays(day.toLong())
            if (date.dayOfMonth == 1) {
                passPoints = 0
                passTierPaid = 0
            }
            var coinsToday = 0
            var xpBefore = p.xp
            // Sessions at 09:00, 14:00, 20:00 …
            profile.sessions.forEachIndexed { i, minutes ->
                val startMs = date.atTime(9 + i * 5, 0).atZone(zone).toInstant().toEpochMilli()
                val endMs = startMs + minutes * 60_000L
                val s = FocusSession(
                    id = sessionId++, targetMinutes = minutes, status = FocusStatus.COMPLETED, wallStartMs = startMs,
                    elapsedStartMs = 0, bootCount = 1, endWallMs = endMs, activeMsAtEnd = minutes * 60_000L,
                )
                val before = p
                val r = Settlement.compute(s, emptyList(), true, p, date, endMs, emptyList(), IslandRules.allTiles(), Random(sessionId), zone = zone)
                p = r.newPlayer
                coinsToday += r.coins
                diamondsTotal += r.diamonds
                // Level-up gifts for every level the session reached.
                for (level in LevelRewards.reached(before.xp, p.xp)) {
                    val g = LevelRewards.gift(level, 7L, profile.member)
                    coinsToday += g.coins
                    diamondsTotal += g.diamonds
                    p = p.copy(coins = p.coins + g.coins, diamonds = p.diamonds + g.diamonds)
                }
            }
            // Daily quests: three of them and the all-done bonus.
            val questCoins = com.islandsurvival.app.domain.LevelScale.coins(
                DailyQuests.forDate(date).sumOf { it.reward } + DailyQuests.ALL_DONE_BONUS, Progression.levelFor(p.xp),
            )
            coinsToday += questCoins
            p = p.copy(coins = p.coins + questCoins)
            // The free pass track: quest points, focus points and (spread over the week) weekly goals.
            passPoints += MonthlyPass.QUEST_POINTS * 3 + MonthlyPass.ALL_QUESTS_POINTS +
                MonthlyPass.focusPoints(profile.sessions.sum()) + WeeklyGoals.POINTS * WeeklyGoals.PER_WEEK / 7
            val tier = MonthlyPass.tier(passPoints)
            while (passTierPaid < tier) {
                passTierPaid++
                val g = MonthlyPass.free(passTierPaid)
                val lvBefore = p.xp
                p = p.copy(coins = p.coins + g.coins, diamonds = p.diamonds + g.diamonds, xp = p.xp + g.xp)
                coinsToday += g.coins
                diamondsTotal += g.diamonds
                for (level in LevelRewards.reached(lvBefore, p.xp)) {
                    val lg = LevelRewards.gift(level, 7L, profile.member)
                    coinsToday += lg.coins
                    diamondsTotal += lg.diamonds
                    p = p.copy(coins = p.coins + lg.coins, diamonds = p.diamonds + lg.diamonds)
                }
            }
            coinsTotal += coinsToday
            recentCoins.addLast(coinsToday)
            if (recentCoins.size > 7) recentCoins.removeFirst()
            val level = Progression.levelFor(p.xp)
            milestones.filter { it <= level && reached.none { m -> m.level == it } }.forEach {
                reached += Milestone(it, day + 1, coinsTotal, diamondsTotal, recentCoins.average().toInt())
            }
            day++
        }
        return Run(profile, reached, day, Progression.levelFor(p.xp))
    }

    /** Buildings that can be bought with coins, unlocked by [level]. */
    private fun buildingsUpTo(level: Int) = BuildingType.entries.filter {
        it.purchasable && it.removable && it.diamondCost == 0 && !it.subscriberOnly && it.season == null && it.unlockLevel <= level
    }

    private fun newAt(level: Int, prev: Int) = buildingsUpTo(level).filter { it.unlockLevel > prev }

    @Test
    fun economy() {
        val runs = profiles.map { simulate(it) }
        // Sanity: everyone gets somewhere, heavier players get there sooner.
        runs.forEach { assertTrue(it.milestones.isNotEmpty()) }
        val lv20 = runs.map { r -> r.milestones.firstOrNull { it.level == 20 }?.day ?: Int.MAX_VALUE }
        assertTrue(lv20[0] >= lv20[1] && lv20[1] >= lv20[2])

        val out = System.getenv("ECONOMY_OUT") ?: return
        File(out).writeText(report(runs))
    }

    private fun fmt(n: Long) = "%,d".format(n)

    private fun report(runs: List<Run>): String = buildString {
        appendLine("# 經濟數值驗算報告")
        appendLine()
        appendLine("由 `app/src/test/java/com/islandsurvival/app/tools/EconomyReport.kt` 產生（`ECONOMY_OUT=docs/economy-report.md ./gradlew :app:testDebugUnitTest --tests '*EconomyReport'`）。")
        appendLine("用遊戲本身的規則一天一天模擬：每場專注都完成、每天做完三個任務、領免費通行證、升級獎勵，**不買任何東西**（金幣只進不出）、不用道具、不是會員。")
        appendLine()
        appendLine("## 升到各等級要幾天")
        appendLine()
        append("| 等級 |")
        runs.forEach { append(" ${it.profile.name} |") }
        appendLine()
        append("| --- |")
        runs.forEach { append(" --- |") }
        appendLine()
        milestones.forEach { lv ->
            append("| Lv$lv |")
            runs.forEach { r ->
                val m = r.milestones.firstOrNull { it.level == lv }
                append(if (m == null) " 超過 ${maxDays / 365} 年 |" else " 第 ${m.day} 天（約 ${"%.1f".format(m.day / 30.0)} 個月） |")
            }
            appendLine()
        }
        appendLine()
        appendLine("## 累積的金幣、鑽石與當時每天的金幣收入")
        runs.forEach { r ->
            appendLine()
            appendLine("### ${r.profile.name}")
            appendLine()
            appendLine("| 等級 | 天數 | 累積金幣 | 累積鑽石 | 當時每天金幣 | 到這級為止能買的建築（款） | 全部各買一個要多少金幣 | 約等於幾天的收入 |")
            appendLine("| --- | --- | --- | --- | --- | --- | --- | --- |")
            r.milestones.forEach { m ->
                val all = buildingsUpTo(m.level)
                val cost = all.sumOf { it.cost.toLong() }
                val days = if (m.coinsPerDay > 0) cost / m.coinsPerDay else 0
                appendLine("| Lv${m.level} | ${m.day} | ${fmt(m.coins)} | ${fmt(m.diamonds)} | ${fmt(m.coinsPerDay.toLong())} | ${all.size} | ${fmt(cost)} | ${fmt(days)} |")
            }
        }
        appendLine()
        appendLine("## 各等級新解鎖的建築價格")
        appendLine()
        appendLine("| 解鎖區間 | 新建築（款） | 最便宜 | 中位數 | 最貴 |")
        appendLine("| --- | --- | --- | --- | --- |")
        var prev = 0
        milestones.forEach { lv ->
            val fresh = newAt(lv, prev).map { it.cost }.sorted()
            if (fresh.isNotEmpty()) {
                appendLine("| Lv${prev + 1}～$lv | ${fresh.size} | ${fmt(fresh.first().toLong())} | ${fmt(fresh[fresh.size / 2].toLong())} | ${fmt(fresh.last().toLong())} |")
            }
            prev = lv
        }
        appendLine()
        appendLine("## 道具價格（金幣）")
        appendLine()
        appendLine("| 道具 | 價格 | 解鎖等級 |")
        appendLine("| --- | --- | --- |")
        ShopItem.entries.filter { it.coinCost > 0 }.sortedBy { it.coinCost }.forEach {
            appendLine("| ${it.label} | ${fmt(it.coinCost.toLong())} | Lv${it.unlockLevel} |")
        }
        appendLine()
        appendLine("## 任務與通行證（每天）")
        appendLine()
        appendLine("- 每日任務：三個任務各 ${QuestType.entries.minOf { it.reward }}～${QuestType.entries.maxOf { it.reward }} 金幣，全部完成再加 ${DailyQuests.ALL_DONE_BONUS}。")
        appendLine("- 免費通行證一個月 50 階合計：金幣 ${fmt((1..MonthlyPass.TIERS).sumOf { MonthlyPass.free(it).coins }.toLong())}、鑽石 ${(1..MonthlyPass.TIERS).sumOf { MonthlyPass.free(it).diamonds }}、經驗值 ${fmt((1..MonthlyPass.TIERS).sumOf { MonthlyPass.free(it).xp }.toLong())}。")
    }
}
