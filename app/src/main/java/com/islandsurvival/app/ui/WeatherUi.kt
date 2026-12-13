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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.withTransform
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
                Text(tr("選一個城市，島上就會跟著那裡下雨、起霧、出太陽（中央氣象署資料）。只是畫面，不影響遊戲數值，也不需要定位權限。", "Pick a city and your island rains, fogs and shines with it (Central Weather Administration data). It’s just for looks: no effect on the game, and no location permission."))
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
                vm.weather != null -> tr("${city.label}：${vm.weather!!.label}（每 15 分鐘更新）", "${city.label}: ${vm.weather!!.label} (updated every 15 min)")
                else -> tr("${city.label}：讀取中，連上網路後就會出現", "${city.label}: loading; it shows once you’re online")
            },
        )
        WeatherCityChips(city) { vm.chooseWeatherCity(it) }
        // The agency's licence (政府資料開放授權條款) asks for the source to be named.
        HelpText(
            tr("天氣資料來源：中央氣象署（政府資料開放授權條款）。下雨看附近雨量站的即時觀測，晴、雲、霧看天氣預報。", "Weather data: Central Weather Administration, Taiwan (Open Government Data License). Rain comes from nearby rain gauges as it falls; sun, cloud and fog from the forecast."),
            modifier = Modifier.testTag("weather-credit"),
        )
        if (city != null) {
            TextButton(
                onClick = { vm.chooseWeatherCity(null) },
                modifier = Modifier.heightIn(min = TouchTarget).testTag("weather-off"),
            ) { Text(tr("關閉天氣", "Turn weather off")) }
        }
    }
}

/**
 * The weather over the map: rain or drizzle streaks, snowflakes, fog banks drifting sideways,
 * clouds sailing across a grey sky, and lightning now and then in a thunderstorm. It draws only
 * (taps go through to the map). With reduced motion it stands still.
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
    } else remember { androidx.compose.runtime.mutableFloatStateOf(0.3f) }
    // Fog and clouds move slowly: one crossing of the screen takes about this long.
    val drifts = weather == Weather.FOG || weather == Weather.CLOUDY || weather == Weather.OVERCAST
    val drift by if (animate && drifts) {
        transition.animateFloat(0f, 1f, infiniteRepeatable(tween(if (weather == Weather.FOG) 40_000 else 60_000, easing = LinearEasing), RepeatMode.Restart), label = "drift")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(0.35f) }
    val flashClock by if (animate && weather == Weather.THUNDER) {
        transition.animateFloat(0f, 1f, infiniteRepeatable(tween(7_000, easing = LinearEasing), RepeatMode.Restart), label = "flash")
    } else remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    // Fixed scatter: each drop or flake keeps its column and its place in the fall.
    val seeds = remember { List(120) { i -> Pair(((i * 0.6180339887) % 1.0).toFloat(), ((i * 0.7548776662 + 0.31) % 1.0).toFloat()) } }
    Canvas(modifier.fillMaxSize().testTag("weather-layer")) {
        val w = size.width
        val h = size.height
        when (weather) {
            Weather.CLOUDY, Weather.OVERCAST -> {
                val overcast = weather == Weather.OVERCAST
                drawRect(Color(0xFF37474F).copy(alpha = if (overcast) 0.22f else 0.10f))
                // Puffy clouds sailing left to right at different heights and speeds; each comes
                // back in from the left after leaving on the right.
                val clouds = if (overcast) 6 else 4
                val tint = if (overcast) Color(0xFFB0BEC5).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.55f)
                for (i in 0 until clouds) {
                    val (sx, sy) = seeds[i * 7 + 3]
                    val speed = 1 + i % 2 // the lower ones go a little faster
                    val cw = w * (0.32f + sy * 0.18f)
                    val x = ((sx + drift * speed) % 1f) * (w + cw * 2f) - cw
                    val y = h * (0.06f + (i.toFloat() / clouds) * 0.55f + sy * 0.05f)
                    cloud(tint, Offset(x, y), cw)
                }
            }
            Weather.FOG -> {
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.36f))))
                // Banks of mist drifting sideways, the rows going opposite ways.
                for (i in 0 until 5) {
                    val (sx, _) = seeds[i * 11 + 5]
                    val dir = if (i % 2 == 0) 1f else -1f
                    val bw = w * 1.3f
                    val t = ((sx + drift * dir) % 1f + 1f) % 1f
                    val cx = t * (w + bw) - bw / 2f
                    val cy = h * (0.12f + i * 0.19f)
                    // A round soft puff stretched sideways, so it fades out on every edge.
                    val r = h * 0.12f
                    withTransform({ scale(scaleX = bw / (2f * r), scaleY = 1f, pivot = Offset(cx, cy)) }) {
                        drawCircle(
                            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.60f), Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0f)), center = Offset(cx, cy), radius = r),
                            radius = r,
                            center = Offset(cx, cy),
                        )
                    }
                }
            }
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

/** One cloud [width] wide, its left edge at [at].x and its middle at [at].y: a few round puffs on a flat base. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.cloud(color: Color, at: Offset, width: Float) {
    val r = width * 0.18f
    val solid = color.copy(alpha = 1f)
    // Drawn solid into its own layer, then faded as one, so the puffs don't show darker overlaps.
    val bounds = androidx.compose.ui.geometry.Rect(at.x - r, at.y - r * 1.5f, at.x + width + r, at.y + r * 1.6f)
    drawContext.canvas.saveLayer(bounds, androidx.compose.ui.graphics.Paint().apply { alpha = color.alpha })
    drawRoundRect(solid, topLeft = Offset(at.x, at.y), size = androidx.compose.ui.geometry.Size(width, r * 1.3f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.65f))
    drawCircle(solid, radius = r, center = Offset(at.x + width * 0.28f, at.y + r * 0.2f))
    drawCircle(solid, radius = r * 1.35f, center = Offset(at.x + width * 0.52f, at.y - r * 0.05f))
    drawCircle(solid, radius = r * 0.95f, center = Offset(at.x + width * 0.76f, at.y + r * 0.3f))
    drawContext.canvas.restore()
}

/** The words for the weather: 「台北市・下雨」. */
fun weatherChipText(city: TwCity, weather: Weather): String = tr("${city.label}・${weather.label}", "${city.label} · ${weather.label}")

