package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandsurvival.app.domain.StoryScene

private val Night = Color(0xFF0B1426)
private val Sea = Color(0xFF123A5C)
private val Paper = Color(0xFFF7EBD3)
private val Gold = Color(0xFFFFCF4D)

/**
 * The first page when nobody is signed in: the island at dusk, then Google sign-in (with an optional invite code for a new account), or play without an account.
 */
@Composable
fun LoginScreen(vm: GameViewModel) {
    val context = LocalContext.current
    var invite by rememberSaveable { mutableStateOf("") }
    val busy = vm.cloudBusy

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Night, Sea)))
            .testTag("login"),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            // The island, moving gently (the same pixel scene as the end of the story).
            StoryScenePicture(StoryScene.NAMING, animate = !LocalReducedMotion.current, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            Text(
                tr("孤島求生", "Island Survival"),
                color = Paper,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() },
            )
            Text(tr("專注，讓你的島活下去", "Focus, and keep your island alive"), color = Paper.copy(alpha = 0.75f), fontSize = 16.sp)
            Spacer(Modifier.height(28.dp))

            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vm.googleReady) {
                    // A friend's code, sent with the first sign-in (a brand-new Google account).
                    OutlinedTextField(
                        value = invite,
                        onValueChange = { invite = it.take(16) },
                        singleLine = true,
                        label = { Text(tr("邀請碼（選填）", "Invite code (optional)")) },
                        supportingText = { Text(tr("第一次登入、建立帳號時才能填", "Only when signing in for the first time")) },
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("login-invite"),
                    )
                    Button(
                        onClick = { vm.signInWithGoogle(context, invite) },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1F1F)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("login-google"),
                    ) {
                        GoogleMark()
                        Spacer(Modifier.size(12.dp))
                        Text(tr("使用 Google 帳號登入", "Sign in with Google"), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    SignInConsent(text = Paper.copy(alpha = 0.7f), link = Gold)
                } else {
                    Text(tr("這個版本沒有設定登入，可以直接玩。", "Sign-in isn’t set up in this build. You can play right away."), color = Paper.copy(alpha = 0.7f), fontSize = 14.sp)
                }

                if (busy) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = Gold, strokeWidth = 3.dp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            TextButton(onClick = vm::skipLogin, enabled = !busy, modifier = Modifier.testTag("login-skip")) {
                Text(tr("先不登入，直接玩", "Play without signing in"), color = Paper.copy(alpha = 0.8f), fontSize = 15.sp)
            }
            Text(
                tr("不登入也能完整遊玩，之後可在設定登入備份", "Everything works without an account; sign in later in Settings to back up"),
                color = Paper.copy(alpha = 0.5f),
                fontSize = 12.sp,
                modifier = Modifier.widthIn(max = 420.dp),
            )
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Paper, unfocusedTextColor = Paper,
    focusedLabelColor = Gold, unfocusedLabelColor = Paper.copy(alpha = 0.7f),
    focusedBorderColor = Gold, unfocusedBorderColor = Paper.copy(alpha = 0.35f),
    cursorColor = Gold,
    focusedSupportingTextColor = Paper.copy(alpha = 0.6f), unfocusedSupportingTextColor = Paper.copy(alpha = 0.5f),
)

/** The four-colour "G", drawn as quarters of a ring. */
@Composable
private fun GoogleMark() {
    androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
        val stroke = size.width * 0.22f
        val inset = stroke / 2f
        val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val tl = androidx.compose.ui.geometry.Offset(inset, inset)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
        drawArc(Color(0xFFEA4335), 200f, 110f, false, tl, arc, style = style)
        drawArc(Color(0xFFFBBC05), 140f, 60f, false, tl, arc, style = style)
        drawArc(Color(0xFF34A853), 50f, 90f, false, tl, arc, style = style)
        drawArc(Color(0xFF4285F4), -40f, 90f, false, tl, arc, style = style)
        drawRect(Color(0xFF4285F4), androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f - stroke / 2f), androidx.compose.ui.geometry.Size(size.width / 2f - inset + stroke / 2f, stroke))
    }
}
