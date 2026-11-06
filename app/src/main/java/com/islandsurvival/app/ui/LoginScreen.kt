package com.islandsurvival.app.ui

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
import com.islandsurvival.app.domain.AccountRules
import com.islandsurvival.app.domain.StoryScene

private val Night = Color(0xFF0B1426)
private val Sea = Color(0xFF123A5C)
private val Paper = Color(0xFFF7EBD3)
private val Gold = Color(0xFFFFCF4D)

/**
 * The first page when nobody is signed in: the island at dusk, then Google, username +
 * password (sign in or sign up), or play without an account.
 */
@Composable
fun LoginScreen(vm: GameViewModel) {
    val context = LocalContext.current
    var registering by rememberSaveable { mutableStateOf(false) }
    var showForm by rememberSaveable { mutableStateOf(!vm.googleReady) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var question by rememberSaveable { mutableStateOf<String?>(null) }
    var answer by rememberSaveable { mutableStateOf("") }
    var forgot by rememberSaveable { mutableStateOf(false) }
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
                "孤島求生",
                color = Paper,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.semantics { heading() },
            )
            Text("專注，讓你的島活下去", color = Paper.copy(alpha = 0.75f), fontSize = 16.sp)
            Spacer(Modifier.height(28.dp))

            Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (vm.googleReady) {
                    Button(
                        onClick = { vm.signInWithGoogle(context) },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1F1F)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("login-google"),
                    ) {
                        GoogleMark()
                        Spacer(Modifier.size(12.dp))
                        Text("使用 Google 帳號登入", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (!showForm) {
                        OutlinedButton(
                            onClick = { showForm = true },
                            enabled = !busy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("login-show-password"),
                        ) { Text("使用帳號密碼", fontSize = 16.sp) }
                    }
                }

                if (showForm) {
                    if (vm.googleReady) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HorizontalDivider(Modifier.weight(1f), color = Paper.copy(alpha = 0.2f))
                            Text("或使用帳號密碼", color = Paper.copy(alpha = 0.6f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp))
                            HorizontalDivider(Modifier.weight(1f), color = Paper.copy(alpha = 0.2f))
                        }
                    }
                    // 登入 / 註冊 switch
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f)).padding(4.dp),
                    ) {
                        listOf(false to "登入", true to "註冊新帳號").forEach { (reg, label) ->
                            val on = registering == reg
                            TextButton(
                                onClick = { registering = reg },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.textButtonColors(
                                    containerColor = if (on) Gold else Color.Transparent,
                                    contentColor = if (on) Color(0xFF3B2A12) else Paper,
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag(if (reg) "login-mode-register" else "login-mode-sign-in"),
                            ) { Text(label, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
                        }
                    }
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.take(20) },
                        singleLine = true,
                        label = { Text("帳號") },
                        supportingText = { Text(if (registering) AccountRules.USERNAME_HINT + "；註冊後不能更改" else " ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("login-username"),
                    )
                    if (registering) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(AccountRules.DISPLAY_NAME_MAX) },
                            singleLine = true,
                            label = { Text("暱稱") },
                            supportingText = { Text("顯示給其他人看的名字，最多 ${AccountRules.DISPLAY_NAME_MAX} 個字") },
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("login-display-name"),
                        )
                    }
                    PasswordField(
                        password, { password = it }, "密碼", "login-password",
                        supporting = if (registering) "至少 ${AccountRules.MIN_PASSWORD} 個字，要有英文字母和數字" else null,
                        colors = fieldColors(),
                    )
                    if (registering) {
                        PasswordField(confirm, { confirm = it }, "再輸入一次密碼", "login-confirm", colors = fieldColors())
                        Text("安全提問（忘記密碼時用來重設）", color = Paper.copy(alpha = 0.8f), fontSize = 14.sp)
                        SecurityQuestionPicker(question, { question = it }, contentColor = Paper, tag = "login-question")
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { answer = it.take(60) },
                            singleLine = true,
                            label = { Text("答案") },
                            supportingText = { Text("不分大小寫；請記好，別告訴別人") },
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("login-answer"),
                        )
                    }
                    if (registering) {
                        OutlinedTextField(
                            value = invite,
                            onValueChange = { invite = it.take(16) },
                            singleLine = true,
                            label = { Text("邀請碼（選填）") },
                            supportingText = { Text("朋友給你的推薦碼；只有註冊時能填") },
                            colors = fieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("login-invite"),
                        )
                    }
                    Button(
                        onClick = {
                            if (registering) vm.signUpWithPassword(username, displayName, password, confirm, question, answer, invite)
                            else vm.signInWithPassword(username, password)
                        },
                        enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3B2A12)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("login-submit"),
                    ) { Text(if (registering) "註冊並登入" else "登入", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    if (!registering) {
                        TextButton(onClick = { forgot = true }, enabled = !busy, modifier = Modifier.testTag("login-forgot")) {
                            Text("忘記密碼？", color = Paper.copy(alpha = 0.8f))
                        }
                    }
                }

                if (busy) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = Gold, strokeWidth = 3.dp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            TextButton(onClick = vm::skipLogin, enabled = !busy, modifier = Modifier.testTag("login-skip")) {
                Text("先不登入，直接玩", color = Paper.copy(alpha = 0.8f), fontSize = 15.sp)
            }
            if (forgot) ForgotPasswordDialog(vm, username) { forgot = false }
            Text(
                "不登入也能完整遊玩，島嶼只存在這支手機；之後可以在設定登入，把島備份到雲端。",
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
