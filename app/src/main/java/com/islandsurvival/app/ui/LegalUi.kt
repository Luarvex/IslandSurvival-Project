package com.islandsurvival.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.tr

/** The terms of service and privacy policy pages (gradle.properties termsUrl / privacyPolicyUrl). */
object LegalLinks {
    val terms: String get() = com.islandsurvival.app.BuildConfig.TERMS_URL
    val privacy: String get() = com.islandsurvival.app.BuildConfig.PRIVACY_URL
    /** The closed-test feedback form (Google Forms), shown in 關於 while it is set. */
    val testForm: String get() = com.islandsurvival.app.BuildConfig.TEST_FORM_URL

    fun open(context: android.content.Context, url: String) {
        if (url.isBlank()) return
        runCatching {
            context.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

/** Under a sign-in button: signing in means agreeing to the terms and the privacy policy. */
@Composable
fun SignInConsent(text: Color, link: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth().testTag("legal-consent"), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            tr("登入即表示你已閱讀並同意", "By signing in, you agree to the"),
            color = text,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            LegalLink(tr("服務條款", "Terms of Service"), link, "legal-terms") { LegalLinks.open(context, LegalLinks.terms) }
            Text(tr("與", "and"), color = text, fontSize = 12.sp)
            LegalLink(tr("隱私權政策", "Privacy Policy"), link, "legal-privacy") { LegalLinks.open(context, LegalLinks.privacy) }
        }
    }
}

@Composable
private fun LegalLink(label: String, color: Color, tag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.testTag(tag)) {
        Text(label, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)
    }
}
