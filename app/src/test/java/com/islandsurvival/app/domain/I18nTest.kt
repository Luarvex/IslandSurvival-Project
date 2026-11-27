package com.islandsurvival.app.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class I18nTest {
    @After fun back() { I18n.lang = Lang.ZH }

    @Test fun followingTheSystemPicksTraditionalChineseOnlyForZhHant() {
        fun sys(l: Locale) = I18n.resolve(LanguageChoice.SYSTEM, l, override = null)
        assertEquals(Lang.ZH, sys(Locale.TAIWAN))
        assertEquals(Lang.ZH, sys(Locale.forLanguageTag("zh-HK")))
        assertEquals(Lang.ZH, sys(Locale.forLanguageTag("zh-MO")))
        assertEquals(Lang.ZH, sys(Locale.forLanguageTag("zh-Hant")))
        assertEquals(Lang.ZH, sys(Locale.forLanguageTag("zh-Hant-SG")))
        // Simplified Chinese and every other language: English.
        assertEquals(Lang.EN, sys(Locale.SIMPLIFIED_CHINESE))
        assertEquals(Lang.EN, sys(Locale.forLanguageTag("zh-Hans-TW")))
        assertEquals(Lang.EN, sys(Locale.JAPAN))
        assertEquals(Lang.EN, sys(Locale.US))
        assertEquals(Lang.EN, sys(Locale.forLanguageTag("fr-FR")))
    }

    @Test fun aChosenLanguageWinsOverTheSystem() {
        assertEquals(Lang.EN, I18n.resolve(LanguageChoice.EN, Locale.TAIWAN, override = "zh"))
        assertEquals(Lang.ZH, I18n.resolve(LanguageChoice.ZH, Locale.US, override = "en"))
        assertEquals(LanguageChoice.SYSTEM, LanguageChoice.from(null))
        assertEquals(LanguageChoice.EN, LanguageChoice.from("en"))
    }

    @Test fun textFollowsTheLanguageWhenRead() {
        val t = Txt("島嶼", "Island")
        I18n.lang = Lang.EN
        assertEquals("Island", t.toString())
        assertEquals("Island Survival", tr("孤島求生", "Island Survival"))
        assertEquals("Owner's Hut", BuildingType.HUT.label)
        assertEquals("Not enough coins", PlaceCheck.NOT_ENOUGH_COINS.message)
        I18n.lang = Lang.ZH
        assertEquals("島嶼", t.toString())
        assertEquals("島主小屋", BuildingType.HUT.label)
    }

    @Test fun everyBuildingHasAnEnglishNameWithoutChinese() {
        I18n.lang = Lang.EN
        val han = Regex("[\\u3000-\\u303f\\u4e00-\\u9fff\\uff00-\\uffef]")
        BuildingType.entries.forEach { assert(!han.containsMatchIn(it.label)) { "${it.name}: ${it.label}" } }
        StoryChapter.entries.forEach { c ->
            assert(!han.containsMatchIn(c.title)) { c.name }
            c.pages.forEach { assert(!han.containsMatchIn(it.text)) { "${c.name}: ${it.text}" } }
        }
    }
}
