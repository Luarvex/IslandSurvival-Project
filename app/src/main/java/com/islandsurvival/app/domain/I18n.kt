package com.islandsurvival.app.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** The languages the app is written in. */
enum class Lang { ZH, EN }

/** The player's choice in 設定 → 外觀 → 語言. */
enum class LanguageChoice(val wire: String) {
    SYSTEM("system"), ZH("zh"), EN("en");

    val label: String get() = when (this) {
        SYSTEM -> tr("跟隨系統", "System default")
        ZH -> "繁體中文"
        EN -> "English"
    }

    companion object {
        fun from(wire: String?): LanguageChoice = entries.firstOrNull { it.wire == wire } ?: SYSTEM
    }
}

/**
 * Traditional Chinese or English (0.60.21). Every piece of text carries both and is picked when
 * shown ([tr]), so switching is immediate. Following the system: Traditional Chinese for
 * zh-Hant (Taiwan, Hong Kong, Macau), English for every other language, Simplified Chinese too.
 */
object I18n {
    /** Compose state: screens that show text redraw when it changes. */
    var lang by mutableStateOf(Lang.ZH)

    val isEnglish: Boolean get() = lang == Lang.EN

    /** Dates and weekday names in the language shown. */
    val locale: Locale get() = if (isEnglish) Locale.ENGLISH else Locale.TAIWAN

    fun resolve(choice: LanguageChoice, system: Locale, override: String? = System.getProperty(TEST_OVERRIDE)): Lang = when (choice) {
        LanguageChoice.ZH -> Lang.ZH
        LanguageChoice.EN -> Lang.EN
        // Unit tests run on an English JVM but were written against the Chinese text.
        LanguageChoice.SYSTEM -> when (override) {
            "zh" -> Lang.ZH
            "en" -> Lang.EN
            else -> if (traditionalChinese(system)) Lang.ZH else Lang.EN
        }
    }

    fun traditionalChinese(l: Locale): Boolean =
        l.language == "zh" && (l.script == "Hant" || (l.script.isEmpty() && l.country in setOf("TW", "HK", "MO")))

    const val TEST_OVERRIDE = "islandsurvival.lang"
}

/** [zh] or [en], whichever the app is showing. */
fun tr(zh: String, en: String): String = studyTr(zh, en).let { if (Exp.on) Exp.islandWords(it) else it }

/** [tr] for the research build's own words, where 金幣 means the vault's coins. */
fun studyTr(zh: String, en: String): String = if (I18n.lang == Lang.EN) en else zh

/**
 * Text in both languages kept for later, for names built once (enum entries, fixed lists):
 * read it with [toString] (or in a string template) and it is in the language shown now.
 */
class Txt(val zh: String, val en: String, private val study: Boolean = false) {
    override fun toString(): String = if (study) studyTr(zh, en) else tr(zh, en)
    override fun equals(other: Any?): Boolean = other is Txt && other.zh == zh && other.en == en
    override fun hashCode(): Int = zh.hashCode() * 31 + en.hashCode()
}
