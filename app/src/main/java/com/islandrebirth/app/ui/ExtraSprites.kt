package com.islandrebirth.app.ui

import com.islandrebirth.app.domain.BuildingType

/**
 * Hand-drawn 12×12 sprites for the Lv21–Lv100 buildings, the diamond collection and the
 * member buildings. Colours are chars from [Sprites.palette]; every building has its own art.
 */
object ExtraSprites {
    val sprites: Map<BuildingType, List<String>> = mapOf(
        BuildingType.APPLE_TREE to listOf(
            "...GGGGG....", ".GGgGGGRGG..", "GGRGGgGGGGG.", "GGGGGGRGgGG.",
            "GgGRGGGGGRG.", ".GGGGgGGGG..", "...GGTTGG...", ".....TT.....",
            ".....TT.....", "....TTTT....", "...tT..Tt...", "............",
        ),
        BuildingType.BARN to listOf(
            ".....RR.....", "...RRRRRR...", ".RRRRRRRRRR.", "RRRVVVVVVRRR",
            "RRRRRRRRRRRR", "RRVRRRRRRVRR", "RRRRVVVVRRRR", "RRRRVkkVRRRR",
            "RRRRkVVkRRRR", "RRRRVkkVRRRR", "RRRRVVVVRRRR", "dddddddddddd",
        ),
        BuildingType.LAVENDER to listOf(
            "............", ".M..M..M..M.", ".m..M..m..M.", ".M..m..M..m.",
            "Mm.Mm.Mm.Mm.", ".z..z..z..z.", ".z..z..z..z.", "zz.zz.zz.zz.",
            "DDDDDDDDDDDD", "DdDdDdDdDdDd", "dddddddddddd", "............",
        ),
        BuildingType.SILO to listOf(
            "....llll....", "...llVVll...", "...SSSSSS...", "...lSSSSl...",
            "...RRRRRR...", "...lSSSSl...", "...SSSSSS...", "...lSSSSl...",
            "...SSSSSS...", "...lSkkSl...", "...SSkkSS...", "..ssssssss..",
        ),
        BuildingType.FARM_FLAG to listOf(
            "..K.........", "..KRRYYRR...", "..KYYRRYY...", "..KRRYYRR...",
            "..KYYRRYY...", "..K.........", "..K.........", "..K.........",
            "..K.........", "..K.........", ".DDD........", "DDDDD.......",
        ),
        BuildingType.GOLDEN_APPLE to listOf(
            "..y.GGGG.y..", ".GGGGAGGGG..", "GGAGGGGGAGG.", "GGGGAGGGGGG.",
            "GAGGGGGAGGG.", ".GGGAGGGGG..", "...GGTTGG...", ".....TT.....",
            "..y..TT..y..", "....TTTT....", "...AAAAAA...", "..aaaaaaaa..",
        ),
        BuildingType.MILL_HOUSE to listOf(
            "....wwww....", "...wWWWWw...", "..wWWWWWWw..", ".wwwwwwwwww.",
            "..EEEEEESSS.", "..EbbEESlSlS", "..EbbEESSSSS", "..EEEEESlSlS",
            "..EEKKESSSS.", "..EEKKE.S...", "BBBBBBBBBBBB", "bBBbBBbBBbBB",
        ),
        BuildingType.TULIP_BED to listOf(
            "............", ".R...Y...h..", "RRR.YYY.hhh.", "RrR.YyY.hhh.",
            ".z...z...z..", ".zz.zz..zz..", "..R...h...Y.", ".RRR.hhh.YYY",
            ".RrR.hhh.YyY", "..z...z...z.", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.WATER_TOWER to listOf(
            "....wwww....", "...wWWWWw...", "..WWWWWWWW..", "..WwWwWwWW..",
            "..WWWWWWWW..", "..wwwwwwww..", "..T..TT..T..", "..T.T..T.T..",
            "..TT....TT..", "..T.T..T.T..", "..T..TT..T..", ".tt......tt.",
        ),
        BuildingType.HONEY_STALL to listOf(
            "YHYHYHYHYHYH", "YHYHYHYHYHYH", ".HYHYHYHYHY.", ".T........T.",
            ".T.aa..aa.T.", ".T.AA..AA.T.", "TTTTTTTTTTTT", "TWWWWWWWWWWT",
            "TWaaWAAWaaWT", "TWWWWWWWWWWT", "TTTTTTTTTTTT", "............",
        ),
        BuildingType.FARM_POND to listOf(
            "............", "............", ".z.......z..", "zz.SSSSS.zz.",
            ".zSBBBBBSz..", "SBBbBBVYBBS.", "SBBBBBVVBBBS", "SBbBBBBBbBBS",
            ".SBBBBBBBBS.", "..SSSSSSSS..", "............", "............",
        ),
        BuildingType.HARVEST_STATUE to listOf(
            ".....EE.....", "....EeeE....", "....EEEE....", ".H...EE.....",
            ".HH.EEEEE...", "..HEEEeEE...", "...EEEEEE...", "....EeeE....",
            "....EEEE....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.HARBOR_LAMP to listOf(
            "....KKKK....", "...KYYYYK...", "...KYyyYK...", "...KYYYYK...",
            "....KKKK....", ".....KK.....", "..RVR.KK....", "..V.V.KK....",
            "..RVR.KK....", "....KKKK....", "WWWWWWWWWWWW", "wwwwwwwwwwww",
        ),
        BuildingType.FISH_HOUSE to listOf(
            ".....BB.....", "....BBBB....", "...BBbbBB...", "..BBBBBBBB..",
            ".BBBBBBBBBB.", "BBBBBBBBBBBB", ".WWWWWWWWWW.", ".WbbWWWWOOW.",
            ".WbbWKKWOoO.", ".WWWWKKWWWW.", ".WWWWKKWWWW.", "wwwwwwwwwwww",
        ),
        BuildingType.SEA_SHRINE to listOf(
            "....QQQQ....", "..QQQQQQQQ..", "QQQqqqqqqQQQ", "..V......V..",
            "..V.oOOo.V..", "..V.OooO.V..", "..V.oOOo.V..", "..V......V..",
            "SSSSSSSSSSSS", "slslslslslsl", "............", "............",
        ),
        BuildingType.FISHING_BOAT to listOf(
            ".....K......", ".....KV.....", ".....KVV....", ".....KVVV...",
            "..l..KVVVV..", "..ll.KVVVVV.", "..lll.K.....", "WWWWWWWWWWWW",
            ".WwwwwwwwwW.", "..WWWWWWWW..", "BBbBBBBbBBBB", "bBBBBbBBBBbB",
        ),
        BuildingType.PEARL_FOUNTAIN to listOf(
            ".....VV.....", "....VccV....", ".....VV.....", "..c..ll..c..",
            ".c...ll...c.", "...llllll...", "..lCCcCCCl..", "..llllllll..",
            ".....ll.....", ".llllllllll.", "lCCcCCCCcCCl", "llllllllllll",
        ),
        BuildingType.HARBOR_TOWER to listOf(
            "......R.....", "......RR....", "......K.....", "....VVVV....",
            "....BBBB....", "....VbbV....", "....BBBB....", "....VVVV....",
            "....BBBB....", "....VKKV....", "...SSSSSS...", "..SSSSSSSS..",
        ),
        BuildingType.NAVY_FLAG to listOf(
            "..K.........", "..KNNNNNNN..", "..KNNVNNNN..", "..KNVVVNNN..",
            "..KNNVNNNN..", "..KNVVVVNN..", "..KNNNNNNN..", "..K.........",
            "..K.........", "..K.........", ".SSS........", "SSSSS.......",
        ),
        BuildingType.SEAFOOD_STALL to listOf(
            "BVBVBVBVBVBV", "BVBVBVBVBVBV", ".VBVBVBVBVB.", ".T........T.",
            ".T.OO..RR.T.", ".T.Oo..RR.T.", "TTTTTTTTTTTT", "TbbbbbbbbbbT",
            "TbOObRRbbbbT", "TbbbbbbbbbbT", "TTTTTTTTTTTT", "............",
        ),
        BuildingType.CORAL_REEF to listOf(
            "............", "..O....h....", ".OO.O.hh.h..", "..OOO..hhh..",
            "O..O..h.h.O.", "OO.O.hhhh.OO", ".OOO..hh.OO.", "..O....h..O.",
            "..O.Q..h.O..", ".EEQQQEEEEE.", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.COCONUT_GROVE to listOf(
            "GG.GG.......", ".GGG...GG.GG", "GGwGG...GGG.", ".wT....GGwGG",
            "..T.....wT..", "..T......T..", "..T......T..", "...T.....T..",
            "...T....T...", "...T....T...", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.MERMAID_STATUE to listOf(
            ".....OO.....", "....OEEO....", "....OEEO....", "....OEE.....",
            "...EEEE.....", "....QQQ.....", "....QjQQ....", ".....QjQ....",
            "...QQ.QQ....", "..SSSSSSSS..", ".SsSSSSsSSS.", "BBBBBBBBBBBB",
        ),
        BuildingType.CAPTAIN_HOUSE to listOf(
            "..........R.", ".....NN...K.", "....NNNN..K.", "...NNNNNN.K.",
            "..NNNNNNNNNN", ".NNNNNNNNNN.", ".VVVVVVVVVV.", ".VbbVVVVbbV.",
            ".VbbVKKVbbV.", ".VVVVKKVVVV.", ".VVVVKKVVVV.", "SSSSSSSSSSSS",
        ),
        BuildingType.STONE_LANTERN to listOf(
            "....SSSS....", "..SSSSSSSS..", "....SSSS....", "....SyyS....",
            "....SyyS....", "...SSSSSS...", ".....SS.....", ".....SS.....",
            "....SSSS....", "...SSSSSS...", "..ssssssss..", "............",
        ),
        BuildingType.TEA_HOUSE to listOf(
            "............", "k..........k", "kkkkkkkkkkkk", ".kKKKKKKKKk.",
            "..kkkkkkkk..", "..WVVWWVVW..", "..WVVWWVVW..", "..WWWWWWWW..",
            "..WVVWwwWW..", "..WVVWwwWW..", "SSSSSSSSSSSS", "ssssssssssss",
        ),
        BuildingType.RED_MAPLE to listOf(
            "....RR......", "..RFRRRR....", ".RRRRFRRR...", "RRFRRRRRRR..",
            "RRRRRRFRRRF.", ".RRFRRRRRR..", "..RRRTRRF...", ".....TT.....",
            ".....TT..F..", "....TTT.....", "...tTTTt....", "............",
        ),
        BuildingType.ZEN_GARDEN to listOf(
            "............", "............", "............", "KKKKKKKKKKKK",
            "KlVlVlVlVlVK", "KlSSlVlVlVlK", "KSssSlVlVSlK", "KlVlVlVSSSlK",
            "KlVlVlSssSlK", "KlVlVlVlVlVK", "KKKKKKKKKKKK", "............",
        ),
        BuildingType.KOI_BANNER to listOf(
            "..Y.........", "..K.........", "..KRRRRRRR..", "..KRVRRRRRR.",
            "..KRRRRRRR..", "..K.........", "..KBBBBBB...", "..KBVBBBBB..",
            "..KBBBBBB...", "..K.........", "..K.........", ".DDD........",
        ),
        BuildingType.SAKURA_GATE to listOf(
            "LL.LLLLL.LL.", "RRRRRRRRRRRR", ".RRRRRRRRRR.", "..R..LL..R..",
            "RRRRRRRRRRRR", "..R......R..", "..R......R..", "..R......R..",
            "..R......R..", ".LR......RL.", "LkkL....kkL.", "............",
        ),
        BuildingType.FIVE_STORY to listOf(
            ".....A......", ".....A......", "...XXXXX....", "....RRR.....",
            "..XXXXXXX...", "....RRR.....", ".XXXXXXXXX..", "....RRR.....",
            "XXXXXXXXXXX.", "...RRkRR....", "...RRkRR....", "..SSSSSSS...",
        ),
        BuildingType.BONSAI to listOf(
            "............", "..zz....GG..", ".GGGG..GGGG.", "GGzGG.GGzGG.",
            ".GGGTTTGGG..", "....T..T....", "...TT...T...", "....TT......",
            ".....T......", "..XXXXXXXX..", "...XXXXXX...", "....XXXX....",
        ),
        BuildingType.IRIS_BED to listOf(
            "............", ".M....P..M..", "MPM..PMP.MPM", ".M....P..M..",
            ".z.z..z.z.z.", ".zz...zz..z.", "..z.M..z.P..", "..zMPM.zPMP.",
            "...zM...zP..", "...z.....z..", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.MOON_GATE to listOf(
            "kkkkkkkkkkkk", "SSSS....SSSS", "SSS......SSS", "SS........SS",
            "SS........SS", "SS........SS", "SS........SS", "SSS......SSS",
            "SSSS....SSSS", "SSSSSSSSSSSS", "llllllllllll", "ssssssssssss",
        ),
        BuildingType.BELL_TOWER to listOf(
            ".....kk.....", "...kkkkkk...", ".kkkkkkkkkk.", "..X......X..",
            "..X..AA..X..", "..X.AAAA.X..", "..X.AAAA.X..", "..X..a...X..",
            "..XXXXXXXX..", "..XXXXXXXX..", "..XXXwwXXX..", ".SSSSSSSSSS.",
        ),
        BuildingType.JIZO_STATUE to listOf(
            "............", "....llll....", "...llllll...", "...lkllkl...",
            "...llllll...", "....RRRR....", "...RRRRRR...", "...llllll...",
            "...llllll...", "..ssssssss..", ".SSSSSSSSSS.", "............",
        ),
        BuildingType.GOLD_PAVILION to listOf(
            ".....A......", "..kkkkkkk...", "...AAAAA....", "...AkAkA....",
            ".kkkkkkkkk..", "..AAAAAAA...", "..AkAkAkA...", "..AAAAAAA...",
            "..AAAkAAA...", "BBBBBBBBBBBB", "bBAbBBBAbBBB", "BBBBBBBBBBBB",
        ),
        BuildingType.MUSHROOM_HOUSE to listOf(
            "...RRRRRR...", ".RRVRRRRVRR.", "RRRRRRVRRRRR", "RVRRRRRRRRVR",
            "RRRRVRRRRRRR", ".eeeeeeeeee.", "..EEEEEEEE..", "..EbEEEEbE..",
            "..EEEwwEEE..", "..EEEwwEEE..", "..EEEwwEEE..", ".gggggggggg.",
        ),
        BuildingType.ELF_TREE to listOf(
            "....jjjj....", "..jjcjjjj...", ".jjjjjjcjj..", "jcjjjjjjjjj.",
            ".jjjjcjjjj..", "..jjjjjjj...", "....jTj.....", ".....T..y...",
            "..y..T......", "....TT......", "...TTTT.....", "..tt..tt....",
        ),
        BuildingType.FIREFLY_LAMP to listOf(
            "....KKKK....", "...KK..KK...", "....KKKK....", "...cccccc...",
            "..cyccccyc..", "..ccccyccc..", "..cycccccc..", "..ccccccyc..",
            "...cccccc...", "..y.KKKK..y.", "y...KKKK....", "...KKKKKK...",
        ),
        BuildingType.MOSS_STONE to listOf(
            "............", "............", "....zzzz....", "..zzGzzSzz..",
            ".zSSzzSSSSz.", ".SSSlSSSSSS.", "SSlSSSSSlSSS", "SSSSSSlSSSSS",
            "SsSSSSSSSSsS", ".ssSSSSSSss.", "..gg.ggg.g..", "............",
        ),
        BuildingType.FAIRY_RING to listOf(
            "............", "....R..R....", "...RRR.RRR..", ".R..V...V.R.",
            "RRR......RRR", ".V...cy...V.", ".R...yc...R.", "RRR......RRR",
            ".V..R..R..V.", "...RRR.RRR..", "....V..V....", "gggggggggggg",
        ),
        BuildingType.UNICORN_SPRING to listOf(
            "..RRRRRRRR..", ".RUUUUUUUUR.", "RUYYYYYYYYUR", "UYgg....ggYU",
            "Yg..mVVm..gY", "...lccccl...", "..lcCcccCl..", ".lccccmcccl.",
            ".lcmcccccCl.", "..llllllll..", "............", "............",
        ),
        BuildingType.OWL_TOWER to listOf(
            "....GGGG....", "...GGGGGG...", "..GGGGGGGG..", "...WWWWWW...",
            "...WYWWYW...", "...WkWWkW...", "...WWEEWW...", "...WWWWWW...",
            "...WwWWwW...", "...WWWWWW...", "...WWwwWW...", "..dddddddd..",
        ),
        BuildingType.ANCIENT_OAK to listOf(
            ".GGGGGGGGGG.", "GGzGGGGzGGGG", "GGGGGzGGGGzG", "GzGGGGGGzGGG",
            "GGGGGzGGGGGG", ".GGGTTTGGGG.", "..TT.TT.TT..", ".....TT.....",
            "....TTTT....", "...TTTTTT...", "..TTtTTtTT..", ".tt.tt.tt.tt",
        ),
        BuildingType.VINE_ARCH to listOf(
            "..gGGGGGGg..", ".GGhGGGGhGG.", "GGTTTTTTTTGG", "GT........TG",
            "Th........hT", "TG........GT", "Tg........gT", "TG........GT",
            "Th........hT", "TG........GT", "Tg........gT", "tt........tt",
        ),
        BuildingType.DRUID_STATUE to listOf(
            ".....GG.....", "....GGGG....", "...GGkkG....", "...GGkkG.T..",
            "...GGGGGGT..", "..GGGzGGGT..", "..GGGzGGGT..", "...GGGGG.T..",
            "...GG.GG.T..", "..SSSSSSSS..", "..ssssssss..", ".SSzSSSSzSS.",
        ),
        BuildingType.SPIRIT_CRYSTAL to listOf(
            "....g.......", "...gjg..g...", "...gjg.gjg..", "..gjjg.gjg..",
            "..gjjgggjjg.", ".ggjjgjgjjg.", ".gjjjgjgjjg.", ".gjjgjjgjg..",
            "..gjgjjgjg..", "..ssssssss..", ".ssssssssss.", "............",
        ),
        BuildingType.TREE_SHRINE to listOf(
            "..GGGGGGGG..", ".GGGGGGGGGG.", "GGGGGGGGGGGG", ".GGGTTTTGGG.",
            "...TTTTTT...", "...VYVYVYV..", "...TTTTTT...", "..dYYYYYYd..",
            "..dRRkkRRd..", "..dRRkkRRd..", ".dddddddddd.", "............",
        ),
        BuildingType.SANDSTONE_HOUSE to listOf(
            "....EEEE....", "...EEEEEE...", "..EEEEEEEE..", "..eeeeeeee..",
            ".EEEEEEEEEE.", ".EbeEEEEebE.", ".EbeEEEEebE.", ".EEEEEEEEEE.",
            ".EEEEwwEEEE.", ".EEEwwwwEEE.", "eeeeeeeeeeee", "............",
        ),
        BuildingType.DATE_PALM to listOf(
            "zz..zzz..zz.", ".zzz.z.zzz..", "zz..zUz..zz.", "...zUUUz....",
            "....UTU.....", ".....T......", ".....T......", "....TT......",
            "....TT......", "....T.......", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.OBELISK to listOf(
            ".....A......", "....AAA.....", "....EEE.....", "....EeE.....",
            "....EEE.....", "....EkE.....", "...EEEEE....", "...EEeEE....",
            "...EEEEE....", "...EkEeE....", "..eeeeeee...", ".eeeeeeeee..",
        ),
        BuildingType.OASIS to listOf(
            "zz.zz.......", ".zzz........", "zzTzz.......", "..T.........",
            "..T..EEEE...", "..T.EBBBBE..", "..TEBBbBBBE.", "..EBBBBBbBE.",
            "..EBbBBBBBE.", "...EBBBBBE..", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.DESERT_TENT to listOf(
            ".....K......", ".....R......", "....RER.....", "...RRERR....",
            "...REERE....", "..RERRERR...", "..RREERRE...", ".RERRkERRR..",
            ".RRERkkRER..", "RERRRkkRRRE.", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.SPHINX to listOf(
            "............", "............", "..AaA.......", ".AAkAA......",
            ".AaAaA......", ".AAAA.......", ".EEEEEEEEE..", "EEEEEEEEEEE.",
            "EEeEEEEEeEEE", "EE.EE..EE.EE", "eeeeeeeeeeee", "............",
        ),
        BuildingType.MINARET to listOf(
            ".....A......", "....CC......", "...CccC.....", "...CCCC.....",
            "....VV......", "...VVVV.....", "....VC......", "....VV......",
            "....VC......", "....VV......", "...EEEE.....", "..EEEEEE....",
        ),
        BuildingType.CACTUS_GARDEN to listOf(
            "....h.......", "...zZz...h..", "...zZz..zZz.", "z..zZz..zZz.",
            "zZ.zZz..zZz.", "zZzzZz.zzZz.", ".zZzZz.zZz..", "...zZz..zZ..",
            "...zZz..zZ..", "EEEEEEEEEEEE", "EeEEeEEEeEEE", "eeeeeeeeeeee",
        ),
        BuildingType.SUN_GATE to listOf(
            "....AAAA....", "...AaYYaA...", "...AYaaYA...", "....AAAA....",
            "EEEEEEEEEEEE", "eEEEEEEEEEEe", ".EE......EE.", ".EE......EE.",
            ".EE......EE.", ".EE......EE.", "eeee....eeee", "............",
        ),
        BuildingType.SCARAB_BANNER to listOf(
            "..A.........", "..KCCCCCCC..", "..KCCAACCC..", "..KCAAAACC..",
            "..KCCAACCC..", "..KCACCACC..", "..KCCCCCCC..", "..K.CC.CC...",
            "..K.........", "..K.........", ".EEE........", "EEEEE.......",
        ),
        BuildingType.AMBER_CRYSTAL to listOf(
            "............", "....aaaa....", "...aUUUUa...", "..aUAUUUUa..",
            "..aUUUUUUa..", ".aUUUkkUUUa.", ".aUUkkkkUUa.", ".aUUUkkUUUa.",
            "..aUUUUUUa..", "...aUUUUa...", "..eeeeeeee..", ".eeeeeeeeee.",
        ),
        BuildingType.PHARAOH_SHRINE to listOf(
            "............", ".....AA.....", "....EAEE....", "....EEEE....",
            "...EEeEEE...", "...EEEEEE...", "..EEeEEeEE..", "..EEEEEEEE..",
            ".EEEEkkEEEE.", ".EeEEkkEEeE.", "EEEEEkkEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.CARAVAN_LAMP to listOf(
            "..TTTTTT....", "..T....K....", "..T....K....", "..T...UUU...",
            "..T..UaYaU..", "..T..UYYYU..", "..T..UaYaU..", "..T...UUU...",
            "..T....a....", "..T.........", ".TTT........", "TTTTT.......",
        ),
        BuildingType.SNOW_CABIN to listOf(
            "............", ".....VV.....", "...VVVVVV...", ".VVVVVVVVVV.",
            "VVcVVVVVVcVV", ".WWWWWWWWWW.", ".WwwwwwwwwW.", ".WYYWWWWYYW.",
            ".WYYWwwWYYW.", ".WWWWwwWWWW.", ".WwwwwwwwwW.", "VVVVVVVVVVVV",
        ),
        BuildingType.SNOW_PINE to listOf(
            ".....VV.....", "....VGGV....", "....GGGG....", "...VVGGVV...",
            "...GGGGGG...", "..VVGGGGVV..", "..GGGGGGGG..", ".VVGGGGGGVV.",
            ".GGGGGGGGGG.", ".....TT.....", "....VTTV....", "VVVVVVVVVVVV",
        ),
        BuildingType.ICE_LAMP to listOf(
            ".....c......", "....cCc.....", "...cCiCc....", "...CiiiC....",
            "...cCiCc....", "....cCc.....", ".....l......", ".....l......",
            ".....l......", "....lll.....", "...ccccc....", "..cccccccc..",
        ),
        BuildingType.FROZEN_LAKE to listOf(
            "............", "............", "...VVVVVV...", "..VciiiicV..",
            ".VciicCiicV.", "VciCiiiiciiV", "ViiicCiiiicV", "VcCiiiiCciiV",
            ".VciiiiiicV.", "..VVVVVVVV..", "............", "............",
        ),
        BuildingType.ICE_BANNER to listOf(
            "..C.........", "..KVVVVVVV..", "..KVVCVVVV..", "..KVCVCVCV..",
            "..KVVCCCVV..", "..KVCVCVCV..", "..KVVCVVVV..", "..KVVVVVVV..",
            "..K.........", "..K.........", ".VVV........", "VVVVV.......",
        ),
        BuildingType.ICE_QUEEN to listOf(
            ".....C......", "....CcC.....", "....iii.....", "....iii.....",
            "...cCCCc....", "..c.CcC.c...", "....CCC.....", "...CCcCC....",
            "..CCCCCCC...", ".CCcCCCcCC..", "..llllllll..", ".llllllllll.",
        ),
        BuildingType.ICE_TOWER to listOf(
            ".....C......", ".....C......", "....cCc.....", "....CiC.....",
            "...cCiCc....", "...CiiiC....", "...CiCiC....", "..cCiiiCc...",
            "..CiiCiiC...", "..CiiciiC...", ".cCCCCCCCc..", "cccccccccccc",
        ),
        BuildingType.FROST_CRYSTAL to listOf(
            "............", "..c..C..c...", "...c.C.c....", "....cCc.....",
            ".CCCCiCCCC..", "....cCc.....", "...c.C.c....", "..c..C..c...",
            ".....C......", "....lll.....", "...lllll....", "..lllllll...",
        ),
        BuildingType.AURORA_GATE to listOf(
            "..gggCCC....", ".gMMMMCCg...", "gMm....mCg..", "gM......Mg..",
            "CM......MC..", "C........C..", "m........m..", "m........m..",
            "l........l..", "l........l..", "llll..llll..", "............",
        ),
        BuildingType.SNOWMAN_STATUE to listOf(
            "....kkk.....", "...kkkkk....", "....VVV.....", "...VkVkV....",
            "...VVUVV....", "....VVV.....", "..RRRRRRR...", "T.VVVkVVV.T.",
            ".TVVVVVVVT..", "..VVVkVVV...", "...VVVVV....", ".lllllllll..",
        ),
        BuildingType.SNOW_SHRINE to listOf(
            "....VVVV....", "..VVVVVVVV..", "VVVVVVVVVVVV", "cXcXXXXXXcXc",
            "..X......X..", "..X.CCCC.X..", "..X.CiiC.X..", "..X.CCCC.X..",
            "..X......X..", "llllllllllll", "VVVVVVVVVVVV", "............",
        ),
        BuildingType.FROST_TREE to listOf(
            "..c.cccc.c..", ".ccicccicc..", "ccccciccccc.", "cicccccccic.",
            "ccccicccccc.", ".cccccciccc.", "...cclcc....", ".....ll.....",
            ".....ll.....", "....lll.....", "...llVll....", "VVVVVVVVVVVV",
        ),
        BuildingType.COCOA_STALL to listOf(
            "WVWVWVWVWVWV", "WVWVWVWVWVWV", ".VWVWVWVWVW.", ".T........T.",
            ".T.VV..VV.T.", ".T.Vd..Vd.T.", "TTTTTTTTTTTT", "TDDDDDDDDDDT",
            "TDVVDDDVVDDT", "TDDDDDDDDDDT", "TTTTTTTTTTTT", "VVVVVVVVVVVV",
        ),
        BuildingType.CLOUD_HOUSE to listOf(
            ".....RR.....", "....RRRR....", "...RRrrRR...", "..RRRRRRRR..",
            "...WWWWWW...", "...WbbWbW...", "...WbbWwW...", "...WWWWwW...",
            ".VVVVVVVVVV.", "VVlVVVVVlVVV", ".VVVlVVVVVl.", "..VVV..VVV..",
        ),
        BuildingType.MAGIC_LAMP to listOf(
            "....m.......", "...mMm......", "....mMm.....", ".....mM.....",
            "......m.....", ".....AAA....", "..aAAAAAAA..", ".AAaAAAAAaA.",
            "..aAAAAAa...", "....AAA.....", "...MMMMM....", "..MMMMMMM...",
        ),
        BuildingType.SKY_TREE to listOf(
            "..VVV..VV...", ".VVbbVVbbV..", "VbbbbbbbbbV.", ".bbBbbbbBb..",
            "..bbbbbbb...", "...bbTbb....", ".....T......", ".....T......",
            "....TT......", ".....T......", "....TTT.....", "...tTTTt....",
        ),
        BuildingType.WIZARD_TOWER to listOf(
            "......M.....", ".....MM.....", "....MMY.....", "...MMMMM....",
            "..MMYMMMM...", "...NNNNN....", "...NYNNN....", "...NNNNN....",
            "...NNNYN....", "...NNkkN....", "...NNkkN....", "..ssssssss..",
        ),
        BuildingType.RUNE_STONE to listOf(
            "............", "....ssss....", "...sSSSSs...", "...SSCSSs...",
            "...SCSCSs...", "...SSCSSs...", "...SSSSSs...", "...SCCCSs...",
            "...SSCSSs...", "..ssSSSSss..", ".gggggggggg.", "............",
        ),
        BuildingType.WYVERN_STATUE to listOf(
            "..G......G..", "..GG.GG.GG..", "...GGGGGG...", "....GkGG....",
            "....GGRR....", ".GG.GGG.....", "GGGGGGGG....", "..GGGGGGG...",
            "...GG.GGGG..", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.STAR_POOL to listOf(
            "............", "............", "...SSSSSS...", "..SNNNNNNS..",
            ".SNNYNNNNNS.", "SNNNNNNYNNNS", "SNYNNNNNNNNS", "SNNNNNYNNYNS",
            ".SNNYNNNNNS.", "..SSSSSSSS..", "............", "............",
        ),
        BuildingType.MANA_CRYSTAL to listOf(
            ".....M......", "....MmM.....", "...MmmmM....", "..MmmVmmM...",
            "...MmmmM....", "m...MmM...m.", ".m...M...m..", "..mm...mm...",
            "....mmm.....", ".....N......", "....NNN.....", "...NNNNN....",
        ),
        BuildingType.PORTAL to listOf(
            "...NNNNNN...", "..NMMMMMMN..", ".NMmCCCCmMN.", "NMmCcmmcCmMN",
            "NMCcmVVmcCMN", "NMCcmVVmcCMN", "NMmCcmmcCmMN", ".NMmCCCCmMN.",
            "..NMMMMMMN..", "...NNNNNN...", "..ssssssss..", "............",
        ),
        BuildingType.MAGIC_BANNER to listOf(
            "..Y.........", "..KMMMMMMM..", "..KMMMYMMM..", "..KMMYYYMM..",
            "..KYYYYYYY..", "..KMMYYYMM..", "..KMYMMMYM..", "..KMMMMMMM..",
            "..K.M.M.M...", "..K.........", ".KKK........", "KKKKK.......",
        ),
        BuildingType.SKY_SHRINE to listOf(
            ".....A......", "....AAA.....", "..bbbbbbb...", "...VbVbV....",
            "...VbVbV....", "...VVVVV....", "..lllllll...", ".VVVVVVVVV..",
            "VVlVVVVlVVV.", ".VVVVVVVV...", "..VV..VV....", "............",
        ),
        BuildingType.FLOATING_GARDEN to listOf(
            "..L..C..h...", ".LLLCCChhh..", "..g..g..g...", ".gggggggggg.",
            "GGGGGGGGGGGG", "DDDDDDDDDDDD", ".DdDDDDDdDD.", "..DDdDDDD...",
            "...DDDdD....", "....DDD.....", ".....d......", "..b......b..",
        ),
        BuildingType.MOON_HOUSE to listOf(
            "........YY..", ".......Y....", "....mm.YY...", "...mmmm.....",
            "..mmmmmm....", ".mmmmmmmm...", ".NNNNNNNN...", ".NYYNNYYN...",
            ".NYYNkkN....", ".NNNNkkN....", ".NNNNkkN....", "kkkkkkkkkk..",
        ),
        BuildingType.STAR_TREE to listOf(
            "....NNNN....", "..NNYNNNNN..", ".NNNNNNYNNN.", "NYNNNNNNNNN.",
            "NNNNYNNNNYN.", ".NNNNNNNNN..", "...NNkNN....", ".....kk.....",
            ".....kk.....", "....kkk.....", "...kkkkk....", "............",
        ),
        BuildingType.COMET_LAMP to listOf(
            "..........Y.", ".......yyYY.", "....yyyYYY..", "..yyYYYY....",
            "...KKKK.....", "..KYYYYK....", "..KYVVYK....", "..KYYYYK....",
            "...KKKK.....", "....KK......", "....KK......", "...KKKK.....",
        ),
        BuildingType.GALAXY_TOWER to listOf(
            "..MmNNmM....", ".mNYNmNm....", "..MmNNmM....", "....kk......",
            "...NNNN.....", "...NYNN.....", "...NNNN.....", "...NNYN.....",
            "...NNNN.....", "...NkkN.....", "..kkkkkk....", ".kkkkkkkk...",
        ),
        BuildingType.STARDUST_BED to listOf(
            "..Y...c..Y..", ".YcY.cYc.Yc.", "..Y...c..Y..", "..N...N..N..",
            "..N.Y.N..N..", ".NN.YcNNNNY.", "..NN.YN..N..", "...NNNN.NN..",
            "....NNNNN...", "kkkkkkkkkkkk", "kNkkkNkkkNkk", "kkkkkkkkkkkk",
        ),
        BuildingType.CELESTIAL_STATUE to listOf(
            ".....AA.....", "Y...AYYA...Y", "YY..AAAA..YY", "YYY..AA..YYY",
            ".YYYAAAAYYY.", "..YYAaaAYY..", "....AAAA....", "....AaaA....",
            "....A..A....", "..llllllll..", "..VVVVVVVV..", ".llllllllll.",
        ),
        BuildingType.NEBULA_POOL to listOf(
            "............", "............", "...kkkkkk...", "..kMMmCCCk..",
            ".kMmCCcMMmk.", "kmCCMMMmCCmk", "kMMmcCCMMmCk", "kCmMMmCCcMMk",
            ".kCCmMMmCCk.", "..kkkkkkkk..", "............", "............",
        ),
        BuildingType.COSMIC_CRYSTAL to listOf(
            "...kkkkkk...", "..kNNNNNNk..", ".kNNCNNNNNk.", ".kNNNNNYNNk.",
            ".kNYNNNNNNk.", ".kNNNNCNNNk.", "..kNNNNNNk..", "...kkkkkk...",
            "....AAAA....", "...AaaaaA...", "..AAAAAAAA..", "............",
        ),
        BuildingType.ETERNAL_GATE to listOf(
            "A.AAAAAAAA.A", "AAVVVVVVVVAA", ".AVkkkkkkVA.", ".AVk....kVA.",
            ".AVk....kVA.", ".AVk....kVA.", ".AVk....kVA.", ".AVk....kVA.",
            ".AVk....kVA.", "AAVV....VVAA", "AAAA....AAAA", "............",
        ),
        BuildingType.LEGEND_BANNER to listOf(
            "..A.........", "..KNNNNNNNN.", "..KNANANANN.", "..KNAAAAANN.",
            "..KNAAAAANN.", "..KNNNNNNNN.", "..KNANNNANN.", "..KNNNNNNNN.",
            "..K.AN.NA...", "..K.........", ".AAA........", "AAAAA.......",
        ),
        BuildingType.TEMPLE_OF_STARS to listOf(
            ".....Y......", "....YYY.....", "....NNN.....", "..NNNNNNN...",
            "NNNNNNNNNNN.", ".VVVVVVVVV..", ".V.V.V.V.V..", ".V.V.V.V.V..",
            ".V.V.V.V.V..", ".VVVVVVVVV..", "kkkkkkkkkkk.", "............",
        ),
        BuildingType.HEART_OF_ISLAND to listOf(
            "............", "..RR...RR...", ".RhhR.RhhR..", ".RhRRRRRhR..",
            ".RRRRRRRRR..", "..RRRRRRR...", "...RRRRR....", "....RRR.....",
            ".....R......", "...AAAAA....", "..AaaaaaA...", ".AAAAAAAAA..",
        ),
        BuildingType.ETERNAL_TREE to listOf(
            ".AAAyAAAAA..", "AAyAAAAAyAA.", "AAAAAyAAAAAA", "AyAAAAAAAyAA",
            "AAAAyAAyAAAA", ".AAAATTAAAA.", "..AATTTTAA..", ".....TT.....",
            "....TTTT....", "...TTTTTT...", "..aTTaaTTa..", ".aa.aaaa.aa.",
        ),
        BuildingType.CRYSTAL_ROSE to listOf(
            "....CCC.....", "...CcCcC....", "..CccCccC...", "..CcCCCcC...",
            "...CccccC...", "....CCCC....", ".....j......", "..jj.j......",
            "...jjj..jj..", ".....j.jj...", "....lll.....", "...lllll....",
        ),
        BuildingType.RUBY_TREE to listOf(
            "...RRRRR....", ".RRnRRRnRR..", "RRRRRhRRRRR.", "RnRRRRRRnRR.",
            "RRRhRRRRRRR.", ".RRRRnRRRR..", "...RRllRR...", ".....ll.....",
            ".....ll.....", "....llll....", "...llllll...", "............",
        ),
        BuildingType.SAPPHIRE_LAMP to listOf(
            "....llll....", "...lBBBBl...", "..lBbBBBBl..", "..lBBBbBBl..",
            "...lBBBBl...", "....llll....", ".....ll.....", "....l..l....",
            ".....ll.....", ".....ll.....", "....llll....", "...lBBBBl...",
        ),
        BuildingType.EMERALD_STATUE to listOf(
            "...j....j...", "...jj..jj...", "...jjjjjj...", "...jkjjkj...",
            "...jjJJjj...", "....jjjj....", "...jjjjjj...", "..jjJjjJjj..",
            "..jjjjjjjj..", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.AMETHYST_TOWER to listOf(
            ".....m......", "....mMm.....", "....MxM.....", "...mMMMm....",
            "...MxMxM....", "...MMMMM....", "...MxMxM....", "..mMMMMMm...",
            "..MMxkxMM...", "..MMMkMMM...", ".xxxxxxxxx..", "xxxxxxxxxxx.",
        ),
        BuildingType.TOPAZ_FOUNTAIN to listOf(
            "............", "..b.....b...", ".b..aaa..b..", "...aAyAa....",
            "..aAyAAAa...", "..aAAAAAa...", "...aAAAa....", "....aAa.....",
            "..BBBBBBB...", ".BbBBBBbBB..", ".lllllllll..", "lllllllllll.",
        ),
        BuildingType.PEARL_GATE to listOf(
            "...VVVVVV...", "..VlVlVlVV..", ".VV......VV.", "VV........VV",
            "Vl........lV", "VV........VV", "Vl........lV", "VV........VV",
            "Vl........lV", "VV........VV", "cccc....cccc", "............",
        ),
        BuildingType.OPAL_CLUSTER to listOf(
            "............", "............", "....cmc.....", "...cmVhc....",
            "..cmc.hcmc..", ".cVhcmcVhmc.", ".mchmcVmchc.", "cmVcmhcmVcmc",
            "chcmVcmhcmhc", "llllllllllll", "ssssssssssss", "............",
        ),
        BuildingType.JADE_SHRINE to listOf(
            ".....A......", "..JJJJJJJ...", "JJJJJJJJJJJ.", "..jjjjjjj...",
            "..jJjjjJj...", "..jjjAjjj...", "..jJjjjJj...", ".JJJJJJJJJ..",
            "..jjjkjjj...", "..jjjkjjj...", ".lllllllll..", "............",
        ),
        BuildingType.DIAMOND_BANNER to listOf(
            "..C.........", "..KVVVVVVV..", "..KVVNNNVV..", "..KVNcCcNV..",
            "..KVNCCCNV..", "..KVVNCNVV..", "..KVVVNVVV..", "..KVVVVVVV..",
            "..K.V.V.V...", "..K.........", ".lll........", "lllll.......",
        ),
        BuildingType.GOLDEN_HOUSE to listOf(
            "....AAAA....", "...AyyyyA...", "..AyAAAAyA..", "..AAAAAAAA..",
            "..yAyAyAyA..", ".VVVVVVVVVV.", ".VyyVVVVyyV.", ".VyyVaaVyyV.",
            ".VVVVaaVVVV.", ".VVVVaaVVVV.", "AAAAAAAAAAAA", "aaaaaaaaaaaa",
        ),
        BuildingType.SILVER_TREE to listOf(
            "...llllll...", ".llVllllVll.", "llllllVlllll", "lVlllllllVll",
            "llllVlllllll", ".lllllllVll.", "...llsslll..", ".....ss.....",
            ".....ss.....", "....ssss....", "...ssssss...", "............",
        ),
        BuildingType.ROYAL_LAMP to listOf(
            "..f..f..f...", "..F..F..F...", "..V..V..V...", "..A..A..A...",
            "..AAAAAAA...", ".....A......", ".....A......", "....AAA.....",
            ".....A......", ".....A......", "....AAA.....", "..AAAAAAA...",
        ),
        BuildingType.KNIGHT_STATUE to listOf(
            ".....ll.....", "....llll....", "....lkkl....", "....llll..V.",
            "...llllll.V.", "..llRRRRllV.", "..l.RRRR.Al.", "....llll..A.",
            "....l..l....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.ROYAL_TOWER to listOf(
            ".....R......", ".....RR.....", ".....K......", "....NNN.....",
            "...NNNNN....", "..NNNNNNN...", "..VVVVVVV...", "..VVbVbVV...",
            "..VVVVVVV...", "..VVbVbVV...", "..VVVkVVV...", ".lllllllll..",
        ),
        BuildingType.ROYAL_BATH to listOf(
            "..V...V.....", "...V.V...V..", "..V...V.V...", "............",
            "AAAAAAAAAAAA", "AccccccccccA", "AcCcccCcccCA", "AccccCcccccA",
            "AAAAAAAAAAAA", ".V.V.V.V.V..", ".VVVVVVVVVV.", "............",
        ),
        BuildingType.TRIUMPH_ARCH to listOf(
            "VVVVVVVVVVVV", "VAVAVAVAVAVA", "VVVVVVVVVVVV", "VVV......VVV",
            "VlV......VlV", "VVV......VVV", "VlV......VlV", "VVV......VVV",
            "VlV......VlV", "VVV......VVV", "llll....llll", "............",
        ),
        BuildingType.CROWN_CRYSTAL to listOf(
            "............", "..A..A..A...", "..AA.AA.AA..", "..AAAAAAAA..",
            "..AAARAAAA..", "..AAAAAAAA..", "..aaaaaaaa..", ".RRRRRRRRRR.",
            "RRrRRRRRRrRR", ".RRRRRRRRRR.", "..A......A..", "............",
        ),
        BuildingType.ROYAL_CHAPEL to listOf(
            ".....A......", ".....A......", "....NNN.....", "....VVV.....",
            "...NNNNN....", "..NNNNNNN...", ".VVVVVVVVV..", ".VVVMmMVVV..",
            ".VbVmCmVbV..", ".VVVMmMVVV..", ".VVVVkkVVV..", "lllllkklll..",
        ),
        BuildingType.ROYAL_BANNER to listOf(
            "..A.........", "..KRRRRRRR..", "..KRAAARRR..", "..KRAAAARR..",
            "..KRRAARRR..", "..KRRAAARR..", "..KRRRRRRR..", "..KR.R.R.R..",
            "..K.........", "..K.........", ".AAA........", "AAAAA.......",
        ),
        BuildingType.FAIRY_HOUSE to listOf(
            "...L...L....", "..LLL.LLL...", ".LLmLLLmLL..", "LLLLLLLLLLL.",
            ".LLLLLLLLL..", "..VVVVVVV...", "..VbVVVbV...", "..VVVwVVV...",
            "..VVwwwVV...", "..VVwwwVV...", ".zgzgzgzgz..", "............",
        ),
        BuildingType.MOONLIGHT_TREE to listOf(
            "........YY..", "...mmmmY....", ".mmVmmmmYY..", "mmmmmmVmmm..",
            "mVmmmmmmmVm.", ".mmmVmmmmm..", "...mmlmm....", ".....l......",
            ".....l......", "....ll......", "...llll.....", "............",
        ),
        BuildingType.WISH_LAMP to listOf(
            "...LLLLLL...", "..LhhhhhhL..", "..LhyyyyhL..", "..LhyYYyhL..",
            "..LhyyyyhL..", "..LhhhhhhL..", "...LLLLLL...", "....F..F....",
            ".....ff.....", "............", "..y......y..", "............",
        ),
        BuildingType.ANGEL_STATUE to listOf(
            "....YYYY....", ".....ll.....", "V...llll...V", "VV..lkkl..VV",
            "VVV..ll..VVV", ".VVVllllVVV.", "..VVllllVV..", "....llll....",
            "....l..l....", "..mmmmmmmm..", "..MMMMMMMM..", ".mmmmmmmmmm.",
        ),
        BuildingType.ARCHMAGE_TOWER to listOf(
            ".....c......", "....cVc.....", ".....c......", "....mMm.....",
            "...mMMMm....", "..mMMMMMm...", "...LLLLL....", "...LmLmL....",
            "...LLLLL....", "...LmLmL....", "...LLkLL....", "..mmmmmmm...",
        ),
        BuildingType.WISHING_POOL to listOf(
            "............", "............", "...mmmmmm...", "..mccccccm..",
            ".mcLcccAccm.", "mccccLLccccm", "mcAcccccLccm", "mccLcccAcccm",
            ".mccccccccm.", "..mmmmmmmm..", "............", "............",
        ),
        BuildingType.RAINBOW_GATE to listOf(
            "...RRRRRR...", "..RUUUUUUR..", ".RUYYYYYYUR.", "RUYggggggYUR",
            "UYgBBBBBBgYU", "YgBM....MBgY", "gBM......MBg", "BM........MB",
            "M..........M", "VV........VV", "VVV......VVV", "............",
        ),
        BuildingType.PHOENIX_STONE to listOf(
            ".....F......", "..F.FfF.F...", "...FfYfF....", "..FfRRRfF...",
            "..fRRhRRf...", ".FRRhRRRRF..", "..fRRRRRf...", "...FRRRF....",
            "....FRF.....", "...aaaaa....", "..aAAAAAa...", ".aaaaaaaaa..",
        ),
        BuildingType.CLOUD_TEMPLE to listOf(
            "....LLLL....", "..LLLLLLLL..", "LLLLLLLLLLLL", ".V.V.V.V.V..",
            ".V.V.V.V.V..", ".V.V.V.V.V..", ".VVVVVVVVV..", "VVVVVVVVVVV.",
            "VVlVVVVVlVVV", ".VVVlVVVVV..", "..VV...VV...", "............",
        ),
        BuildingType.UNICORN_BANNER to listOf(
            "..m.........", "..KmmmmmmmA.", "..KmmmmmmA..", "..KmmmVVA...",
            "..KmmVVVVm..", "..KmVVkVVm..", "..KmmVVVVm..", "..KmmmVVmm..",
            "..Km.m.m.m..", "..K.........", ".mmm........", "mmmmm.......",
        ),
        BuildingType.CANDY_HOUSE to listOf(
            ".....VV.....", "....VhhV....", "...VhVVhV...", "..VhVhhVhV..",
            ".VVVVVVVVVV.", ".DDDDDDDDDD.", ".DRVDDDDVRD.", ".DVRDhhDRVD.",
            ".DDDDhhDDDD.", ".DYDDhhDDYD.", ".VVVVVVVVVV.", "hRhRhRhRhRhR",
        ),
        BuildingType.COTTON_CANDY_TREE to listOf(
            "...hhhh.....", ".hhLhhbbb...", "hhhhhbbbbb..", "hLhhbbcbbb..",
            ".hhhhbbbb...", "..hhVVbb....", ".....VV.....", ".....VV.....",
            ".....VV.....", "....VVVV....", "...hhhhhh...", "............",
        ),
        BuildingType.FESTIVAL_LANTERN to listOf(
            "K..........K", ".K........K.", "..KK....KK..", "R...KKKK..Y.",
            "RR.h....b.YY", "RR.hh..bb.YY", "R..hh..bb.Y.", "...h....b...",
            "............", "..T......T..", "..T......T..", ".TTT....TTT.",
        ),
        BuildingType.TEDDY_STATUE to listOf(
            "..WW....WW..", "..WwWWWWwW..", "...WWWWWW...", "...WkWWkW...",
            "...WWuuWW...", "....WkkW....", "..WWWWWWWW..", ".WW.WuuW.WW.",
            "....WWWW....", "...WW..WW...", "..hhhhhhhh..", ".hhhhhhhhhh.",
        ),
        BuildingType.TOY_TOWER to listOf(
            "....RRRR....", "....RrrR....", "....RRRR....", "...BBBBBB...",
            "...BbbbbB...", "...BBBBBB...", "..YYYYYYYY..", "..YyyyyyyY..",
            "..YYYYYYYY..", ".GGGGGGGGGG.", ".GggggggggG.", ".GGGGGGGGGG.",
        ),
        BuildingType.CHOCOLATE_POOL to listOf(
            "............", "....R.......", "...RRR.g....", "...SSSSSS...",
            "..SddddddS..", ".SdDdddDddS.", "SdddDddddddS", "SddDddddDddS",
            ".SddddddddS.", "..SSSSSSSS..", "............", "............",
        ),
        BuildingType.CAKE_ARCH to listOf(
            "..hhhhhhhh..", ".hVhVhVhVhh.", "hhhhhhhhhhhh", "VVVV....VVVV",
            "hhhh....hhhh", "DDDD....DDDD", "VVVV....VVVV", "hhhh....hhhh",
            "DDDD....DDDD", "VVVV....VVVV", "llll....llll", "............",
        ),
        BuildingType.SUGAR_CRYSTAL to listOf(
            ".....c......", "....cVc.....", "...cVcVc....", "...VcVcV....",
            "...cVcVc....", "...VcVcV....", "...cVcVc....", "....cVc.....",
            ".....W......", ".....W......", ".....W......", "....hhh.....",
        ),
        BuildingType.DESSERT_TEMPLE to listOf(
            ".....R......", "....hhh.....", "...hhhhh....", "..hhVhhhh...",
            "..yyyyyyy...", ".hVhVhVhVh..", ".D.D.D.D.D..", ".D.D.D.D.D..",
            ".D.D.D.D.D..", ".DDDDDDDDD..", "hhhhhhhhhhh.", "............",
        ),
        BuildingType.CARNIVAL_BANNER to listOf(
            "..Y.........", "..KRRRRYYYY.", "..K.RRR.YY..", "..K..R...Y..",
            "..KBBBBhhhh.", "..K.BBB.hh..", "..K..B...h..", "..KGGGGPPPP.",
            "..K.GGG.PP..", "..K..G...P..", ".hhh........", "hhhhh.......",
        ),
        BuildingType.DRAGON_NEST to listOf(
            "............", "............", "....R.......", "...RRR.A....",
            "..RnRRAAA.X.", "..RRR.AaAXXX", "TTTTTTTTTTTT", "TtTTtTTtTTtT",
            ".TTtTTtTTtT.", "..TTTTTTTT..", "...tttttt...", "............",
        ),
        BuildingType.DRAGON_TREE to listOf(
            "..GGGGGGGG..", ".GzGGzGGzGG.", "GGGGGGGGGGGG", ".T.T.TT.T.T.",
            "..T.TTTT.T..", "...TTTTTT...", ".....TT.....", ".....TT.....",
            ".....TT.....", "....TTTT....", "...nnnnnn...", "............",
        ),
        BuildingType.DRAGON_LAMP to listOf(
            "....F.F.....", "...FfFfF....", "...FYfYF....", "..RRRRRRR...",
            "..RkRRRkR...", "...RRRRR....", "....kkk.....", ".....k......",
            "....kkk.....", ".....k......", "...kkkkk....", "..kkkkkkk...",
        ),
        BuildingType.DRAGON_KING to listOf(
            "...A.A.A....", "...AAAAA....", "...RRRRR....", "..RRkRRkR...",
            "..RRRRRRRA..", ".X.RRRR..A..", "XXRRRRRRR...", ".XRRnRRRRR..",
            "...RRRRRRRR.", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.DRAGON_TOWER to listOf(
            ".....R......", "....RkR.....", "....kkk.....", "...kRkkk....",
            "...kkRRk....", "...kkkkR....", "...kRRkk....", "...Rkkkk....",
            "...kRRRk....", "...kkFFk....", "...kkFFk....", "..XXXXXXX...",
        ),
        BuildingType.DRAGON_SPRING to listOf(
            "..RRR.......", ".RkRRR......", ".RRRRRR.....", "..RR.RRbb...",
            "..RR...b....", "..RR..b.....", "..XXXXXXXXX.", ".XBBBBBBBBX.",
            "XBBbBBBBbBBX", "XBBBBbBBBBBX", ".XXXXXXXXXX.", "............",
        ),
        BuildingType.DRAGON_GATE to listOf(
            "kkkkkkkkkkkk", "RRRRRRRRRRRR", ".RRAAAAAARR.", ".RR......RR.",
            ".RA......AR.", ".RR......RR.", ".RA......AR.", ".RR......RR.",
            ".RA......AR.", ".RR......RR.", "kkkk....kkkk", "............",
        ),
        BuildingType.DRAGON_PEARL to listOf(
            "....AAAA....", "...AyyyyA...", "..AyVyyyyA..", "..AyyyyyyA..",
            "..AyyyyyyA..", "...AyyyyA...", ".R..AAAA..R.", ".RR......RR.",
            "..RRR..RRR..", "...RRRRRR...", "..XXXXXXXX..", ".XXXXXXXXXX.",
        ),
        BuildingType.DRAGON_TEMPLE to listOf(
            "R.........R.", "RRkkkkkkkkRR", ".kkkkkkkkkk.", "..RRRRRRRR..",
            "..RARRRRAR..", "..RRRRRRRR..", "kkkkkkkkkkkk", ".RRRRRRRRRR.",
            ".RAARkkRAAR.", ".RRRRkkRRRR.", "XXXXXXXXXXXX", "............",
        ),
        BuildingType.DRAGON_BANNER to listOf(
            "..R.........", "..KkkkkkkkkA", "..KkRRkkkkk.", "..KkkRRRkkk.",
            "..KkkkkRRkk.", "..KkkRRRRkk.", "..KkRRkkRRk.", "..KkkkkkkRk.",
            "..Kk.k.k.k..", "..K.........", ".RRR........", "RRRRR.......",
        ),
        BuildingType.MEMBER_TEMPLE to listOf(
            "....A.A.A...", "....AAAAA...", "..MMMMMMMMM.", "MMMMMMMMMMMM",
            ".mVmVmVmVm..", ".mVmVmVmVm..", ".mVmVmVmVm..", ".mmmmkmmmm..",
            "AAAAAkAAAAA.", "aaaaaaaaaaa.", "............", "............",
        ),
        BuildingType.MEMBER_GARDEN to listOf(
            "..A..M..A...", ".AYA.MmM.AYA", "..A..M..A...", "..G..G..G...",
            ".GG.GG.GG...", "A.A.A.A.A.A.", "AAAAAAAAAAAA", "A.A.A.A.A.A.",
            "GGGGGGGGGGGG", "DDDDDDDDDDDD", "dddddddddddd", "............",
        ),
        // Floors and furniture (0.9.1).
        BuildingType.WOOD_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....WW.....", "...wwWWww...", ".WWwwWWwwWW.",
            "wwWWwwWWwwWW", ".WWwwWWwwWW.", "...wwWWww...", ".....WW.....",
        ),
        BuildingType.SAND_PATH to listOf(
            "............", "............", "............", "............",
            "............", ".....eE.....", "...EEEeEE...", ".EEEEEEeEEE.",
            "EEeEEEEEEeEE", ".EEEEEeEEEE.", "...EeEEEE...", ".....EE.....",
        ),
        BuildingType.GRASS_MAT to listOf(
            "............", "............", "............", "............",
            "............", ".....hZ.....", "...ZZzZZz...", ".ZhZZzZZzZZ.",
            "zZZzZZzhZzZZ", ".ZZhZZzZZzZ.", "...ZzZZzZ...", ".....zZ.....",
        ),
        BuildingType.STONE_TILE to listOf(
            "............", "............", "............", "............",
            "............", ".....ll.....", "...SSllSS...", ".llSSllSSll.",
            "SSllSSllSSll", ".llSSllSSll.", "...SSllSS...", ".....ll.....",
        ),
        BuildingType.BRICK_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....rX.....", "...XXrXXX...", ".rXXXrXXXrX.",
            "XXrXXXrXXXrX", ".rXXXrXXXrX.", "...XXrXXX...", ".....rX.....",
        ),
        BuildingType.MOSAIC_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....BY.....", "...YRVBYR...", ".RVBYRVBYRV.",
            "VBYRVBYRVBYR", ".BYRVBYRVBY.", "...YRVBYR...", ".....RV.....",
        ),
        BuildingType.PICNIC_TABLE to listOf(
            "............", "............", "............", "............",
            "WWWWWWWWWWWW", "WwwwwwwwwwwW", ".w.w....w.w.", "WWWWw..wWWWW",
            ".w.w....w.w.", ".w.w....w.w.", "............", "............",
        ),
        BuildingType.PARASOL to listOf(
            ".....RR.....", "...RRVVRR...", ".RRVVRRVVRR.", "RVVRRVVRRVVR",
            ".....K......", ".....K......", ".....K......", ".....K......",
            ".....K......", ".....K......", "....KKK.....", "...SSSSS....",
        ),
        BuildingType.HAMMOCK to listOf(
            "............", "............", "T..........T", "T..........T",
            "TK........KT", "T.K......K.T", "T..HHHHHH..T", "T..eHHHHe..T",
            "T...eeee...T", "T..........T", "T..........T", "tt........tt",
        ),
        BuildingType.ROCKING_CHAIR to listOf(
            "............", "...WWWW.....", "...WwwW.....", "...WwwW.....",
            "...WwwW.....", "...WwwW.....", "...WWWWWWW..", "...WwwwwwW..",
            "...W.....W..", "...W.....W..", ".WWWWWWWWWWW", "..W.......W.",
        ),
    )
}
