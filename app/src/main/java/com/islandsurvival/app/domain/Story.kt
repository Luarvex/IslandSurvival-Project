package com.islandsurvival.app.domain

/** The island's name, picked at the end of the opening story (and changeable in settings). */
object IslandName {
    const val DEFAULT = "無名島"
    const val MAX_LENGTH = 12

    /** Trimmed, inner whitespace collapsed; null when empty or longer than [MAX_LENGTH] characters. */
    fun clean(raw: String): String? {
        val s = raw.trim().replace(Regex("\\s+"), " ")
        val length = s.codePointCount(0, s.length)
        return s.takeIf { length in 1..MAX_LENGTH }
    }
}

/** What a story page shows behind its text (drawn by the UI). */
enum class StoryScene {
    STORM, SHORE, SPIRIT, EMBERS, NAMING,
    SHIP, FESTIVAL, LIGHTHOUSE, WHALE,
    SUNRISE, FAREWELL,
}

data class StoryPage(val scene: StoryScene, val text: String)

/**
 * The island's story: an opening for new players, chapters at a few levels on the way, and an
 * ending at the top level. Each is shown once, after the level-up celebration; all of them can be
 * watched again from settings once reached.
 */
enum class StoryChapter(val level: Int, val title: String, val pages: List<StoryPage>) {
    INTRO(
        0, "序章：漂流",
        listOf(
            StoryPage(StoryScene.STORM, "那一夜，暴風雨吞沒了你的小船。浪一道比一道高，你緊緊抓著一塊木板。"),
            StoryPage(StoryScene.SHORE, "醒來時，你躺在一片小小的沙灘上。四周只有海，和一間快要倒塌的小屋。"),
            StoryPage(StoryScene.SPIRIT, "沙漏裡走出一個發光的身影：「我是這座島的守護靈。這座島沉睡了很久……只有專注的力量能叫醒它。」"),
            StoryPage(StoryScene.EMBERS, "「你每專注一分鐘，島就多一分生機。但如果你分心、放棄，島會挨餓，甚至燃起大火。」"),
            StoryPage(StoryScene.NAMING, "「從今天起，這就是你的島了。給它取個名字吧。」"),
        ),
    ),
    SHIP(
        10, "第一章：遠方的船",
        listOf(
            StoryPage(StoryScene.SHIP, "某個早晨，海平線上出現了一面帆。被你島上的燈火吸引，一艘小船靠了岸。"),
            StoryPage(StoryScene.SHIP, "船上的旅人說：「好久沒看到有人住的島了。」他們留下了補給，答應會再回來。"),
        ),
    ),
    FESTIVAL(
        25, "第二章：燈籠節",
        listOf(
            StoryPage(StoryScene.FESTIVAL, "島民越來越多。今晚，大家在沙灘上點起燈籠，慶祝這座島的第一個節日。"),
            StoryPage(StoryScene.FESTIVAL, "守護靈在火光裡笑了：「你看，你的專注，已經變成了大家的家。」"),
        ),
    ),
    LIGHTHOUSE(
        50, "第三章：古老的燈塔",
        listOf(
            StoryPage(StoryScene.LIGHTHOUSE, "島的另一端，你們找到了一座被藤蔓蓋住的古老燈塔。"),
            StoryPage(StoryScene.LIGHTHOUSE, "你們一起修好了它。燈塔再次亮起，光一路照到很遠很遠的海上。迷路的船，從此找得到回家的路。"),
        ),
    ),
    WHALE(
        75, "第四章：鯨魚的歌",
        listOf(
            StoryPage(StoryScene.WHALE, "深夜，海面下傳來低低的歌聲。一頭巨大的鯨魚游到岸邊，噴出一道銀色的水柱。"),
            StoryPage(StoryScene.WHALE, "守護靈說：「牠是這片海最老的居民。牠來，是因為這座島終於又醒過來了。」"),
        ),
    ),
    ENDING(
        100, "終章：重生",
        listOf(
            StoryPage(StoryScene.SUNRISE, "太陽升起時，整座島都在發光。花開滿了山坡，島民在港口唱歌，鯨魚在遠方回應。"),
            StoryPage(StoryScene.SUNRISE, "守護靈輕輕地說：「謝謝你。這座島，因為你的每一分鐘專注，完全重生了。」"),
            StoryPage(StoryScene.FAREWELL, "這不是結束。只要你還在專注，島就會一直陪著你。\n\n孤島生存 · 完"),
        ),
    ),
    ;

    companion object {
        /** Chapters unlocked by going from [fromLevel] to [toLevel] (the opening is not one of them). */
        fun reached(fromLevel: Int, toLevel: Int): List<StoryChapter> =
            entries.filter { it.level > 0 && it.level > fromLevel && it.level <= toLevel }

        /** Chapters a player at [level] may watch again (the opening always). */
        fun unlocked(level: Int): List<StoryChapter> = entries.filter { it.level <= level }
    }
}
