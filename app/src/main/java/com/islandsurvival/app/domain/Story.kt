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
 * an ending at the top level. The same people come back from chapter to chapter: the spirit,
 * 阿海 the sailor, 栗子 the fox, 陳伯 the tea merchant and 小麥, 阿海's niece. Enum names are stored as "seen", so existing ones never change. Each is shown once, after the level-up celebration; all of them can be
 * watched again from settings once reached.
 */
enum class StoryChapter(val level: Int, val title: String, val pages: List<StoryPage>) {
    INTRO(
        0, "序章：漂流",
        listOf(
            StoryPage(StoryScene.STORM, "那一夜，暴風雨吞沒了你的小船。浪一道比一道高，你緊緊抓著一塊木板。"),
            StoryPage(StoryScene.SHORE, "醒來時，你躺在一片小小的沙灘上。四周只有海，和一間快要倒塌的小屋。"),
            StoryPage(StoryScene.SHORE, "口袋裡的手機泡了水，螢幕再也亮不起來。這是很久以來，你第一次只聽得見海浪。"),
            StoryPage(StoryScene.SPIRIT, "沙漏裡走出一個發光的身影：「我是這座島的守護靈。這座島沉睡了很久……只有專注的力量能叫醒它。」"),
            StoryPage(StoryScene.EMBERS, "「你每專注一分鐘，島就多一分生機。但如果你分心、放棄，島會挨餓，甚至燃起大火。」"),
            StoryPage(StoryScene.NAMING, "「從今天起，這就是你的島了。給它取個名字吧。」"),
        ),
    ),
    SPROUT(
        5, "第一章：第一片綠",
        listOf(
            StoryPage(StoryScene.RAINBOW, "下了一整夜的雨。早上推開門，沙地上冒出一片嫩綠的草，海上掛著一道彩虹。"),
            StoryPage(StoryScene.SHORE, "你蹲下來數，一共十七株。昨天這裡明明只有沙。"),
            StoryPage(StoryScene.SPIRIT, "守護靈摸了摸草尖：「島記得你。你專注的每一分鐘，它都收下了。」"),
            StoryPage(StoryScene.SPIRIT, "「別急著讓它一下子長大。每天一點點，根才會扎得深。」"),
            StoryPage(StoryScene.SUNRISE, "傍晚，你在小屋前種下第一棵樹苗。第一次覺得，這裡也許可以是家。"),
        ),
    ),
    SHIP(
        10, "第二章：遠方的船",
        listOf(
            StoryPage(StoryScene.SHIP, "某個清晨，海平線上出現一面白帆。被島上的燈火吸引，一艘小船慢慢靠了岸。"),
            StoryPage(StoryScene.SHIP, "船長是個曬得黝黑的年輕人。他說他叫阿海，在這片海上跑了好多年。"),
            StoryPage(StoryScene.SHIP, "「好久沒看到有人住的島了。」阿海卸下一箱米和幾袋種子，「先給你，當作見面禮。」"),
            StoryPage(StoryScene.SPIRIT, "船走後，守護靈說：「有燈火的地方，就會有人來。你點亮的，不只是你自己的島。」"),
            StoryPage(StoryScene.SHORE, "你在沙灘上插了一面旗子，好讓阿海下次回來時，一眼就能找到。"),
        ),
    ),
    FOREST(
        15, "第三章：森林裡的聲音",
        listOf(
            StoryPage(StoryScene.FOREST, "領土開拓到島的深處，一片沉睡的森林。樹影裡有螢火蟲，也有窸窸窣窣的腳步聲。"),
            StoryPage(StoryScene.FOREST, "一隻小狐狸從樹後探出頭，盯著你看了很久。牠的尾巴尖是栗子色的。"),
            StoryPage(StoryScene.FOREST, "你把飯糰掰了一半放在石頭上，退開幾步。小狐狸叼走飯糰，一溜煙跑掉了。"),
            StoryPage(StoryScene.SHORE, "第二天早上，小屋門口多了一顆松果。你決定叫牠「栗子」。"),
            StoryPage(StoryScene.SPIRIT, "守護靈說：「森林裡的動物都在等，等一個願意留下來、好好照顧這座島的人。」"),
        ),
    ),
    MARKET(
        20, "第四章：第一個市集",
        listOf(
            StoryPage(StoryScene.SHIP, "阿海真的回來了，身後還跟著三艘船，坐滿了商人。"),
            StoryPage(StoryScene.MARKET, "沙灘上搭起攤位，香料、布匹和糖果的味道飄滿港口。栗子在攤位之間鑽來鑽去。"),
            StoryPage(StoryScene.MARKET, "賣茶的陳伯對你眨眨眼：「做生意要看人。這座島的主人很專心，我信得過。」"),
            StoryPage(StoryScene.MARKET, "「我走過很多島。主人一分心，島就跟著荒掉。你的島不一樣，它在長大。」"),
            StoryPage(StoryScene.FESTIVAL, "收攤時，陳伯留下一包茶葉：「專注累了就泡一杯。下次來，我要看到更熱鬧的島。」"),
        ),
    ),
    FESTIVAL(
        25, "第五章：燈籠節",
        listOf(
            StoryPage(StoryScene.SHIP, "這次阿海帶來一個綁辮子的小女孩。「我姪女小麥，她吵著要看你的島。」"),
            StoryPage(StoryScene.FESTIVAL, "小麥一上岸就提議：「我們來辦燈籠節吧！」大家在沙灘上點起一盞又一盞燈籠。"),
            StoryPage(StoryScene.FESTIVAL, "小麥問你：「每天專注那麼久，不會無聊嗎？」你想了想：「一開始會。現在，就像吃飯一樣自然。」"),
            StoryPage(StoryScene.FESTIVAL, "燈籠飄上夜空，倒映在海面上，像兩片星空。"),
            StoryPage(StoryScene.SPIRIT, "守護靈在火光裡笑了：「你看，你的專注，已經變成大家的家了。」"),
        ),
    ),
    STORM_AGAIN(
        30, "第六章：再一次的風暴",
        listOf(
            StoryPage(StoryScene.STORM, "又是一個暴風雨的夜晚，和你漂流來的那天一模一樣。燈籠一盞一盞被吹熄。"),
            StoryPage(StoryScene.STORM, "你有點發抖。那一夜的記憶又回來了：冰冷的海水，怎麼也抓不住的木板。"),
            StoryPage(StoryScene.EMBERS, "但這一次，你不是一個人。阿海和島民搬沙包、綁屋頂，小麥抱著栗子守在小屋裡。"),
            StoryPage(StoryScene.STORM, "有人大喊：「碼頭的繩子斷了！」你衝出去，和大家一起把船拉回岸邊。"),
            StoryPage(StoryScene.SUNRISE, "天亮了，島還在。守護靈說：「島變強了，因為守著它的人變多了。」"),
        ),
    ),
    CAVE(
        35, "第七章：發光的洞穴",
        listOf(
            StoryPage(StoryScene.CAVE, "退潮時，北邊岩壁露出一個洞口。栗子先鑽了進去，你只好跟上。"),
            StoryPage(StoryScene.CAVE, "洞裡長滿會發光的水晶，一閃一閃，像在說話。"),
            StoryPage(StoryScene.CAVE, "水晶裡映著模糊的畫面：很久以前，這座島也很熱鬧。"),
            StoryPage(StoryScene.CAVE, "後來，人們漸漸只顧著手裡發亮的小方塊，低著頭走路，忘了照顧田，也忘了抬頭看海。"),
            StoryPage(StoryScene.SPIRIT, "守護靈看著那些畫面，很久都沒有說話。"),
        ),
    ),
    SPIRIT_PAST(
        40, "第八章：守護靈的過去",
        listOf(
            StoryPage(StoryScene.SPIRIT, "那天晚上，守護靈終於開口：「我曾經是這座島的第一個主人。」"),
            StoryPage(StoryScene.SPIRIT, "「那時我總告訴自己：再看一下就好，再一下就好。一天就這樣過去了，然後是一年。」"),
            StoryPage(StoryScene.EMBERS, "「島一點一點餓壞了，最後燒了一場好大的火。等我回過神，只剩下我自己，和這只沙漏。」"),
            StoryPage(StoryScene.SPIRIT, "「我把剩下的力量都放進沙漏裡，等一個能比我更專心的人。」"),
            StoryPage(StoryScene.SUNRISE, "「謝謝你，讓我又看到這座島醒過來。」守護靈的光，比平常亮了一點。"),
        ),
    ),
    METEOR(
        45, "第九章：流星雨",
        listOf(
            StoryPage(StoryScene.METEOR, "夏天的夜裡，滿天流星劃過海面。島民都爬上屋頂，一個接一個許願。"),
            StoryPage(StoryScene.METEOR, "阿海希望海上永遠風平浪靜，陳伯希望茶葉賣得好。栗子在屋頂上睡著了。"),
            StoryPage(StoryScene.METEOR, "小麥問你許了什麼願。你說：「希望明天也能好好專注。」大家都笑了，但你是認真的。"),
            StoryPage(StoryScene.SPIRIT, "守護靈小聲說：「這是我聽過最好的願望。因為它每天都能實現。」"),
        ),
    ),
    LIGHTHOUSE(
        50, "第十章：古老的燈塔",
        listOf(
            StoryPage(StoryScene.FOREST, "島的另一端，你們在藤蔓底下找到一座古老的燈塔。門鎖生鏽，窗戶全碎了。"),
            StoryPage(StoryScene.LIGHTHOUSE, "修燈塔花了好幾個月。白天搬石頭，晚上點著油燈畫圖，大家輪流專注做好自己那一份。"),
            StoryPage(StoryScene.LIGHTHOUSE, "點燈那天，全島的人都來了。光一路照到很遠很遠的海上。"),
            StoryPage(StoryScene.SPIRIT, "守護靈說：「這座燈塔，是我當年沒能守住的東西。今天，你幫我把它點亮了。」"),
            StoryPage(StoryScene.LIGHTHOUSE, "從此以後，迷路的船都找得到回家的路。"),
        ),
    ),
    LOST_SHIP(
        55, "第十一章：迷航的船",
        listOf(
            StoryPage(StoryScene.STORM, "濃霧籠罩海面。半夜，守燈塔的小麥跑來敲門：「外面有船在礁石之間打轉！」"),
            StoryPage(StoryScene.LIGHTHOUSE, "你們把燈塔的光轉向那艘船，一次又一次。船跟著光，慢慢繞開礁石。"),
            StoryPage(StoryScene.SHIP, "船靠岸了，上面是一家四口。爸爸說：「我們以為這片海上已經沒有人了。」"),
            StoryPage(StoryScene.SHORE, "他們累壞了，在小屋裡睡了整整一天。醒來時，桌上擺著陳伯泡的熱茶。"),
            StoryPage(StoryScene.SHIP, "一家人決定留下來。島上，又多了一戶人家。"),
        ),
    ),
    OLD_TREE(
        60, "第十二章：古樹開花",
        listOf(
            StoryPage(StoryScene.FOREST, "森林中央有一棵比燈塔還老的大樹，從你上島以來，一次也沒開過花。"),
            StoryPage(StoryScene.FOREST, "栗子每天都繞著它轉，好像在等什麼。"),
            StoryPage(StoryScene.RAINBOW, "今天早上，它開滿了白色的花。花瓣被風吹到整座島上，連海面都是香的。"),
            StoryPage(StoryScene.SPIRIT, "一片花瓣穿過守護靈的手心。「上一次它開花，是我還是島主的時候。」"),
            StoryPage(StoryScene.FESTIVAL, "大家在樹下野餐，小麥用花瓣編了一頂花冠，戴在你頭上。"),
        ),
    ),
    OLD_FIRE(
        65, "第十三章：火的記憶",
        listOf(
            StoryPage(StoryScene.EMBERS, "乾季來了。一個悶熱的午後，森林邊冒出了煙。你想起守護靈說過的那場大火。"),
            StoryPage(StoryScene.SPIRIT, "守護靈的光開始發抖：「又來了……又來了……」"),
            StoryPage(StoryScene.EMBERS, "但這一次，大家知道該怎麼做：挖溝、提水、守著風向。阿海指揮，小麥帶著孩子們傳水桶。"),
            StoryPage(StoryScene.EMBERS, "火在天黑前熄了，只燒掉一小片草地。"),
            StoryPage(StoryScene.SUNRISE, "守護靈看著被保住的森林，輕聲說：「原來我當年缺的，不只是專注，還有一起守著的人。」"),
        ),
    ),
    HARBOR(
        70, "第十四章：港口",
        listOf(
            StoryPage(StoryScene.MARKET, "碼頭蓋好了。來自不同島嶼的船在這裡停靠，交換貨物，也交換故事。"),
            StoryPage(StoryScene.SHIP, "阿海當上了港口的領航員。「跑了這麼多年的海，還是第一次想在一個地方停下來。」"),
            StoryPage(StoryScene.MARKET, "陳伯的茶攤變成一間小茶館，牆上貼滿各島寄來的明信片。"),
            StoryPage(StoryScene.SHIP, "海上的人都在傳：有一座島，主人每天專注，島就一天比一天熱鬧。"),
            StoryPage(StoryScene.SHORE, "你站在碼頭邊看著船進港，想起自己是抱著一塊木板上岸的。"),
        ),
    ),
    WHALE(
        75, "第十五章：鯨魚的歌",
        listOf(
            StoryPage(StoryScene.WHALE, "深夜，海面下傳來低低的歌聲，連小屋的窗戶都跟著輕輕震動。"),
            StoryPage(StoryScene.WHALE, "一頭巨大的鯨魚游到岸邊，噴出一道銀色水柱。水珠落在大家身上，暖暖的。"),
            StoryPage(StoryScene.SPIRIT, "守護靈說：「牠是這片海最老的居民。島睡著之後，牠就再也沒來過。」"),
            StoryPage(StoryScene.WHALE, "「牠來，是因為這座島終於又醒過來了。」"),
            StoryPage(StoryScene.WHALE, "從那天起，每到滿月，鯨魚都會在外海唱一首歌。小麥說，那是在說晚安。"),
        ),
    ),
    RUINS(
        80, "第十六章：海底的遺跡",
        listOf(
            StoryPage(StoryScene.CAVE, "一次罕見的大退潮，海底露出一片石頭遺跡。鯨魚在旁邊游著，像在帶路。"),
            StoryPage(StoryScene.CAVE, "遺跡中央的石台上，放著另一只沙漏，比守護靈的那只大上好幾倍。"),
            StoryPage(StoryScene.CAVE, "沙漏裡的沙只剩最後一點點，正一粒一粒往下落。"),
            StoryPage(StoryScene.SPIRIT, "守護靈的光晃了一下：「這是島的心。等沙全部落完，島就會完全醒過來。」"),
            StoryPage(StoryScene.SPIRIT, "你問：「那你呢？」守護靈沒有回答，只是笑了笑。"),
        ),
    ),
    HARVEST(
        85, "第十七章：豐收祭",
        listOf(
            StoryPage(StoryScene.FESTIVAL, "稻子熟了，果樹壓彎了枝。全島辦了一場三天三夜的豐收祭。"),
            StoryPage(StoryScene.MARKET, "攤位一路排到碼頭，陳伯的茶館擠滿了人，連鯨魚都在外海跟著歌聲換氣。"),
            StoryPage(StoryScene.FESTIVAL, "小麥長高了，現在是燈塔的守夜人。她說：「我以後也要有一座自己的島。」"),
            StoryPage(StoryScene.SHORE, "你忽然發現，已經想不起剛漂流來時，這裡有多安靜了。"),
            StoryPage(StoryScene.SPIRIT, "守護靈坐在你旁邊看煙火，難得地沒有說話。"),
        ),
    ),
    STAR_BRIDGE(
        90, "第十八章：星之橋",
        listOf(
            StoryPage(StoryScene.METEOR, "那一晚，流星沒有落進海裡，而是排成一條發光的橋，從島的心一直連到天上。"),
            StoryPage(StoryScene.METEOR, "島民都跑出來看。栗子對著天空叫了好久。"),
            StoryPage(StoryScene.SPIRIT, "守護靈望著那座橋，聲音很輕：「快了。等島完全醒來，我就可以休息了。」"),
            StoryPage(StoryScene.SPIRIT, "「休息，是要去哪裡？」你問。"),
            StoryPage(StoryScene.SPIRIT, "「去一個不用再等的地方。」守護靈說，「別擔心，那是好事。」"),
        ),
    ),
    FAREWELL_SIGN(
        95, "第十九章：越來越淡的光",
        listOf(
            StoryPage(StoryScene.SPIRIT, "這陣子，守護靈的光一天比一天淡。早上還看得見，到了中午只剩一點微光。"),
            StoryPage(StoryScene.SPIRIT, "你問它會不會痛。它笑著搖頭：「就像要睡著那樣，很舒服。」"),
            StoryPage(StoryScene.LIGHTHOUSE, "你們坐在燈塔頂上看了一整晚的海。它說了很多以前的事，你都記下來了。"),
            StoryPage(StoryScene.SPIRIT, "「別難過。島會記得你，就像它記得我。」"),
            StoryPage(StoryScene.LIGHTHOUSE, "「最後一段路，讓我陪你走完。」"),
        ),
    ),
    ENDING(
        100, "終章：重生",
        listOf(
            StoryPage(StoryScene.SUNRISE, "太陽升起時，整座島都在發光。花開滿了山坡，島民在港口唱歌，鯨魚在遠方回應。"),
            StoryPage(StoryScene.CAVE, "島的心裡，最後一粒沙落下了。"),
            StoryPage(StoryScene.SPIRIT, "守護靈的光變得好亮好亮，亮到你幾乎看不清它的樣子。"),
            StoryPage(StoryScene.SUNRISE, "「謝謝你。這座島，因為你的每一分鐘專注，完全重生了。」"),
            StoryPage(StoryScene.SUNRISE, "光散開來，落在每一片葉子、每一朵浪花上。栗子跳進你懷裡，小麥握住你的手。"),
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
