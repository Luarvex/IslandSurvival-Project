package com.islandsurvival.app.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.FocusStatus

/**
 * Content block used by every tab. Flat on purpose: a tonal fill and a hairline, no drop shadow,
 * so a screen full of cards reads as one calm sheet instead of a stack of floating boxes.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = color),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md), content = content)
    }
}

/**
 * Lets a child reach [horizontal] past its parent's padding on both sides, e.g. a list item that
 * spans a card edge to edge while its text stays aligned with the card's other content.
 */
fun Modifier.bleed(horizontal: Dp): Modifier = layout { measurable, constraints ->
    val extra = horizontal.roundToPx() * 2
    val widened = if (constraints.hasBoundedWidth) {
        constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra)
    } else {
        constraints
    }
    val placeable = measurable.measure(widened)
    val width = (placeable.width - extra).coerceIn(constraints.minWidth, constraints.maxWidth)
    layout(width, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // A short accent tick in front of every section: the one repeated mark of the look.
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(Spacing.sm))
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke(this)
    }
}

/**
 * Tab / page header: a Material 3 top app bar. Tabs put it inside their padded list and pass
 * `Modifier.bleed(Spacing.lg)` so the title lines up with the cards below.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    TopAppBar(
        title = {
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) { GlyphIcon(Glyph.BACK, contentDescription = "返回") }
            }
        },
        windowInsets = WindowInsets(0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        modifier = modifier,
    )
}

/** Small value chip: coloured badge + value. Used on the map HUD and in cards. */
@Composable
fun StatPill(
    badge: Badge,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .border(1.dp, content.copy(alpha = 0.14f), RoundedCornerShape(50))
            .heightIn(min = 32.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + 2.dp),
    ) {
        BadgeIcon(badge, contentDescription = label, size = IconSize.md)
        Text(value, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

/**
 * Progress bar, full width unless [modifier] sets a width. Regular bars use the expressive wavy
 * indicator; thin ones (the map HUD, under 8dp) stay flat so they read at a glance.
 */
@Composable
fun LinearMeter(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val progress = fraction.coerceIn(0f, 1f)
    if (height >= 8.dp) {
        val px = with(LocalDensity.current) { (height / 2).toPx() }
        LinearWavyProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = track,
            stroke = Stroke(width = px, cap = StrokeCap.Round),
            trackStroke = Stroke(width = px, cap = StrokeCap.Round),
            // Keep it calm: a gentle wave while filling, flat when empty or full.
            amplitude = { p -> if (p <= 0.02f || p >= 0.98f) 0f else 0.6f },
            modifier = modifier.fillMaxWidth().height(height + 6.dp),
        )
    } else {
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Round,
            modifier = modifier.fillMaxWidth().height(height),
        )
    }
}

@Composable
fun ProgressRing(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 8.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    wavelength: Dp = 44.dp,
    content: @Composable () -> Unit = {},
) = ProgressRing({ fraction }, color, modifier, stroke, track, wavelength, content)

/** Same ring, with the fraction read while drawing (no recomposition when it changes every frame). */
@Composable
fun ProgressRing(
    fraction: () -> Float,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 8.dp,
    track: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    /** Length of one ripple; long and shallow so the ring reads as a calm line, not a chain of beads. */
    wavelength: Dp = 44.dp,
    content: @Composable () -> Unit = {},
) {
    val px = with(LocalDensity.current) { stroke.toPx() }
    Box(modifier, contentAlignment = Alignment.Center) {
        // Expressive wavy ring: the filled arc ripples, the track stays smooth.
        CircularWavyProgressIndicator(
            progress = { fraction().coerceIn(0f, 1f) },
            color = color,
            trackColor = track,
            stroke = Stroke(width = px, cap = StrokeCap.Round),
            trackStroke = Stroke(width = px, cap = StrokeCap.Round),
            amplitude = { p -> if (p <= 0.02f || p >= 0.98f) 0f else 0.5f },
            wavelength = wavelength,
            modifier = Modifier.fillMaxSize(),
        )
        content()
    }
}

/**
 * Material 3 list item with a leading icon, title, optional supporting text and a trailing slot.
 * Meant for card content: it reaches the card edges (so a click ripple fills the row) while its
 * text stays aligned with the rest of the card.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    glyph: Glyph? = null,
    glyphTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = glyph?.let {
            {
                Box(
                    Modifier.size(40.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(it, contentDescription = null, tint = glyphTint, size = IconSize.lg) }
            }
        },
        trailingContent = trailing?.let { { it() } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.bleed(Spacing.lg).then(modifier),
    )
}

/** Short muted help text. */
@Composable
fun HelpText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = modifier)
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

