package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.MonthlyPass
import com.islandsurvival.app.domain.PassGift

/** The 通行證 bookmark on the 今日 page: progress, this week's goals and the 50 tiers. */
fun LazyListScope.passItems(vm: GameViewModel) {
    val pass = vm.pass ?: return
    if (vm.passes.size > 1) item(key = "pass-pick") { PassPicker(vm, pass) }
    item(key = "pass-header") { PassHeaderCard(vm, pass) }
    // The built-in theme's buildings sit on fixed tiers; rewards set on the admin site say their own.
    vm.passTheme?.takeIf { t -> !pass.season.special && pass.season.premium == null && t.month == pass.month && t.buildings.any { it != null } }?.let { theme ->
        item(key = "pass-theme") { PassThemeCard(theme) }
    }
    item(key = "pass-rules") { PassRulesCard(pass) }
    item(key = "pass-weekly") { WeeklyGoalsCard(vm, pass) }
    item(key = "pass-tiers-title") {
        SectionTitle(tr("獎勵", "Rewards")) {
            if (pass.season.hasPremium) Text(tr("左：免費　右：豪華版", "Left: free · Right: deluxe"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items(pass.season.tiers, key = { "pass-tier-${pass.key}-${it + 1}" }) { i -> PassTierCard(vm, pass, i + 1) }
}

/** This month's pass and the special ones on now (一週年慶…), each with its own progress. */
@Composable
private fun PassPicker(vm: GameViewModel, pass: PassUi) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("pass-pick"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        vm.passes.forEach { p ->
            FilterChip(
                selected = p.key == pass.key,
                onClick = { vm.showPass(p.key) },
                label = {
                    Text(if (p.claimable > 0) "${p.season.title}（${p.claimable}）" else p.season.title, maxLines = 1)
                },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("pass-pick-${p.key}"),
            )
        }
    }
}

/** How points are earned in this pass: the rules set on the admin site (or the built-in ones). */
@Composable
private fun PassRulesCard(pass: PassUi) {
    val rules = pass.season.rules
    if (rules.isEmpty()) return
    AppCard(Modifier.testTag("pass-rules")) {
        SectionTitle(tr("怎麼得到點數", "How to earn points"))
        rules.forEach { r ->
            Row(verticalAlignment = Alignment.Top) {
                Text("・", style = MaterialTheme.typography.bodyMedium)
                Text(r.describe(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        pass.season.noteZh?.takeIf { it.isNotBlank() }?.let { HelpText(it) }
    }
}

@Composable
private fun PassHeaderCard(vm: GameViewModel, pass: PassUi) {
    AppCard(Modifier.testTag("pass-header"), color = MaterialTheme.colorScheme.primaryContainer) {
        val season = pass.season
        SectionTitle(season.title) {
            Text(
                if (pass.ended) tr("已結束・補領剩 ${pass.graceDays} 天", "Ended · ${pass.graceDays} days to claim") else tr("還剩 ${pass.daysLeft} 天", "${pass.daysLeft} days left"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(tr("第 ${pass.tier} 階", "Tier ${pass.tier}"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("pass-tier"))
            Spacer(Modifier.width(Spacing.sm))
            Text("/ ${season.tiers}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.weight(1f))
            if (pass.tier < season.tiers) {
                Text(
                    tr("${season.pointsIntoTier(pass.points)} / ${season.pointsPerTier} 點", "${season.pointsIntoTier(pass.points)} / ${season.pointsPerTier} pts"),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        LinearMeter(
            fraction = if (pass.tier >= season.tiers) 1f else season.pointsIntoTier(pass.points) / season.pointsPerTier.coerceAtLeast(1).toFloat(),
            color = MaterialTheme.colorScheme.primary,
        )
        HelpText(
            when {
                pass.ended -> tr("通行證已結束，不會再累積點數。已達到但還沒領的獎勵，${pass.graceDays} 天內記得補領，過了就不能領了。", "This pass has ended and earns no more points. Claim reached rewards within ${pass.graceDays} days; after that they're gone.")
                season.special -> tr("和月通行證分開計算，專注和任務的點數兩邊都會加。", "Separate from the monthly pass: focus and quests count for both.")
                else -> tr("每月 1 號重置。", "Resets on the 1st of each month.")
            },
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        if (!pass.ended) Text(
            if (pass.focusCap > 0) tr("今天專注得到 ${pass.focusToday} / ${pass.focusCap} 點", "Focus points today: ${pass.focusToday} / ${pass.focusCap}")
            else tr("今天專注得到 ${pass.focusToday} 點", "Focus points today: ${pass.focusToday}"),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.testTag("pass-focus-today"),
        )
        if (!season.hasPremium) {
            // Free-only special pass: nothing to buy.
        } else if (pass.premium) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeIcon(Badge.PASS, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    if (vm.subscribed() && !season.special) tr("豪華版已開通（島主月卡）", "Deluxe unlocked (membership)") else tr("豪華版已開通", "Deluxe unlocked"),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("pass-premium-on"),
                )
            }
        } else if (vm.payments && !pass.ended) {
            val product = if (season.special) com.islandsurvival.app.domain.PassSeasons.SPECIAL_PRODUCT else MonthlyPass.PREMIUM_PRODUCT
            val price = if (season.special) com.islandsurvival.app.domain.PassSeasons.SPECIAL_PRICE_TWD else MonthlyPass.PREMIUM_PRICE_TWD
            Button(
                onClick = vm::buyPassPremium,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("pass-buy-premium"),
            ) {
                Text(tr("開通豪華版", "Unlock deluxe"))
                Spacer(Modifier.width(Spacing.sm))
                PriceText(price, vm.charge(product, price))
            }
            HelpText(
                if (season.special) tr("每階多一份更好的獎勵，已達到的階級可補領。只限這個活動，月卡不包含。", "A better reward on every tier; tiers already reached can be claimed. For this event only; not part of membership.")
                else tr("每階多一份更好的獎勵，已達到的階級可補領。月卡已包含。", "A better reward on every tier; tiers already reached can be claimed. Included with membership."),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        if (pass.claimable > 0) {
            FilledTonalButton(
                onClick = vm::claimAllPass,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("pass-claim-all"),
            ) { Text(tr("全部領取（${pass.claimable}）", "Claim all (${pass.claimable})")) }
        }
    }
}

@Composable
private fun WeeklyGoalsCard(vm: GameViewModel, pass: PassUi) {
    val today = java.time.LocalDate.now()
    val points = pass.season.rules.filter { it.kind == com.islandsurvival.app.domain.PassRuleKind.WEEKLY_GOAL && it.onDay(today) }.sumOf { it.points }
    AppCard(Modifier.testTag("pass-weekly")) {
        SectionTitle(tr("本週目標", "This week’s goals")) {
            Text(
                if (pass.daysToRefresh <= 1) tr("明天更新", "New tomorrow") else tr("${pass.daysToRefresh} 天後更新", "New in ${pass.daysToRefresh} days"),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        pass.goals.forEach { g ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("weekly-${g.progress.goal.name}")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.progress.goal.title, style = MaterialTheme.typography.bodyLarge)
                        HelpText(
                            if (points > 0) tr("${g.progress.shown} / ${g.progress.goal.target}・$points 點", "${g.progress.shown} / ${g.progress.goal.target}・$points pts")
                            else "${g.progress.shown} / ${g.progress.goal.target}",
                        )
                    }
                    when {
                        g.claimed -> Text(tr("已領取", "Claimed"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        g.progress.done -> FilledTonalButton(
                            onClick = { vm.claimWeeklyGoal(g.progress.goal) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("weekly-claim-${g.progress.goal.name}"),
                        ) { Text(tr("領取", "Claim")) }
                    }
                }
                LinearMeter(
                    fraction = g.progress.shown / g.progress.goal.target.toFloat(),
                    color = if (g.progress.done) LocalGameTokens.current.success else MaterialTheme.colorScheme.primary,
                    height = 4.dp,
                )
            }
        }
    }
}

@Composable
private fun PassTierCard(vm: GameViewModel, pass: PassUi, tier: Int) {
    val reached = tier <= pass.tier
    AppCard(Modifier.testTag("pass-tier-$tier")) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$tier",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (reached) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(Spacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TrackRewards(tr("免費", "Free"), pass.season.gift(tier, false))
                TrackAction(reached, tier in pass.freeClaimed, owned = true, tag = "pass-free-$tier") { vm.claimPassTier(tier, false) }
            }
            if (!pass.season.hasPremium) return@Row
            Spacer(Modifier.width(Spacing.sm))
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
                    .padding(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                TrackRewards(tr("豪華", "Deluxe"), pass.season.gift(tier, true))
                TrackAction(reached, tier in pass.premiumClaimed, owned = pass.premium, tag = "pass-plus-$tier", payments = vm.payments && !pass.ended) { vm.claimPassTier(tier, true) }
            }
        }
    }
}

@Composable
private fun ColumnScope.TrackRewards(label: String, gift: PassGift) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    gift.lines().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
}

@Composable
private fun TrackAction(reached: Boolean, claimed: Boolean, owned: Boolean, tag: String, payments: Boolean = true, onClaim: () -> Unit) {
    when {
        claimed -> Text(tr("已領取", "Claimed"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        !owned -> Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.xs))
            Text(if (payments) tr("開通豪華版", "Get deluxe") else tr("豪華版", "Deluxe"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        reached -> TextButton(onClick = onClaim, modifier = Modifier.heightIn(min = TouchTarget).testTag(tag)) { Text(tr("領取", "Claim")) }
        else -> Unit
    }
}

@Composable
fun PassRewardDialog(lines: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.buttonSounds(),
        onDismissRequest = onDismiss,
        title = { Text(tr("通行證獎勵", "Pass rewards")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("pass-reward")) {
                lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                HelpText(tr("道具和建物已放進背包", "Items and buildings are in your bag"))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("pass-reward-ok")) { Text(tr("好", "OK")) }
        },
    )
}

/** The month's theme: its three limited buildings and the 豪華版 tiers that give them. */
@Composable
private fun PassThemeCard(theme: com.islandsurvival.app.domain.MonthTheme) {
    AppCard(Modifier.testTag("pass-theme")) {
        SectionTitle(tr("本月主題：${theme.title}", "This month: ${theme.title}"))
        HelpText(tr("豪華版限定建築：這個月升到那一階就送；過季後只有月卡會員能用鑽石買", "Deluxe-only buildings: free at their tier this month; after that, members only, for diamonds"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            com.islandsurvival.app.domain.PassThemes.TIERS.zip(theme.buildings).forEach { (tier, b) ->
                if (b == null) return@forEach
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    SpriteIcon(b, Modifier.size(56.dp))
                    Text(b.label, style = MaterialTheme.typography.labelMedium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text(tr("第 $tier 階", "Tier $tier"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
