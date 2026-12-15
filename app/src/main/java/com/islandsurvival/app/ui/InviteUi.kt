package com.islandsurvival.app.ui

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.islandsurvival.app.domain.tr

/**
 * 1.0.0: an invite (團隊, 讀書室, 好友) as a link to share, or a QR code to scan with a phone camera.
 * The link is https://islandsurvival.luarvex.com/join/… (domain/StudyRoom.kt's JoinLink): it opens
 * the app when installed, and otherwise a page saying how to get it.
 */
@Composable
fun InviteButtons(text: String, url: String, chooserTitle: String, qrTitle: String, qrHint: String, tag: String) {
    val context = LocalContext.current
    var qr by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        OutlinedButton(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text + url)
                runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
            },
            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("$tag-share"),
        ) { Text(tr("分享連結", "Share link"), maxLines = 1) }
        OutlinedButton(
            onClick = { qr = true },
            modifier = Modifier.weight(1f).heightIn(min = TouchTarget).testTag("$tag-qr"),
        ) { Text(tr("QR code", "QR code"), maxLines = 1) }
    }
    if (qr) {
        AlertDialog(
            onDismissRequest = { qr = false },
            title = { Text(qrTitle) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md), modifier = Modifier.fillMaxWidth()) {
                    QrCode(url, Modifier.size(240.dp).testTag("$tag-qr-code"))
                    Text(qrHint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text + url)
                    runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
                }) { Text(tr("分享連結", "Share link")) }
            },
            dismissButton = { TextButton(onClick = { qr = false }, modifier = Modifier.testTag("$tag-qr-close")) { Text(tr("關閉", "Close")) } },
        )
    }
}

/** A QR code of [content], black on white with a quiet zone (scannable in dark mode too). */
@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val bitmap = remember(content) { qrBitmap(content) }
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp)
            .semantics { contentDescription = tr("邀請 QR code", "Invite QR code") },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, filterQuality = FilterQuality.None, contentScale = androidx.compose.ui.layout.ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            Text(content, style = MaterialTheme.typography.bodySmall, color = Color.Black)
        }
    }
}

/** One pixel per module; scaled up without smoothing. Null if it can't be encoded. */
internal fun qrBitmap(content: String): ImageBitmap? = runCatching {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(
        content, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
        mapOf(
            com.google.zxing.EncodeHintType.MARGIN to 0,
            com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
        ),
    )
    val w = m.width
    val h = m.height
    val px = IntArray(w * h) { i -> if (m.get(i % w, i / w)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    android.graphics.Bitmap.createBitmap(px, w, h, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()
