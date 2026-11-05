package com.islandsurvival.app.ui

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
import androidx.compose.material3.AlertDialog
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
    item(key = "pass-weekly") { WeeklyGoalsCard(vm, pass) }
    item(key = "pass-tiers-title") {
        SectionTitle("獎勵") {
            Text("左：免費　右：豪華版", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items(MonthlyPass.TIERS, key = { "pass-tier-${it + 1}" }) { i -> PassTierCard(vm, pass, i + 1) }
}

@Composable
private fun PassHeaderCard(vm: GameViewModel, pass: PassUi) {
    AppCard(Modifier.testTag("pass-header"), color = MaterialTheme.colorScheme.primaryContainer) {
        SectionTitle("${pass.month.monthValue} 月通行證") {
            Text("還剩 ${pass.daysLeft} 天", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("第 ${pass.tier} 階", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("pass-tier"))
            Spacer(Modifier.width(Spacing.sm))
            Text("/ ${MonthlyPass.TIERS}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.weight(1f))
            if (pass.tier < MonthlyPass.TIERS) {
                Text(
                    "${MonthlyPass.pointsIntoTier(pass.points)} / ${MonthlyPass.POINTS_PER_TIER} 點",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        LinearMeter(
            fraction = if (pass.tier >= MonthlyPass.TIERS) 1f else MonthlyPass.pointsIntoTier(pass.points) / MonthlyPass.POINTS_PER_TIER.toFloat(),
            color = MaterialTheme.colorScheme.primary,
        )
        HelpText(
            "專注每 ${MonthlyPass.FOCUS_STEP_MINUTES} 分鐘 +${MonthlyPass.FOCUS_STEP_POINTS} 點（每天最多 ${MonthlyPass.FOCUS_DAILY_MAX} 點），" +
                "完成每日任務和本週目標也有點數，點數滿了就升一階。每個月 1 號重新開始。",
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            "今天專注得到 ${pass.focusToday} / ${MonthlyPass.FOCUS_DAILY_MAX} 點",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.testTag("pass-focus-today"),
        )
        if (pass.premium) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BadgeIcon(Badge.TICKET, contentDescription = null, size = IconSize.md)
                Spacer(Modifier.width(Spacing.sm))
                Text(
                    when {
                        vm.role.freePremiumPass -> "豪華版已開通（${vm.role.label} 每月贈送）"
                        vm.subscribed() -> "豪華版已開通（島主月卡）"
                        else -> "豪華版已開通"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("pass-premium-on"),
                )
            }
        } else {
            Button(
                onClick = vm::buyPassPremium,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("pass-buy-premium"),
            ) { Text("開通豪華版　NT\$${vm.priceOf(MonthlyPass.PREMIUM_PRICE_TWD)}") }
            HelpText("豪華版每一階都多一份更豐富的獎勵：更多鑽石、建物禮包、永久提高最大 HP 和飢餓上限。已經達到的階級開通後馬上可以領。島主月卡已包含豪華版。")
        }
        if (pass.claimable > 0) {
            FilledTonalButton(
                onClick = vm::claimAllPass,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("pass-claim-all"),
            ) { Text("全部領取（${pass.claimable}）") }
        }
    }
}

@Composable
private fun WeeklyGoalsCard(vm: GameViewModel, pass: PassUi) {
    AppCard(Modifier.testTag("pass-weekly")) {
        SectionTitle("本週目標") {
            Text(
                if (pass.daysToRefresh <= 1) "明天更新" else "${pass.daysToRefresh} 天後更新",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        pass.goals.forEach { g ->
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("weekly-${g.progress.goal.name}")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.progress.goal.title, style = MaterialTheme.typography.bodyLarge)
                        HelpText("${g.progress.shown} / ${g.progress.goal.target}・${WeeklyGoals.POINTS} 點")
                    }
                    when {
                        g.claimed -> Text("已領取", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        g.progress.done -> FilledTonalButton(
                            onClick = { vm.claimWeeklyGoal(g.progress.goal) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.heightIn(min = TouchTarget).testTag("weekly-claim-${g.progress.goal.name}"),
                        ) { Text("領取") }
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
                TrackRewards("免費", MonthlyPass.free(tier, pass.month))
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
                TrackRewards("豪華", MonthlyPass.premium(tier, pass.month))
                TrackAction(reached, tier in pass.premiumClaimed, owned = pass.premium, tag = "pass-plus-$tier") { vm.claimPassTier(tier, true) }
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
private fun TrackAction(reached: Boolean, claimed: Boolean, owned: Boolean, tag: String, onClaim: () -> Unit) {
    when {
        claimed -> Text("已領取", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        !owned -> Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(Glyph.LOCK, contentDescription = null, size = IconSize.sm, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(Spacing.xs))
            Text("開通豪華版", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        reached -> TextButton(onClick = onClaim, modifier = Modifier.heightIn(min = TouchTarget).testTag(tag)) { Text("領取") }
        else -> Unit
    }
}

@Composable
fun PassRewardDialog(lines: List<String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("通行證獎勵") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), modifier = Modifier.testTag("pass-reward")) {
                lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                HelpText("道具和建物已放進背包")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = TouchTarget).testTag("pass-reward-ok")) { Text("好") }
        },
    )
}