/** 1234567 → "1,234,567". */
fun formatAmount(n: Int): String = "%,d".format(n)

enum class Currency { COINS, DIAMONDS }

/**
 * A price shown as a pill: coin or diamond icon and a bold amount with thousands separators.
 * [original] (e.g. the price before a member discount) is shown struck through.
 */
@Composable
fun PriceChip(amount: Int, currency: Currency, modifier: Modifier = Modifier, original: Int? = null, dim: Boolean = false) {
    val tint = when (currency) {
        Currency.COINS -> Color(0xFFFFC83D)
        Currency.DIAMONDS -> Color(0xFF4FC3F7)
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = if (dim) 0.12f else 0.22f),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Row(Modifier.padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            BadgeIcon(if (currency == Currency.COINS) Badge.COIN else Badge.DIAMOND, contentDescription = null, size = 16.dp)
            Spacer(Modifier.width(4.dp))
            if (original != null && original != amount) {
                Text(
                    formatAmount(original),
                    style = MaterialTheme.typography.labelSmall.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                formatAmount(amount),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dim) 0.6f else 1f),
            )
        }
    }
}

/**
 * Quantity picker: − on the left, + on the right, the number in the middle. Tapping the number
 * lets the player type one; it is kept within [range] when they finish.
 */
@Composable
fun QuantityStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    tag: String = "qty",
) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    val focus = LocalFocusManager.current
    fun commit() {
        val v = (text.toIntOrNull() ?: value).coerceIn(range)
        text = v.toString()
        if (v != value) onValueChange(v)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        FilledTonalIconButton(
            onClick = { onValueChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(TouchTarget).testTag("$tag-minus"),
        ) { GlyphIcon(Glyph.MINUS, contentDescription = "減少") }
        OutlinedTextField(
            value = text,
            onValueChange = { t ->
                text = t.filter(Char::isDigit).take(3)
                // Typed numbers apply right away when they are in range; others are clamped on done.
                text.toIntOrNull()?.takeIf { it in range && it != value }?.let(onValueChange)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { commit(); focus.clearFocus() }),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .width(96.dp)
                .onFocusChanged { if (!it.isFocused) commit() }
                .semantics { contentDescription = "數量" }
                .testTag("$tag-value"),
        )
        FilledTonalIconButton(
            onClick = { onValueChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(TouchTarget).testTag("$tag-plus"),
        ) { GlyphIcon(Glyph.PLUS, contentDescription = "增加") }
    }
}

/**
 * Material 3 Expressive grouped list, as in Android 16's settings: each row is its own tile, a
 * little apart from the next; the group's first and last tiles are rounder at the outer ends.
 * Icons share a circular container and the theme's primary tone.
 */
@Composable
fun ExpressiveListGroup(title: String?, modifier: Modifier = Modifier, content: @Composable ExpressiveGroupScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = Spacing.lg, bottom = Spacing.xs, top = Spacing.sm),
            )
        }
        ExpressiveGroupScope().content()
    }
}

class ExpressiveGroupScope {
    @Composable
    fun Item(
        title: String,
        supporting: String?,
        glyph: Glyph,
        first: Boolean,
        last: Boolean,
        modifier: Modifier = Modifier,
        attention: Boolean = false,
        onClick: () -> Unit,
    ) {
        val c = MaterialTheme.colorScheme
        val big = 24.dp
        val small = 6.dp
        val shape = RoundedCornerShape(
            topStart = if (first) big else small, topEnd = if (first) big else small,
            bottomStart = if (last) big else small, bottomEnd = if (last) big else small,
        )
        val container = c.primaryContainer
        val onContainer = c.onPrimaryContainer
        Surface(
            onClick = onClick,
            shape = shape,
            color = c.surfaceContainerLow,
            border = BorderStroke(1.dp, c.outlineVariant),
            modifier = modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = Spacing.md, vertical = Spacing.md).heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(container),
                    contentAlignment = Alignment.Center,
                ) { GlyphIcon(glyph, contentDescription = null, tint = onContainer, size = IconSize.md) }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (supporting != null) {
                        Text(
                            supporting,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (attention) c.error else c.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlyphIcon(Glyph.CHEVRON, contentDescription = null, size = IconSize.md, tint = c.onSurfaceVariant)
            }
        }
    }
}
