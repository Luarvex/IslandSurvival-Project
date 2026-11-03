package com.islandrebirth.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.FocusStatus
import com.islandrebirth.app.domain.PlayerState
import com.islandrebirth.app.domain.Progression

@Composable
fun Header(title: String, onBack: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack) { Text("‹ 返回", fontSize = 16.sp) }
        } else {
            Box(Modifier.width(12.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SectionCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(10.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(Color(0x55000000)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(10.dp)
                .background(color),
        )
    }
}

@Composable
fun StatsBar(p: PlayerState) {
    val level = Progression.levelFor(p.xp)
    Surface(color = IslandColors.OceanDeep, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lv $level", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = IslandColors.Sand)
                Box(Modifier.width(10.dp))
                Bar(Progression.progress(p.xp), IslandColors.Sand, Modifier.weight(1f))
                Box(Modifier.width(10.dp))
                Text("💰 ${p.coins}", fontWeight = FontWeight.Bold, color = IslandColors.Coin)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("HP", fontWeight = FontWeight.Bold, color = IslandColors.Hp)
                Box(Modifier.width(10.dp))
                val hpColor = when {
                    p.hp < EconomyRules.HP_FIRE_BELOW -> IslandColors.Hp
                    p.hp < EconomyRules.HP_SMOKE_BELOW -> IslandColors.Warn
                    else -> IslandColors.HpOk
                }
                Bar(p.hp / EconomyRules.HP_MAX.toFloat(), hpColor, Modifier.weight(1f))
                Box(Modifier.width(10.dp))
                Text("${p.hp}/${EconomyRules.HP_MAX}", color = IslandColors.TextDim, fontSize = 13.sp)
            }
        }
    }
}

fun statusLabel(status: FocusStatus): String = when (status) {
    FocusStatus.COMPLETED -> "完成"
    FocusStatus.UNVERIFIED -> "完成（未完整驗證）"
    FocusStatus.ABANDONED -> "放棄"
    FocusStatus.EMERGENCY -> "緊急退出"
    FocusStatus.RUNNING -> "進行中"
    FocusStatus.PAUSED -> "暫停中"
}

fun formatMs(ms: Long): String {
    val total = (ms + 999) / 1000
    return "%02d:%02d".format(total / 60, total % 60)
}

fun signed(n: Int) = if (n > 0) "+$n" else "$n"
