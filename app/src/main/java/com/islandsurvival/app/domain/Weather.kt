package com.islandsurvival.app.domain

/**
 * 天氣 (競賽版 0.82.4): the island shows the real weather of a city the player picks — only on
 * screen, never in the game's numbers. No location permission: the player chooses the city.
 * 0.83.1: the Central Weather Administration's data (free for commercial use, credited in the
 * app), through our own Supabase function (docs/supabase/functions/weather).
 */
enum class Weather(private val labelText: Txt) {
    CLEAR(Txt("晴", "Clear")),
    CLOUDY(Txt("多雲", "Cloudy")),
    OVERCAST(Txt("陰天", "Overcast")),
    FOG(Txt("起霧", "Fog")),
    DRIZZLE(Txt("毛毛雨", "Drizzle")),
    RAIN(Txt("下雨", "Rain")),
    THUNDER(Txt("雷雨", "Thunderstorm")),
    SNOW(Txt("下雪", "Snow")),
    ;

    val label: String get() = labelText.toString()
}

/** The 22 counties and cities of Taiwan, each with the point its weather is read at (its seat). */
enum class TwCity(private val zh: String, private val en: String, val lat: Double, val lon: Double) {
    KEELUNG("基隆市", "Keelung", 25.1276, 121.7392),
    TAIPEI("台北市", "Taipei", 25.0375, 121.5637),
    NEW_TAIPEI("新北市", "New Taipei", 25.0120, 121.4657),
    TAOYUAN("桃園市", "Taoyuan", 24.9937, 121.3010),
    HSINCHU_CITY("新竹市", "Hsinchu City", 24.8138, 120.9675),
    HSINCHU_COUNTY("新竹縣", "Hsinchu County", 24.8383, 121.0177),
    MIAOLI("苗栗縣", "Miaoli", 24.5602, 120.8214),
    TAICHUNG("台中市", "Taichung", 24.1477, 120.6736),
    CHANGHUA("彰化縣", "Changhua", 24.0758, 120.5440),
    NANTOU("南投縣", "Nantou", 23.9157, 120.6639),
    YUNLIN("雲林縣", "Yunlin", 23.7093, 120.5431),
    CHIAYI_CITY("嘉義市", "Chiayi City", 23.4801, 120.4491),
    CHIAYI_COUNTY("嘉義縣", "Chiayi County", 23.4590, 120.3329),
    TAINAN("台南市", "Tainan", 22.9999, 120.2270),
    KAOHSIUNG("高雄市", "Kaohsiung", 22.6273, 120.3014),
    PINGTUNG("屏東縣", "Pingtung", 22.6690, 120.4862),
    YILAN("宜蘭縣", "Yilan", 24.7570, 121.7533),
    HUALIEN("花蓮縣", "Hualien", 23.9871, 121.6015),
    TAITUNG("台東縣", "Taitung", 22.7583, 121.1444),
    PENGHU("澎湖縣", "Penghu", 23.5655, 119.5793),
    KINMEN("金門縣", "Kinmen", 24.4342, 118.3172),
    LIENCHIANG("連江縣", "Matsu", 26.1597, 119.9497),
    ;

    val label: String get() = tr(zh, en)

    /** The name as the weather agency writes it (臺, not 台): the key in the weather reply. */
    val cwaName: String get() = zh.replace('台', '臺')

    companion object {
        fun from(name: String?): TwCity? = entries.firstOrNull { it.name == name }
    }
}

/**
 * One city in the weather reply: the forecast for now in the agency's words, and the middle
 * rain of the gauges near its seat (mm in the past 10 minutes and hour; [gauges] = 0: none).
 */
data class CityReading(val wx: String?, val rain10: Double?, val rain1h: Double?, val gauges: Int)

object WeatherRules {
    /** Asked again after this long while the app is open (the rain gauges report every 10 minutes). */
    const val REFRESH_MS = 15 * 60_000L
    /** A reading older than this isn't shown any more (offline for a long time). */
    const val STALE_MS = 3 * 60 * 60_000L

    /** 10 minutes of this much rain (or an hour of [HEAVY_1H]) is 下雨 rather than 毛毛雨. */
    const val HEAVY_10MIN = 1.0
    const val HEAVY_1H = 5.0
    /** An hour this wet still counts as raining when the last 10 minutes were dry (showers come and go). */
    const val WET_1H = 2.0

    /**
     * The weather to show for one city. Rain measured now wins: wet gauges make it rain (thunder or
     * snow when the forecast says so), dry gauges keep it dry even if the forecast says 陣雨. With
     * no gauge near, the forecast alone decides. The sky comes from the forecast's first words.
     */
    fun combine(r: CityReading): Weather? {
        val wx = r.wx.orEmpty()
        val thunder = '雷' in wx
        val snow = '雪' in wx
        val fog = '霧' in wx
        val r10 = r.rain10
        val r1h = r.rain1h ?: 0.0
        if (r.gauges > 0 && r10 != null) {
            val raining = r10 > 0.0 || r1h >= WET_1H
            if (raining) return when {
                snow -> Weather.SNOW
                thunder -> Weather.THUNDER
                r10 >= HEAVY_10MIN || r1h >= HEAVY_1H -> Weather.RAIN
                else -> Weather.DRIZZLE
            }
            return if (fog) Weather.FOG else sky(wx)
        }
        if (r.wx == null) return null
        return when {
            snow -> Weather.SNOW
            thunder -> Weather.THUNDER
            '雨' in wx -> Weather.RAIN
            fog -> Weather.FOG
            else -> sky(wx)
        }
    }

    /** 晴… → clear, 多雲… → cloudy, 陰… → overcast (the agency's forecasts start with the sky). */
    fun sky(wx: String): Weather? = when {
        wx.startsWith("晴") -> Weather.CLEAR
        wx.startsWith("多雲") -> Weather.CLOUDY
        wx.startsWith("陰") -> Weather.OVERCAST
        wx.isBlank() -> null
        else -> Weather.CLOUDY
    }

    /** A reading taken at [atMs] is still worth showing at [nowMs]. */
    fun fresh(atMs: Long, nowMs: Long): Boolean = atMs > 0 && nowMs - atMs in 0 until STALE_MS
}
