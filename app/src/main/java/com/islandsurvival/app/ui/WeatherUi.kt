package com.islandsurvival.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import com.islandsurvival.app.domain.TwCity
import com.islandsurvival.app.domain.Weather
import com.islandsurvival.app.domain.tr

/** The cities as chips, one picked (or none). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherCityChips(selected: TwCity?, onPick: (TwCity) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        TwCity.entries.forEach { c ->
            FilterChip(
                selected = selected == c,
                onClick = { onPick(c) },
                label = { Text(c.label) },
                modifier = Modifier.testTag("weather-city-${c.name}"),
            )
        }
    }
}

/** 0.82.4: asked once — pick a city and the island shows its weather (on screen only). */
@Composable
fun WeatherAskDialog(vm: GameViewModel) {
    var pick by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        modifier = Modifier.buttonSounds().testTag("weather-ask"),
        onDismissRequest = vm::dismissWeatherAsk,
        title = { Text(tr("讓島上跟著真實天氣？", "Real weather on your island?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(tr("選一個城市，島上就會跟著那裡下雨、起霧、出太陽。只是畫面，不影響遊戲數值，也不需要定位權限。", "Pick a city and your island rains, fogs and shines with it. It’s just for looks: no effect on the game, and no location permission."))
                WeatherCityChips(TwCity.from(pick)) { pick = it.name }
                HelpText(tr("之後可以在 設定 → 外觀與音效 更改或關閉。", "Change or turn it off later in Settings → Look & sound."))
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.chooseWeatherCity(TwCity.from(pick)) },
                enabled = pick != null,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.testTag("weather-ask-ok"),
            ) { Text(tr("就這裡", "Use this city")) }
        },
        dismissButton = {
            TextButton(onClick = vm::dismissWeatherAsk, modifier = Modifier.testTag("weather-ask-no")) { Text(tr("不用了", "No thanks")) }
        },
    )
}

/** 設定 → 外觀與音效 → 天氣: the city, or off. */
@Composable
fun WeatherSettingsCard(vm: GameViewModel) {
    AppCard(Modifier.testTag("weather-settings")) {
        SectionTitle(tr("島上的天氣", "Weather on the island"))
        val city = vm.weatherCity
        HelpText(
            when {
                city == null -> tr("已關閉：選一個城市，島上就會跟著那裡的天氣（只有畫面）", "Off: pick a city and your island follows its weather (just for looks)")
                vm.weather != null -> tr("${city.label}：${vm.weather!!.label}（每 30 分鐘更新）", "${city.label}: ${vm.weather!!.label} (updated every 30 min)")
                else -> tr("${city.label}：讀取中，連上網路後就會出現", "${city.label}: loading; it shows once you’re online")
            },
        )
        WeatherCityChips(city) { vm.chooseWeatherCity(it) }
        if (city != null) {
            TextButton(
                onClick = { vm.chooseWeatherCity(null) },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("weather-off"),
            ) { Text(tr("關閉天氣", "Turn weather off")) }
        }
    }
}

/**
 * The weather over the map: rain or drizzle streaks, snowflakes, a fog wash, a grey sky, and
 * lightning now and then in a thunderstorm. It draws only (taps go through to the map). With
 * reduced motion it stands still.
 */
@Composable
fun WeatherLayer(weather: Weather?, animate: Boolean, modifier: Modifier = Modifier) {
    if (weather == null || weather == Weather.CLEAR) return
    val transition = rememberInfiniteTransition(label = "weather")
    val fall by if (animate) {
        transition.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(if (weather == Weather.SNOW) 9_000 else if (weather == Weather.DRIZZLE) 1_400 else 800, easing = LinearEasing), RepeatMode.Restart),
            label = "fall",
        )
    } else remember { mutableStateOf(0.3f) }
    val flashClock by if (animate && weather == Weather.THUNDER) {
        transition.animateFloat(0f, 1f, infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Restart), label = "flash")
    } else remember { mutableStateOf(0.5f) }
    // Fixed scatter: each drop or flake keeps its column and its place in the fall.
    val seeds = remember { List(120) { i -> Pair(((i * 0.6180339887) % 1.0).toFloat(), ((i * 0.7548776662 + 0.31) % 1.0).toFloat()) } }
    Canvas(modifier.fillMaxSize().testTag("weather-layer")) {
        val w = size.width
        val h = size.height
        when (weather) {
            Weather.CLOUDY -> drawRect(Color(0xFF37474F).copy(alpha = 0.10f))
            Weather.OVERCAST -> drawRect(Color(0xFF37474F).copy(alpha = 0.22f))
            Weather.FOG -> drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.38f))))
            Weather.DRIZZLE, Weather.RAIN, Weather.THUNDER -> {
                drawRect(Color(0xFF263238).copy(alpha = if (weather == Weather.THUNDER) 0.32f else if (weather == Weather.RAIN) 0.18f else 0.10f))
                val count = if (weather == Weather.DRIZZLE) 45 else 110
                val len = h * (if (weather == Weather.DRIZZLE) 0.018f else 0.035f)
                val slant = len * 0.35f
                val color = Color(0xFFCFE3F2).copy(alpha = if (weather == Weather.DRIZZLE) 0.45f else 0.6f)
                for (i in 0 until count) {
                    val (sx, sy) = seeds[i]
                    val x = sx * (w + slant) - slant / 2f
                    val y = ((sy + fall) % 1f) * (h + len) - len
                    drawLine(color, Offset(x, y), Offset(x - slant, y + len), strokeWidth = if (weather == Weather.DRIZZLE) 1.5f else 2.5f, cap = StrokeCap.Round)
                }
                if (weather == Weather.THUNDER) {
                    // Two quick flashes about every seven seconds.
                    val f = flashClock
                    val a = when {
                        f < 0.015f -> 0.55f
                        f in 0.04f..0.05f -> 0.35f
                        else -> 0f
                    }
                    if (a > 0f) drawRect(Color.White.copy(alpha = a))
                }
            }
            Weather.SNOW -> {
                drawRect(Color(0xFF90A4AE).copy(alpha = 0.14f))
                for (i in 0 until 70) {
                    val (sx, sy) = seeds[i]
                    val y = ((sy + fall) % 1f) * h
                    val x = sx * w + kotlin.math.sin((fall + sx) * 2f * Math.PI.toFloat() * 2f) * w * 0.015f
                    drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.5f + (i % 3) * 1.2f, center = Offset(x, y))
                }
            }
            Weather.CLEAR -> Unit
        }
    }
}

/** The HUD's word for the weather: 「台北・下雨」. */
fun weatherChipText(city: TwCity, weather: Weather): String = tr("${city.label}・${weather.label}", "${city.label} · ${weather.label}")
