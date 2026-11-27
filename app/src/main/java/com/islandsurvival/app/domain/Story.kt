package com.islandsurvival.app.domain

/** The island's name, picked at the end of the opening story (and changeable in settings). */
object IslandName {
    val DEFAULT: String get() = tr("無名島", "Nameless Isle")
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

data class StoryPage(val scene: StoryScene, private val textTxt: Txt) {
    val text: String get() = textTxt.toString()
}

/**
 * The island's story: an opening for new players, a chapter every five levels on the way, and
 * an ending at the top level. The same people come back from chapter to chapter: the spirit,
 * 海翔 the sailor, 栗子 the fox, 陳伯 the tea merchant and 麥穗, 海翔's niece. Enum names are stored as "seen", so existing ones never change. Each is shown once, after the level-up celebration; all of them can be
 * watched again from settings once reached.
 */
enum class StoryChapter(val level: Int, private val titleText: Txt, val pages: List<StoryPage>) {
    INTRO(
        0, Txt("序章：漂流", "Prologue: Adrift"),
        listOf(
            StoryPage(StoryScene.STORM, Txt("那一夜，暴風雨吞沒了你的小船。浪一道比一道高，你緊緊抓著一塊木板。", "That night the storm swallowed your little boat. The waves rose one after another, and you clung to a single plank.")),
            StoryPage(StoryScene.SHORE, Txt("醒來時，你躺在一片小小的沙灘上。四周只有海，和一間快要倒塌的小屋。", "You woke on a tiny beach. Nothing but sea all around, and a hut about to fall down.")),
            StoryPage(StoryScene.SHORE, Txt("口袋裡的手機泡了水，螢幕再也亮不起來。這是很久以來，你第一次只聽得見海浪。", "The phone in your pocket had drowned; its screen would never light up again. For the first time in a long while, all you could hear was the waves.")),
            StoryPage(StoryScene.SPIRIT, Txt("沙漏裡走出一個發光的身影：「我是這座島的守護靈。這座島沉睡了很久……只有專注的力量能叫醒它。」", "A glowing figure stepped out of an hourglass: “I am the spirit of this island. It has slept for a very long time… only the power of focus can wake it.”")),
            StoryPage(StoryScene.EMBERS, Txt("「你每專注一分鐘，島就多一分生機。但如果你分心、放棄，土地會變得貧瘠，甚至燃起大火。」", "“Every minute you focus brings the island a little more life. But if you get distracted or give up, the land goes barren, and may even catch fire.”")),
            StoryPage(StoryScene.NAMING, Txt("「從今天起，這就是你的島了。給它取個名字吧。」", "“From today, this island is yours. Give it a name.”")),
        ),
    ),
    SPROUT(
        5, Txt("第一章：第一片綠", "Chapter 1: The First Green"),
        listOf(
            StoryPage(StoryScene.RAINBOW, Txt("下了一整夜的雨。早上推開門，沙地上冒出一片嫩綠的草，海上掛著一道彩虹。", "It rained all night. In the morning you opened the door to fresh green grass on the sand, and a rainbow over the sea.")),
            StoryPage(StoryScene.SHORE, Txt("你蹲下來數，一共十七株。昨天這裡明明只有沙。", "You knelt and counted: seventeen shoots. Yesterday there had been only sand.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈摸了摸草尖：「島記得你。你專注的每一分鐘，它都收下了。」", "The spirit touched a blade of grass: “The island remembers you. It kept every minute you focused.”")),
            StoryPage(StoryScene.SPIRIT, Txt("「別急著讓它一下子長大。每天一點點，根才會扎得深。」", "“Don’t rush it to grow all at once. A little each day, and the roots go deep.”")),
            StoryPage(StoryScene.SUNRISE, Txt("傍晚，你在小屋前種下第一棵樹苗。第一次覺得，這裡也許可以是家。", "At dusk you planted your first sapling by the hut. For the first time, this place felt like it could be home.")),
        ),
    ),
    SHIP(
        10, Txt("第二章：遠方的船", "Chapter 2: A Ship from Afar"),
        listOf(
            StoryPage(StoryScene.SHIP, Txt("某個清晨，海平線上出現一面白帆。被島上的燈火吸引，一艘小船慢慢靠了岸。", "One morning a white sail appeared on the horizon. Drawn by the island’s lights, a small boat came slowly ashore.")),
            StoryPage(StoryScene.SHIP, Txt("船長是個曬得黝黑的年輕人。他說他叫海翔，在這片海上跑了好多年。", "The skipper was a sun-browned young man. He said his name was Kai, and he had sailed these waters for years.")),
            StoryPage(StoryScene.SHIP, Txt("「好久沒看到有人住的島了。」海翔卸下一箱米和幾袋種子，「先給你，當作見面禮。」", "“Haven’t seen anyone living on an island in ages.” Kai unloaded a crate of rice and a few bags of seeds. “For you. Call it a hello.”")),
            StoryPage(StoryScene.SPIRIT, Txt("船走後，守護靈說：「有燈火的地方，就會有人來。你點亮的，不只是你自己的島。」", "When the boat had gone, the spirit said: “Where there are lights, people will come. What you light up isn’t only your own island.”")),
            StoryPage(StoryScene.SHORE, Txt("你在沙灘上插了一面旗子，好讓海翔下次回來時，一眼就能找到。", "You planted a flag on the beach so Kai would find the island at a glance next time.")),
        ),
    ),
    FOREST(
        15, Txt("第三章：森林裡的聲音", "Chapter 3: Voices in the Forest"),
        listOf(
            StoryPage(StoryScene.FOREST, Txt("領土開拓到島的深處，一片沉睡的森林。樹影裡有螢火蟲，也有窸窸窣窣的腳步聲。", "Your land reached deep into the island: a sleeping forest, with fireflies among the trees and something rustling.")),
            StoryPage(StoryScene.FOREST, Txt("一隻小狐狸從樹後探出頭，盯著你看了很久。牠的尾巴尖是栗子色的。", "A little fox peeked out from behind a trunk and stared at you for a long time. The tip of its tail was the colour of chestnuts.")),
            StoryPage(StoryScene.FOREST, Txt("你把飯糰掰了一半放在石頭上，退開幾步。小狐狸叼走飯糰，一溜煙跑掉了。", "You broke your rice ball in half, left it on a rock and stepped back. The fox snatched it and was gone in a flash.")),
            StoryPage(StoryScene.SHORE, Txt("第二天早上，小屋門口多了一顆松果。你決定叫牠「栗子」。", "The next morning there was a pine cone at the hut’s door. You decided to call the fox “Chestnut”.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈說：「森林裡的動物都在等，等一個願意留下來、好好照顧這座島的人。」", "The spirit said: “The forest’s animals are waiting, for someone willing to stay and look after this island.”")),
        ),
    ),
    MARKET(
        20, Txt("第四章：第一個市集", "Chapter 4: The First Market"),
        listOf(
            StoryPage(StoryScene.SHIP, Txt("海翔真的回來了，身後還跟著三艘船，坐滿了商人。", "Kai really did come back, with three more ships full of traders behind him.")),
            StoryPage(StoryScene.MARKET, Txt("沙灘上搭起攤位，香料、布匹和糖果的味道飄滿港口。栗子在攤位之間鑽來鑽去。", "Stalls went up on the beach, and the smell of spices, cloth and sweets filled the harbour. Chestnut darted between the stalls.")),
            StoryPage(StoryScene.MARKET, Txt("賣茶的陳伯對你眨眨眼：「做生意要看人。這座島的主人很專心，我信得過。」", "Uncle Chen, who sold tea, winked at you: “In business you judge people. This island’s owner knows how to focus. I trust that.”")),
            StoryPage(StoryScene.MARKET, Txt("「我走過很多島。主人一分心，島就跟著荒掉。你的島不一樣，它在長大。」", "“I’ve seen many islands. When the owner gets distracted, the island goes to ruin. Yours is different. It’s growing.”")),
            StoryPage(StoryScene.FESTIVAL, Txt("收攤時，陳伯留下一包茶葉：「專注累了就泡一杯。下次來，我要看到更熱鬧的島。」", "Packing up, Uncle Chen left a bag of tea leaves: “Brew a cup when focusing tires you. Next time, I want to see a livelier island.”")),
        ),
    ),
    FESTIVAL(
        25, Txt("第五章：燈籠節", "Chapter 5: The Lantern Festival"),
        listOf(
            StoryPage(StoryScene.SHIP, Txt("這次海翔帶來一個綁辮子的小女孩。「我姪女麥穗，她吵著要看你的島。」", "This time Kai brought a little girl with braids. “My niece Maisie. She begged to see your island.”")),
            StoryPage(StoryScene.FESTIVAL, Txt("麥穗一上岸就提議：「我們來辦燈籠節吧！」大家在沙灘上點起一盞又一盞燈籠。", "The moment Maisie landed she said, “Let’s have a lantern festival!” and everyone lit lantern after lantern on the beach.")),
            StoryPage(StoryScene.FESTIVAL, Txt("麥穗問你：「每天專注那麼久，不會無聊嗎？」你想了想：「一開始會。現在，就像吃飯一樣自然。」", "Maisie asked you: “Isn’t focusing that long every day boring?” You thought about it. “At first. Now it’s as natural as eating.”")),
            StoryPage(StoryScene.FESTIVAL, Txt("燈籠飄上夜空，倒映在海面上，像兩片星空。", "The lanterns floated into the night sky and shone back from the sea, like two skies full of stars.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈在火光裡笑了：「你看，你的專注，已經變成大家的家了。」", "The spirit smiled in the firelight: “Look. Your focus has become everyone’s home.”")),
        ),
    ),
    STORM_AGAIN(
        30, Txt("第六章：再一次的風暴", "Chapter 6: Another Storm"),
        listOf(
            StoryPage(StoryScene.STORM, Txt("又是一個暴風雨的夜晚，和你漂流來的那天一模一樣。燈籠一盞一盞被吹熄。", "Another stormy night, just like the night you washed ashore. One by one the lanterns blew out.")),
            StoryPage(StoryScene.STORM, Txt("你有點發抖。那一夜的記憶又回來了：冰冷的海水，怎麼也抓不住的木板。", "You shivered a little. That night came back to you: the icy water, the plank you couldn’t hold on to.")),
            StoryPage(StoryScene.EMBERS, Txt("但這一次，你不是一個人。海翔和島民搬沙包、綁屋頂，麥穗抱著栗子守在小屋裡。", "But this time you weren’t alone. Kai and the islanders hauled sandbags and tied down roofs; Maisie held Chestnut tight in the hut.")),
            StoryPage(StoryScene.STORM, Txt("有人大喊：「碼頭的繩子斷了！」你衝出去，和大家一起把船拉回岸邊。", "Someone shouted, “The dock rope’s snapped!” You ran out and helped pull the boats back to shore.")),
            StoryPage(StoryScene.SUNRISE, Txt("天亮了，島還在。守護靈說：「島變強了，因為守著它的人變多了。」", "Day broke, and the island was still there. The spirit said: “The island is stronger, because more people are watching over it.”")),
        ),
    ),
    CAVE(
        35, Txt("第七章：發光的洞穴", "Chapter 7: The Glowing Cave"),
        listOf(
            StoryPage(StoryScene.CAVE, Txt("退潮時，北邊岩壁露出一個洞口。栗子先鑽了進去，你只好跟上。", "At low tide an opening appeared in the northern cliff. Chestnut slipped in first, so you had to follow.")),
            StoryPage(StoryScene.CAVE, Txt("洞裡長滿會發光的水晶，一閃一閃，像在說話。", "The cave was full of glowing crystals, twinkling as if they were talking.")),
            StoryPage(StoryScene.CAVE, Txt("水晶裡映著模糊的畫面：很久以前，這座島也很熱鬧。", "Hazy pictures shone in the crystals: long ago, this island had been full of life too.")),
            StoryPage(StoryScene.CAVE, Txt("後來，人們漸漸只顧著手裡發亮的小方塊，低著頭走路，忘了照顧田，也忘了抬頭看海。", "Then people began to care only about the little glowing squares in their hands. They walked with their heads down, forgot the fields, forgot to look up at the sea.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈看著那些畫面，很久都沒有說話。", "The spirit watched the pictures and said nothing for a long time.")),
        ),
    ),
    SPIRIT_PAST(
        40, Txt("第八章：守護靈的過去", "Chapter 8: The Spirit’s Past"),
        listOf(
            StoryPage(StoryScene.SPIRIT, Txt("那天晚上，守護靈終於開口：「我曾經是這座島的第一個主人。」", "That night the spirit finally spoke: “I was once this island’s first owner.”")),
            StoryPage(StoryScene.SPIRIT, Txt("「那時我總告訴自己：再看一下就好，再一下就好。一天就這樣過去了，然後是一年。」", "“I always told myself: just a little longer, just a little more. A day went by like that, then a year.”")),
            StoryPage(StoryScene.EMBERS, Txt("「土地一點一點變得貧瘠，最後燒了一場好大的火。等我回過神，只剩下我自己，和這只沙漏。」", "“Bit by bit the land went barren, and at last a great fire burned it. When I came to my senses, there was only me, and this hourglass.”")),
            StoryPage(StoryScene.SPIRIT, Txt("「我把剩下的力量都放進沙漏裡，等一個能比我更專心的人。」", "“I put all my remaining strength into the hourglass, to wait for someone who could focus better than I did.”")),
            StoryPage(StoryScene.SUNRISE, Txt("「謝謝你，讓我又看到這座島醒過來。」守護靈的光，比平常亮了一點。", "“Thank you for letting me see this island wake again.” The spirit’s light was a little brighter than usual.")),
        ),
    ),
    METEOR(
        45, Txt("第九章：流星雨", "Chapter 9: Meteor Shower"),
        listOf(
            StoryPage(StoryScene.METEOR, Txt("夏天的夜裡，滿天流星劃過海面。島民都爬上屋頂，一個接一個許願。", "On a summer night, shooting stars streaked across the sea. The islanders climbed onto their roofs and made wishes one after another.")),
            StoryPage(StoryScene.METEOR, Txt("海翔希望海上永遠風平浪靜，陳伯希望茶葉賣得好。栗子在屋頂上睡著了。", "Kai wished for calm seas forever; Uncle Chen wished his tea would sell well. Chestnut fell asleep on a roof.")),
            StoryPage(StoryScene.METEOR, Txt("麥穗問你許了什麼願。你說：「希望明天也能好好專注。」大家都笑了，但你是認真的。", "Maisie asked what you wished for. You said, “To focus well tomorrow too.” Everyone laughed, but you meant it.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈小聲說：「這是我聽過最好的願望。因為它每天都能實現。」", "The spirit said softly: “That’s the best wish I’ve ever heard. It can come true every day.”")),
        ),
    ),
    LIGHTHOUSE(
        50, Txt("第十章：古老的燈塔", "Chapter 10: The Old Lighthouse"),
        listOf(
            StoryPage(StoryScene.FOREST, Txt("島的另一端，你們在藤蔓底下找到一座古老的燈塔。門鎖生鏽，窗戶全碎了。", "At the far end of the island you found an old lighthouse under the vines. The lock had rusted and every window was broken.")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("修燈塔花了好幾個月。白天搬石頭，晚上點著油燈畫圖，大家輪流專注做好自己那一份。", "Repairing it took months. Stones by day, plans by oil lamp at night, everyone taking turns to focus on their own part.")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("點燈那天，全島的人都來了。光一路照到很遠很遠的海上。", "On the day it was lit, the whole island came. The light reached far, far out to sea.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈說：「這座燈塔，是我當年沒能守住的東西。今天，你幫我把它點亮了。」", "The spirit said: “This lighthouse is what I failed to keep, long ago. Today you lit it for me.”")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("從此以後，迷路的船都找得到回家的路。", "From then on, every lost ship could find its way home.")),
        ),
    ),
    LOST_SHIP(
        55, Txt("第十一章：迷航的船", "Chapter 11: The Lost Ship"),
        listOf(
            StoryPage(StoryScene.STORM, Txt("濃霧籠罩海面。半夜，守燈塔的麥穗跑來敲門：「外面有船在礁石之間打轉！」", "Thick fog lay over the sea. At midnight Maisie, keeping the lighthouse, knocked at your door: “There’s a ship going round in circles among the rocks!”")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("你們把燈塔的光轉向那艘船，一次又一次。船跟著光，慢慢繞開礁石。", "You turned the lighthouse beam onto the ship, again and again. Following the light, it slowly found its way around the rocks.")),
            StoryPage(StoryScene.SHIP, Txt("船靠岸了，上面是一家四口。爸爸說：「我們以為這片海上已經沒有人了。」", "When it landed, a family of four stepped off. The father said, “We thought nobody lived out here any more.”")),
            StoryPage(StoryScene.SHORE, Txt("他們累壞了，在小屋裡睡了整整一天。醒來時，桌上擺著陳伯泡的熱茶。", "Worn out, they slept in the hut for a whole day. When they woke, there was hot tea from Uncle Chen on the table.")),
            StoryPage(StoryScene.SHIP, Txt("一家人決定留下來。島上，又多了一戶人家。", "The family decided to stay. One more household on the island.")),
        ),
    ),
    OLD_TREE(
        60, Txt("第十二章：古樹開花", "Chapter 12: The Old Tree Blooms"),
        listOf(
            StoryPage(StoryScene.FOREST, Txt("森林中央有一棵比燈塔還老的大樹，從你上島以來，一次也沒開過花。", "In the heart of the forest stood a tree older than the lighthouse. Since you arrived, it had never once flowered.")),
            StoryPage(StoryScene.FOREST, Txt("栗子每天都繞著它轉，好像在等什麼。", "Chestnut circled it every day, as if waiting for something.")),
            StoryPage(StoryScene.RAINBOW, Txt("今天早上，它開滿了白色的花。花瓣被風吹到整座島上，連海面都是香的。", "This morning it was covered in white blossoms. The wind carried the petals over the whole island; even the sea smelled sweet.")),
            StoryPage(StoryScene.SPIRIT, Txt("一片花瓣穿過守護靈的手心。「上一次它開花，是我還是島主的時候。」", "A petal drifted through the spirit’s palm. “The last time it bloomed, I was still the island’s owner.”")),
            StoryPage(StoryScene.FESTIVAL, Txt("大家在樹下野餐，麥穗用花瓣編了一頂花冠，戴在你頭上。", "Everyone picnicked under the tree, and Maisie wove a crown of petals and put it on your head.")),
        ),
    ),
    OLD_FIRE(
        65, Txt("第十三章：火的記憶", "Chapter 13: Memories of Fire"),
        listOf(
            StoryPage(StoryScene.EMBERS, Txt("乾季來了。一個悶熱的午後，森林邊冒出了煙。你想起守護靈說過的那場大火。", "The dry season came. One sultry afternoon, smoke rose at the forest’s edge. You remembered the great fire the spirit had told you about.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈的光開始發抖：「又來了……又來了……」", "The spirit’s light began to tremble: “Not again… not again…”")),
            StoryPage(StoryScene.EMBERS, Txt("但這一次，大家知道該怎麼做：挖溝、提水、守著風向。海翔指揮，麥穗帶著孩子們傳水桶。", "But this time everyone knew what to do: dig trenches, carry water, watch the wind. Kai gave orders, and Maisie led the children passing buckets.")),
            StoryPage(StoryScene.EMBERS, Txt("火在天黑前熄了，只燒掉一小片草地。", "The fire was out before dark, with only a small patch of grass burnt.")),
            StoryPage(StoryScene.SUNRISE, Txt("守護靈看著被保住的森林，輕聲說：「原來我當年缺的，不只是專注，還有一起守著的人。」", "Looking at the forest they had saved, the spirit said quietly: “So it wasn’t only focus I lacked back then. It was people to keep watch with me.”")),
        ),
    ),
    HARBOR(
        70, Txt("第十四章：港口", "Chapter 14: The Harbour"),
        listOf(
            StoryPage(StoryScene.MARKET, Txt("碼頭蓋好了。來自不同島嶼的船在這裡停靠，交換貨物，也交換故事。", "The dock was finished. Ships from other islands moored there to trade goods, and stories.")),
            StoryPage(StoryScene.SHIP, Txt("海翔當上了港口的領航員。「跑了這麼多年的海，還是第一次想在一個地方停下來。」", "Kai became the harbour pilot. “All these years at sea, and this is the first place I’ve wanted to stop.”")),
            StoryPage(StoryScene.MARKET, Txt("陳伯的茶攤變成一間小茶館，牆上貼滿各島寄來的明信片。", "Uncle Chen’s tea stall became a little teahouse, its walls covered in postcards from other islands.")),
            StoryPage(StoryScene.SHIP, Txt("海上的人都在傳：有一座島，主人每天專注，島就一天比一天熱鬧。", "Word spread across the sea: there was an island whose owner focused every day, and it grew livelier by the day.")),
            StoryPage(StoryScene.SHORE, Txt("你站在碼頭邊看著船進港，想起自己是抱著一塊木板上岸的。", "Standing on the dock watching the ships come in, you remembered washing ashore clinging to a plank.")),
        ),
    ),
    WHALE(
        75, Txt("第十五章：鯨魚的歌", "Chapter 15: The Whale’s Song"),
        listOf(
            StoryPage(StoryScene.WHALE, Txt("深夜，海面下傳來低低的歌聲，連小屋的窗戶都跟著輕輕震動。", "Late at night a low song rose from beneath the sea, gently rattling the hut’s windows.")),
            StoryPage(StoryScene.WHALE, Txt("一頭巨大的鯨魚游到岸邊，噴出一道銀色水柱。水珠落在大家身上，暖暖的。", "A huge whale swam up to the shore and blew a silver spout. The drops fell on everyone, warm.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈說：「牠是這片海最老的居民。島睡著之後，牠就再也沒來過。」", "The spirit said: “She is the oldest resident of these waters. After the island fell asleep, she never came again.”")),
            StoryPage(StoryScene.WHALE, Txt("「牠來，是因為這座島終於又醒過來了。」", "“She’s here because the island has finally woken up.”")),
            StoryPage(StoryScene.WHALE, Txt("從那天起，每到滿月，鯨魚都會在外海唱一首歌。麥穗說，那是在說晚安。", "From that day, at every full moon the whale sang a song out at sea. Maisie said it was her way of saying good night.")),
        ),
    ),
    RUINS(
        80, Txt("第十六章：海底的遺跡", "Chapter 16: Ruins Under the Sea"),
        listOf(
            StoryPage(StoryScene.CAVE, Txt("一次罕見的大退潮，海底露出一片石頭遺跡。鯨魚在旁邊游著，像在帶路。", "A rare low tide uncovered stone ruins on the seabed. The whale swam alongside, as if showing the way.")),
            StoryPage(StoryScene.CAVE, Txt("遺跡中央的石台上，放著另一只沙漏，比守護靈的那只大上好幾倍。", "On a stone altar at the centre stood another hourglass, many times larger than the spirit’s.")),
            StoryPage(StoryScene.CAVE, Txt("沙漏裡的沙只剩最後一點點，正一粒一粒往下落。", "Only the last of its sand remained, falling grain by grain.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈的光晃了一下：「這是島的心。等沙全部落完，島就會完全醒過來。」", "The spirit’s light flickered: “This is the island’s heart. When all the sand has fallen, the island will be fully awake.”")),
            StoryPage(StoryScene.SPIRIT, Txt("你問：「那你呢？」守護靈沒有回答，只是笑了笑。", "You asked, “And you?” The spirit didn’t answer. It only smiled.")),
        ),
    ),
    HARVEST(
        85, Txt("第十七章：豐收祭", "Chapter 17: Harvest Festival"),
        listOf(
            StoryPage(StoryScene.FESTIVAL, Txt("稻子熟了，果樹壓彎了枝。全島辦了一場三天三夜的豐收祭。", "The rice ripened and the fruit trees bent under their load. The whole island held a harvest festival for three days and nights.")),
            StoryPage(StoryScene.MARKET, Txt("攤位一路排到碼頭，陳伯的茶館擠滿了人，連鯨魚都在外海跟著歌聲換氣。", "Stalls stretched all the way to the dock, Uncle Chen’s teahouse was packed, and even the whale breathed in time with the singing out at sea.")),
            StoryPage(StoryScene.FESTIVAL, Txt("麥穗長高了，現在是燈塔的守夜人。她說：「我以後也要有一座自己的島。」", "Maisie had grown tall; now she kept the lighthouse at night. She said, “Someday I’ll have an island of my own.”")),
            StoryPage(StoryScene.SHORE, Txt("你忽然發現，已經想不起剛漂流來時，這裡有多安靜了。", "You suddenly realised you could no longer remember how quiet it had been when you washed ashore.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈坐在你旁邊看煙火，難得地沒有說話。", "The spirit sat beside you watching the fireworks, quiet for once.")),
        ),
    ),
    STAR_BRIDGE(
        90, Txt("第十八章：星之橋", "Chapter 18: The Bridge of Stars"),
        listOf(
            StoryPage(StoryScene.METEOR, Txt("那一晚，流星沒有落進海裡，而是排成一條發光的橋，從島的心一直連到天上。", "That night the shooting stars didn’t fall into the sea. They lined up into a glowing bridge, from the island’s heart all the way to the sky.")),
            StoryPage(StoryScene.METEOR, Txt("島民都跑出來看。栗子對著天空叫了好久。", "The islanders all ran out to look. Chestnut barked at the sky for a long time.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈望著那座橋，聲音很輕：「快了。等島完全醒來，我就可以休息了。」", "Gazing at the bridge, the spirit spoke softly: “Soon. When the island is fully awake, I can rest.”")),
            StoryPage(StoryScene.SPIRIT, Txt("「休息，是要去哪裡？」你問。", "“Rest? Where will you go?” you asked.")),
            StoryPage(StoryScene.SPIRIT, Txt("「去一個不用再等的地方。」守護靈說，「別擔心，那是好事。」", "“Somewhere I won’t have to wait any more,” said the spirit. “Don’t worry. It’s a good thing.”")),
        ),
    ),
    FAREWELL_SIGN(
        95, Txt("第十九章：越來越淡的光", "Chapter 19: A Fading Light"),
        listOf(
            StoryPage(StoryScene.SPIRIT, Txt("這陣子，守護靈的光一天比一天淡。早上還看得見，到了中午只剩一點微光。", "Lately the spirit’s light grew fainter every day. Visible in the morning, by noon only a faint glimmer.")),
            StoryPage(StoryScene.SPIRIT, Txt("你問它會不會痛。它笑著搖頭：「就像要睡著那樣，很舒服。」", "You asked if it hurt. It smiled and shook its head: “It’s like falling asleep. It feels nice.”")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("你們坐在燈塔頂上看了一整晚的海。它說了很多以前的事，你都記下來了。", "You sat on top of the lighthouse watching the sea all night. It told you many stories from long ago, and you remembered every one.")),
            StoryPage(StoryScene.SPIRIT, Txt("「別難過。島會記得你，就像它記得我。」", "“Don’t be sad. The island will remember you, just as it remembers me.”")),
            StoryPage(StoryScene.LIGHTHOUSE, Txt("「最後一段路，讓我陪你走完。」", "“Let me walk the last stretch with you.”")),
        ),
    ),
    ENDING(
        100, Txt("終章：重生", "Epilogue: Reborn"),
        listOf(
            StoryPage(StoryScene.SUNRISE, Txt("太陽升起時，整座島都在發光。花開滿了山坡，島民在港口唱歌，鯨魚在遠方回應。", "When the sun rose, the whole island was glowing. Flowers covered the hills, the islanders sang at the harbour, and the whale answered from afar.")),
            StoryPage(StoryScene.CAVE, Txt("島的心裡，最後一粒沙落下了。", "In the island’s heart, the last grain of sand fell.")),
            StoryPage(StoryScene.SPIRIT, Txt("守護靈的光變得好亮好亮，亮到你幾乎看不清它的樣子。", "The spirit’s light grew brighter and brighter, so bright you could hardly make it out.")),
            StoryPage(StoryScene.SUNRISE, Txt("「謝謝你。這座島，因為你的每一分鐘專注，完全重生了。」", "“Thank you. Because of every minute you focused, this island has been completely reborn.”")),
            StoryPage(StoryScene.SUNRISE, Txt("光散開來，落在每一片葉子、每一朵浪花上。栗子跳進你懷裡，麥穗握住你的手。", "The light scattered, settling on every leaf and every crest of every wave. Chestnut leapt into your arms, and Maisie took your hand.")),
            StoryPage(StoryScene.FAREWELL, Txt("這不是結束。只要你還在專注，島就會一直陪著你。\n\n孤島求生 · 完", "This isn’t the end. As long as you keep focusing, the island will always be with you.\n\nIsland Survival · The End")),
        ),
    ),
    ;

    val title: String get() = titleText.toString()


    companion object {
        /** Chapters unlocked by going from [fromLevel] to [toLevel] (the opening is not one of them). */
        fun reached(fromLevel: Int, toLevel: Int): List<StoryChapter> =
            entries.filter { it.level > 0 && it.level > fromLevel && it.level <= toLevel }

        /** Chapters a player at [level] may watch again (the opening always). */
        fun unlocked(level: Int): List<StoryChapter> = entries.filter { it.level <= level }
    }
}
