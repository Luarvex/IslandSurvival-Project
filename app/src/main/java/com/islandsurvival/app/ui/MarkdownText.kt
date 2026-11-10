package com.islandsurvival.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.Markdown
import com.islandsurvival.app.domain.MdBlock

/** An announcement written in Markdown ([Markdown]), drawn with the app's type scale. */
@Composable
fun MarkdownText(md: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge) {
    val blocks = remember(md) { Markdown.parse(md) }
    val link = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val type = MaterialTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> MdText(
                    styled(b.text, link, codeBg),
                    style = when (b.level) {
                        1 -> type.titleLarge
                        2 -> type.titleMedium
                        else -> type.titleSmall
                    },
                    fontWeight = FontWeight.Bold,
                )
                is MdBlock.Paragraph -> MdText(styled(b.text, link, codeBg), style = style)
                is MdBlock.Item -> Row {
                    Text(b.number?.let { "$it." } ?: "•", style = style, modifier = Modifier.width(24.dp))
                    MdText(styled(b.text, link, codeBg), style = style, modifier = Modifier.weight(1f))
                }
                is MdBlock.Quote -> Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline),
                    )
                    MdText(
                        styled(b.text, link, codeBg),
                        style = style,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = Spacing.sm),
                    )
                }
                is MdBlock.Code -> Text(
                    b.text,
                    style = type.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth().background(codeBg, MaterialTheme.shapes.small).padding(Spacing.sm),
                )
                MdBlock.Rule -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

private const val URL_TAG = "url"

/** A block's text; tapping a link opens it in the browser. */
@Composable
private fun MdText(
    text: AnnotatedString,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    if (text.getStringAnnotations(URL_TAG, 0, text.length).isEmpty()) {
        Text(text, style = style, color = color, fontWeight = fontWeight, modifier = modifier)
        return
    }
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    var layout by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    Text(
        text,
        style = style,
        color = color,
        fontWeight = fontWeight,
        onTextLayout = { layout = it },
        modifier = modifier.pointerInput(text) {
            detectTapGestures { pos ->
                val at = layout?.getOffsetForPosition(pos) ?: return@detectTapGestures
                text.getStringAnnotations(URL_TAG, at, at).firstOrNull()?.let { runCatching { uri.openUri(it.item) } }
            }
        },
    )
}

/** Bold, italic, code and links of one block. */
private fun styled(text: String, link: Color, codeBg: Color): AnnotatedString = buildAnnotatedString {
    Markdown.inline(text).forEach { s ->
        val span = SpanStyle(
            fontWeight = if (s.bold) FontWeight.Bold else null,
            fontStyle = if (s.italic) FontStyle.Italic else null,
            fontFamily = if (s.code) FontFamily.Monospace else null,
            background = if (s.code) codeBg else Color.Unspecified,
        )
        if (s.link != null) {
            // A plain annotation plus a tap handler (LinkAnnotation keeps Compose 1.11 beta from going idle).
            pushStringAnnotation(URL_TAG, s.link)
            withStyle(span.merge(SpanStyle(color = link, textDecoration = TextDecoration.Underline))) { append(s.text) }
            pop()
        } else {
            withStyle(span) { append(s.text) }
        }
    }
}
