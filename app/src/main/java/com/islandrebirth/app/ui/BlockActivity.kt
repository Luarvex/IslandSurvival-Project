package com.islandrebirth.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.islandrebirth.app.MainActivity
import com.islandrebirth.app.domain.BlockPolicy
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.platform.AndroidTimeSource
import com.islandrebirth.app.platform.BlockStateStore
import kotlinx.coroutines.delay

/** Shown on top when a sealed app is opened during a focus session. */
class BlockActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PACKAGE = "pkg"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val time = AndroidTimeSource(this)
        val store = BlockStateStore(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        setContent {
            IslandTheme {
                val pkg = intent.getStringExtra(EXTRA_PACKAGE)
                val label = remember(pkg) { appLabel(pkg) }
                var remaining by remember { mutableLongStateOf(BlockPolicy.remainingMs(store.read(), time.now())) }
                LaunchedEffect(Unit) {
                    while (true) {
                        remaining = BlockPolicy.remainingMs(store.read(), time.now())
                        delay(500)
                    }
                }
                Surface(color = IslandColors.Ocean, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.size(120.dp)) { SpriteIcon(BuildingType.HUT, Modifier.fillMaxSize()) }
                        Text("🔒 $label 封印中", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = IslandColors.Sand, textAlign = TextAlign.Center)
                        if (remaining > 0) {
                            Text("專注還剩", color = IslandColors.TextDim)
                            Text(formatMs(remaining), fontSize = 48.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        } else {
                            Text("專注時間已經結束，回島上領獎吧！", color = IslandColors.HpOk)
                        }
                        Text(
                            "這次打開已經被擋下，不會扣 HP。\n真的需要用的話，回到專注畫面按「暫停」（每場 2 次）或「緊急退出」。",
                            color = IslandColors.TextDim, fontSize = 14.sp, textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = ::backToFocus,
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) { Text("回到專注", fontSize = 17.sp) }
                        OutlinedButton(onClick = ::goHome, modifier = Modifier.fillMaxWidth()) { Text("回主畫面") }
                    }
                }
            }
        }
    }

    private fun appLabel(pkg: String?): String {
        if (pkg == null) return "這個 App"
        return runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
    }

    private fun backToFocus() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
