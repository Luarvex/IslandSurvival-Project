package com.islandsurvival.app.platform

import com.islandsurvival.app.domain.CityReading
import com.islandsurvival.app.domain.TwCity
import com.islandsurvival.app.domain.Weather
import com.islandsurvival.app.domain.WeatherRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WeatherClientTest {
    /**
     * What docs/supabase/functions/weather returned for the real agency replies in its fixtures
     * (2026-11-14 22:15 Taiwan time), cut to three cities.
     */
    private val reply = """{"updatedAt":"2026-11-14T14:15:00.000Z","cities":{"臺北市":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":1},"基隆市":{"wx":null,"rain10":0,"rain1h":0,"gauges":1},"高雄市":{"wx":null,"rain10":null,"rain1h":null,"gauges":0}}}"""

    /** The deployed function's first real reply (2026-11-14 22:54 Taiwan time, a dry evening). */
    private val live = """{"updatedAt":"2026-11-14T14:54:14.524Z","cities":{"基隆市":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":20},"臺北市":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":58},"新北市":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":32},"桃園市":{"wx":"陰短暫陣雨","rain10":0,"rain1h":0,"gauges":14},"新竹市":{"wx":"陰短暫陣雨","rain10":0,"rain1h":0,"gauges":15},"新竹縣":{"wx":"陰短暫陣雨","rain10":0,"rain1h":0,"gauges":15},"苗栗縣":{"wx":"陰短暫陣雨","rain10":0,"rain1h":0,"gauges":20},"臺中市":{"wx":"陰短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":14},"彰化縣":{"wx":"陰短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":13},"南投縣":{"wx":"陰短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":14},"雲林縣":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":9},"嘉義市":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":17},"嘉義縣":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":12},"臺南市":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":9},"高雄市":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":11},"屏東縣":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":12},"宜蘭縣":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":16},"花蓮縣":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":9},"臺東縣":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0,"gauges":9},"澎湖縣":{"wx":"陰時多雲短暫陣雨或雷雨","rain10":0,"rain1h":0,"gauges":3},"金門縣":{"wx":"多雲時陰短暫陣雨","rain10":0,"rain1h":0,"gauges":3},"連江縣":{"wx":"陰時多雲短暫陣雨","rain10":0,"rain1h":0.5,"gauges":3}}}"""

    @Test
    fun `every one of the 22 cities is found in the deployed function's real reply`() {
        TwCity.entries.forEach { c ->
            val r = WeatherClient.parse(live, c)
            org.junit.Assert.assertNotNull("${c.cwaName} missing from the reply", r)
            org.junit.Assert.assertTrue("${c.cwaName} has no gauges", r!!.gauges >= 3)
        }
        // Showers forecast everywhere but the gauges dry: overcast, and 金門's 多雲時陰 cloudy.
        assertEquals(Weather.OVERCAST, WeatherClient.parse(live, TwCity.TAIPEI)?.let(WeatherRules::combine))
        assertEquals(Weather.OVERCAST, WeatherClient.parse(live, TwCity.TAICHUNG)?.let(WeatherRules::combine))
        assertEquals(Weather.CLOUDY, WeatherClient.parse(live, TwCity.KINMEN)?.let(WeatherRules::combine))
        // 馬祖: half a millimetre in the past hour, dry for 10 minutes: not enough to call it rain.
        assertEquals(Weather.OVERCAST, WeatherClient.parse(live, TwCity.LIENCHIANG)?.let(WeatherRules::combine))
    }

    @Test
    fun `the function's reply is read for the player's city`() {
        assertEquals(CityReading("陰時多雲短暫陣雨", 0.0, 0.0, 1), WeatherClient.parse(reply, TwCity.TAIPEI))
        // Showers forecast, dry gauges: overcast.
        assertEquals(Weather.OVERCAST, WeatherClient.parse(reply, TwCity.TAIPEI)?.let(WeatherRules::combine))
        assertEquals(CityReading(null, 0.0, 0.0, 1), WeatherClient.parse(reply, TwCity.KEELUNG))
        assertEquals(CityReading(null, null, null, 0), WeatherClient.parse(reply, TwCity.KAOHSIUNG))
        assertNull(WeatherClient.parse(reply, TwCity.KAOHSIUNG)?.let(WeatherRules::combine))
        // Not in the reply, an error reply, or not JSON at all.
        assertNull(WeatherClient.parse(reply, TwCity.PENGHU))
        assertNull(WeatherClient.parse("""{"error":"cwa_unavailable"}""", TwCity.TAIPEI))
        assertNull(WeatherClient.parse("<html>502</html>", TwCity.TAIPEI))
    }
}
