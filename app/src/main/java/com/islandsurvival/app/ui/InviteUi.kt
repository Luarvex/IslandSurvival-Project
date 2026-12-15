package com.islandsurvival.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag

/** 1.0.0: shares an invite (團隊, 讀書室, 好友) as plain text with the code or player ID; no link. */
@Composable
fun ShareCodeButton(label: String, text: String, chooserTitle: String, tag: String) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            runCatching { context.startActivity(Intent.createChooser(send, chooserTitle)) }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget).testTag("$tag-share"),
    ) { Text(label, maxLines = 1) }
}