/** The round map button showing the weather now (0.82.6; it replaced the zoom, recentre and share buttons). */
@Composable
fun WeatherMapButton(city: TwCity, weather: Weather, onClick: () -> Unit) {
    androidx.compose.material3.FilledIconButton(
        onClick = onClick,
        colors = androidx.compose.material3.IconButtonDefaults.filledIconButtonColors(
            containerColor = LocalGameTokens.current.mapScrim,
            contentColor = Color.White,
        ),
        modifier = Modifier.size(TouchTarget).testTag("map-weather")
            .semantics { contentDescription = tr("天氣：", "Weather: ") + weatherChipText(city, weather) },
    ) { WeatherIcon(weather, Modifier.size(IconSize.md)) }
}

/**
 * A line-art icon for [weather], drawn in [tint] on a 24-unit grid like the app's Material
 * symbols: a sun; a sun behind a cloud; two clouds; fog lines; a cloud with drizzle, rain, a
 * lightning bolt or snowflakes under it.
 */
@Composable
fun WeatherIcon(weather: Weather, modifier: Modifier = Modifier, tint: Color = Color.White) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        val stroke = 2f * u
        fun sun(cx: Float, cy: Float, r: Float, rays: Boolean = true) {
            drawCircle(tint, radius = r * u, center = p(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            if (rays) for (k in 0 until 8) {
                val a = k * Math.PI / 4
                val c = kotlin.math.cos(a).toFloat()
                val sn = kotlin.math.sin(a).toFloat()
                drawLine(tint, p(cx + c * (r + 2.2f), cy + sn * (r + 2.2f)), p(cx + c * (r + 4.2f), cy + sn * (r + 4.2f)), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
        // A filled cloud whose flat bottom sits at [bottom], [w] units wide, starting at [left].
        fun cloud(left: Float, bottom: Float, w: Float, color: Color = tint) {
            val r = w * 0.2f
            drawRoundRect(color, topLeft = p(left, bottom - r * 1.6f), size = androidx.compose.ui.geometry.Size(w * u, r * 1.6f * u), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.8f * u))
            drawCircle(color, radius = r * u, center = p(left + w * 0.3f, bottom - r * 1.4f))
            drawCircle(color, radius = r * 1.45f * u, center = p(left + w * 0.58f, bottom - r * 1.75f))
        }
        when (weather) {
            Weather.CLEAR -> sun(12f, 12f, 4.5f)
            Weather.CLOUDY -> {
                sun(8.5f, 8.5f, 3.2f)
                cloud(5f, 20f, 16f)
            }
            Weather.OVERCAST -> {
                cloud(9.5f, 11.5f, 13f, androidx.compose.ui.graphics.lerp(tint, Color(0xFF78909C), 0.45f))
                cloud(2f, 20.5f, 15f)
            }
            Weather.FOG -> {
                listOf(7f to 4f, 12f to 2f, 17f to 5f).forEach { (y, inset) ->
                    drawLine(tint, p(2f + inset, y), p(22f - (6f - inset), y), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            Weather.DRIZZLE, Weather.RAIN -> {
                cloud(3f, 14f, 18f)
                val drops = if (weather == Weather.RAIN) listOf(7f, 12f, 17f) else listOf(9f, 15f)
                val len = if (weather == Weather.RAIN) 4.5f else 2.2f
                drops.forEach { x -> drawLine(tint, p(x, 17f), p(x - 1.4f, 17f + len), strokeWidth = stroke, cap = StrokeCap.Round) }
            }
            Weather.THUNDER -> {
                cloud(3f, 13f, 18f)
                val bolt = androidx.compose.ui.graphics.Path().apply {
                    moveTo(13.5f * u, 14f * u); lineTo(9f * u, 19.5f * u); lineTo(12f * u, 19.5f * u)
                    lineTo(10.5f * u, 23.5f * u); lineTo(15.5f * u, 17.5f * u); lineTo(12.5f * u, 17.5f * u); close()
                }
                drawPath(bolt, tint)
            }
            Weather.SNOW -> {
                cloud(3f, 14f, 18f)
                listOf(7f to 18f, 12f to 21f, 17f to 18f).forEach { (x, y) -> drawCircle(tint, radius = 1.5f * u, center = p(x, y)) }
            }
        }
    }
}
