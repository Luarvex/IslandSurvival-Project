package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.HpRules
import com.islandsurvival.app.domain.LevelRewards
import com.islandsurvival.app.domain.Progression
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What one settlement's level-up brought: the new level and the gifts for every level reached. */
data class LevelUpUi(
    val from: Int,
    val to: Int,
    val coins: Int,
    val flags: Int,
    val maxHpGain: Int,
    /** The random items the level-ups gave, with how many of each (from the settlement). */
    val items: List<Pair<com.islandsurvival.app.domain.ShopItem, Int>> = emptyList(),
    val diamonds: Int = 0,
    val hungerGain: Int = 0,
    /** The 島主月卡 bonus was included. */
    val member: Boolean = false,
) {
    /** What the level-ups actually gave (coins, flags, diamonds, items, the extra max HP and hunger cap). */
    fun with(gifts: List<com.islandsurvival.app.domain.LevelUpGift>): LevelUpUi = if (gifts.isEmpty()) this else copy(
        coins = gifts.sumOf { it.coins },
        flags = gifts.sumOf { it.flags },
        items = gifts.flatMap { it.items },
        diamonds = gifts.sumOf { it.diamonds },
        maxHpGain = maxHpGain + gifts.sumOf { it.maxHp },
        hungerGain = hungerGain + gifts.sumOf { it.hungerCap },
        member = gifts.any { it.member },
    )

    companion object {
        /** null when [xpBefore] → [xpAfter] reaches no new level. */
        fun of(xpBefore: Int, xpAfter: Int, withGifts: Boolean = true): LevelUpUi? {
            val levels = LevelRewards.reached(xpBefore, xpAfter)
            if (levels.isEmpty()) return null
            val from = Progression.levelFor(xpBefore)
            return LevelUpUi(
                from = from,
                to = levels.last,
                coins = if (withGifts) levels.sumOf { LevelRewards.coins(it) } else 0,
                flags = if (withGifts) levels.sumOf { LevelRewards.flags(it) } else 0,
                maxHpGain = HpRules.max(levels.last) - HpRules.max(from),
                hungerGain = com.islandsurvival.app.domain.HungerRules.max(levels.last) - com.islandsurvival.app.domain.HungerRules.max(from),
            )
        }
    }
}

/**
 * The level-up celebration, over everything: a burst of rays and sparks, the star springing in,
 * the new level, then the gifts one after another. A tap anywhere (or back) closes it. With
 * "remove animations" on, it simply appears.
 */
