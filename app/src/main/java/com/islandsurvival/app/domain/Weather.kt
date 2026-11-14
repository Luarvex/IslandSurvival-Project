package com.islandsurvival.app.domain

/**
 * 天氣 (競賽版 0.82.4): the island shows the real weather of a city the player picks — only on
 * screen, never in the game's numbers. No location permission: the player chooses the city.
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

    companion object {
        fun from(name: String?): TwCity? = entries.firstOrNull { it.name == name }
    }
}

object WeatherRules {
    /** Asked again after this long while the app is open (the weather doesn't change faster). */
    const val REFRESH_MS = 30 * 60_000L
    /** A reading older than this isn't shown any more (offline for a long time). */
    const val STALE_MS = 3 * 60 * 60_000L

    /** Open-Meteo's current weather for [city] (free, no key; only the city's point is sent). */
    fun url(city: TwCity): String =
        "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}&current=weather_code&timezone=Asia%2FTaipei"

    /** The WMO weather code Open-Meteo gives, as one of ours. */
    fun fromWmo(code: Int): Weather? = when (code) {
        0, 1 -> Weather.CLEAR
        2 -> Weather.CLOUDY
        3 -> Weather.OVERCAST
        45, 48 -> Weather.FOG
        in 51..57 -> Weather.DRIZZLE
        in 61..67, in 80..82 -> Weather.RAIN
        in 71..77, 85, 86 -> Weather.SNOW
        in 95..99 -> Weather.THUNDER
        else -> null
    }

    /**
     * The WMO code in Open-Meteo's reply ({"current":{…,"weather_code":61}}), or null. Read with a
     * pattern rather than org.json so the rule runs (and is tested) without Android.
     */
    fun parseCode(json: String): Int? =
        Regex("\"current\"\\s*:\\s*\\{[^}]*\"weather_code\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toIntOrNull()

    /** A reading taken at [atMs] is still worth showing at [nowMs]. */
    fun fresh(atMs: Long, nowMs: Long): Boolean = atMs > 0 && nowMs - atMs in 0 until STALE_MS
}
