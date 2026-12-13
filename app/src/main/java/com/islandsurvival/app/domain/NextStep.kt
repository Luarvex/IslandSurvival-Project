package com.islandsurvival.app.domain

/**
 * The 「下一步」 card (1.0.0): the one thing most worth doing now, at the top of 任務 → 總覽.
 * Danger first (starving, low HP, burnt land), then rewards waiting, then today's goal, then
 * ways to grow the island.
 */
enum class NextStepKind { FOCUS_SAVE, REPAIR, CLAIM_QUESTS, CLAIM_PASS, CLAIM_OVERVIEW, GOAL, CLAIM_LAND, BUILD, DONE }

data class NextStep(val kind: NextStepKind, val title: String, val detail: String, val action: String)

data class NextStepInput(
    val hp: Int,
    val maxHp: Int,
    val starving: Boolean,
    val damagedTiles: Int,
    val focusMinutesToday: Int,
    val goalMinutes: Int,
    val claimQuests: Int,
    val claimPass: Int,
    val claimOverview: Int,
    val flags: Int,
    val coins: Int,
    /** The cheapest building this player can buy now (coins), or null. */
    val cheapestBuilding: Int?,
)

object NextSteps {
    fun pick(i: NextStepInput): NextStep {
        val left = (i.goalMinutes - i.focusMinutesToday).coerceAtLeast(0)
        return when {
            i.starving || (i.hp > 0 && i.hp * 100 < i.maxHp * EconomyRules.HP_SMOKE_PERCENT) -> NextStep(
                NextStepKind.FOCUS_SAVE,
                tr("先救島嶼", "Save your island first"),
                if (i.starving) tr("土地貧瘠，HP 正在下降。專注一場就能補充養分、回復 HP。", "The land is barren and HP is dropping. One focus session feeds the soil and restores HP.")
                else tr("HP 只剩 ${i.hp}／${i.maxHp}，專注可以回復 HP。", "HP is down to ${i.hp}/${i.maxHp}; focusing restores it."),
                tr("去專注", "Focus now"),
            )
            i.damagedTiles > 0 -> NextStep(
                NextStepKind.REPAIR,
                tr("修復燒焦的土地", "Repair the burnt land"),
                tr("還有 ${i.damagedTiles} 塊土地燒焦了。專注會自動修復，也可以在島上花金幣修。", "${i.damagedTiles} tiles are still burnt. Focusing repairs them, or spend coins on the island."),
                tr("去專注", "Focus now"),
            )
            i.claimQuests > 0 -> NextStep(NextStepKind.CLAIM_QUESTS, tr("有任務獎勵可以領", "Quest rewards are waiting"), tr("${i.claimQuests} 個任務完成了，記得領獎勵。", "${i.claimQuests} quest(s) done; claim the rewards."), tr("去領取", "Claim"))
            i.claimPass > 0 -> NextStep(NextStepKind.CLAIM_PASS, tr("通行證有獎勵可以領", "Pass rewards are waiting"), tr("有 ${i.claimPass} 份通行證獎勵還沒領。", "${i.claimPass} pass reward(s) not claimed yet."), tr("去領取", "Claim"))
            i.claimOverview > 0 -> NextStep(NextStepKind.CLAIM_OVERVIEW, tr("有東西可以領", "Something to collect"), tr("往下看看寶箱、攤位和島民的請求。", "Scroll down for chests, stalls and islanders' requests."), tr("往下看", "Look below"))
            left > 0 -> NextStep(
                NextStepKind.GOAL,
                tr("今天還差 $left 分鐘", "$left minutes to today's goal"),
                if (i.focusMinutesToday == 0) tr("今天還沒專注。從 15 分鐘開始就好。", "No focus yet today. Fifteen minutes is a good start.")
                else tr("已經專注 ${i.focusMinutesToday} 分鐘，達成每日目標可以開寶箱。", "${i.focusMinutesToday} minutes so far; reach the daily goal to open the chest."),
                tr("去專注", "Focus now"),
            )
            i.flags > 0 -> NextStep(NextStepKind.CLAIM_LAND, tr("擴大你的島", "Grow your island"), tr("你有 ${i.flags} 支開拓旗，可以開拓新的土地。", "You have ${i.flags} flag(s) to claim new land."), tr("去開拓", "Claim land"))
            i.cheapestBuilding != null && i.coins >= i.cheapestBuilding -> NextStep(NextStepKind.BUILD, tr("蓋點新東西", "Build something new"), tr("你有 ${i.coins} 金幣，去商店挑個建築吧。", "You have ${i.coins} coins; pick a building in the shop."), tr("去商店", "Shop"))
            else -> NextStep(NextStepKind.DONE, tr("今天的目標達成了！", "Today's goal is done!"), tr("想多拿一點經驗和金幣，可以再專注一場。", "Focus again for more XP and coins."), tr("再專注一場", "Focus again"))
        }
    }
}
