package com.islandsurvival.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Exp
import com.islandsurvival.app.domain.ExpText
import com.islandsurvival.app.domain.ExpUi
import com.islandsurvival.app.domain.ExpVault
import com.islandsurvival.app.domain.studyTr

private fun coins(n: Int) = "%,d".format(java.util.Locale.ROOT, n)

@Composable
private fun VaultHead(v: ExpVault) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        BadgeIcon(Badge.COIN, contentDescription = null, size = IconSize.lg)
        Text(studyTr("寶庫 ${coins(v.coins)} 金幣", "Vault: ${coins(v.coins)} coins"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.testTag("exp-vault-coins"))
    }
}

private fun today(v: ExpVault) = studyTr("今天專注 ${v.minutesToday} / ${Exp.VAULT_MINUTES} 分鐘", "${v.minutesToday} / ${Exp.VAULT_MINUTES} minutes today")

/** Above the start button: the vault, tonight, and what this session would change. */
@Composable
internal fun ExpVaultFrame(v: ExpVault, minutes: Int) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("exp-frame-before")) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            VaultHead(v)
            Text(ExpText.tonight(v), style = MaterialTheme.typography.bodyLarge)
            if (!v.over) Text(ExpText.before(v.ui, minutes, v.gain(minutes)).orEmpty(), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** On the quests page: the same, with the days so far and the rules. */
@Composable
internal fun ExpVaultCard(v: ExpVault) {
    AppCard(Modifier.testTag("exp-vault")) {
        VaultHead(v)
        Text(ExpText.tonight(v), style = MaterialTheme.typography.bodyLarge)
        if (!v.over) Text(today(v), style = MaterialTheme.typography.bodyLarge)
        ExpText.last(v)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        VaultChart(v)
        HelpText(ExpText.rule(v.ui) + ExpText.common)
    }
}

/** The coins after each midnight, over the whole two weeks. The numbers are in the text above it. */
@Composable
private fun VaultChart(v: ExpVault) {
    val line = MaterialTheme.colorScheme.tertiary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = Spacing.sm)) {
        fun at(i: Int) = Offset(size.width * i / Exp.VAULT_DAYS, size.height * (1f - v.after(i).toFloat() / Exp.VAULT_TOTAL))
        for (y in listOf(0f, size.height)) drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        val path = Path().apply { (0..v.settled).forEach { i -> at(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(line, 5.dp.toPx(), at(v.settled))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        HelpText(studyTr("開始", "Start"))
        HelpText(if (v.over) studyTr("結束", "End") else studyTr("第 ${v.settled + 1} 天，共 ${Exp.VAULT_DAYS} 天", "Day ${v.settled + 1} of ${Exp.VAULT_DAYS}"))
    }
}

/** Once, when the group begins. It can't be tapped away by accident. */
@Composable
internal fun ExpVaultIntro(ui: ExpUi, onSeen: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(ExpText.introTitle(ui)) },
        text = { Text(listOf(ExpText.intro(ui), ExpText.rule(ui), ExpText.common).joinToString("\n\n")) },
        confirmButton = { TextButton(onClick = onSeen, modifier = Modifier.testTag("exp-vault-intro-ok")) { Text(studyTr("知道了", "Got it")) } },
    )
}
