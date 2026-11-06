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
    RAINBOW, FOREST, MARKET, CAVE, METEOR,
}

data class StoryPage(val scene: StoryScene, val text: String)

/**
 * The island's story: an opening for new players, a chapter every five levels on the way, and
 * an ending at the top level. Enum names are stored as "seen", so existing ones never change. Each is shown once, after the level-up celebration; all of them can be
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
    SPROUT(
        5, "第一章：第一片綠",
        listOf(
            StoryPage(StoryScene.RAINBOW, "下了一整夜的雨。早上走出小屋，沙地上冒出了一片嫩綠的草，海上掛著一道彩虹。"),
            StoryPage(StoryScene.SPIRIT, "守護靈蹲下來摸了摸草尖：「你看，島記得你。你專注的每一分鐘，它都收下了。」"),
        ),
    ),
    SHIP(
        10, "第二章：遠方的船",
        listOf(
            StoryPage(StoryScene.SHIP, "某個早晨，海平線上出現了一面帆。被你島上的燈火吸引，一艘小船靠了岸。"),
            StoryPage(StoryScene.SHIP, "船上的旅人說：「好久沒看到有人住的島了。」他們留下了補給，答應會再回來。"),
        ),
    ),
    FOREST(
        15, "第三章：森林裡的聲音",
        listOf(
            StoryPage(StoryScene.FOREST, "領土開拓到了島的深處，一片沉睡的森林。樹影裡有螢火蟲，也有窸窸窣窣的腳步聲。"),
            StoryPage(StoryScene.FOREST, "一隻小狐狸從樹後探出頭，盯著你看了很久，才慢慢走過來。"),
            StoryPage(StoryScene.SPIRIT, "守護靈說：「森林裡的動物都在等。等一個願意留下來、好好照顧這座島的人。」"),
        ),
    ),
    MARKET(
        20, "第四章：第一個市集",
        listOf(
            StoryPage(StoryScene.MARKET, "旅人真的回來了，還帶著一船的商人。沙灘上搭起攤位，香料、布匹和糖果的味道飄滿整個港口。"),
            StoryPage(StoryScene.MARKET, "一位老商人對你眨眨眼：「做生意要看人。這座島的主人很專心，我信得過。」"),
        ),
    ),
    FESTIVAL(
        25, "第五章：燈籠節",
        listOf(
            StoryPage(StoryScene.FESTIVAL, "島民越來越多。今晚，大家在沙灘上點起燈籠，慶祝這座島的第一個節日。"),
            StoryPage(StoryScene.FESTIVAL, "守護靈在火光裡笑了：「你看，你的專注，已經變成了大家的家。」"),
        ),
    ),
    STORM_AGAIN(
        30, "第六章：再一次的風暴",
        listOf(
            StoryPage(StoryScene.STORM, "又是一個暴風雨的夜晚，和你漂流來的那天一模一樣。浪拍上岸，燈籠一盞一盞被吹熄。"),
            StoryPage(StoryScene.EMBERS, "但這一次，你不是一個人。島民一起搬沙包、綁屋頂，守在小屋旁邊一整夜。"),
            StoryPage(StoryScene.SUNRISE, "天亮了，島還在。守護靈說：「島變強了，因為守著它的人變多了。」"),
        ),
    ),
    CAVE(
        35, "第七章：發光的洞穴",
        listOf(
            StoryPage(StoryScene.CAVE, "退潮時，北邊的岩壁露出一個洞口。洞裡長滿了會發光的水晶，一閃一閃，像在說話。"),
            StoryPage(StoryScene.CAVE, "水晶裡映著模糊的畫面：很久以前，這座島也很熱鬧。後來，人們漸漸只顧著手裡發亮的東西，忘了照顧島。"),
            StoryPage(StoryScene.SPIRIT, "守護靈看著那些畫面，很久沒有說話。"),
        ),
    ),
    SPIRIT_PAST(
        40, "第八章：守護靈的過去",
        listOf(
            StoryPage(StoryScene.SPIRIT, "那天晚上，守護靈終於開口：「我曾經是這座島的第一個主人。」"),
            StoryPage(StoryScene.EMBERS, "「我也分心過。島一點一點餓壞了，最後燒了一場好大的火。等我回過神，只剩下我自己，和這只沙漏。」"),
            StoryPage(StoryScene.SPIRIT, "「所以我一直在等。等一個能比我更專心的人。謝謝你，讓我又看到這座島醒過來。」"),
        ),
    ),
    METEOR(
        45, "第九章：流星雨",
        listOf(
            StoryPage(StoryScene.METEOR, "夏天的夜裡，滿天的流星劃過海面。島民都爬上屋頂，一個接一個許願。"),
            StoryPage(StoryScene.METEOR, "有個孩子問你許了什麼願。你想了想，說：「希望明天也能好好專注。」大家都笑了，但你是認真的。"),
        ),
    ),
    LIGHTHOUSE(
        50, "第十章：古老的燈塔",
        listOf(
            StoryPage(StoryScene.LIGHTHOUSE, "島的另一端，你們找到了一座被藤蔓蓋住的古老燈塔。"),
            StoryPage(StoryScene.LIGHTHOUSE, "你們一起修好了它。燈塔再次亮起，光一路照到很遠很遠的海上。迷路的船，從此找得到回家的路。"),
        ),
    ),
    LOST_SHIP(
        55, "第十一章：迷航的船",
        listOf(
            StoryPage(StoryScene.STORM, "濃霧裡，一艘船失去了方向，在礁石之間打轉。"),
            StoryPage(StoryScene.LIGHTHOUSE, "燈塔的光穿過霧，船跟著光慢慢靠岸。船上是一家人，他們說：「我們本來以為，這片海上已經沒有人了。」"),
            StoryPage(StoryScene.SHIP, "他們決定留下來。島上，又多了一戶人家。"),
        ),
    ),
    OLD_TREE(
        60, "第十二章：古樹開花",
        listOf(
            StoryPage(StoryScene.FOREST, "森林中央有一棵比燈塔還老的大樹，從你上島以來，一次也沒開過花。"),
            StoryPage(StoryScene.RAINBOW, "今天早上，它開滿了白色的花。花瓣被風吹到整座島上，連海面都是香的。"),
            StoryPage(StoryScene.SPIRIT, "守護靈說：「上一次它開花，是我還是島主的時候。」"),
        ),
    ),
    OLD_FIRE(
        65, "第十三章：火的記憶",
        listOf(
            StoryPage(StoryScene.EMBERS, "乾季來了。有一天，森林邊冒出了煙。你想起守護靈說過的那場大火。"),
            StoryPage(StoryScene.EMBERS, "這一次，大家知道該怎麼做：挖溝、提水、守著風向。火在天黑前熄了，只燒掉一小片草地。"),
            StoryPage(StoryScene.SUNRISE, "守護靈看著被保住的森林，輕聲說：「原來，這就是我當年缺少的東西。」"),
        ),
    ),
    HARBOR(
        70, "第十四章：港口",
        listOf(
            StoryPage(StoryScene.MARKET, "碼頭蓋好了。來自不同島嶼的船在這裡停靠，交換貨物，也交換故事。"),
            StoryPage(StoryScene.SHIP, "有人說，這片海上的人都在傳：有一座島，主人每天專注，島就一天比一天熱鬧。"),
        ),
    ),
    WHALE(
        75, "第十五章：鯨魚的歌",
        listOf(
            StoryPage(StoryScene.WHALE, "深夜，海面下傳來低低的歌聲。一頭巨大的鯨魚游到岸邊，噴出一道銀色的水柱。"),
            StoryPage(StoryScene.WHALE, "守護靈說：「牠是這片海最老的居民。牠來，是因為這座島終於又醒過來了。」"),
        ),
    ),
    RUINS(
        80, "第十六章：海底的遺跡",
        listOf(
            StoryPage(StoryScene.CAVE, "一次大退潮，海底露出了一片石頭遺跡。中間的石台上，放著另一只沙漏，比守護靈的那只更大。"),
            StoryPage(StoryScene.SPIRIT, "守護靈的光晃了一下：「這是島的心。它一直在等，等島完全醒過來的那一天。」"),
        ),
    ),
    HARVEST(
        85, "第十七章：豐收祭",
        listOf(
            StoryPage(StoryScene.FESTIVAL, "田裡的稻子熟了，果樹壓彎了枝。全島辦了一場三天三夜的豐收祭。"),
            StoryPage(StoryScene.MARKET, "攤位一路排到碼頭，連鯨魚都在外海跟著歌聲換氣。你忽然發現，已經想不起剛漂流來時，這裡有多安靜了。"),
        ),
    ),
    STAR_BRIDGE(
        90, "第十八章：星之橋",
        listOf(
            StoryPage(StoryScene.METEOR, "那一晚，流星沒有落進海裡，而是排成一條發光的橋，從島的心一直連到天上。"),
            StoryPage(StoryScene.SPIRIT, "守護靈望著那座橋，聲音很輕：「快了。等島完全醒來，我就可以休息了。」"),
        ),
    ),
    FAREWELL_SIGN(
        95, "第十九章：越來越淡的光",
        listOf(
            StoryPage(StoryScene.SPIRIT, "這陣子，守護靈的光一天比一天淡。你問它會不會痛，它笑著搖頭。"),
            StoryPage(StoryScene.LIGHTHOUSE, "「別難過。島會記得你，就像它記得我。最後一段路，讓我陪你走完。」"),
        ),
    ),
    ENDING(
        100, "終章：重生",
        listOf(
            StoryPage(StoryScene.SUNRISE, "太陽升起時，整座島都在發光。花開滿了山坡，島民在港口唱歌，鯨魚在遠方回應。"),
            StoryPage(StoryScene.SUNRISE, "守護靈輕輕地說：「謝謝你。這座島，因為你的每一分鐘專注，完全重生了。」"),
            StoryPage(StoryScene.FAREWELL, "這不是結束。只要你還在專注，島就會一直陪著你。\n\n孤島求生 · 完"),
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
