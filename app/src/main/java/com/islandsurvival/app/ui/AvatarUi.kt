package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Avatar
import com.islandsurvival.app.domain.AvatarColour
import com.islandsurvival.app.domain.FaceExtra
import com.islandsurvival.app.domain.HairStyle

/** 設定 → 我的島: dress the island owner who walks around the island. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AvatarCard(vm: GameViewModel) {
    val a = vm.avatar
    AppCard(Modifier.testTag("avatar-card")) {
        SectionTitle(tr("島主外觀", "Island owner’s look")) {
            OutlinedButton(onClick = { vm.updateAvatar(Avatar.random()) }, modifier = Modifier.testTag("avatar-random")) { Text(tr("隨機", "Random")) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            AvatarPreview(a, Modifier.size(112.dp))
            HelpText(tr("你的島主會在島上走來走去。", "Your island owner walks around the island."), Modifier.weight(1f))
        }
        OptionLabel(tr("髮型", "Hair"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            HairStyle.entries.forEach { h ->
                FilterChip(selected = a.hair == h, onClick = { vm.updateAvatar(a.copy(hair = h)) }, label = { Text(h.label) }, modifier = Modifier.testTag("avatar-hair-${h.name}"))
            }
        }
        OptionLabel(tr("髮色", "Hair colour"))
        Swatches(Avatar.HAIR_COLOURS, a.hairColour, "hair-colour") { vm.updateAvatar(a.copy(hairColour = it)) }
        OptionLabel(tr("膚色", "Skin"))
        Swatches(Avatar.SKINS, a.skin, "skin") { vm.updateAvatar(a.copy(skin = it)) }
        OptionLabel(tr("上衣", "Top"))
        Swatches(Avatar.SHIRTS, a.shirt, "shirt") { vm.updateAvatar(a.copy(shirt = it)) }
        OptionLabel(tr("褲子", "Trousers"))
        Swatches(Avatar.PANTS, a.pants, "pants") { vm.updateAvatar(a.copy(pants = it)) }
        OptionLabel(tr("臉上", "Face"))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FaceExtra.entries.forEach { e ->
                FilterChip(selected = a.extra == e, onClick = { vm.updateAvatar(a.copy(extra = e)) }, label = { Text(e.label) }, modifier = Modifier.testTag("avatar-extra-${e.name}"))
            }
        }
    }
}

@Composable
private fun OptionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Swatches(options: List<AvatarColour>, selected: Char, tag: String, onPick: (Char) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        options.forEach { c ->
            val colour = Sprites.palette[c.key] ?: Color.Gray
            val on = c.key == selected
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onPick(c.key) }
                    .semantics { contentDescription = c.label + if (on) tr("（已選）", " (selected)") else "" }
                    .testTag("avatar-$tag-${c.key}"),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = colour,
                    border = if (on) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(if (on) 34.dp else 28.dp),
                ) {}
            }
        }
    }
}

/** The island owner, big, on a little patch of grass. */
@Composable
fun AvatarPreview(a: Avatar, modifier: Modifier = Modifier) {
    val rows = Avatar.rows(a)
    Box(
        modifier.clip(MaterialTheme.shapes.large).background(Color(0xFFDCEFC8)).semantics { contentDescription = tr("島主外觀預覽", "Island owner preview") }.testTag("avatar-preview"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().padding(Spacing.md).size(88.dp)) {
            val px = size.minDimension / (rows.size + 2)
            drawWalker(rows, Offset(size.width / 2f, size.height - px), px, facingRight = true)
        }
    }
}

/**
 * Someone's island owner as a round portrait (0.80.17): friends and neighbours show the look
 * they chose instead of a letter. Null = the default look (their save isn't readable yet).
 */
@Composable
fun OwnerFace(a: Avatar?, modifier: Modifier = Modifier, background: Color = Color(0xFFDCEFC8)) {
    val rows = Avatar.rows(a ?: Avatar())
    Box(modifier.clip(androidx.compose.foundation.shape.CircleShape).background(background), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().padding(2.dp).size(64.dp)) {
            // Head and shoulders: the figure is drawn big and low, so its top half fills the circle.
            val px = size.minDimension / (rows.size * 0.62f)
            drawWalker(rows, Offset(size.width / 2f, size.height + px * rows.size * 0.42f), px, facingRight = true)
        }
    }
}
