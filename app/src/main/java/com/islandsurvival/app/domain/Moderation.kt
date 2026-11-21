package com.islandsurvival.app.domain

/**
 * Reporting and blocking players (Google Play's user-generated content policy). The names other
 * players see — 暱稱, 島名, 玩家 ID — are the app's only user-generated content. Server side:
 * docs/supabase/moderation.sql.
 */
enum class ReportReason(val wire: String, private val labelText: Txt) {
    NAME("name", Txt("暱稱不當", "Offensive nickname")),
    ISLAND("island", Txt("島名不當", "Offensive island name")),
    OTHER("other", Txt("其他（騷擾、冒充等）", "Other (harassment, impersonation…)")),
    ;

    val label: String get() = labelText.toString()


    companion object {
        fun of(wire: String): ReportReason? = entries.firstOrNull { it.wire == wire }
    }
}

/** Someone the player blocked: they can't send friend requests, and they're hidden from the board. */
data class BlockedPlayer(val username: String, val name: String)

/** Admin review: one reported player and their open reports. */
data class ReportedPlayer(
    val username: String,
    val name: String,
    val islandName: String?,
    val reports: Int,
    val reasons: List<ReportReason>,
)

/**
 * The same word list and the same matching as the server's name_ok() (moderation.sql plus the
 * name filter update of 0.85.9), so the player hears about a bad name right away instead of it
 * silently not showing to others. Words that are never innocent inside a longer name only
 * (幹 alone would catch 幹部 and 能幹). A name is checked in five forms, and any of them holding a
 * word blocks it: full-width to half-width with accents dropped, keeping only letters, digits and
 * CJK / zhuyin / kana / hangul; the same with look-alikes swapped back (0→o 1→i 3→e 4→a 5→s 7→t
 * @→a $→s !→i |→l); CJK and zhuyin only; letters only; and as typed (for emoji).
 */
object NameFilter {
    // Lazy: normalising the words uses the patterns below, which an object sets up in order.
    private val words by lazy {
        listOf(
        "幹你", "幹妳", "幹林", "幹拎", "操你", "操妳", "肏", "屌你", "雞掰", "機掰",
        "雞巴", "機巴", "靠北", "靠杯", "靠腰", "三小", "你娘", "妳娘", "他媽的", "你媽的",
        "婊子", "賤人", "傻逼", "煞筆", "智障", "去死", "自殺", "強姦", "強暴", "做愛",
        "性交", "色情", "援交", "陰莖", "陰道", "屁眼", "毒品", "納粹", "希特勒", "fuck",
        "fuk", "shit", "bitch", "cunt", "dick", "pussy", "porn", "nigger", "nigga", "faggot",
        "rape", "nazi", "hitler", "whore", "slut", "干你", "干妳", "干林", "干拎", "干恁",
        "干您", "幹恁", "幹您", "幹ㄋ", "淦", "艹", "ㄍㄢ", "ganni", "ganlin", "操您",
        "操他", "操她", "草泥馬", "草泥马", "草你媽", "草你妈", "操你妈", "屌妳", "屌他", "屌她",
        "日你媽", "日你妈", "caonima", "cnm", "wcnm", "rnm", "雞歪", "機歪", "雞8", "機8",
        "ㄐㄅ", "ㄐ8", "屄", "鸡巴", "鸡掰", "懶叫", "懶趴", "羼", "靠ㄅ", "ㄎㄅ",
        "靠夭", "靠邀", "靠么", "哭夭", "哭么", "哭爸", "三洨", "啥洨", "蝦洨", "殺小",
        "恁娘", "您娘", "你老母", "你老木", "你媽咧", "你媽死", "他妈的", "你妈的", "她媽的", "尼瑪",
        "尼玛", "nmsl", "tmd", "婊", "賤貨", "贱人", "贱货", "傻b", "傻比", "煞比",
        "沙比", "傻屌", "煞笔", "二逼", "白癡", "白痴", "北七", "北爛", "低能兒", "腦殘",
        "脑残", "弱智", "智缺", "王八蛋", "王八羔子", "混蛋", "混帳", "雜種", "杂种", "狗娘養",
        "狗娘养", "畜生", "畜牲", "人渣", "敗類", "死全家", "全家死", "給我死", "殺了你", "杀了你",
        "砍死", "打死你", "自杀", "割腕", "做爱", "打炮", "打砲", "約炮", "約砲", "约炮",
        "口交", "肛交", "乳交", "群交", "自慰", "手淫", "打手槍", "尻槍", "射精", "精液",
        "陽具", "阴茎", "陰蒂", "陰部", "陰毛", "阴道", "奶子", "巨乳", "爆乳", "淫",
        "騷貨", "骚货", "騷逼", "裸照", "裸聊", "裸體", "性愛", "性奴", "姦", "强奸",
        "强暴", "戀童", "恋童", "嫖", "賣淫", "卖淫", "妓女", "黃片", "黄片", "成人片",
        "海洛因", "安非他命", "k他命", "冰毒", "搖頭丸", "摇头丸", "嗑藥", "吸毒", "販毒", "吸大麻",
        "抽大麻", "纳粹", "支那", "黑鬼", "台巴子", "娛樂城", "代儲", "外掛", "加賴", "加line",
        "加微信", "加wx", "加tg", "加telegram", "http", "www", "discordgg", "fck", "fcuk", "fvck",
        "phuck", "phuk", "fuq", "fking", "wtf", "stfu", "biatch", "bytch", "btch", "asshole",
        "arsehole", "bastard", "wanker", "twat", "bollocks", "douchebag", "jackass", "dumbass", "cocksucker", "blowjob",
        "handjob", "rimjob", "cumshot", "jizz", "orgasm", "dildo", "hentai", "milf", "nudes", "boobs",
        "boobies", "titties", "penis", "vagina", "sexy", "xvideos", "onlyfans", "pedophile", "paedophile", "molest",
        "incest", "chink", "tranny", "retard", "wetback", "gook", "killyourself", "suicide", "heilhitler", "siegheil",
        "whitepower", "🖕",
        ).map { norm(it) }.distinct()
    }

