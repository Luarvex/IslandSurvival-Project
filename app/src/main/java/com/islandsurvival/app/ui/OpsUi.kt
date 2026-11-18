package com.islandsurvival.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.AccountBan

// ---- 0.85.2: 停權、限時活動 (docs/supabase/ops.sql) ----------------------------------------------

/** A full ban: the whole app is this page until it ends (the server refuses uploads meanwhile). */
@Composable
fun BanScreen(ban: AccountBan) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).testTag("ban-screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            GlyphIcon(Glyph.SHIELD, contentDescription = null, size = IconSize.xl, tint = MaterialTheme.colorScheme.error)
            Text(
                ban.title,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(ban.body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** On the friends card while social features are banned. */
@Composable
fun SocialBanNotice(ban: AccountBan) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("social-ban"),
    ) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(ban.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(ban.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

/** The HUD pill for the admins' events on now; tap it for what they are and when they end. */
@Composable
fun LiveEventPill(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(50),
        modifier = Modifier.widthIn(max = 240.dp).testTag("live-event"),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 32.dp).padding(horizontal = Spacing.md, vertical = Spacing.xs + 2.dp),
        )
    }
}