@Composable
fun LevelUpOverlay(ui: LevelUpUi, onDismiss: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val game = LocalGameTokens.current
    val scrim = remember { Animatable(if (reduced) 1f else 0f) }
    val burst = remember { Animatable(if (reduced) 1f else 0f) }
    val star = remember { Animatable(if (reduced) 1f else 0f) }
    val title = remember { Animatable(if (reduced) 1f else 0f) }
    val gifts = remember { List(4) { Animatable(if (reduced) 1f else 0f) } }

    LaunchedEffect(ui) {
        if (reduced) return@LaunchedEffect
        launch { scrim.animateTo(1f, tween(220)) }
        launch { burst.animateTo(1f, tween(1_400, easing = FastOutSlowInEasing)) }
        launch { star.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow)) }
        delay(260)
        launch { title.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)) }
        delay(320)
        gifts.forEach { g ->
            launch { g.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) }
            delay(140)
        }
    }
    BackHandler(onBack = onDismiss)

    // Slow turn of the rays behind the star, for as long as the overlay is up.
    val spin by if (reduced) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "levelup").animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
            label = "spin",
        )
    }

    // Always on the dark scrim, so one bright gold works in both themes.
    val rayColor = Gold
    val sparkColors = listOf(Gold, game.coin, MaterialTheme.colorScheme.primary, Color.White)
    Box(
        Modifier
            .fillMaxSize()
            .testTag("level-up")
            .background(Color.Black.copy(alpha = 0.62f * scrim.value))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp).widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = center
                    val r = size.minDimension / 2
                    val b = burst.value
                    // Rays: fade in, then stay faint while they turn.
                    rotate(spin, c) {
                        val rays = 12
                        for (i in 0 until rays) {
                            val a = (2 * PI * i / rays).toFloat()
                            val len = r * (0.55f + 0.45f * b)
                            drawLine(
                                rayColor.copy(alpha = 0.35f * scrim.value),
                                start = c + Offset(cos(a), sin(a)) * (r * 0.32f),
                                end = c + Offset(cos(a), sin(a)) * len,
                                strokeWidth = 10.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            )
                        }
                    }
                    // Sparks: fly out once and fade.
                    if (b < 1f) {
                        val sparks = 22
                        for (i in 0 until sparks) {
                            val a = (2 * PI * i / sparks + i * 0.37).toFloat()
                            val speed = 0.6f + (i * 7 % 5) / 10f
                            val d = r * (0.25f + 0.85f * b * speed)
                            drawCircle(
                                sparkColors[i % sparkColors.size].copy(alpha = (1f - b).coerceIn(0f, 1f)),
                                radius = (3 + i % 3).dp.toPx(),
                                center = c + Offset(cos(a), sin(a)) * d,
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .size(112.dp)
                        .scale(star.value)
                        .rotate((1f - star.value) * -90f),
                    contentAlignment = Alignment.Center,
                ) {
                    BadgeIcon(Badge.STAR, contentDescription = null, size = 112.dp)
                }
            }
            Column(
                Modifier.graphicsLayer {
                    alpha = title.value.coerceIn(0f, 1f)
                    translationY = (1f - title.value) * 24.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    tr("升級了！", "Level up!"),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    "Lv ${ui.to}",
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Black,
                    color = Gold,
                    modifier = Modifier.testTag("level-up-level"),
                )
                if (ui.to - ui.from > 1) {
                    Text(tr("連升 ${ui.to - ui.from} 級（Lv ${ui.from} → Lv ${ui.to}）", "Up ${ui.to - ui.from} levels (Lv ${ui.from} → Lv ${ui.to})"), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                }
                if (ui.member) {
                    Text(tr("島主月卡加成", "Membership bonus"), style = MaterialTheme.typography.labelLarge, color = Gold, modifier = Modifier.testTag("level-up-member"))
                }
            }
            Spacer(Modifier.height(Spacing.lg))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (ui.coins > 0) GiftChip(Badge.MONEY, tr("金幣 +${ui.coins}", "Coins +${ui.coins}"), gifts[0].value)
                if (ui.diamonds > 0) GiftChip(Badge.DIAMOND, tr("鑽石 +${ui.diamonds}", "Diamonds +${ui.diamonds}"), gifts[0].value)
                if (ui.flags > 0) GiftChip(Badge.FLAG, tr("開拓旗 +${ui.flags}", "Flags +${ui.flags}"), gifts[1].value)
                if (ui.maxHpGain > 0) GiftChip(Badge.HEART, tr("HP 上限 +${ui.maxHpGain}", "Max HP +${ui.maxHpGain}"), gifts[2].value)
                if (ui.hungerGain > 0) GiftChip(Badge.SPROUT, tr("土地養分上限 +${ui.hungerGain}", "Soil nutrient cap +${ui.hungerGain}"), gifts[2].value)
                ui.items.groupBy({ it.first }, { it.second }).forEach { (item, counts) ->
                    GiftChip(itemBadge(item), "${item.label} ×${counts.sum()}", gifts[3].value)
                }
            }
            Spacer(Modifier.height(Spacing.xl))
            Button(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.heightIn(min = TouchTarget).alpha(gifts.last().value.coerceIn(0f, 1f)).testTag("level-up-ok"),
            ) { Text(tr("太好了", "Great")) }
        }
    }
}

private val Gold = Color(0xFFFFCF4D)

@Composable
private fun GiftChip(badge: Badge, label: String, progress: Float) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .scale(0.6f + 0.4f * progress)
            .alpha(progress.coerceIn(0f, 1f)),
    ) {
        Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(badge, contentDescription = null, size = IconSize.sm)
            Spacer(Modifier.width(Spacing.xs))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}
