package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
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
import com.islandsurvival.app.domain.WeeklyGoals

/** The 通行證 bookmark on the 今日 page: progress, this week's goals and the 50 tiers. */
fun LazyListScope.passItems(vm: GameViewModel) {
    val pass = vm.pass ?: return
    item(key = "pass-header") { PassHeaderCard(vm, pass) }
    vm.passTheme?.takeIf { t -> t.month == pass.month && t.buildings.any { it != null } }?.let { theme ->
        item(key = "pass-theme") { PassThemeCard(theme) }
    }
    item(key = "pass-weekly") { WeeklyGoalsCard(vm, pass) }
    item(key = "pass-tiers-title") {
        SectionTitle(tr("獎勵", "Rewards")) {
            Text(tr("左：免費　右：豪華版", "Left: free · Right: deluxe"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items(MonthlyPass.TIERS, key = { "pass-tier-${it + 1}" }) { i -> PassTierCard(vm, pass, i + 1) }
}

@Composable
private fun PassHeaderCard(vm: GameViewModel, pass: PassUi) {
    AppCard(Modifier.testTag("pass-header"), color = MaterialTheme.colorScheme.primaryContainer) {
        SectionTitle(tr("${pass.month.monthValue} 月通行證", "${java.time.Month.of(pass.month.monthValue).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)} pass")) {
            Text(tr("還剩 ${pass.daysLeft} 天", "${pass.daysLeft} days left"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(tr("第 ${pass.tier} 階", "Tier ${pass.tier}"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("pass-tier"))
            Spacer(Modifier.width(Spacing.sm))
            Text("/ ${MonthlyPass.TIERS}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.weight(1f))
            if (pass.tier < MonthlyPass.TIERS) {
                Text(
                    tr("${MonthlyPass.pointsIntoTier(pass.points)} / ${MonthlyPass.POINTS_PER_TIER} 點", "${MonthlyPass.pointsIntoTier(pass.points)} / ${MonthlyPass.POINTS_PER_TIER} pts"),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        LinearMeter(
            fraction = if (pass.tier >= MonthlyPass.TIERS) 1f else MonthlyPass.pointsIntoTier(pass.points) / MonthlyPass.POINTS_PER_TIER.toFloat(),
            color = MaterialTheme.colorScheme.primary,
        )
        HelpText(
            tr("專注每 ${MonthlyPass.FOCUS_STEP_MINUTES} 分鐘 +${MonthlyPass.FOCUS_STEP_POINTS} 點，任務也有點數。每月 1 號重置。", "Every ${MonthlyPass.FOCUS_STEP_MINUTES} minutes of focus gives +${MonthlyPass.FOCUS_STEP_POINTS} points; quests give points too. Resets on the 1st of each month."),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            tr("今天專注得到 ${pass.focusToday} / ${MonthlyPass.FOCUS_DAILY_MAX} 點", "Focus points today: ${pass.focusToday} / ${MonthlyPass.FOCUS_DAILY_MAX}"),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.testTag("pass-focus-today"),
        )
        if (pass.premium) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeIcon(Badge.TICKET, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    if (vm.subscribed()) tr("豪華版已開通（島主月卡）", "Deluxe unlocked (membership)") else tr("豪華版已開通", "Deluxe unlocked"),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("pass-premium-on"),
                )
            }
        } else if (vm.payments) {
            Button(
                onClick = vm::buyPassPremium,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("pass-buy-premium"),
            ) {
                Text(tr("開通豪華版", "Unlock deluxe"))
                Spacer(Modifier.width(Spacing.sm))
                PriceText(MonthlyPass.PREMIUM_PRICE_TWD, vm.charge(MonthlyPass.PREMIUM_PRODUCT, MonthlyPass.PREMIUM_PRICE_TWD))
            }
            HelpText(tr("每階多一份更好的獎勵，已達到的階級可補領。月卡已包含。", "A better reward on every tier; tiers already reached can be claimed. Included with membership."), color = MaterialTheme.colorScheme.onPrimaryContainer)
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
                        HelpText(tr("${g.progress.shown} / ${g.progress.goal.target}・${WeeklyGoals.POINTS} 點", "${g.progress.shown} / ${g.progress.goal.target}・${WeeklyGoals.POINTS} pts"))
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
                TrackRewards(tr("免費", "Free"), MonthlyPass.free(tier, pass.month))
                TrackAction(reached, tier in pass.freeClaimed, owned = true, tag = "pass-free-$tier") { vm.claimPassTier(tier, false) }
            }
            Spacer(Modifier.width(Spacing.sm))
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
                    .padding(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                TrackRewards(tr("豪華", "Deluxe"), MonthlyPass.premium(tier, pass.month))
                TrackAction(reached, tier in pass.premiumClaimed, owned = pass.premium, tag = "pass-plus-$tier", payments = vm.payments) { vm.claimPassTier(tier, true) }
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
        HelpText(tr("豪華版限定建築，只在這個月的通行證拿得到", "Deluxe-only buildings, only from this month's pass"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            com.islandsurvival.app.domain.PassThemes.TIERS.zip(theme.buildings).forEach { (tier, b) ->
                if (b == null) return@forEach
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    SpriteIcon(b, Modifier.size(56.dp))
                    Text(b.label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    Text(tr("第 $tier 階", "Tier $tier"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