    private val strip = Regex("""[^a-z0-9\u4e00-\u9fff\u3400-\u4dbf\uf900-\ufaff\u3100-\u312f\u31a0-\u31bf\u3040-\u30ff\uac00-\ud7af]""")
    private val asciiAlnum = Regex("[a-z0-9]")
    private val notLetter = Regex("[^a-z]")
    private const val LOOK = "013457@$!|"
    private const val BACK = "oieastasil"

    /** The forms a name is checked in (the server's name_forms). */
    fun forms(name: String): List<String> {
        val s = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFKD).lowercase()
        val a = s.replace(strip, "")
        val leet = s.map { c -> LOOK.indexOf(c).let { if (it >= 0) BACK[it] else c } }.joinToString("").replace(strip, "")
        return listOf(a, leet, a.replace(asciiAlnum, ""), a.replace(notLetter, ""), name.lowercase())
    }

    /** How a word is kept (the server's banned_word_norm): the first form, or as typed when nothing is left (emoji). */
    private fun norm(word: String): String = forms(word.trim()).first().ifEmpty { word.trim().lowercase() }

    fun isClean(name: String): Boolean {
        val f = forms(name)
        return words.none { w -> w.isNotEmpty() && f.any { it.contains(w) } }
    }

    /** Blocked players' rows are left off the leaderboard (your own row always stays). */
    fun visible(rows: List<LeaderRow>, blocked: Set<String>): List<LeaderRow> =
        if (blocked.isEmpty()) rows else rows.filter { it.me || it.username == null || it.username !in blocked }
}

object ModerationErrors {
    fun message(code: String): String? = when {
        // The sign-in was ended on the server (0.85.4: signed out on another device, or expired).
        code.contains("session_expired") || code.contains("refresh_token_not_found") || code.contains("refresh_token_already_used") ->
            tr("登入已過期，請重新登入", "Your sign-in expired. Please sign in again")
        code.contains("account_banned") -> tr("你的帳號目前被停權，不能使用這個功能", "Your account is suspended and can’t use this right now")
        code.contains("cannot_report_self") -> tr("不能檢舉自己", "You can’t report yourself")
        code.contains("cannot_block_self") -> tr("不能封鎖自己", "You can’t block yourself")
        code.contains("too_many_reports") -> tr("今天檢舉太多次了，明天再試", "Too many reports today. Try again tomorrow")
        code.contains("too_many_blocks") -> tr("封鎖名單已滿", "Your blocked list is full")
        code.trim() == "blocked" -> tr("無法和這個玩家成為好友", "You can’t be friends with this player")
        code.contains("not_admin") -> tr("只有管理員可以處理檢舉", "Only admins can handle reports")
        // Only the moderation functions: any other missing function has its own message.
        (code.contains("PGRST202") || code.contains("Could not find the function")) &&
            Regex("report_player|block_player|blocked_players|admin_report|admin_resolve").containsMatchIn(code) ->
            tr("檢舉功能尚未啟用（伺服器還沒更新）", "Reports aren’t available yet (the server needs updating)")
        else -> null
    }
}
