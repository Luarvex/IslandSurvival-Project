package com.islandsurvival.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    private fun r(wx: String?, rain10: Double? = null, rain1h: Double? = null, gauges: Int = if (rain10 == null) 0 else 2) =
        CityReading(wx, rain10, rain1h, gauges)

    @Test
    fun `measured rain wins over the forecast, both ways`() {
        // The agency forecast 陣雨 for 臺北 on 2026-11-14 but its gauges were dry: overcast, not rain.
        assertEquals(Weather.OVERCAST, WeatherRules.combine(r("陰時多雲短暫陣雨", 0.0, 0.0)))
        // Forecast sunny, but it is raining now.
        assertEquals(Weather.DRIZZLE, WeatherRules.combine(r("晴時多雲", 0.5, 0.5)))
        assertEquals(Weather.RAIN, WeatherRules.combine(r("多雲時陰短暫陣雨", 1.5, 3.0)))
        // A wet hour with a dry last 10 minutes: showers come and go, still raining.
        assertEquals(Weather.DRIZZLE, WeatherRules.combine(r("陰短暫陣雨", 0.0, 2.5)))
        assertEquals(Weather.RAIN, WeatherRules.combine(r("陰短暫陣雨", 0.0, 6.0)))
        // Wet gauges and a forecast of thunder or snow.
        assertEquals(Weather.THUNDER, WeatherRules.combine(r("多雲午後短暫雷陣雨", 0.5, 1.0)))
        assertEquals(Weather.SNOW, WeatherRules.combine(r("陰短暫雨或雪", 0.5, 1.0)))
    }

    @Test
    fun `dry gauges show the forecast's sky or fog`() {
        assertEquals(Weather.CLEAR, WeatherRules.combine(r("晴時多雲", 0.0, 0.0)))
        assertEquals(Weather.CLOUDY, WeatherRules.combine(r("多雲", 0.0, 0.0)))
        assertEquals(Weather.OVERCAST, WeatherRules.combine(r("陰天", 0.0, 0.0)))
        assertEquals(Weather.FOG, WeatherRules.combine(r("多雲有霧", 0.0, 0.0)))
        // A thunder forecast with dry gauges is just the sky.
        assertEquals(Weather.CLOUDY, WeatherRules.combine(r("多雲午後短暫雷陣雨", 0.0, 0.0)))
    }

    @Test
    fun `with no gauge near, the forecast alone decides`() {
        assertEquals(Weather.RAIN, WeatherRules.combine(r("陰短暫雨")))
        assertEquals(Weather.THUNDER, WeatherRules.combine(r("多雲午後短暫雷陣雨")))
        assertEquals(Weather.FOG, WeatherRules.combine(r("晴有霧")))
        assertEquals(Weather.CLEAR, WeatherRules.combine(r("晴天")))
        // Nothing to go on: no weather (the button stays hidden).
        assertNull(WeatherRules.combine(r(null)))
        // Rain measured but no forecast (a city missing from the forecast reply): rain still shows.
        assertEquals(Weather.DRIZZLE, WeatherRules.combine(r(null, 0.5, 0.5)))
        assertNull(WeatherRules.combine(r(null, 0.0, 0.0)))
    }

    @Test
    fun `the cities carry the agency's spelling, all 22 of them`() {
        assertEquals(22, TwCity.entries.size)
        assertEquals("臺北市", TwCity.TAIPEI.cwaName)
        assertEquals("臺中市", TwCity.TAICHUNG.cwaName)
        assertEquals("臺南市", TwCity.TAINAN.cwaName)
        assertEquals("臺東縣", TwCity.TAITUNG.cwaName)
        assertEquals("新北市", TwCity.NEW_TAIPEI.cwaName)
        assertEquals("連江縣", TwCity.LIENCHIANG.cwaName)
        assertEquals(22, TwCity.entries.map { it.cwaName }.toSet().size)
        assertEquals(TwCity.TAIPEI, TwCity.from("TAIPEI"))
        assertNull(TwCity.from(""))
    }

    @Test
    fun `a reading goes stale after three hours`() {
        val t = 1_000_000_000L
        assertTrue(WeatherRules.fresh(t, t + 60_000))
        assertFalse(WeatherRules.fresh(t, t + WeatherRules.STALE_MS))
        assertFalse(WeatherRules.fresh(0, t))
    }
}
