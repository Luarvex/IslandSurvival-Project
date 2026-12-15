package com.islandsurvival.app.ui

import com.islandsurvival.app.domain.BuildingType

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
            "............", ".....aa.....", "....aAAa....", "...aAyAAa...",
            "..aAAAAAAa..", "..aAAkAAAa..", "..aAkkkAAa..", "...aAAAAa...",
            "....aAAa....", ".....aa.....", "...SSSSSS...", "..ssssssss..",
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
        // 1.0: 200 more buildings.
        BuildingType.WOOD_CHAIR to listOf(
            "............", "....WWWW....", "....WwwW....", "....WwwW....",
            "....WwwW....", "....WWWW....", "...WWWWWW...", "...WwwwwW...",
            "...W....W...", "...W....W...", "...W....W...", "..ww....ww..",
        ),
        BuildingType.BOARDWALK to listOf(
            "............", "............", "............", "............",
            "............", ".....wW.....", "...wWWwWW...", ".wWWwWWwWWw.",
            "wWWwWWwWWwWW", ".wWWwWWwWWw.", "...wWWwWW...", ".....wW.....",
        ),
        BuildingType.ROSE_BUSH to listOf(
            "............", "............", "...R..R.....", "..RrR.RrR...",
            ".GRRGGRRGG..", "GGGGRGGGRGG.", "GRrGGGRrGGG.", "GRRGGGRRGGG.",
            ".GGGGRGGGG..", "..GGGGGGG...", "...dddddd...", "............",
        ),
        BuildingType.PHONE_BOOTH to listOf(
            "...RRRRRR...", "...RVVVVR...", "...RRRRRR...", "...RbbbbR...",
            "...RbkkbR...", "...RbkbbR...", "...RbbbbR...", "...RRRRRR...",
            "...RbbbbR...", "...RbbbbR...", "...RRRRRR...", "..SSSSSSSS..",
        ),
        BuildingType.BAKERY to listOf(
            "............", "..EeEeEeEe..", "..EEEEEEEE..", "YRYRYRYRYRYR",
            ".RYRYRYRYRY.", ".VVVVVVVVVV.", ".VEEVVVVTTV.", ".VEeVkkVTTV.",
            ".VVVVkkVVVV.", ".VVVVkkVVVV.", "WWWWWWWWWWWW", "............",
        ),
        BuildingType.ICE_CREAM_TRUCK to listOf(
            "....h.c.....", "...hhRcc....", "....ee.ee...", "bbbbbbbbbb..",
            "bVVVVbbbbbb.", "bVhcVbbbbbbb", "bbbbbbbbbbbb", "bhbhbhbhbhbb",
            "bbbbbbbbbbbb", ".KK.....KK..", "KlKK...KlKK.", ".KK.....KK..",
        ),
        BuildingType.STRING_LIGHTS to listOf(
            "T..........T", "TK........KT", "T.KR....YK.T", "T..KKBGKK..T",
            "T..........T", "T..........T", "T..........T", "T..........T",
            "T..........T", "T..........T", "T..........T", "tt........tt",
        ),
        BuildingType.WATER_WHEEL to listOf(
            "............", "...W.W.W....", "..WWWWWWW...", ".W.WTTTW.W..",
            "WWWT...TWWW.", ".W.T.T.T.W..", "WWWT...TWWW.", ".W.WTTTW.W..",
            "..WWWWWWW...", "BBBWBWBWBBBB", "bBBBBBBBbBBB", "BBBBBBBBBBBB",
        ),
        BuildingType.ROUND_TABLE to listOf(
            "............", "............", "............", "..WWWWWWWW..",
            ".WwwwwwwwwwW", "..WWWWWWWW..", ".....ww.....", ".....ww.....",
            ".....ww.....", "....wwww....", "...wwwwww...", "............",
        ),
        BuildingType.PEBBLE_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....Sl.....", "...lSluSu...", ".ulSluSulSl.",
            "SulSluSulSlu", ".uSulSluSul.", "...luSulS...", ".....Sl.....",
        ),
        BuildingType.HYDRANGEA to listOf(
            "............", "..bbb..mmm..", ".bBbbbmMmmm.", ".bbBbbmmMmm.",
            "..bbb..mmm..", "..GGG.GGG...", ".GGGGGGGGG..", "..GGGGGGG...",
            "....GGG.....", "...XXXXX....", "...XXXXX....", "............",
        ),
        BuildingType.SIGNPOST to listOf(
            ".....T......", "..WWWWWWW...", "..WVVVVVWW..", "..WWWWWWW...",
            ".....T......", "...WWWWWWW..", "..WWVVVVVW..", "...WWWWWWW..",
            ".....T......", ".....T......", "....TTT.....", "...DDDDD....",
        ),
        BuildingType.FLOWER_SHOP to listOf(
            "............", "hVhVhVhVhVhV", "hVhVhVhVhVhV", ".VhVhVhVhVh.",
            ".WWWWWWWWWW.", ".WbbWWWWbbW.", ".WbbWkkWbbW.", ".WWWWkkWWWW.",
            "RhYWWkkWRhY.", "zzzzzzzzzzzz", "XXXXXXXXXXXX", "............",
        ),
        BuildingType.CANDLE_STAND to listOf(
            "............", "....f.......", "....F...f...", "....V...F...",
            "....V...V...", "....V...V...", "...AAA.AAA..", "....A...A...",
            "....AAAAA...", "......A.....", ".....AAA....", "....AAAAA...",
        ),
        BuildingType.LOTUS_POND to listOf(
            "............", "............", "...SSSSSS...", "..SBBBBBBS..",
            ".SBhBBBGGBS.", "SBhhhBGGGBBS", "SBBhBBBBBhBS", "SBGGBBBBhhhS",
            ".SGGBBGBBhS.", "..SSSSSSSS..", "............", "............",
        ),
        BuildingType.BOOKSHELF to listOf(
            "..wwwwwwww..", "..wRBGYRBw..", "..wRBGYRBw..", "..wwwwwwww..",
            "..wYGRBGYw..", "..wYGRBGYw..", "..wwwwwwww..", "..wBRYGRBw..",
            "..wBRYGRBw..", "..wwwwwwww..", "..w......w..", "............",
        ),
        BuildingType.MARBLE_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....lV.....", "...VVVVlV...", ".VVVlVVVVlV.",
            "VVlVVVVlVVVV", ".VlVVVVlVVV.", "...lVVVVl...", ".....VV.....",
        ),
        BuildingType.POTTED_PALM to listOf(
            "..G..G..G...", "...GGGGG....", ".GG.GGG.GG..", "G...GTG...G.",
            ".....T......", ".....T......", ".....T......", "...XXXXXX...",
            "...XrrrrX...", "...XXXXXX...", "....XXXX....", "............",
        ),
        BuildingType.BIRD_BATH to listOf(
            "............", "....k.......", "...kkO......", "..lllllll...",
            ".lBBBbBBBl..", "..lllllll...", "....lll.....", "....lll.....",
            "....lll.....", "...lllll....", "..sssssss...", "............",
        ),
        BuildingType.CAFE to listOf(
            "............", "GVGVGVGVGVGV", "GVGVGVGVGVGV", ".VGVGVGVGVG.",
            ".WWWWWWWWWW.", ".WbbbbWkkbW.", ".WbbbbWkkbW.", ".WWWWWWkkWW.",
            "............", "..W.W..W.W..", ".WWWW..WWWW.", "..w.w..w.w..",
        ),
        BuildingType.TORCH to listOf(
            ".....f......", "....fFf.....", "....FYF.....", "....FFF.....",
            "....TTT.....", ".....T......", ".....T......", ".....T......",
            ".....T......", ".....T......", "....TTT.....", "...SSSSS....",
        ),
        BuildingType.WATERFALL to listOf(
            "SSSSSSSSSSSS", "SsSbBbBbSsSS", "SSSbBbBbSSSS", "SsSbBbBbSsSS",
            "SSSbBbBbSSSS", ".SSbBbBbSS..", "..SbBbBbS...", "..VbVbVbV...",
            ".VBBVBBVBBV.", "BBBBBBBBBBBB", "bBBbBBbBBbBB", "BBBBBBBBBBBB",
        ),
        BuildingType.WARDROBE to listOf(
            "..WWWWWWWW..", "..WwwwWwwW..", "..WwwwWwwW..", "..WwwwWwwW..",
            "..WwwAWAwW..", "..WwwwWwwW..", "..WwwwWwwW..", "..WwwwWwwW..",
            "..WWWWWWWW..", "..WwwwwwwW..", "..WWWWWWWW..", "..w......w..",
        ),
        BuildingType.CHECKER_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....VV.....", "...kkVVkk...", ".VVkkVVkkVV.",
            "kkVVkkVVkkVV", ".VVkkVVkkVV.", "...kkVVkk...", ".....VV.....",
        ),
        BuildingType.POTTED_CACTUS to listOf(
            ".....h......", "....zZz.....", "....zZz.z...", "..z.zZz.Zz..",
            "..Zzzzz.Zz..", "....zZzzz...", "....zZz.....", "...XXXXXX...",
            "...XEEEEX...", "...XXXXXX...", "....XXXX....", "............",
        ),
        BuildingType.SUNDIAL to listOf(
            "............", "............", "......K.....", ".....KK.....",
            "...SSKSSSS..", "..SlSKlSlSS.", ".SSSSSSSSSS.", "..ssssssss..",
            "....SSSS....", "...SSSSSS...", "..ssssssss..", "............",
        ),
        BuildingType.TACKLE_SHOP to listOf(
            ".....BB.....", "....BbbB....", "...BBBBBB...", "..BBBBBBBB..",
            ".WWWWWWWWWW.", ".WbbWWWW.KW.", ".WbbWkkW.KW.", ".WWWWkkWOOW.",
            ".WWWWkkWWWW.", "WWWWWWWWWWWW", "BBbBBBBbBBBB", "bBBBBbBBBBbB",
        ),
        BuildingType.NEON_SIGN to listOf(
            "............", "kkkkkkkkkkkk", "kMMMkhhhkCCk", "kMkMkhkkkCkk",
            "kMMMkhhkkCkk", "kMkkkhkkkCkk", "kMkkkhhhkCCk", "kkkkkkkkkkkk",
            "....K..K....", "....K..K....", "....K..K....", "...KKKKKK...",
        ),
        BuildingType.STONE_BASIN to listOf(
            "....TTT.....", "....T..T....", "....T...B...", "....T...B...",
            "..SSSSSSSS..", ".SBBBBBBBBS.", ".SBbBBBBbBS.", "..SSSSSSSS..",
            "...SSSSSS...", "..ssssssss..", ".gggggggggg.", "............",
        ),
        BuildingType.OUTDOOR_BED to listOf(
            "............", "W...........", "Ww..........", "WwVVV.......",
            "WwVVVBBBBBB.", "WwVVVBbBBbB.", "WwWWWWWWWWWW", "WwwwwwwwwwwW",
            "W..........W", "W..........W", "............", "............",
        ),
        BuildingType.BLUESTONE_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....SS.....", "...vvvSSS...", ".SSSvvvSSSv.",
            "vvvSSSvvvSSS", ".SSSvvvSSSv.", "...vvvSSS...", ".....SS.....",
        ),
        BuildingType.DANDELION to listOf(
            "..V.....V...", ".VVV...VVV..", "VVlVV.VVlVV.", ".VVV...VVV..",
            "..z..Y..z...", "..z.YYY.z...", "..z..z..z...", "...z.z.z....",
            "....zzz.....", ".zz..z..zz..", "gggggggggggg", "............",
        ),
        BuildingType.WEATHER_VANE to listOf(
            "....R.......", "...RRR.R....", "..RRARRR....", "...RRRRR....",
            "....K.......", "..K.K.K.....", "...KKK......", "....K.......",
            "....K.......", "....K.......", "...KKK......", "..WWWWW.....",
        ),
        BuildingType.LIBRARY to listOf(
            ".....SS.....", "...SSSSSS...", ".SSSSSSSSSS.", "SSSSSSSSSSSS",
            ".lVlVlVlVlV.", ".lVlVlVlVlV.", ".lVlVlVlVlV.", ".lVlVkklVlV.",
            ".lVlVkklVlV.", "SSSSSSSSSSSS", "ssssssssssss", "............",
        ),
        BuildingType.PAPER_LANTERN to listOf(
            ".....K......", ".....K......", "....kkk.....", "...RRRRR....",
            "..RRYYYRR...", "..RYYRYYR...", "..RRYYYRR...", "..RYYRYYR...",
            "...RRRRR....", "....kkk.....", ".....Y......", "....Y.Y.....",
        ),
        BuildingType.CANAL_BRIDGE to listOf(
            "............", "............", "....SSSS....", "..SSSSSSSS..",
            ".SSlSSSSlSS.", "SSS......SSS", "SS........SS", "SB........BS",
            "BBBBbBBBbBBB", "bBBBBBbBBBBB", "BBBbBBBBBbBB", "............",
        ),
        BuildingType.SOFA to listOf(
            "............", "............", "..RRRRRRRR..", ".RrrrrrrrrR.",
            ".RrrrrrrrrR.", "RRRRRRRRRRRR", "RrrRRrrRRrrR", "RRRRRRRRRRRR",
            "RRRRRRRRRRRR", ".w........w.", "............", "............",
        ),
        BuildingType.GRAVEL to listOf(
            "............", "............", "............", "............",
            "............", ".....sS.....", "...SsSuSu...", ".uSsSuSusuS.",
            "SuSsSuSusuSu", ".uSuSsSuSus.", "...suSuSs...", ".....us.....",
        ),
        BuildingType.GRAPE_VINE to listOf(
            "WWWWWWWWWWWW", "WGGzGGGGzGGW", "W.GM.GG.MG.W", "W.MMM..MMM.W",
            "W.MMM..MMM.W", "W..M....M..W", "W..........W", "W..........W",
            "W..........W", "W..........W", "W..........W", "ww........ww",
        ),
        BuildingType.STONE_CAIRN to listOf(
            "............", ".....SS.....", "....SllS....", ".....SS.....",
            "...SSSSSS...", "..SlSSSSlS..", "...SSSSSS...", "..SSSSSSSSS.",
            ".SlSSSSSlSS.", "SSSSSSSSSSSS", "gggggggggggg", "............",
        ),
        BuildingType.SCHOOL to listOf(
            ".....R......", ".....RR.....", ".....K......", "...XXXXXX...",
            "..XXXXXXXX..", "..XYXXXXYX..", ".VVVVVVVVVV.", ".VbbVVVVbbV.",
            ".VbbVkkVbbV.", ".VVVVkkVVVV.", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.TEA_TABLE to listOf(
            "............", "............", "....V..V....", "...VVV.VV...",
            "....V.......", "WWWWWWWWWWWW", "WwwwwwwwwwwW", ".w........w.",
            ".w........w.", ".ww......ww.", "............", "............",
        ),
        BuildingType.MOSS_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....Gz.....", "...zzzGzz...", ".zzGzzzGzzz.",
            "zGzzzGzzzGzz", ".GzzzGzzzGz.", "...zzzGzz...", ".....zz.....",
        ),
        BuildingType.ORANGE_TREE to listOf(
            "...GGGGG....", ".GGUGGGGGG..", "GGGGGGUGGGG.", "GUGGGGGGGUG.",
            "GGGGUGGGGGG.", ".GGGGGGUGG..", "...GGTTGG...", ".....TT.....",
            ".....TT.....", "....TTTT....", "...tT..Tt...", "............",
        ),
        BuildingType.TREE_STUMP to listOf(
            "............", "............", "............", "...TTTTTT...",
            "..TEEeeEET..", "..TEeEEeET..", "..TTTTTTTT..", "..TtTTTtTT..",
            "..TTTtTTTT..", ".TT.TTTT.TT.", "gTgggggggTgg", "............",
        ),
        BuildingType.POST_OFFICE to listOf(
            "............", "..GGGGGGGG..", ".GGGGGGGGGG.", "GGGGGGGGGGGG",
            ".VVVVVVVVVV.", ".VVGVVVVVVV.", ".VGVGVVkkVV.", ".VVGVVVkkVV.",
            ".VVVVVVkkVR.", ".VVVVVVkkVR.", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.PIANO to listOf(
            "............", "..kkkkkkkk..", ".kkkkkkkkkk.", ".kkKKKKKKkk.",
            ".kVkVkVkVkk.", ".kVVVVVVVVk.", ".kkkkkkkkkk.", ".k........k.",
            ".k...kk...k.", ".k........k.", ".kk......kk.", "............",
        ),
        BuildingType.RAINBOW_TILE to listOf(
            "............", "............", "............", "............",
            "............", ".....RR.....", "...RRUUYY...", ".RRUUYYGGBB.",
            "RRUUYYGGBBMM", ".RRUUYYGGBB.", "...RRUUYY...", ".....RR.....",
        ),
        BuildingType.LEMON_TREE to listOf(
            "...zzzzz....", ".zzYzzzzzz..", "zzzzzzYzzzz.", "zYzzzzzzzYz.",
            "zzzzYzzzzzz.", ".zzzzzzYzz..", "...zzTTzz...", ".....TT.....",
            ".....TT.....", "....TTTT....", "...tT..Tt...", "............",
        ),
        BuildingType.TOOL_RACK to listOf(
            "WWWWWWWWWWWW", "W.l.K..S...W", "W.l.K.SSS..W", "W.l.K..T...W",
            "W.T.T..T.l.W", "W.T.T..T.l.W", "W.T.T..T.T.W", "W.T.T..T.T.W",
            "WWWWWWWWWWWW", "W..........W", "W..........W", "ww........ww",
        ),
        BuildingType.FIRE_STATION to listOf(
            "............", "RRRRRRRRRRRR", "RVVRRRRRRVVR", "RRRRRRRRRRRR",
            "RkkkkRRkkkkR", "RkKKkRRkKKkR", "RkkkkRRkkkkR", "RkKKkRRkKKkR",
            "RkkkkRRkkkkR", "RRRRRRRRRRRR", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.GRANDFATHER_CLOCK to listOf(
            "....wwww....", "...wVVVVw...", "...wVkVVw...", "...wVVkVw...",
            "...wVVVVw...", "....wwww....", "....wAAw....", "....wwAw....",
            "....wAww....", "....wwww....", "...wwwwww...", "............",
        ),
        BuildingType.STARRY_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....YN.....", "...NNNNNN...", ".NNNNNNNNNN.",
            "NYNNYNNYNNYN", ".NNNNNNNNNN.", "...NNNNNN...", ".....NN.....",
        ),
        BuildingType.WILLOW to listOf(
            "...zzzzzz...", ".zzZzzzzZzz.", "zzZ.zZZz.Zzz", "zZ.z.TT.z.Zz",
            "z..z.TT.z..z", "z.z..TT..z.z", "..z..TT..z..", "..z..TT..z..",
            ".....TT.....", "....TTTT....", "...TT..TT...", "............",
        ),
        BuildingType.WHEELBARROW to listOf(
            "............", "............", "............", "..GG.Y......",
            ".GGGYYG.....", "RRRRRRRRR...", ".RRRRRRR.TT.", "..RRRRR...TT",
            "...T.T......", "..kkk.T.....", ".k.l.k......", "..kkk.......",
        ),
        BuildingType.CLINIC to listOf(
            "............", "....VVVV....", "....VRRV....", "..VVVRRVVV..",
            "..VRRRRRRV..", "..VVVRRVVV..", ".VVVVRRVVVV.", ".VbbVVVVbbV.",
            ".VbbVkkVbbV.", ".VVVVkkVVVV.", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.FLOWER_STAND to listOf(
            "...R.h.Y....", "..RRhhhYY...", "...z.z.z....", "..XXXXXXXX..",
            "..W......W..", "..W.L.h..W..", "..WLLhhh.W..", "..W.z.z..W..",
            "..WXXXXXXW..", "..W......W..", "..W......W..", "............",
        ),
        BuildingType.SNOW_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....cV.....", "...VVcVVV...", ".VVVVcVVVVV.",
            "VVVVVVcVVVVV", ".VcVVVVVVcV.", "...VVVcVV...", ".....VV.....",
        ),
        BuildingType.SUCCULENT to listOf(
            "............", "............", "....Z.Z.....", "...ZzZzZ....",
            "..ZzhZzhZ...", "..zZZzZZz...", "...ZzZzZ....", "...XXXXXX...",
            "...XuuuuX...", "...XXXXXX...", "....XXXX....", "............",
        ),
        BuildingType.FIREWOOD to listOf(
            "............", "............", "............", "..TETETET...",
            ".TETETETET..", "TETETETETET.", ".TETETETET..", "TETETETETET.",
            "WWWWWWWWWWWW", "W..........W", "............", "............",
        ),
        BuildingType.FARMHOUSE to listOf(
            "............", ".....RR.....", "...RRRRRR...", ".RRRRRRRRRR.",
            "RRRRRRRRRRRR", ".WWWWWWWWWW.", ".WVWWWWWVWW.", ".WWWWkkWWWW.",
            ".WVWWkkWWVW.", ".WWWWkkWWWW.", "HHHHHHHHHHHH", "............",
        ),
        BuildingType.FIREPLACE to listOf(
            "..SSSSSSSS..", ".SSSSSSSSSS.", "..XXXXXXXX..", "..XkkkkkkX..",
            "..XkkFFkkX..", "..XkFfYFkX..", "..XkFYfFkX..", "..XTTTTTTX..",
            "..XXXXXXXX..", ".SSSSSSSSSS.", "............", "............",
        ),
        BuildingType.BEACH_MAT to listOf(
            "............", "............", "............", "............",
            "............", ".....VV.....", "...BBBBBB...", ".VVVVVVVVVV.",
            "BBBBBBBBBBBB", ".VVVVVVVVVV.", "...BBBBBB...", ".....VV.....",
        ),
        BuildingType.MORNING_GLORY to listOf(
            "..T......T..", "..TzMz.zBT..", "..TMmMzBbT..", "..TzMzzzBT..",
            "..T.z.zz.T..", "..TzBz.zMT..", "..TBbBzMmT..", "..TzBz.zMT..",
            "..T.z..z.T..", "..T.z..z.T..", "..TzzzzzzT..", ".tt......tt.",
        ),
        BuildingType.SNOW_GLOBE to listOf(
            "...cccccc...", "..cVcbcVcc..", ".cbcVGcbVcc.", ".cVcGGGcbcc.",
            ".cbGGGGGVcc.", ".cVcbTbcVcc.", "..cccccccc..", "...cccccc...",
            "..XXXXXXXX..", "..XAAAAAAX..", "..XXXXXXXX..", "............",
        ),
        BuildingType.INN to listOf(
            "....XXXX....", "..XXXXXXXX..", "XXXXXXXXXXXX", ".WWWWWWWWWW.",
            ".WYYWWWWYYW.", ".WWWWWWWWWW.", "XXXXXXXXXXXX", ".WYYWkkWYYW.",
            ".WWWWkkWWWW.", ".WWWWkkWWWW.", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.EASEL to listOf(
            ".....W......", "....W.W.....", "...VVVVVV...", "...VBBgbV...",
            "...VYGgGV...", "...VGGzGV...", "...VVVVVV...", "...W.W.W....",
            "..W..W..W...", ".W...W...W..", "W....W....W.", "............",
        ),
        BuildingType.PETAL_CARPET to listOf(
            "............", "............", "............", "............",
            "............", ".....hL.....", "...LRhLRh...", ".RhLRhLRhLR.",
            "hLRhLRhLRhLR", ".LRhLRhLRhL.", "...RhLRhL...", ".....hL.....",
        ),
        BuildingType.STRAWBERRY_FIELD to listOf(
            "............", "............", ".G.G..G.G...", "GRG.GGRG.G..",
            ".R..GR....R.", "DDDDDDDDDDDD", "DdDdDdDdDdDd", ".G.G..G.G...",
            "GRG.GGRG.GR.", ".R...R..R...", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.TELESCOPE to listOf(
            "..........A.", ".........AA.", "........KK..", ".......KK...",
            "......KK....", ".....KK.....", "....A.......", "...K.K......",
            "..K...K.....", ".K.....K....", "K.......K...", "............",
        ),
        BuildingType.TOWN_HALL to listOf(
            ".....AA.....", "....SSSS....", "....SAAS....", "..SSSSSSSS..",
            "SSSSSSSSSSSS", ".V.V.V.V.V..", ".V.V.V.V.V..", ".V.V.V.V.V..",
            ".V.V.V.V.V..", "VVVVVkkVVVVV", "SSSSSkkSSSSS", "ssssssssssss",
        ),
        BuildingType.ROCKING_HORSE to listOf(
            "............", "...W........", "..WWW.......", "..WkWWWWWW..",
            "...WWWWWWWW.", "....WWWWWWW.", "....R....R..", "....W....W..",
            "...W......W.", "..WWWWWWWWWW", "............", "............",
        ),
        BuildingType.CORN_FIELD to listOf(
            "..z....z....", ".zYz..zYz...", ".zYz..zYz.z.", ".zYzz.zYzzYz",
            ".zYz..zYz.Yz", "..z....z..z.", "..z.z..z.z..", "..zz...zz...",
            "..z....z....", "..z....z....", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.HOT_AIR_BALLOON to listOf(
            "...RRYYRR...", "..RRYYYYRR..", ".RRYYRRYYRR.", ".RYYRRRRYYR.",
            ".RRYYRRYYRR.", "..RRYYYYRR..", "...RRYYRR...", "....K..K....",
            "....K..K....", "...WWWWWW...", "...WwwwwW...", "....WWWW....",
        ),
        BuildingType.MUSEUM to listOf(
            "............", ".....SS.....", "...SSSSSS...", ".SSSSSSSSSS.",
            "SSSSSSSSSSSS", ".lAl.lAl.lAl", ".lAl.lAl.lAl", ".lAl.lAl.lAl",
            ".lAl.lAl.lAl", "SSSSSSSSSSSS", "ssssssssssss", "............",
        ),
        BuildingType.TOY_CHEST to listOf(
            "............", "..R.......B.", "..RR.YY..BB.", "...RYYYYBB..",
            "WWWWWWWWWWWW", "WRRRRRRRRRRW", "WRYRRRRRRYRW", "WRRRRAARRRRW",
            "WRRRRRRRRRRW", "WWWWWWWWWWWW", "............", "............",
        ),
        BuildingType.TEA_GARDEN to listOf(
            "............", "............", ".GzGzG.GzGz.", "GzGzGzGzGzGz",
            "DDDDDDDDDDDD", ".GzGzG.GzGz.", "GzGzGzGzGzGz", "DDDDDDDDDDDD",
            ".GzGzG.GzGz.", "GzGzGzGzGzGz", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.GARDEN_GNOME to listOf(
            ".....R......", "....RRR.....", "...RRRRR....", "..RRRRRRR...",
            "...ooooo....", "...okook....", "...VVVVV....", "..BVVVVVB...",
            "..BBBBBBB...", "...BB.BB....", "...TT.TT....", "..gggggggg..",
        ),
        BuildingType.RICE_FIELD to listOf(
            "............", "..H..H..H...", "..z..z..z...", ".zHz.zHz.zH.",
            "BzBzBzBzBzBz", "bBBbBBbBBbBB", "..H..H..H...", "..z..z..z...",
            ".zHz.zHz.zH.", "BzBzBzBzBzBz", "bBBbBBbBBbBB", "SSSSSSSSSSSS",
        ),
        BuildingType.GINKGO to listOf(
            "...YYYYY....", ".YYAYYYYYY..", "YYYYYYAYYYY.", "YAYYYYYYYAY.",
            "YYYYAYYYYYY.", ".YYYYYYAYY..", "...YYTTYY...", ".....TT..A..",
            "..A..TT.....", "....TTTT....", "...tT..Tt.A.", "............",
        ),
        BuildingType.PEARL_SHELL to listOf(
            "............", "............", "..OOOOOOOO..", ".OoOoOoOoOO.",
            "OoOoOoOoOoOO", "............", "....VVVV....", "...VccVVV...",
            "OoOoOoOoOoOO", ".OoOoOoOoOO.", "..OOOOOOOO..", "BBBBBBBBBBBB",
        ),
        BuildingType.ROCKET to listOf(
            ".....R......", "....RRR.....", "....VVV.....", "...VVbVV....",
            "...VVVVV....", "...VVbVV....", "...VVVVV....", "..RVVVVVR...",
            ".RR.VVV.RR..", ".R..F.F..R..", "....fFf.....", "...SSSSS....",
        ),
        BuildingType.PUMPKIN_CARRIAGE to listOf(
            ".....z......", "....zU......", "..UUUUUUUU..", ".UUaUbbUaUU.",
            "UUUaUbbUaUUU", "UUUaUUUUaUUU", ".UUUUUUUUUU.", "..UUUUUUUU..",
            "..A......A..", ".AlA....AlA.", "..A......A..", "............",
        ),
        BuildingType.STEAM_ENGINE to listOf(
            "..l....l....", "...l..l.....", "..XX.l......", "..XX........",
            "..XXAAAAAA..", ".AAAaaaaaAA.", ".AaAAAAAAaA.", ".AAAaaaaaAA.",
            "..A.A..A.A..", ".AlA...AlA..", "..A.....A...", "............",
        ),
        BuildingType.STONE_HEAD to listOf(
            "....SSSS....", "...SSSSSS...", "...SSSSSS...", "...kSSSSk...",
            "...SSSSSS...", "....SSSS....", "...SSssSS...", "...SSSSSS...",
            "...SssssS...", "...SSSSSS...", "..SSSSSSSS..", ".gggggggggg.",
        ),
        BuildingType.SPRING_BLOSSOM to listOf(
            "..LL.LLL.L..", ".LhLLLLhLLL.", "LLLLLhLLLLL.", "LhLLLLLLLhL.",
            "LLLhLLLLLLL.", ".LLLLLhLLL..", "...LLTTLL...", ".....TT.L...",
            "..L..TT.....", "....TTTT....", "...hT..Th...", "..L.....L...",
        ),
        BuildingType.QILIN to listOf(
            "...A....A...", "..AG...AG...", "..GGGGGGG...", ".GkGGGGGGG..",
            ".GGGGGGGGGA.", "..GGAAAGGGG.", "...GGGGGGGG.", "...GG...GG..",
            "...GG...GG..", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.SEAHORSE_STATUE to listOf(
            "....QQQ.....", "...QkQQQ....", "....QQ.Q....", "....QQ......",
            "...QQQ......", "...QQQQ.....", "....QQQ.....", ".....QQ.....",
            "....QQ......", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.UFO to listOf(
            "............", "....cccc....", "...cCCCCc...", "..lllllllll.",
            ".lVlVlVlVlVl", "..lllllllll.", "...y..y..y..", "..yy.yy.yy..",
            ".yyyyyyyyyy.", "............", "............", "............",
        ),
        BuildingType.GLASS_SLIPPER to listOf(
            "............", "............", "............", "........cc..",
            ".......cVc..", "......cVcc..", "..cccccVcc..", ".cVccccccc..",
            "cVcccccccc..", "cccccccccc..", "..mmmmmmmm..", ".mMMMMMMMMm.",
        ),
        BuildingType.GEAR_TOWER to listOf(
            "....a.a.....", "...aAAAa....", "...AakaA....", "...aAAAa....",
            "....a.a.....", "....AAA.....", "...aAaAa....", "...AAAAA....",
            "..a.AAA.a...", "..AAAaAAA...", "..AAAkAAA...", ".aaaaaaaaa..",
        ),
        BuildingType.JADE_DRAGON to listOf(
            "..j......j..", "..jjj..jjj..", "...jJjjjj...", "....jkjj....",
            "..jjjjjjjjj.", ".jJ.....jJ..", "jj..jjj..j..", ".jjjJ.jjj...",
            "...jj..jj...", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.SURFBOARD to listOf(
            "....RR......", "...RVVR.....", "...RVVR..BB.", "...RVVR.BbbB",
            "...RVVR.BbbB", "...RRRR.BbbB", "...RVVR.BbbB", "...RVVR.BbbB",
            "...RVVR..BB.", "....RR......", "EEEEEEEEEEEE", "eeeeeeeeeeee",
        ),
        BuildingType.PEGASUS to listOf(
            "V.......VV..", "VV.....VVV..", "VVV...VV.V..", ".VVV.VVVV...",
            "..VVVVVkV...", "..VVVVVVVV..", ".VVVVVVV....", "VV.V..V.....",
            "...V..V.....", "..llllllll..", "..ssssssss..", ".llllllllll.",
        ),
        BuildingType.WHALE_FOUNTAIN to listOf(
            "...b...b....", "....b.b.....", ".....b......", "..BBBBBBB...",
            ".BBkBBBBBB..", "BBBBBBBBBBB.", "BVVVVVVBBBBB", ".VVVVVVBB.BB",
            "..lllllllll.", ".lBBbBBBbBBl", "lllllllllll.", "............",
        ),
        BuildingType.PLANET_GLOBE to listOf(
            "............", "..y.....y...", "....UUUU....", "..yUUaUUUy..",
            ".yyyyyyyyyy.", "...UaUUUU...", "....UUUU....", ".....A......",
            ".....A......", "....AAA.....", "...AAAAA....", "............",
        ),
        BuildingType.MAGIC_MIRROR to listOf(
            "....AAAA....", "...AAAAAA...", "..AAccccAA..", "..AcVcccCA..",
            "..AccVcccA..", "..AcccVccA..", "..AccccccA..", "..AAccccAA..",
            "...AAAAAA...", ".....AA.....", "....AAAA....", "...AAAAAA...",
        ),
        BuildingType.CLOCKWORK_OWL to listOf(
            "..A......A..", "..AA....AA..", "..AAAAAAAA..", "..AyAAAAyA..",
            "..AkAaaAkA..", "..AAAaaAAA..", "..AaAAAAaA..", "..AAaAAaAA..",
            "...AAAAAA...", "..aaaaaaaa..", "..AAAAAAAA..", ".aaaaaaaaaa.",
        ),
        BuildingType.TERRACOTTA to listOf(
            "....eeee....", "...eeeeee...", "...eEEEEe...", "...EkEEkE...",
            "...EEEEEE...", "..eeeeeeee..", "..eEeeeeEe..", "..eEeeeeEe..",
            "...eeeeee...", "...ee..ee...", "...ee..ee...", "..eeeeeeee..",
        ),
        BuildingType.AUTUMN_GATE to listOf(
            "RF.FRR.RF.R.", "WWWWWWWWWWWW", ".WRFWWWWFRW.", "..W......W..",
            "..W......W..", "..W......W..", "..W......W..", "..W......W..",
            ".FW.....RW..", "..W......W..", "FRWF....WRF.", "............",
        ),
        BuildingType.GRIFFIN_NEST to listOf(
            "...EEEE.....", "..EEkEEE....", "..EEEEAA....", "EE.EEEE.EE..",
            "EEEEEEEEEE..", ".EEEEEEEE...", "TTTTTTTTTTTT", "TtTTtTTtTTtT",
            ".TTtTTtTTtT.", "..TTTTTTTT..", "...tttttt...", "............",
        ),
        BuildingType.CORAL_CASTLE to listOf(
            "..O.....O...", ".OOO...OOO..", ".OhO.O.OhO..", ".OOOOOOOOO..",
            ".OhOOOOOhO..", ".OOOhhhOOO..", ".OOOOOOOOO..", ".OOOOkkOOO..",
            "OOOOOkkOOOO.", "EEEEEEEEEEEE", "BBBBBBBBBBBB", "bBBbBBbBBbBB",
        ),
        BuildingType.SATELLITE to listOf(
            "............", "BBB......BBB", "BbB..ll..BbB", "BBBlllllllBB",
            "BbB.lSSl.BbB", "BBB.lSSl.BBB", "....llll....", ".....l......",
            "....lll.....", "............", "............", "............",
        ),
        BuildingType.BEANSTALK to listOf(
            "....VVV.....", "...VVVVV....", "....GG......", "...GzGG.....",
            "..GG.GG.....", ".....GGzG...", ".....GG.GG..", "....GzG.....",
            "...GG.GG....", "....GGzG....", ".....GG.....", "..dddddddd..",
        ),
        BuildingType.AIRSHIP to listOf(
            "............", "..WWWWWWWW..", ".WwWwWwWwWW.", "WwWwWwWwWwWW",
            ".WwWwWwWwWW.", "..WWWWWWWW..", "....K..K....", "...AAAAAA...",
            "...AbAbAA...", "...AAAAAA...", "............", "............",
        ),
        BuildingType.MAYAN_PYRAMID to listOf(
            "....SSSS....", "....SkkS....", "...SSSSSS...", "...SsssssS..",
            "..SSSSSSSS..", "..SssSSssS..", ".SSSSSSSSSS.", ".SssSSSSssS.",
            "SSSSSSSSSSSS", "SsssSSSSsssS", "gggggggggggg", "............",
        ),
        BuildingType.WINTER_SLED to listOf(
            "............", "............", "..R.......R.", "..RRRRRRRRR.",
            "..RVRVRVRVR.", "..RRRRRRRRR.", "...W.....W..", "..WWWWWWWWWW",
            "WW..........", "VVVVVVVVVVVV", "cVVcVVVcVVVc", "............",
        ),
        BuildingType.KITSUNE_SHRINE to listOf(
            "....RRRR....", "..RRRRRRRR..", "RRRRRRRRRRRR", "..V......V..",
            "..V.U..U.V..", "..V.UUUU.V..", "..V.UkUk.V..", "..V..UU..V..",
            "..V.UVVU.V..", "SSSSSSSSSSSS", "slslslslslsl", "............",
        ),
        BuildingType.OCTOPUS_SLIDE to listOf(
            "...MMMMMM...", "..MMMMMMMM..", "..MVkMMVkM..", "..MMMMMMMM..",
            "...MMMMMM...", "..M.M..M.M..", ".M..M..M..M.", "M...M..M...M",
            "M..M....M..M", ".MM......MM.", "EEEEEEEEEEEE", "............",
        ),
        BuildingType.ASTRONAUT_STATUE to listOf(
            "....VVVV....", "...VVVVVV...", "...VCCCCV...", "...VCcCCV...",
            "...VVVVVV...", "..VVVRVVVV..", "..V.VVVV.V..", "....VVVV....",
            "....V..V....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.GINGERBREAD_MAN to listOf(
            "....DDDD....", "...DDDDDD...", "...DkDDkD...", "...DDVVDD...",
            "D..DDDDDD..D", "DDDDDRDDDDDD", "....DDDD....", "....DRDD....",
            "....DDDD....", "...DD..DD...", "..DD....DD..", "............",
        ),
        BuildingType.BRASS_LAMP to listOf(
            "....aaaa....", "...aAAAAa...", "...ayyyya...", "...ayYYya...",
            "...ayyyya...", "...aAAAAa...", "....aaaa....", ".....a......",
            "....aAa.....", ".....a......", "....aAa.....", "...aaaaa....",
        ),
        BuildingType.GREEK_COLUMN to listOf(
            "..VVVVVVVV..", "..llllllll..", "...VVVVVV...", "...VlVlVV...",
            "...VlVlVV...", "...VlVlVV...", "...VlVlVV...", "...VlVlVV...",
            "...VlVlVV...", "...VVVVVV...", "..llllllll..", ".VVVVVVVVVV.",
        ),
        BuildingType.SNOW_CASTLE to listOf(
            "c.c...c.c...", "ccc...ccc...", "cic.c.cic.c.", "ccccccccccc.",
            "cicccicccic.", "ccccccccccc.", "ciccccccicc.", "ccccCCccccc.",
            "ccccCCccccc.", "VVVVVVVVVVVV", "cVVcVVVcVVVc", "............",
        ),
        BuildingType.THUNDERBIRD to listOf(
            "Y..........Y", "NN.......NN.", ".NNN.Y.NNN..", "..NNNNNNN...",
            "...NYkNN....", "....NNN.....", "....NNN.....", "...N.N.N....",
            "..N..N..N...", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.JELLYFISH_LAMP to listOf(
            "...mmmmmm...", "..mcccccmm..", ".mccVccccmm.", ".mccccccccm.",
            "..mmmmmmmm..", "..m.m.m.m...", "..m..m..m...", "...m..m..m..",
            "..m..m..m...", "....KKKK....", "...KKKKKK...", "............",
        ),
        BuildingType.MOON_ROCK to listOf(
            "............", "............", "....llll....", "..llSllllll.",
            ".lllllSllll.", ".lSlllllllS.", "llllllSlllll", "lllSllllllll",
            ".llllllSlll.", "..llllllll..", "...ssssss...", "............",
        ),
        BuildingType.PRINCESS_TOWER to listOf(
            ".....L......", ".....h......", "....hhh.....", "...hhhhh....",
            "..hhhhhhh...", "...VVVVV....", "...VbVbV....", "...VVVVV....",
            "...VVLVV....", "...VVVVV....", "...VVkVV....", "..LLLLLLL...",
        ),
        BuildingType.ROBOT to listOf(
            ".....R......", ".....l......", "...llllll...", "...lCllCl...",
            "...llllll...", "...lkkkkl...", "..llllllll..", ".l.lAAAAl.l.",
            ".l.llllll.l.", "...ll..ll...", "...ll..ll...", "..sss..sss..",
        ),
        BuildingType.VIKING_SHIP to listOf(
            ".....K......", ".....RVR....", "....RVRVR...", "....RVRVR...",
            ".....RVR....", "W....K....W.", "WW.WWWWWW.WW", ".WWYWYWYWWW.",
            "..WWWWWWWW..", "BBBBBBBBBBBB", "bBBbBBbBBbBB", "BBBBBBBBBBBB",
        ),
        BuildingType.HARVEST_BASKET to listOf(
            "............", "...R.U.Y....", "..RRUUUYY...", "..RRUUUYYz..",
            "..zWWWWWWW..", ".WwWwWwWwWW.", ".WWwWwWwWwW.", ".WwWwWwWwWW.",
            "..WWWWWWWW..", "...WWWWWW...", "............", "............",
        ),
        BuildingType.KRAKEN to listOf(
            "...MMMMM....", "..MMMMMMM...", "..MkMMMkM...", "..MMMMMMM...",
            "...MMMMM....", "M.M.M.M.M.M.", ".M.M.M.M.M..", "M...M.M...M.",
            "BBMBBBBBMBBB", "bBBBBbBBBBbB", "BBBBBBBBBBBB", "............",
        ),
        BuildingType.TREASURE_CHEST to listOf(
            "............", "....A.A.....", "..wwwwwwww..", ".wWWWWWWWWw.",
            "wWWWWWWWWWWw", "wwwwAAAAwwww", "wAAAAkAAAAAw", "wWWWWWWWWWWw",
            "wWWWWWWWWWWw", "wwwwwwwwwwww", "EEEEEEEEEEEE", "............",
        ),
        BuildingType.STAR_GATE to listOf(
            "...NNNNNN...", "..NYNNNNYN..", ".NN......NN.", "NN..YMMY..NN",
            "N..MmmmmM..N", "N..MmVVmM..N", "N..MmmmmM..N", "NN..YMMY..NN",
            ".NN......NN.", "..NNNNNNNN..", "..ssssssss..", "............",
        ),
        BuildingType.FROG_PRINCE to listOf(
            "...A.A.A....", "...AAAAA....", "..GGGGGGG...", ".GVkGGGVkG..",
            ".GGGGGGGGG..", "..GGRRRGG...", "...GGGGG....", "..GGGGGGG...",
            ".GG.GGG.GG..", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.TESLA_COIL to listOf(
            "..c.....c...", "...c.l.c....", "..c.lll.c...", "....lll.....",
            ".....A......", "....AaA.....", ".....A......", "....AaA.....",
            ".....A......", "....AaA.....", "...ssssss...", "..ssssssss..",
        ),
        BuildingType.STONE_CIRCLE to listOf(
            "............", "............", "SSSSSS.SSSSS", "SS..SS.SS..S",
            "SS..SS.SS..S", "SS..SS.SS..S", "SS..SS.SS..S", "............",
            ".SS.....SS..", ".SS.....SS..", "gggggggggggg", "............",
        ),
        BuildingType.EASTER_EGG to listOf(
            "............", "....hhhh....", "...hhhhhh...", "..YYYYYYYY..",
            "..hRhRhRhh..", "..BBBBBBBB..", "..hhhhhhhh..", "..GzGzGzGG..",
            "...hhhhhh...", "....hhhh....", "..zgzgzgzg..", "............",
        ),
        BuildingType.PHOENIX_FEATHER to listOf(
            "......F.....", ".....FfF....", "....FfYfF...", "....FYfYF...",
            "...FfYfYfF..", "...FYfYfYF..", "....FfYfF...", ".....FfF....",
            "......T.....", ".....T......", "....aaaa....", "...aAAAAa...",
        ),
        BuildingType.SHIP_WRECK to listOf(
            "......K.....", "......KV....", "....K.KVV...", "....K.K.....",
            "...WWWWWWW..", "..WwwKwwwWW.", ".WWWWWWWWWWW", "..WwwwwwwwW.",
            "BBBWWBBBWWBB", "bBBBBbBBBBbB", "EEEEEEEEEEEE", "............",
        ),
        BuildingType.METEOR to listOf(
            "Y...........", ".Y..........", "..YF........", "...FFkk.....",
            "....kSkk....", "...kSSkSk...", "...kkSSkk...", "....kkkk....",
            ".....ff.....", "..F.fFFf....", "EEEEEEEEEEEE", "............",
        ),
        BuildingType.SPINNING_WHEEL to listOf(
            "............", "....TTTT....", "...T.TT.T...", "..T..TT..T..",
            "..TTTTTTTT..", "..T..TT..T..", "...T.TT.T...", "....TTTT....",
            "......T..V..", ".....TT.VVV.", "....TTTTTTT.", "...T.....T..",
        ),
        BuildingType.STEAM_TRAIN to listOf(
            "..l.........", ".l..........", "..kk........", "..kk.RRRR...",
            ".kkkkRbbR...", ".kkkkRRRR...", "kkkkkkkkkkk.", "kRkkkkRkkkk.",
            ".lkl..lkl...", "..k....k....", "SSSSSSSSSSSS", "sXsXsXsXsXsX",
        ),
        BuildingType.ANCIENT_SCROLL to listOf(
            "............", "..TTTTTTTT..", "..EEEEEEEE..", "..EkEkkEkE..",
            "..EEEEEEEE..", "..EkkEkEkE..", "..EEEEEEEE..", "..EkEkkkEE..",
            "..EEEEEEEE..", "..TTTTTTTT..", "...WWWWWW...", "..WWWWWWWW..",
        ),
        BuildingType.CHRISTMAS_TREE to listOf(
            ".....Y......", "....YYY.....", "....GGG.....", "...GRGGG....",
            "...GGGYG....", "..GGBGGGG...", "..GYGGGRG...", ".GGGGRGGBG..",
            ".GRGGGGYGG..", "....TT......", "...RRRR.....", "...RRRR.....",
        ),
        BuildingType.WHITE_TIGER to listOf(
            "..V......V..", "..VVVVVVVV..", "..VkVVVVkV..", "..VVVkkVVV..",
            "..VVVVVVVV..", "..VkVVVVkV..", ".VVVVVVVVVV.", ".VkVVVVVVkV.",
            ".VV.VVVV.VV.", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.MERMAID_THRONE to listOf(
            "..Q......Q..", "..QQ.AA.QQ..", "..QQAAAAQQ..", "..QQQQQQQQ..",
            "..QjQQQQjQ..", "..QQQQQQQQ..", "..QQQQQQQQ..", ".OOOOOOOOOO.",
            "OoOoOoOoOoOO", ".QQQQQQQQQQ.", "BBBBBBBBBBBB", "............",
        ),
        BuildingType.SPACE_STATION to listOf(
            "....BBBB....", "....BbbB....", "..ll.ll.ll..", "llllllllllll",
            "lVlVlVlVlVll", "llllllllllll", "..ll.ll.ll..", "....BBBB....",
            "....BbbB....", ".....ll.....", "....ssss....", "...ssssss...",
        ),
        BuildingType.WISHING_STAR to listOf(
            ".....Y......", ".....Y......", "....YYY.....", "YYYYYyYYYYY.",
            ".YYYyyyYYY..", "..YYyyyYY...", "...YYYYY....", "..YY...YY...",
            ".YY.....YY..", "...y...y....", ".....A......", "....AAA.....",
        ),
        BuildingType.PIPE_ORGAN to listOf(
            ".A.A.A.A.A..", ".AAAAAAAAA..", ".AaAaAaAaA..", ".AAAAAAAAA..",
            ".AaAaAaAaA..", "WWWWWWWWWWW.", "WwwwwwwwwwW.", "WVkVkVkVkVW.",
            "WVVVVVVVVVW.", "WWWWWWWWWWW.", ".W.......W..", "............",
        ),
        BuildingType.GOLD_MASK to listOf(
            "...AAAAAA...", "..AAAAAAAA..", ".AAaAAAAaAA.", ".AkkAAAAkkA.",
            ".AAAAAAAAAA.", ".AAAAaaAAAA.", "..AAAAAAAA..", "..AAkkkkAA..",
            "...AAAAAA...", "....AAAA....", "...WWWWWW...", "..WWWWWWWW..",
        ),
        BuildingType.NEW_YEAR_DRUM to listOf(
            "............", "..R.....R...", "...R...R....", "...RRRRRR...",
            "..RVVVVVVR..", "..RAVVVVAR..", "..RRRRRRRR..", "..RARRRRAR..",
            "..RRRRRRRR..", "..RAAAAAAR..", "...W....W...", "..WW....WW..",
        ),
        BuildingType.BLACK_TORTOISE to listOf(
            "............", "............", "....kkkk....", "..kJkJkJkk..",
            ".kkJkJkJkkk.", "kkJkJkJkJkkk", "kkkkkkkkkkkk", "jk..kk..kkj.",
            "jj........jj", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.TRIDENT to listOf(
            "..A..A..A...", "..A..A..A...", "..AA.A.AA...", "...AAAAA....",
            ".....A......", ".....A......", ".....A......", ".....A......",
            ".....A......", ".....A......", "....SSS.....", "...SSSSS....",
        ),
        BuildingType.ALIEN_PLANT to listOf(
            "..M.....C...", ".MmM...CcC..", "..M..h..C...", "..j.hVh.j...",
            "..j..h..j...", "...jj.jj....", ".....j......", "....jjj.....",
            "...jjjjj....", "...MMMMM....", "..MMMMMMM...", "............",
        ),
        BuildingType.BOOK_HOUSE to listOf(
            "............", "RRRRR.BBBBB.", "RVVVR.BVVVB.", "RVVVRRBVVVB.",
            "RVVVRRBVVVB.", "RRRRRRBBBBB.", ".WWWWWWWWW..", ".WbbWWWbbW..",
            ".WbbWkkbbW..", ".WWWWkkWWW..", "SSSSSSSSSSS.", "............",
        ),
        BuildingType.INVENTOR_LAB to listOf(
            "..l.l.......", "...l..A.....", ".....aAa....", "..XXXXXXXX..",
            ".XXXXXXXXXX.", "XXXXXXXXXXXX", ".WWWWWWWWWW.", ".WcCWWWWAaW.",
            ".WcCWkkWaAW.", ".WWWWkkWWWW.", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.ZIGGURAT to listOf(
            "....EeeE....", "....EkkE....", "...EEEEEE...", "...EeeeeE...",
            "..EEEEEEEE..", "..EeEkkEeE..", ".EEEEEEEEEE.", ".EeeeEEeeeE.",
            "EEEEEkkEEEEE", "EeeeEkkEeeeE", "eeeeeeeeeeee", "............",
        ),
        BuildingType.FIREWORKS to listOf(
            "Y..R....M..C", ".Y.R...M..C.", "..YRR.MM.C..", "YYYY.RRMMCCC",
            "..YY.R.MCC..", ".Y..R..M..C.", "............", "....RRRR....",
            "...RYYYYR...", "...RRRRRR...", "..WWWWWWWW..", ".WWWWWWWWWW.",
        ),
        BuildingType.AZURE_DRAGON to listOf(
            "..B.B.......", "..BBB..BB...", "..BkBBBBBB..", "...BBB..BB..",
            "....BB...B..", "...BBBB.BB..", "..BB..BBB...", ".BB....B....",
            "..B.........", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.MEMBER_GATE to listOf(
            "..A.A..A.A..", "MMMMMMMMMMMM", ".MAMAMMAMAM.", "..M......M..",
            "..M......M..", "..A......A..", "..M......M..", "..M......M..",
            "..A......A..", "..M......M..", ".AAA....AAA.", "............",
        ),
        BuildingType.AURORA_HOUSE to listOf(
            "gCgCgCMm....", ".....cc.....", "....cCCc....", "...cCCCCc...",
            "..cCCCCCCc..", ".cCCCCCCCCc.", ".VVVVVVVVVV.", ".VCCVVVVCCV.",
            ".VCCVkkVCCV.", ".VVVVkkVVVV.", "cccccccccccc", "............",
        ),
        BuildingType.SAKURA_HOUSE to listOf(
            "L..LLL..L...", ".LLhLLLL....", "LLLLLhLLL...", ".....kk.....",
            "...kkkkkk...", ".kkkkkkkkkk.", "..WVVWWVVW..", "..WVVWWVVW..",
            "..WWWWWWWW..", "..WVVWwwWW..", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.SUN_THRONE to listOf(
            "...Y.Y.Y....", "..YAYAYAY...", "...AAAAA....", "..YAyyyAY...",
            "...AyyyA....", "..AAAAAAA...", "..AyyyyyA...", "..AAAAAAA...",
            "..A.....A...", "..A.....A...", ".YYYYYYYYY..", "............",
        ),
        BuildingType.GOLD_FOUNTAIN to listOf(
            ".....yy.....", "....yAAy....", ".....yy.....", "..y..AA..y..",
            ".y...AA...y.", "...AAAAAA...", "..AyyyyyyA..", "..AAAAAAAA..",
            ".....AA.....", ".AAAAAAAAAA.", "AyyAyyyyAyyA", "AAAAAAAAAAAA",
        ),
        BuildingType.MEMBER_FOUNTAIN to listOf(
            ".....AA.....", "....AmmA....", ".....AA.....", "..m..MM..m..",
            ".m...MM...m.", "...MMMMMM...", "..McccmcccM.", "..MMMMMMMM..",
            ".....MM.....", ".MMMMMMMMMM.", "McccmccccmcM", "MMMMMMMMMMMM",
        ),
        BuildingType.AURORA_TREE to listOf(
            "...CCCCC....", ".CCgCCCCMC..", "CCCCgCMCCCC.", "CgCCCCCCMCC.",
            "CCCCMCCgCCC.", ".CCCCCCCCC..", "...CCllCC...", ".....ll.....",
            ".....ll.....", "....llll....", "...llllll...", "............",
        ),
        BuildingType.SAKURA_BRIDGE to listOf(
            "L.....L...L.", "....RRRR....", "..RRRRRRRR..", ".RRhRRRRhRR.",
            "RRR......RRR", "RR........RR", "RB....L...BR", "BBBBbBBBbBBB",
            "bBBLBBbBBBBB", "BBBbBBBBBbBB", "............", "............",
        ),
        BuildingType.MOON_SWING to listOf(
            "......K.....", "......K.....", "....YY.K....", "...YY..K....",
            "..YY...K....", "..YY...K....", "..YY..YY....", "...YYYYY....",
            "....YYY.....", "............", "....NNN.....", "...NNNNN....",
        ),
        BuildingType.GOLD_PIANO to listOf(
            "............", "..AAAAAAAA..", ".AAAAAAAAAA.", ".AAaaaaaaAA.",
            ".AVkVkVkVkA.", ".AVVVVVVVVA.", ".AAAAAAAAAA.", ".A........A.",
            ".A...AA...A.", ".A........A.", ".AA......AA.", "............",
        ),
        BuildingType.MEMBER_STATUE to listOf(
            "...A.A.A....", "...AAAAA....", "....mmm.....", "....mkm.....",
            "...MMMMM....", "..MmMMMmM...", "....MMM.....", "....MmM.....",
            "....M.M.....", "..AAAAAAAA..", "..aaaaaaaa..", ".AAAAAAAAAA.",
        ),
        BuildingType.AURORA_POOL to listOf(
            "............", "............", "...llllll...", "..lCCgggMl..",
            ".lCgggMMMmCl", "lCggMMMmmCCl", "lgMMMmmCCggl", "lMMmmCCggMMl",
            ".lmCCggMMml.", "..llllllll..", "............", "............",
        ),
        BuildingType.SAKURA_LANTERN to listOf(
            ".....K......", "....kkk.....", "...LLLLL....", "..LLhhhLL...",
            "..LhhLhhL...", "..LLhhhLL...", "..LhhLhhL...", "...LLLLL....",
            "....kkk.....", ".....L......", "..L.....L...", "............",
        ),
        BuildingType.STAR_FOUNTAIN to listOf(
            ".....Y......", "....YYY.....", ".YYYYyYYYY..", "...YYYYY....",
            "..Y..N..Y...", ".....N......", "...NNNNNN...", "..NYNNNYNN..",
            "..NNNNNNNN..", ".NNNNNNNNNN.", "NYNNNNYNNNYN", "NNNNNNNNNNNN",
        ),
        BuildingType.GOLD_GAZEBO to listOf(
            ".....A......", "....AAA.....", "...AAAAA....", "..AAyAyAA...",
            ".AAAAAAAAA..", "AAAAAAAAAAA.", ".A.......A..", ".A..VVV..A..",
            ".A.......A..", ".A.......A..", "VVVVVVVVVVV.", "AAAAAAAAAAA.",
        ),
        BuildingType.MEMBER_TOWER to listOf(
            ".....A......", "....AmA.....", "....MMM.....", "...MMMMM....",
            "..MMMMMMM...", "...mmmmm....", "...mAmAm....", "...mmmmm....",
            "...mAmAm....", "...mmmmm....", "...mmkmm....", "..AAAAAAA...",
        ),
        BuildingType.AURORA_TOWER to listOf(
            ".....C......", "....CgC.....", "....gMg.....", "...CMmMC....",
            "...cccccc...", "...cCccCc...", "...cccccc...", "...cCccCc...",
            "...cccccc...", "...ccckcc...", "...ccckcc...", "..llllllll..",
        ),
        BuildingType.SAKURA_SWING to listOf(
            "LLhLLLLhLLLL", "TTTTTTTTTTTT", "T..K....K..T", "T..K....K..T",
            "T..K....K..T", "T..K....K..T", "T..LLLLLL..T", "T..........T",
            "T.L........T", "T.......L..T", "T..........T", "tt........tt",
        ),
        BuildingType.ZODIAC_WHEEL to listOf(
            "...NNNNNN...", "..NY.NN.YN..", ".N.Y.NN.Y.N.", "N...YNNY...N",
            "NYYYYAAYYYYN", "NNNNAaaANNNN", "NYYYYAAYYYYN", "N...YNNY...N",
            ".N.Y.NN.Y.N.", "..NY.NN.YN..", "...NNNNNN...", ".....kk.....",
        ),
        BuildingType.GOLD_LION to listOf(
            "..aaaaaa....", ".aAAAAAAa...", ".aAkAAkAa...", ".aAAAAAAa...",
            ".aAAaaAAa...", "..aAAAAa....", "...AAAAAAAA.", "..AAAAAAAAA.",
            "..AA.AA.AA..", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.MEMBER_LAMP to listOf(
            "...AAAAAA...", "..AmmmmmmA..", "..AmYYYYmA..", "..AmYyyYmA..",
            "..AmYYYYmA..", "..AmmmmmmA..", "...AAAAAA...", ".....AA.....",
            ".....AA.....", ".....AA.....", "....AAAA....", "...MMMMMM...",
        ),
        BuildingType.AURORA_ARCH to listOf(
            "...gggggg...", "..gCCCCCCg..", ".gCMMMMMMCg.", "gCMm....mMCg",
            "CM........MC", "M..........M", "M..........M", "l..........l",
            "l..........l", "l..........l", "ll........ll", "............",
        ),
        BuildingType.SAKURA_FOUNTAIN to listOf(
            ".....LL.....", "....LhhL....", ".....LL.....", "..L..ll..h..",
            ".h...ll...L.", "...llllll...", "..lbbLbbbl..", "..llllllll..",
            ".....ll.....", ".llllllllll.", "lbbLbbbbLbbl", "llllllllllll",
        ),
        BuildingType.CELESTIAL_GLOBE to listOf(
            "....AAAA....", "..AANNNNAA..", ".ANYNNNYNNA.", ".ANNNANNNNA.",
            "ANYNAAANYNNA", ".ANNNANNNNA.", ".ANYNNNNYNA.", "..AANNNNAA..",
            "....AAAA....", ".....AA.....", "....AAAA....", "...AAAAAA...",
        ),
        BuildingType.GOLD_CLOCK to listOf(
            "....AAAA....", "..AAyyyyAA..", ".AyyykyyyyA.", ".AyyykyyyyA.",
            "AyyyykkkyyyA", "AyyyyyyyyyyA", ".AyyyyyyyyA.", ".AyyyyyyyyA.",
            "..AAyyyyAA..", "....AAAA....", "...AAAAAA...", "..AAAAAAAA..",
        ),
        BuildingType.MEMBER_TREE to listOf(
            "..MmMMMmM...", ".MmAMMMMmMM.", "MMMMMmMMAMM.", "MAMMMMMMMmM.",
            "MMMmMMAMMMM.", ".MMMMMMMMM..", "...MMAAMM...", ".....AA.....",
            ".....AA.....", "....AAAA....", "...AAAAAA...", "............",
        ),
        BuildingType.AURORA_CRYSTAL to listOf(
            "....g.......", "...gCg..M...", "...gCg.MmM..", "..gCCg.MmM..",
            "..gCCgCCMmM.", ".gCCCgCCMmM.", ".gCCgCCgMM..", ".gCCgCCgM...",
            "..gCgCCg....", "..llllllll..", ".llllllllll.", "............",
        ),
        BuildingType.SAKURA_PAVILION to listOf(
            "L.LLLLLLL.L.", "LLLLhLLLLLL.", ".kkkkkkkkkk.", "kkkkkkkkkkkk",
            ".R........R.", ".R..LLLL..R.", ".R........R.", ".R........R.",
            ".R........R.", "WWWWWWWWWWWW", "wwwwwwwwwwww", "............",
        ),
        BuildingType.MOON_RABBIT to listOf(
            "......YYY...", ".V.V.YY.....", ".V.V.Y......", ".VVV.YY.....",
            "VVVVV.YYY...", "VkVkV.......", "VVhVV.......", ".VVVVV......",
            "VVVVVVV.....", "..llllllll..", "..ssssssss..", ".llllllllll.",
        ),
        BuildingType.GOLD_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....AA.....", "...yyAAyy...", ".AAyyAAyyAA.",
            "yyAAyyAAyyAA", ".AAyyAAyyAA.", "...yyAAyy...", ".....AA.....",
        ),
        BuildingType.MEMBER_BANNER to listOf(
            "..A.........", "..KMMMMMMMM.", "..KMAMMAMMM.", "..KMAAAAAMM.",
            "..KMMAAAMMM.", "..KMMMMMMMM.", "..KMM.MM.MM.", "..KM...M..M.",
            "..K.........", "..K.........", ".AAA........", "AAAAA.......",
        ),
        BuildingType.AURORA_BENCH to listOf(
            "............", "............", "............", "CCCCCCCCCCCC",
            "CgggMMMggggC", "CCCCCCCCCCCC", "............", "MMMMMMMMMMMM",
            "MmmmmmmmmmmM", ".l........l.", ".l........l.", "............",
        ),
        BuildingType.SAKURA_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....hL.....", "...LhLLLh...", ".LLhLLLhLLL.",
            "LLLhLLLhLLLh", ".hLLLhLLLhL.", "...LhLLLh...", ".....LL.....",
        ),
        BuildingType.STAR_BRIDGE to listOf(
            "............", "....YNNY....", "..YNNNNNNY..", ".NNYNNNNYNN.",
            "NNN......NNN", "NN........NN", "N..........N", "Y..........Y",
            "N..........N", "N..........N", "kk........kk", "............",
        ),
        BuildingType.GOLD_LEAF_TREE to listOf(
            "...AAyAA....", ".AyAAAAyAA..", "AAAAyAAAAyA.", "AyAAAAAyAAA.",
            "AAAyAAAAAAy.", ".AAAAyAAAA..", "...AATTAA...", ".....TT.....",
            ".....TT.....", "....TTTT....", "...aaaaaa...", "............",
        ),
        BuildingType.MEMBER_THRONE to listOf(
            "...A....A...", "...AMMMMA...", "...AMmmMA...", "...AMmmMA...",
            "...AMmmMA...", "..AAMMMMAA..", "..AMMMMMMA..", "..AAAAAAAA..",
            "..AM....MA..", "..A......A..", ".MMMMMMMMMM.", "............",
        ),
        BuildingType.AURORA_FLOOR to listOf(
            "............", "............", "............", "............",
            "............", ".....gC.....", "...CMmgCM...", ".MmgCMmgCMm.",
            "mgCMmgCMmgCM", ".gCMmgCMmgC.", "...CMmgCM...", ".....Mm.....",
        ),
        BuildingType.SAKURA_BENCH to listOf(
            "..L....h....", ".LLhL.LLL...", "LLLLLLLLLL..", "...WWWWWWWW.",
            "...WwwwwwwW.", "...WWWWWWWW.", "............", "WWWWWWWWWWWW",
            "WwwwwwwwwwwW", ".w........w.", ".w........w.", "............",
        ),
        BuildingType.SOLAR_LAMP to listOf(
            "Y....Y....Y.", ".Y..YYY..Y..", "..YYAAAYY...", "..YAyyyAY...",
            "YYAyyYyyAYY.", "..YAyyyAY...", "..YYAAAYY...", ".Y...A...Y..",
            ".....A......", ".....A......", "....AAA.....", "...AAAAA....",
        ),
        BuildingType.GOLD_VAULT to listOf(
            "............", "..SSSSSSSS..", ".SllllllllS.", ".SlAAAAAAlS.",
            ".SlAyyyyAlS.", ".SlAykkyAlS.", ".SlAyyyyAlS.", ".SlAAAAAAlS.",
            ".SllllllllS.", "..SSSSSSSS..", "..s......s..", "............",
        ),
        BuildingType.MEMBER_CARRIAGE to listOf(
            ".....A......", "....AAA.....", "..MMMMMMMM..", ".MmmMAAMmmM.",
            "MMmmMAAMmmMM", "MMMMMMMMMMMM", ".MAMAMAMAMM.", "..MMMMMMMM..",
            "..A......A..", ".AmA....AmA.", "..A......A..", "............",
        ),
        BuildingType.AURORA_BANNER to listOf(
            "..C.........", "..KgggggggC.", "..KCCCCCCCC.", "..KMMMMMMMM.",
            "..KmmmmmmmM.", "..KgggggggC.", "..KCCCCCCCC.", "..K.M.M.M...",
            "..K.........", "..K.........", ".lll........", "lllll.......",
        ),
        BuildingType.SAKURA_SHRINE to listOf(
            "..LLLLLLLL..", "RRRRRRRRRRRR", ".RRRRRRRRRR.", "..V......V..",
            "..V.LhhL.V..", "..V.hLLh.V..", "..V.LhhL.V..", "..V......V..",
            "LLLLLLLLLLLL", "SSSSSSSSSSSS", "slslslslslsl", "............",
        ),
        BuildingType.ECLIPSE_GATE to listOf(
            "...YYYYYY...", "..YkkkkkkY..", ".YkkkkkkkkY.", "YkkkkkkkkkkY",
            "Ykkk....kkkY", "Ykk......kkY", "Ykk......kkY", "Ykk......kkY",
            "Ykkk....kkkY", "kk........kk", "kk........kk", "............",
        ),
        BuildingType.GOLD_HARP to listOf(
            "...AAAA.....", "..A....A....", "..A.....A...", "..AK.K.K.A..",
            "..AK.K.K.KA.", "..AK.K.K.K.A", "..AK.K.K.K.A", "..AK.K.K.KA.",
            "..AAAAAAAA..", "..A.........", "..A.........", ".AAAA.......",
        ),
        BuildingType.MEMBER_CRYSTAL to listOf(
            ".....m......", "....mMm.....", "...mMAMm....", "...MMMMM....",
            "..mMMAMMm...", "..MMMMMMM...", "..mMAMMMm...", "...MMMMM....",
            "....mMm.....", "...AAAAA....", "..AaaaaaA...", ".AAAAAAAAA..",
        ),
        BuildingType.AURORA_STATUE to listOf(
            ".g.C.M.g....", "..gCMMg.....", "....ccc.....", "....ckc.....",
            "...CCCCC....", "..CcCCCcC...", "....CCC.....", "....CcC.....",
            "....C.C.....", "..llllllll..", "..ssssssss..", ".llllllllll.",
        ),
        BuildingType.SAKURA_GOLD_TREE to listOf(
            "...LLLLL....", ".LLALLLLLL..", "LLLLLLALLLL.", "LALLLLLLLAL.",
            "LLLLALLLLLL.", ".LLLLLLALL..", "...LLAALL...", ".....AA.....",
            ".....AA.....", "....AAAA....", "...AAAAAA...", "............",
        ),
        BuildingType.NEBULA_TREE to listOf(
            "...MMCCC....", ".MMYMCCCYC..", "MMMMMCCYCCC.", "MYMMNNNCCYC.",
            "MMMNNYNNCCC.", ".MMNNNNNCC..", "...MNkkNC...", ".....kk.....",
            ".....kk..Y..", "..Y.kkkk....", "...kkkkkk...", "............",
        ),
        BuildingType.CROWN_STATUE to listOf(
            "............", "..A..A..A...", "..AA.AA.AA..", "..AAAAAAAA..",
            "..ARAAAAMA..", "..AAAAAAAA..", "..aaaaaaaa..", "...AAAAAA...",
            "....AAAA....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        // Winter-limited
        BuildingType.WINTER_SNOWBALLS to listOf(
            "............", "............", "............", "............",
            "............", ".....VV.....", "....ViVV....", "....VVVl....",
            "..VV.ll.VV..", ".ViVVVVViVV.", ".VVlVVVVVlV.", "..llllllll..",
        ),
        BuildingType.WINTER_ICICLE_FENCE to listOf(
            "............", "............", "............", "............",
            ".V..V..V..V.", ".T..T..T..T.", "VVVVVVVVVVVV", "TTTTTTTTTTTT",
            "cTc.cTc.cTc.", ".T...T..cT..", ".T..cT...T..", "llllllllllll",
        ),
        BuildingType.WINTER_MITTEN_LINE to listOf(
            "............", "............", "T..........T", "TkkkkkkkkkkT",
            "T.RR..BB...T", "T.RRR.BBB..T", "T.RVR.BVB..T", "T..R...B.hhT",
            "T.......hhhT", "T.......hVhT", "T........h.T", "llllllllllll",
        ),
        BuildingType.WINTER_COCOA_STALL to listOf(
            "............", "..RVRVRVRV..", ".RVRVRVRVRV.", ".T........T.",
            ".T...V.V..T.", ".T..V.V...T.", ".T.wwwwwV.T.", ".T.wDDDwwVT.",
            "TTTTTTTTTTTT", "TWWWWWWWWWWT", "TWWWWWWWWWWT", "llllllllllll",
        ),
        BuildingType.WINTER_SNOW_LANTERN to listOf(
            "............", ".....VV.....", "....VVVV....", "...VVVVVV...",
            "....SSSS....", "....SffS....", "....SfYS....", "....SSSS....",
            ".....SS.....", "....SSSS....", "...SSSSSS...", "..llllllll..",
        ),
        BuildingType.WINTER_HOLLY_BUSH to listOf(
            "............", "............", "............", ".....GG.....",
            "...GGgGGG...", "..GgGRGgGG..", ".GGRRGGgRGG.", ".GgGGgGRRGG.",
            ".GGRGGgGGgG.", "..GGgGGRGG..", "....tttt....", "..VVVVVVVV..",
        ),
        BuildingType.WINTER_SLED_RACK to listOf(
            "............", "............", "............", "t..........t",
            "tttttttttttt", "t.RR.BB.GG.t", "t.RR.BB.GG.t", "t.RR.BB.GG.t",
            "t.RR.BB.GG.t", "t.SS.SS.SS.t", "t..........t", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_CHESTNUT_STALL to listOf(
            "............", "..YRYRYRYR..", ".YRYRYRYRYR.", ".t........t.",
            ".t..S.S.S.t.", ".t.kkkkkk.t.", ".t.kDdDdk.t.", ".t.kdDdDk.t.",
            "TTTkkkkkkTTT", "TWWWWWWWWWWT", "TWWWFFFWWWWT", "llllllllllll",
        ),
        BuildingType.WINTER_PENGUIN to listOf(
            "............", "....kkkk....", "...kkkkkk...", "...kVkkVk...",
            "...kkUUkk...", "..kkVVVVkk..", ".kkVVVVVVkk.", ".k.VVVVVV.k.",
            "...VVVVVV...", "...kVVVVk...", "...UU..UU...", "..llllllll..",
        ),
        BuildingType.WINTER_IGLOO to listOf(
            "............", "............", "....iiii....", "...iVlVli...",
            "..iVlVVlVi..", ".iVVlVVlVVi.", ".ilVVlVVlVl.", "iVVlVkkkVVli",
            "iVlVVkkkVlVi", "ilVVlkkkVVli", "iiiiikkkiiii", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_WREATH_GATE to listOf(
            "............", "..GGGGGGGG..", ".GGRGGGGRGG.", ".GG.GRRG.GG.",
            ".GG..RR..GG.", ".GG......GG.", ".tt......tt.", ".tt......tt.",
            ".tt......tt.", ".tt......tt.", ".tt......tt.", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_CANDY_LAMP to listOf(
            "....RVR.....", "...V...R....", "...R...V....", ".......R..Y.",
            "......VR.YyY", "......RV..Y.", "......VR....", "......RV....",
            "......VR....", "......RV....", ".....SSSS...", "...llllllll.",
        ),
        BuildingType.WINTER_SKI_LODGE to listOf(
            "............", ".....VV.....", "....VVVV....", "...VVVVVV...",
            "..VVVVVVVV..", ".nnnnnnnnnn.", "..TTTTTTTT..", "..TbbTTbbT..",
            "..TbbTTbbT..", "..TTTddTTT..", "S.TTTddTTT.S", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_FROST_FERN to listOf(
            "............", ".....c......", "....cJc..c..", "..c.cJc.cJc.",
            ".cJc.Jc.cJ..", "..cJcJ.cJ...", "...cJJcJ....", ".....JJ.....",
            ".....J......", "....SSSS....", "...SSSSSS...", "..iiiiiiii..",
        ),
        BuildingType.WINTER_ICE_FOUNTAIN to listOf(
            ".....c......", "....cic.....", "...c.i.c....", ".....i......",
            "....iii.....", "...ccccc....", "....lll.....", ".....l......",
            "..lllllll...", ".lcicicicl..", ".lllllllll..", "VVVVVVVVVVV.",
        ),
        BuildingType.WINTER_REINDEER to listOf(
            "..T.T.......", "..TTT.......", "...T........", "...DD.......",
            "..DDDk......", "..RDD.......", "...DDDDDDD..", "...DDDDDDDD.",
            "...DuuuuDD..", "...D.D.D.D..", "...d.d.d.d..", "..VVVVVVVV..",
        ),
        BuildingType.WINTER_STOCKING_BANNER to listOf(
            "....Y.......", "....T.......", "....TVVVVV..", "....TRRRRR..",
            "....TRRRRR..", "....TRRRRRR.", "....TRRRRRR.", "....T.RRRR..",
            "....T.......", "....T.......", "...SSS......", "..VVVVV.....",
        ),
        BuildingType.WINTER_HOTPOT_STALL to listOf(
            "............", "..RRRRRRRR..", ".RRRRRRRRRR.", ".t...VV...t.",
            ".t..V..V..t.", ".t.ssssss.t.", ".t.sRFRFs.t.", ".t.sFRFRs.t.",
            "TTTTssssTTTT", "TWWWWFFWWWWT", "TWWWWWWWWWWT", "llllllllllll",
        ),
        BuildingType.WINTER_CABIN_STOVE to listOf(
            "......ss....", "......ss....", "......ss....", "...KKKKKKK..",
            "...KsssssK..", "...KkFFFkK..", "...KFfYfFK..", "...KkFFFkK..",
            "...KKKKKKK..", "...K.....K..", ".TtTt.......", "..XXXXXXXXX.",
        ),
        BuildingType.WINTER_POLAR_BEAR to listOf(
            "............", "............", "..VV........", ".VkVV.......",
            ".VVVVVVVVV..", "kVVVVVVVVVV.", ".VVVVVVVVVVV", "..VVVVVVVVVV",
            "..VlVVlVVlV.", "..VV.VV.VV..", "..ll.ll.ll..", ".cccccccccc.",
        ),
        BuildingType.WINTER_SKATE_RINK to listOf(
            "............", "............", "............", "....R.......",
            "...RRR..B...", "....R..BBB..", "....k...B...", "TTTTkTTTkTTT",
            "TcicicicicT.", "TicicicicicT", "TcicicicicT.", "TTTTTTTTTTTT",
        ),
        BuildingType.WINTER_BELL_TOWER to listOf(
            ".....Y......", "....VVV.....", "...VVVVV....", "...XXXXX....",
            "...XAAAX....", "...XAYAX....", "...XAAAX....", "...XX.XX....",
            "...XXXXX....", "...XbXbX....", "...XXXXX....", "..VVVVVVV...",
        ),
        BuildingType.WINTER_PLUM_TREE to listOf(
            "............", "..h.L...h...", ".hLh.t.hLh..", "..h..t..h.L.",
            ".L..ttt...hL", "..htt.tth...", ".hLh.t..tLh.", "..h..t...h..",
            ".....t......", ".....tt.....", "....ttt.....", "..VVVVVVVV..",
        ),
        BuildingType.WINTER_GIFT_PILE to listOf(
            "............", "............", "....Y.Y.....", ".....Y......",
            "...RRYRR....", "...RRYRR....", "...YYYYY.G..", ".BBBYBGGYGG.",
            ".BBBYBGGYGG.", ".YYYYYYYYYY.", ".BBBYBGGYGG.", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_SNOW_OWL to listOf(
            "............", "...V....V...", "...VVVVVV...", "..VYkVVYkV..",
            "..VVVaaVVV..", "..VVVVVVVV..", ".VVkVVVkVVV.", ".VVVVkVVVVV.",
            "..VVVVVVkV..", "...aa..aa...", "tttttttttttt", "..t......t..",
        ),
        BuildingType.WINTER_ICE_PALACE_GATE to listOf(
            "..c......c..", ".cic....cic.", ".cic.cc.cic.", ".cicciicic..",
            ".ciciiiiic..", ".cic....cic.", ".cic....cic.", ".cic....cic.",
            ".cic....cic.", ".cic....cic.", ".ccc....ccc.", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_STAR_TREE to listOf(
            ".....Y......", "....YyY.....", ".....G......", "....GVG.....",
            "...GYGGG....", "...VGGVG....", "..GGGYGGG...", "..GVGGGVGG..",
            ".GGGYGGGYGG.", ".....tt.....", ".....tt.....", "..VVVVVVVV..",
        ),
        BuildingType.WINTER_CRYSTAL_SNOWMAN to listOf(
            "............", "....NNN.....", "...NNNNN....", "....ccc.....",
            "...ckcck....", "...ccUcc....", "...RRRRRR...", "..cciccicc..",
            ".ccicciccic.", ".cicciccicc.", "..cciccicc..", "..bbbbbbbb..",
        ),
        BuildingType.WINTER_MUSIC_BOX to listOf(
            "............", ".....h......", "....hLh.....", ".....h......",
            ".....A......", "..AAAAAAA...", "..AMMMMMA...", "..AMYMYMA...",
            "..AMMMMMA...", "..AMYMYMA...", "..AAAAAAA...", "..llllllll..",
        ),
        BuildingType.WINTER_SANTA_SLEIGH to listOf(
            "............", "............", "......RR....", ".....RVVR...",
            "...BRRRRRYG.", "..RRRRRRRRR.", "..RAARRAARR.", "..RRRRRRRRR.",
            "...A.....A..", "..AAAAAAAAAA", "............", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_ICE_DRAGON to listOf(
            "...cc.......", "..cccc......", ".cBcccc.....", "..cccic.....",
            "....cic..c..", "...ciccccic.", "..ciccicci..", ".cic.cicc...",
            ".ci..ci.ci..", "..c..c...c..", ".bbbbbbbbbb.", "............",
        ),
        BuildingType.WINTER_SNOW_FAIRY to listOf(
            ".....yY.....", "....YoY.....", "....oko.....", "..c.ooo.c...",
            ".cic.m..cic.", ".ciccmmccic.", "..ccmmmmcc..", "....mmmm....",
            "...mmmmmm...", "....o..o....", "............", "..iiiiiiii..",
        ),
        BuildingType.WINTER_GINGER_HOUSE to listOf(
            "............", ".....VV.....", "....VeeV....", "...VeeeeV...",
            "..VeRVRVeV..", ".VVVVVVVVVV.", "..eeeeeeee..", "..eGVeeRVe..",
            "..eVVeeVVe..", "..eeeddeee..", "..ehhddhhe..", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_AURORA_WHALE to listOf(
            ".g.......M..", "..gC...CM...", "...gCCCM....", "............",
            "...NNNNNN...", "..NNNNNNNNN.", ".NkNNNNNNNNN", ".NNNNNNNNNN.",
            "..bbbbbbN.NN", "...bbbb...N.", "BbBbBbBbBbBb", "bBbBbBbBbBbB",
        ),
        BuildingType.WINTER_ICE_CAROUSEL to listOf(
            ".....c......", "....ccc.....", "..ccccccc...", ".cicicicic..",
            "..A..A..A...", "..A..A..A...", ".VVA.AVVA...", ".VVVVA.VVV..",
            "..A..A..A...", ".ccccccccc..", ".AAAAAAAAA..", "iiiiiiiiiii.",
        ),
        BuildingType.WINTER_FROST_PHOENIX to listOf(
            "....c.c.....", ".....cc.....", "....cBc.....", "c...cic...c.",
            "cc.ciiic.cc.", ".ccciiiccc..", "..cciciicc..", "...ciiic....",
            "....cic.....", "...c.c.c....", "..c..c..c...", "..llllllll..",
        ),
        BuildingType.WINTER_TRAIN to listOf(
            "..ss........", "..ss...VV...", ".RRRR..RRRR.", ".RbbR..RbbR.",
            "NRRRRRRRRRRN", "NRRRRRRRRRRN", ".kAk.kAk.kA.", "SSSSSSSSSSSS",
            "............", "............", "VVVVVVVVVVVV", "............",
        ),
        BuildingType.WINTER_CRYSTAL_TREE to listOf(
            ".....A......", "....AYA.....", ".....c......", "....cic.....",
            "...ciMic....", "...cicci....", "..ciciYic...", "..cMiccic...",
            ".cicicicMc..", ".....SS.....", "....SSSS....", "..iiiiiiii..",
        ),
        BuildingType.WINTER_SNOW_LION to listOf(
            "............", "..VlVlV.....", ".lVVVVVl....", ".VVkVkVV....",
            ".lVVRVVl....", "..VVVVVVVVV.", "...VVVVVVVVl", "...VVVVVVVV.",
            "...VV.VV.VV.", "...SSSSSSSS.", "..SSSSSSSSSS", "..llllllllll",
        ),
        BuildingType.WINTER_ICE_LIGHTHOUSE to listOf(
            ".....N......", "....NNN.....", "...cYYYc....", "...cyYyc....",
            "....ccc.....", "....cic.....", "....NNN.....", "....cic.....",
            "...ccicc....", "...NNNNN....", "...ccicc....", ".bbbbbbbbb..",
        ),
        BuildingType.WINTER_NORTH_STAR to listOf(
            ".....Y......", ".Y...Y...Y..", "..Y.yYy.Y...", "...yYVYy....",
            "YYYYVVVYYYY.", "...yYVYy....", "..Y.yYy.Y...", ".....Y......",
            ".....N......", "....NNN.....", "...NNNNN....", "..NNNNNNN...",
        ),
        BuildingType.WINTER_PALACE to listOf(
            "..Y...Y...Y.", ".cic.cic.cic", ".ccc.ccc.ccc", ".cic.cic.cic",
            ".ccccccccccc", ".ciciciciccc", ".cccccccccic", ".cicNNNNcicc",
            ".cccNNNNcccc", ".cicNYYNcicc", ".cccNNNNcccc", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_MEMBER_GLOBE to listOf(
            ".....A......", "....AYA.....", "...cccccc...", "..ciVciVic..",
            ".ccVGGGVcc..", ".cVGGVGGVc..", ".cciGtGicc..", "..cVVVVVc...",
            "...cccccc...", "..AAAAAAAA..", "..AnnnnnnA..", "..AAAAAAAA..",
        ),
        BuildingType.WINTER_MEMBER_CHALET to listOf(
            ".....A......", "....AYA.....", "...VVVVV....", "..VVVVVVV...",
            ".VVVVVVVVV..", ".ttttttttt..", ".tTTyTTyTt..", ".tTTTTTTTt..",
            ".tTyTddTyt..", ".tTTTddTTt..", ".tttttttttS.", "VVVVVVVVVVVV",
        ),
        BuildingType.WINTER_MEMBER_THRONE to listOf(
            "...A.A.A....", "...AAAAA....", "..cicicic...", "..cciciic...",
            "..cicicic...", "..cMMMMMc...", "..cMMMMMc...", "cccccccccc..",
            "ciMMMMMMic..", "cc......cc..", "ci......ic..", "iiiiiiiiiiii",
        ),
        BuildingType.WINTER_MEMBER_CROWN to listOf(
            "............", "..c..c..c...", ".cic.cic.cic", ".cAc.cAc.cAc",
            ".AAAAAAAAAAA", ".AMAAcAAMAAA", ".AAAAAAAAAAA", "..aaaaaaaaa.",
            "...SSSSSSS..", "..SSSSSSSSS.", ".SSSSSSSSSSS", ".llllllllll.",
        ),
        // 0.58.0: funny ones and animals
        BuildingType.GIANT_DUCK to listOf(
            "............", "......YYY...", ".....YYYYY..", ".....YkYYYa.",
            ".....YYYYaa.", "..Y..YYYY...", ".YYYYYYYYY..", "YYYYYYYYYYY.",
            "YYyYYYYYYYY.", ".YYYYYYYYY..", "bbbbbbbbbbbb", ".bbbbbbbbbb.",
        ),
        BuildingType.BANANA_PEEL to listOf(
            "............", "............", "............", "............",
            "....YY......", "...YyyY.....", "..Y.YY.Y....", ".YY.YY.YY...",
            "YY..YY..YY..", "Y...YY...Y..", "..YYYYYY....", "..dddddd....",
        ),
        BuildingType.SALTED_FISH to listOf(
            "............", "..l......l..", ".lll....lll.", "..lvvvvvvl..",
            ".lvvvvvvvkv.", "lvvvvvvvvvvv", ".lvvvvvvvvv.", "..lvvvvvvl..",
            ".......T....", ".......T....", "......TTT...", ".....TTTTT..",
        ),
        BuildingType.TOILET_THRONE to listOf(
            "...A.A.A....", "...AAAAA....", "..VVVVVVV...", "..VlllllV...",
            "..VlllllV...", "..VVVVVVV...", ".VVVVVVVVV..", ".VlbbbbblV..",
            ".VVVVVVVVV..", "..VVVVVVV...", "...VVVVV....", "..SSSSSSS...",
        ),
        BuildingType.DANCING_CACTUS to listOf(
            "............", "G....GG.....", "GG..GGGG..G.", ".G..GkGk.GG.",
            ".GGGGGGGGG..", "....GrrG....", "....GGGG....", "....GGGG....",
            "...GG..GG...", "..GG....GG..", "..T......T..", ".TTT....TTT.",
        ),
        BuildingType.GOLDEN_POOP to listOf(
            "............", ".....H......", "....HAH.....", "....AAA.....",
            "...HAAAH....", "...AAAAA....", "..HkAAkAH...", "..AAAAAAA...",
            ".HAAArAAAH..", ".AAAAAAAAA..", "aaaaaaaaaaa.", "............",
        ),
        BuildingType.SLEEPY_CAT_PILE to listOf(
            "..O.O.......", "..OOOOOO....", "..OdOdOOO...", ".OOOOOOOOO..",
            "..S.S.......", "..SSSSSS....", "..SdSdSSS...", ".SSSSSSSSSS.",
            "..K.K.......", "..KKKKKK....", "..KYKYKKK...", ".KKKKKKKKKKK",
        ),
        BuildingType.FLYING_PIG to listOf(
            "..VV....VV..", ".VVVV..VVVV.", "..VVVhhVVV..", "....hhhh....",
            "...hhhhhh...", "..hkhhhhkh..", "..hhhLLhhh..", "..hhhLLhhh..",
            "...hhhhhh...", "...h.hh.h...", "............", "....SSSS....",
        ),
        BuildingType.CHICKEN_LEG to listOf(
            "............", "...aaaa.....", "..aOOOOa....", ".aOOyOOOa...",
            ".aOOOOOOa...", ".aOOOOOOa...", "..aOOOOa....", "...aOOa.....",
            "....VV......", "...V..V.....", "...SSSSS....", "..SSSSSSS...",
        ),
        BuildingType.BOBA_TOWER to listOf(
            ".....k......", ".....k......", "...lllll....", "..lWWWWWl...",
            "..lWWWWWl...", "..lWWWWWl...", "..lWkWkWl...", "..lkWkWkl...",
            "..lWkWkWl...", "...lllll....", "...ddddd....", "..dddddddd..",
        ),
        BuildingType.UFO_COW to listOf(
            "....CCCC....", "..SSSSSSSS..", ".SlSlSlSlSS.", "..SSSSSSSS..",
            "...cccccc...", "..cccccccc..", "..ccVVkVcc..", ".cccVkVVccc.",
            ".cccVVVVccc.", "cccc.V.V.ccc", "............", "..GGGGGGGG..",
        ),
        BuildingType.MOAI_SUNGLASSES to listOf(
            "...SSSSS....", "..SSSSSSS...", "..SsSSSsS...", "..kkkkkkkk..",
            "..kk.SS.kk..", "..SSSSSSS...", "..SSSsSSS...", "..SSSSSSS...",
            "..SssssSS...", "..SSSSSSS...", "..SSSSSSS...", ".lllllllll..",
        ),
        BuildingType.DUCKLING to listOf(
            "............", "............", "............", "............",
            "......YY....", ".....YkYa...", "......YY....", "...YYYYY....",
            "..YYYYYYY...", "...YYYYY....", "....a..a....", "............",
        ),
        BuildingType.PIGLET to listOf(
            "............", "............", "............", "..h....h....",
            "..hhhhhh....", "..hkhhkh....", "..hhLLhh..h.", "...hhhhhhhh.",
            "...hhhhhhhh.", "...hhhhhhhh.", "...h.h..h.h.", "............",
        ),
        BuildingType.SHIBA to listOf(
            "............", "............", "..O....O....", "..OO..OO....",
            "..OOOOOO....", "..OkOOkO....", "..VVVkVV.O..", "...VVVV..O..",
            "..OOOOOOOO..", "..OVOOOOOO..", "..O.O..O.O..", "..k.k..k.k..",
        ),
        BuildingType.TURTLE to listOf(
            "............", "............", "............", "............",
            "....GzGz....", "...zGzGzG...", "..GzGzGzGz.g", "..zGzGzGzGgg",
            "..GGGGGGGGkg", "..g.g..g.g..", "............", "............",
        ),
        BuildingType.CORGI to listOf(
            "............", "............", ".O....O.....", ".OO..OO.....",
            ".OOOOOO.....", ".OkOOkO.....", ".VVkVVV.....", "..VVVOOOOOO.",
            "..OOOOOOOOO.", "..VVVVVVVV..", "..O.O..O.O..", "..k.k..k.k..",
        ),
        BuildingType.HEDGEHOG to listOf(
            "............", "............", "............", "..d.d.d.....",
            ".ddddddd....", "ddddddddd...", "dddddddWWW..", "ddddddWWkWk.",
            "dddddWWWWWW.", ".ddddWWWWW..", "..W.W..W.W..", "............",
        ),
        BuildingType.PENGUIN to listOf(
            "............", "....kkkk....", "...kkkkkk...", "...kVkkVk...",
            "...kVVVVkk..", "..kkVaaVkk..", "..kkVVVVkk..", ".kkVVVVVVkk.",
            "..kVVVVVVk..", "..kVVVVVVk..", "...kVVVVk...", "...aa..aa...",
        ),
        BuildingType.CAPYBARA to listOf(
            "............", "....U.......", "...WW.......", "..WWWWWWWW..",
            ".WkWWWWWWWW.", ".WWWWWWWWWW.", "wwWWWWWWWWW.", ".WWWWWWWWWW.",
            "..WWWWWWWW..", "..W.W..W.W..", "..w.w..w.w..", "............",
        ),
        BuildingType.FOX to listOf(
            ".O.....O....", ".OO...OO....", ".OOOOOOO....", ".OkOOOkO....",
            ".VOOOOOV....", "..VVkVV.....", "...OOOOOOO..", "..OOOOOOOOO.",
            "..OOOOOOOOOV", "..OVOOOOOOV.", "..O.O..O.O..", "..k.k..k.k..",
        ),
        BuildingType.ALPACA to listOf(
            "..VV........", ".VVVV.......", ".VkVV.......", ".VVVV.......",
            "..VV........", "..VV........", "..VVVVVVVV..", ".VVVVVVVVVV.",
            ".VVVVVVVVVV.", "..VVVVVVVV..", "..V.V..V.V..", "..k.k..k.k..",
        ),
        BuildingType.PANDA to listOf(
            "............", "..kk....kk..", "..kVVVVVVk..", "..VkkVVkkV..",
            "..VkVVVVkV..", "..VVVkkVVV..", "...VVVVVV...", "..kkVVVVkk..",
            ".kkVVVVVVkk.", "..kVVVVVVk..", "..kk....kk..", "............",
        ),
        BuildingType.DINO to listOf(
            "......GGGG..", ".....GkGGGG.", ".....GGGGGG.", ".....GGrrr..",
            "G....GGG....", "GG..GGGGG...", ".GGGGGGGGG..", "..GGGGGGGG..",
            "..GGGGGGG...", "...G...G....", "...GG..GG...", "............",
        ),
        // 0.58.0: big buildings (drawn over 2×2 tiles)
        BuildingType.BIG_WINDMILL to listOf(
            "V.........V.", ".V.......V..", "..V.....V...", "...V.R.V....",
            "....RRR.....", "...V.R.V....", "..VWWWWWV...", ".V.WWkWW.V..",
            "V..WWWWW..V.", "...WkkkW....", "...WkkkW....", "..dddddddd..",
        ),
        BuildingType.GIANT_TREE to listOf(
            "...GGGGGG...", ".GGgGGGGgGG.", "GGGGGgGGGGGG", "GgGGGGGGGgGG",
            "GGGGgGGGGGGG", ".GGGGGGgGGG.", "...GTTTTG...", "....TTTT....",
            "....TTTT....", "...TTTTTT...", "..TT.TT.TT..", ".tt..tt..tt.",
        ),
        BuildingType.CAROUSEL to listOf(
            ".....A......", "....RRR.....", "..RRVRVRR...", ".RVRVRVRVR..",
            "RRRRRRRRRRR.", ".A..A..A..A.", ".A..A..A..A.", "hW.bW.YW.MW.",
            ".A..A..A..A.", "VVVVVVVVVVV.", "RRRRRRRRRRR.", "............",
        ),
        BuildingType.FERRIS_WHEEL to listOf(
            "....SSSS....", "..SR.SS.BS..", ".S..S..S..S.", "SY..S..S..GS",
            "S.SSSSSSSS.S", "S...SSSS...S", "SM..S..S..RS", ".S..S..S..S.",
            "..SB.SS.YS..", "....SKKS....", "...K....K...", "..KKKKKKKK..",
        ),
        BuildingType.GRAND_CASTLE to listOf(
            "R.R.....R.R.", "SSS..B..SSS.", "SSS.BBB.SSS.", "SsS.SSS.SsS.",
            "SSSSSSSSSSS.", "SsSSsSSsSsS.", "SSSSSSSSSSS.", "SSSSkkkSSSS.",
            "SsSkkkkkSsS.", "SSSkkkkkSSS.", "SSSkkkkkSSS.", "llllllllllll",
        ),
        BuildingType.BIG_TEMPLE to listOf(
            ".....AA.....", "....AAAA....", "..AAAAAAAA..", ".AAAAAAAAAA.",
            "VVVVVVVVVVVV", ".V.V.V.V.V..", ".V.V.V.V.V..", ".V.V.V.V.V..",
            ".V.V.V.V.V..", "VVVVVVVVVVVV", "llllllllllll", "SSSSSSSSSSSS",
        ),
        BuildingType.LEMONADE_STAND to listOf(
            "YVYVYVYVYVYV", "YVYVYVYVYVYV", ".VYVYVYVYVY.", ".w........w.", ".w.YY..cc.w.", ".w.Yy..Cc.w.",
            "WWWWWWWWWWWW", "WyyyyyyyyyyW", "WyYYyyccyyyW", "WyyyyyyyyyyW", "WWWWWWWWWWWW", "............",
        ),
        BuildingType.NOODLE_STALL to listOf(
            "..R......R..", "..r......r..", "nnnnnnnnnnnn", "nVnVnVnVnVnn", ".D........D.", ".D.VVVV...D.",
            ".D.ESSE.R.D.", "DDDDDDDDDDDD", "DwwwwwwwwwwD", "DwwwwwwwwwwD", "DDDDDDDDDDDD", "............",
        ),
        BuildingType.TAKOYAKI_STALL to listOf(
            "OVOVOVOVOVOV", "OVOVOVOVOVOV", ".VOVOVOVOVO.", ".K........K.", ".K.eeeeee.K.", ".K.kekeke.K.",
            "KKKKKKKKKKKK", "KSSSSSSSSSSK", "KSkkkkkkkkSK", "KSSSSSSSSSSK", "KKKKKKKKKKKK", "............",
        ),
        BuildingType.BOBA_STALL to listOf(
            "MmMmMmMmMmMm", "MmMmMmMmMmMm", ".mMmMmMmMmM.", ".W........W.", ".W.uu.uu..W.", ".W.uk.uk..W.",
            "WWWWWWWWWWWW", "WmmmmmmmmmmW", "WmMMmmMMmmmW", "WmmmmmmmmmmW", "WWWWWWWWWWWW", "............",
        ),
        BuildingType.FLOWER_STALL to listOf(
            "GVGVGVGVGVGV", "GVGVGVGVGVGV", ".VGVGVGVGVG.", ".T........T.", ".ThR.Yh.MRT.", ".TgGgGgGgGT.",
            "TTTTTTTTTTTT", "TZZZZZZZZZZT", "ThZRZYZhZMZT", "TZZZZZZZZZZT", "TTTTTTTTTTTT", "............",
        ),
        BuildingType.BBQ_STALL to listOf(
            "...S..S.....", "..S..S..S...", "KKKKKKKKKKKK", "KkKkKkKkKkKK", ".K........K.", ".K.FfFfFf.K.",
            ".K.XXXXXX.K.", "KKKKKKKKKKKK", "KssssssssssK", "KsFFFFFFFFsK", "KKKKKKKKKKKK", "............",
        ),
        BuildingType.TEA_HOUSE_STALL to listOf(
            "....JJJJ....", "..JJJJJJJJ..", "JJJJJJJJJJJJ", ".D........D.", ".D.qq..qq.D.", ".D.qV..qV.D.",
            "DDDDDDDDDDDD", "DuuuuuuuuuuD", "DuJJuuJJuuuD", "DuuuuuuuuuuD", "DDDDDDDDDDDD", "............",
        ),
        BuildingType.SPICE_BAZAAR to listOf(
            "UAUAUAUAUAUA", "UAUAUAUAUAUA", ".AUAUAUAUAU.", ".w........w.", ".wF.U.R.A.w.", ".wFFUURRAAw.",
            "WWWWWWWWWWWW", "WeeeeeeeeeeW", "WeFFeUUeRReW", "WeeeeeeeeeeW", "WWWWWWWWWWWW", "............",
        ),
        BuildingType.CANDY_FLOSS_CART to listOf(
            "....LLL.....", "...LhLLL....", "..LLLhLL....", "...LLLL.....", "....ll......", "LLLLLLLLLLL.",
            "LVhVhVhVhVL.", "LhhhhhhhhhL.", "LVVVVVVVVVL.", "LLLLLLLLLLL.", ".kk.....kk..", ".kk.....kk..",
        ),
        BuildingType.PASTRY_STALL to listOf(
            "hVhVhVhVhVhV", "hVhVhVhVhVhV", ".VhVhVhVhVh.", ".T........T.", ".T.yR.oL..T.", ".T.yy.oo..T.",
            "TTTTTTTTTTTT", "ToooooooooTT", "ToRRohhoyyTT", "ToooooooooTT", "TTTTTTTTTTTT", "............",
        ),
        BuildingType.STARGAZE_CAFE to listOf(
            "NNNNNNNNNNNN", "NYNNNYNNNYNN", "NNNYNNNYNNNN", ".K........K.", ".K.dd..VV.K.", ".K.dD..Vk.K.",
            "KKKKKKKKKKKK", "KNNNNNNNNNNK", "KNYNNNNYNNNK", "KNNNNNNNNNNK", "KKKKKKKKKKKK", "............",
        ),
        BuildingType.GOLDEN_FEAST_STALL to listOf(
            "AHAHAHAHAHAH", "AHAHAHAHAHAH", ".HAHAHAHAHA.", ".A........A.", ".A.RR.HH.EA.", ".A.Rn.He.EA.",
            "AAAAAAAAAAAA", "AnnnnnnnnnnA", "AnHHnRRnHHnA", "AnnnnnnnnnnA", "AAAAAAAAAAAA", "............",
        ),
        // 友誼等級 (0.80.10): two hearts over a bench, and a blossom tree with heart fruit.
        BuildingType.FRIEND_BENCH to listOf(
            ".R.R...h.h..", "RRRRR.hhhhh.", ".RRR...hhh..", "..R.....h...",
            "............", "WWWWWWWWWWWW", "WwwwwwwwwwwW", "WWWWWWWWWWWW",
            "TTTTTTTTTTTT", "TtTTTTTTTTtT", ".t........t.", ".t........t.",
        ),
        BuildingType.FRIEND_TREE to listOf(
            "...hhhhhh...", ".hhLhhhhLhh.", "hhRhhLhhRhhh", "hLhhhRhhhhLh",
            "hhhRhhhhRhhh", ".hhhhLhhhhh.", "...hhTThh...", ".....TT.....",
            ".....TT.....", "....TTTT....", "...tT..Tt...", "..GgGgGgGg..",
        ),
        BuildingType.PASS_NY_LANTERNS to listOf(
            "T..........T", "TKKKKKKKKKKT", "T..K....K..T", "T.YYY..YYY.T",
            "T.RrR..RrR.T", "T.RRR..RRR.T", "T.RrR..RrR.T", "T.YYY..YYY.T",
            "T..Y....Y..T", "T..A....A..T", "T..........T", "tt........tt",
        ),
        BuildingType.PASS_NY_LION to listOf(
            "............", "...YY..YY...", "..YRRRRRRY..", ".YRRRRRRRRY.",
            ".RRVkRRkVRR.", ".RRRRRRRRRR.", "YRRRYYYYRRRY", ".RRVVVVVVRR.",
            "..RRRRRRRR..", "..VV.RR.VV..", "..TT....TT..", "..kk....kk..",
        ),
        BuildingType.PASS_NY_GATE to listOf(
            "..nnnnnnnn..", "nnnnnnnnnnnn", ".YYYYYYYYYY.", "..RRRRRRRR..",
            "..R.YYYY.R..", "..R.YkkY.R..", "..R.YYYY.R..", "..R......R..",
            "..R......R..", "..R......R..", ".SRS....SRS.", "SSSSSSSSSSSS",
        ),
        BuildingType.PASS_VAL_ROSES to listOf(
            "............", "..R....R....", ".RrR..RrR.R.", "..R.GG.R.RrR",
            ".GGRGGGGG.R.", "GGRrRGGRGGG.", "GGGRGGRrRGG.", ".GGGGGGRGGG.",
            "..GGgGGGgG..", "....TTTT....", "...DDDDDD...", "..dddddddd..",
        ),
        BuildingType.PASS_VAL_SWING to listOf(
            "WWWWWWWWWWWW", "W.k......k.W", "W.k......k.W", "W.k......k.W",
            "W.k......k.W", "W..RR..RR..W", "W.RrRRRRRR.W", "W..RRRRRR..W",
            "W...RRRR...W", "W....RR....W", "W..........W", "ww........ww",
        ),
        BuildingType.PASS_VAL_ARCH to listOf(
            "..hh....hh..", ".hLLh..hLLh.", "hLLLLhhLLLLh", "hLLLLLLLLLLh",
            ".hLL....LLh.", ".hL......Lh.", ".GR......RG.", ".Gh......hG.",
            ".GG......GG.", ".GR......RG.", ".GG......GG.", "DDDD....DDDD",
        ),
        BuildingType.PASS_SPRING_KITE to listOf(
            ".....R......", "....RRY.....", "...RRRYY....", "..RRRRYYY...",
            "...BBBCC....", "....BBC.....", ".....K......", "......K.h...",
            ".......K....", "........K.h.", ".........K..", "........ttt.",
        ),
        BuildingType.PASS_SPRING_BUNNY to listOf(
            "...VV.VV....", "...VL.VL....", "...VL.VL....", "..VVVVVVV...",
            ".VVkVVVkVV..", ".VVVVhVVVV..", "..VVVVVVV...", ".VVVVVVVVVV.",
            ".VVVVVVVVVV.", "..VVlVVlVV..", "Y.h......h.Y", "zzzzzzzzzzzz",
        ),
        BuildingType.PASS_SPRING_BLOSSOM to listOf(
            "..LLLL.LLL..", ".LLhLLLLhLL.", "LLLLLhLLLLLL", "LhLLLLLLLhLL",
            "LLLLhLLtLLLL", ".LLLtLLLLhL.", "...LLtTLL...", ".h...TT...h.",
            ".....TT.....", "..h..TT.....", "....TTTT.h..", "..GgGgGgGg..",
        ),
        BuildingType.PASS_GRAD_CAP to listOf(
            "............", ".....kk.....", "...kkkkkk...", ".kkkkkkkkkk.",
            "...kkkkkk.Y.", "....kkkk..Y.", "....kkkk..A.", "...SSSSSS...",
            "....SllS....", "....SSSS....", "...SSSSSS...", "..ssssssss..",
        ),
        BuildingType.PASS_GRAD_PODIUM to listOf(
            "..NNNNNNNN..", "..NYYYYYYN..", "..NNNNNNNN..", "......K.....",
            "......K.....", "..WWWWWWWW..", "..WwwwwwwW..", "...WWYYWW...",
            "...WWWWWW...", "...WWWWWW...", ".NNNNNNNNNN.", "NNNNNNNNNNNN",
        ),
        BuildingType.PASS_GRAD_FLAME_TREE to listOf(
            "...FRFFRF...", ".FRFGFFRFGF.", "FGFFRFGFFRFF", "GFRGFFFGRFGF",
            "FFGFRGFFGFFR", ".GFFtFFGtFG.", "...GFtTFG...", ".....TT.....",
            ".....TT.....", "....TTT.....", "...tT..Tt...", "..GgGgGgGg..",
        ),
        BuildingType.PASS_KID_BALLOONS to listOf(
            "..R...B.....", ".RRR.BBB.Y..", ".RrR.BbB.YYY", ".RRR.BBB.YyY",
            "..R...B..YYY", "...K..K...Y.", "....K.K..K..", ".....KK.K...",
            "......KK....", "......K.....", ".....WWW....", "....wwwww...",
        ),
        BuildingType.PASS_KID_SLIDE to listOf(
            "............", ".RR.........", ".RRK........", ".RRKY.......",
            ".K.KYY......", ".K.K.YY.....", ".KKK..YY....", ".K.K...YY...",
            ".K.K....YY..", ".K.K.....YY.", ".K.K......YY", "SSSSSSSSSSSS",
        ),
        BuildingType.PASS_KID_TEACUPS to listOf(
            "....RVRV....", "..RVRVRVRV..", "YYYYYYYYYYYY", ".K........K.",
            ".K.hh..BB.K.", ".KhLLhBbbBK.", ".Khhhh.BBBK.", ".K.hh...B.K.",
            ".K...YY...K.", ".K..YyyY..K.", "MMMMMMMMMMMM", "mmmmmmmmmmmm",
        ),
        BuildingType.PASS_MOM_CARNATION to listOf(
            "............", "..R....R....", ".RrR..RrR...", "..RR.R.RR...",
            "...gRrR.g...", "....gRg.....", "...Gg.gG....", "....GGG.....",
            "...XXXXXX...", "...XXXXXX...", "....nXXn....", "....nnnn....",
        ),
        BuildingType.PASS_MOM_TEA to listOf(
            "............", "....VV......", "...VhhV..y..", "...VVVV.yAy.",
            "..V.VV..yyy.", "...VVVV.....", "LLLLLLLLLLLL", "hLhLhLhLhLhL",
            "..W......W..", "..W......W..", "..W......W..", ".ww......ww.",
        ),
        BuildingType.PASS_MOM_GIFT to listOf(
            "...hh..hh...", "..h..hh..h..", "...hhhhhh...", "MMMMMhhMMMMM",
            "MmmmMhhMmmmM", "MMMMMhhMMMMM", "hhhhhhhhhhhh", "MmmmMhhMmmmM",
            "MmmmMhhMmmmM", "MmmmMhhMmmmM", "MMMMMhhMMMMM", "xxxxxxxxxxxx",
        ),
        BuildingType.PASS_SUM_WATERMELON to listOf(
            "............", "............", "............", "RRRRRRRRRRRR",
            "RRkRRRRkRRRR", ".RRRRkRRRRR.", "..RRRRRRkR..", "...VVVVVV...",
            "....GGGG....", ".....zz.....", "............", "............",
        ),
        BuildingType.PASS_SUM_SHAVED_ICE to listOf(
            ".RVRVRVRVRV.", "RVRVRVRVRVRV", ".W........W.", ".W..iii...W.",
            ".W.ihLhi..W.", ".W..ihi...W.", ".W..bbb...W.", "WWWWWWWWWWWW",
            "WwbbwwwwhhwW", "WwwwwwwwwwwW", "WWWWWWWWWWWW", ".k........k.",
        ),
        BuildingType.PASS_SUM_CASTLE to listOf(
            "..R......R..", "..RR.....RR.", "..E...R..E..", ".EEE..RR.EEE",
            ".EkE..E..EkE", ".EEE.EEE.EEE", ".EEEEEkEEEEE", ".EeEEEEEEEeE",
            "EEEEEkkEEEEE", "EEeEEkkEEeEE", "EEEEEEEEEEEE", "bBbBbBbBbBbB",
        ),
        BuildingType.PASS_QX_MAGPIE to listOf(
            "............", "............", "....kk......", "...kkkk.....",
            "..AkVkk.....", "..kkkkkk....", "...kVVVkkk..", "...VVVVkkkkk",
            "....VVkk..kk", ".....AA.....", "....WWWWW...", "...wwwwwww..",
        ),
        BuildingType.PASS_QX_STAR_LANTERN to listOf(
            ".....KK.....", ".....AA.....", ".....YY.....", "....YyyY....",
            "YYYYYyyYYYYY", ".YYyyyyyyYY.", "..YYyyyyYY..", "..YYyYYyYY..",
            ".YYY....YYY.", ".YY......YY.", ".....TT.....", "....tttt....",
        ),
        BuildingType.PASS_QX_BRIDGE to listOf(
            "..Y.....Y...", "Y.....Y....Y", "...kRRRRk...", "..RRrrrrRR..",
            ".RrR....RrR.", "RR........RR", "R.R......R.R", "R..........R",
            "BbBBbBBbBBbB", "bBBbBBbBBbBB", "BBbBBbBBbBBb", "bBBbBBbBBbBB",
        ),
        BuildingType.PASS_MOON_POMELO to listOf(
            "............", "......g.....", ".....Gg.....", "....ZZZZ....",
            "...ZZZZZZ...", "..ZZzZZZZZ..", "..ZZZZZZzZ..", "..ZZZZZZZZ..",
            "...ZZZZZZ...", "....ZZZZ....", "...DDDDDD...", "..dddddddd..",
        ),
        BuildingType.PASS_MOON_BBQ to listOf(
            "....S..S....", ".....S..S...", "....S..S....", "............",
            ".kkkkkkkkkk.", ".kTRtTRtTRk.", ".kkkkkkkkkk.", "..sFfFfFfs..",
            "..ssssssss..", "...s....s...", "..s......s..", ".s........s.",
        ),
        BuildingType.PASS_MOON_PAVILION to listOf(
            ".yyy...RR...", "yyyyy.RRRR..", "yyyyyRRRRRR.", ".yyyRRRRRRRR",
            ".....V....V.", ".....V....V.", ".....V.SS.V.", ".....V.SS.V.",
            ".....V....V.", "...WWWWWWWWW", "...wwwwwwwww", "............",
        ),
        BuildingType.PASS_HW_GHOST to listOf(
            "............", "....VVVV....", "...VVVVVV...", "..VVkVVkVV..",
            "..VVkVVkVV..", "..VVVVVVVV..", "..VVVkkVVV..", "..VVVVVVVV..",
            "..VVVVVVVV..", "..VV.VV.VV..", "..V..V..V...", "............",
        ),
        BuildingType.PASS_HW_CAULDRON to listOf(
            "...Z..Z.....", "....ZZ..Z...", "..Z.ZZZZ....", "..ZZZzZZZ...",
            ".kkkkkkkkkk.", ".kKKKKKKKKk.", "kKKKKKKKKKKk", "kKKKKKKKKKKk",
            ".kKKKKKKKKk.", "..kkkkkkkk..", "..F.FUF.F...", ".UFUFFFUFU..",
        ),
        BuildingType.PASS_HW_JACK to listOf(
            ".....GG.....", ".....G......", "..UUUUUUUU..", ".UUaUUUUaUU.",
            "UUkkUUUUkkUU", "UUkkUaUUkkUU", "UUUUUkkUUUUU", "UaUUUUUUUUaU",
            "UUkYkYkYkYUU", "UUUkkkkkkUUU", ".UUUaUUaUUU.", "..UUUUUUUU..",
        ),
        BuildingType.PASS_AUT_LEAVES to listOf(
            "............", "............", "............", ".....F......",
            "...a..F.....", ".....R..U...", "..UFRUFaF...", ".FRUaFRUFR..",
            "FUaRFUFRaUF.", "UFRUFaRUFRUF", "............", "............",
        ),
        BuildingType.PASS_AUT_PERSIMMON to listOf(
            "WWWWWWWWWWWW", "W..........W", "W.UU.UU.UU.W", "W.Ua.Ua.Ua.W",
            "W..........W", "W.UU.UU.UU.W", "W.Ua.Ua.Ua.W", "W..........W",
            "W.UU.UU.UU.W", "W.Ua.Ua.Ua.W", "W..........W", "ww........ww",
        ),
        BuildingType.PASS_AUT_PERSIMMON_TREE to listOf(
            "...GzG.GG...", ".GGUGGzGUGG.", "GzGGGUGGGzGG", "GGUGzGGGUGGU",
            "GGGGGGUGGGGG", ".GUGGtGGzUG.", "...GGtTGG...", ".....TT.....",
            ".....TT..U..", "....TTT.....", ".U.tT..Tt...", "..GgGgGgGg..",
        ),
        BuildingType.PASS_DEC_TANGYUAN to listOf(
            "............", "............", "...V...V....", "....V.V.....",
            "............", "..VVhVVhVV..", ".BVLVVVLVVB.", ".BBBBBBBBBB.",
            "..BbBBbBBb..", "...BBBBBB...", "....bbbb....", "............",
        ),
        BuildingType.PASS_DEC_WISH_TREE to listOf(
            "....GGGG....", "..GGRGGBGG..", ".GGGKGGKGGG.", "GGBGGGGGGYGG",
            "GGKGGRGGGKGG", ".GGGGKGGGGG.", "..GYGGGGRG..", "...GKGGKG...",
            ".....TT.....", ".....TT.....", "....TTTT....", "..GgGgGgGg..",
        ),
        BuildingType.PASS_DEC_COUNTDOWN to listOf(
            "R...Y..B...M", "............", ".kkkkkkkkkk.", ".kYkYkkYkYk.",
            ".kYkYkkYkYk.", ".kkkkkkkkkk.", ".K........K.", ".K........K.",
            "NNNNNNNNNNNN", "NYNYNYNYNYNN", "NNNNNNNNNNNN", "............",
        ),
        BuildingType.STARTER_BOAT to listOf(
            ".....R......", ".....KV.....", ".....KVV....", ".....KVVV...",
            ".....KVVVV..", ".....KVVVVV.", ".....K......", "TTTTTTTTTTTT",
            ".TWWWWWWWWT.", "..TTTTTTTT..", "BBbBBBBbBBBB", "bBBBBbBBBBbB",
        ),
        BuildingType.GLORY_MONUMENT to listOf(
            ".....YY.....", "...YYyyYY...", "....YYYY....", "....Y..Y....",
            ".....SS.....", "....SlSs....", "....SYSs....", "....SlSs....",
            "...SSYSSs...", "..SYYYYYYs..", ".ssssssssss.", "GgGgGgGgGgGg",
        ),
        BuildingType.GLORY_MONUMENT_BRONZE to listOf(
            ".....YY.....", "...YYyyYY...", "....YYYY....", "....Y..Y....",
            ".....ee.....", "....eEeX....", "....eYeX....", "....eEeX....",
            "...eeYeeX...", "..eYYYYYYX..", ".XXXXXXXXXX.", "GgGgGgGgGgGg",
        ),
        BuildingType.GLORY_MONUMENT_SILVER to listOf(
            ".....YY.....", "...YYyyYY...", "....YYYY....", "....Y..Y....",
            ".....ll.....", "....lilS....", "....lblS....", "....lilS....",
            "...llbllS...", "..lbbbbbbS..", ".SSSSSSSSSS.", "GgGgGgGgGgGg",
        ),
        BuildingType.GLORY_MONUMENT_GOLD to listOf(
            ".....YY.....", "...YYyyYY...", "....YYYY....", "....Y..Y....",
            ".....YY.....", "....YyYa....", "....YAYa....", "....YyYa....",
            "...YYAYYa...", "..YAAAAAAa..", ".aaaaaaaaaa.", "GgGgGgGgGgGg",
        ),
        BuildingType.GLORY_MONUMENT_DIAMOND to listOf(
            ".....CC.....", "...CCccCC...", "....CCCC....", "....C..C....",
            ".....CC.....", "....CcCB....", "....CiCB....", "....CcCB....",
            "...CCiCCB...", "..CiiiiiiB..", ".BBBBBBBBBB.", "GgGgGgGgGgGg",
        ),
        BuildingType.RAID_PIRATE to listOf(
            ".....TT.....", "..T..tt..T..", "...TTTTTT...", "..TtT..TtT..",
            ".TTt.YY.tTT.", "..T.YttY.T..", "..T.YttY.T..", ".TTt.YY.tTT.",
            "..TtT..TtT..", "...TTTTTT...", "..T..tt..T..", ".....TT.....",
        ),
        BuildingType.RAID_KRAKEN to listOf(
            "....MMMM....", "...MMMMMM...", "..MVkMMVkM..", "..MMMMMMMM..",
            "...MmMMmM...", ".M.MmMMmM.M.", "M..M.MM.M..M", "MM.M.MM.M.MM",
            ".MMm.MM.mMM.", "..SSSSSSSS..", ".SsSSSSSSsS.", "SSSSSSSSSSSS",
        ),
        BuildingType.RAID_GOLEM to listOf(
            "...SSSSSS...", "..SSCSSCSS..", "..SSSSSSSS..", "...SsssSS...",
            ".SSSSSSSSSS.", "SSzSSSSSSzSS", "SS.SSZSSS.SS", "Ss.SSSSSS.sS",
            "...SSS.SSS..", "...SS...SS..", "..sSS...SSs.", "GgGgGgGgGgGg",
        ),
        BuildingType.RAID_DRAGON to listOf(
            ".....aa.....", "....aAAa....", "...aAAFAa...", "...AFAAAA...",
            "..aAAAFAAa..", "..AAFAAAFA..", "..aAAAAAAa..", "...aAFAAa...",
            "..F.aaaa.F..", ".TtTtTtTtTt.", "TtfTtTftTtTt", ".TtTtTtTtTt.",
        ),
        // 副本 (generated by tools/raids/gen_raids.py)
        BuildingType.RAID_CRAB to listOf(
            "............", ".R........R.", "RR........RR", ".R.k....k.R.",
            "..R.R..R.R..", "...RRRRRR...", "..RYRRRRYR..", "..RRRRRRRR..",
            ".n.n.nn.n.n.", "n..n....n..n", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MONKEY to listOf(
            "..T......T..", "..TT....TT..", "..TTTTTTTTT.", ".TTkTTTTkTTT",
            ".TTTTEETTTT.", "..TTttttTT..", "...TTTTTT...", "..TTTTTTTT..",
            "..TT.TT.TT..", "..tt.tt.tt..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SLIME to listOf(
            "............", ".....VV.....", "....gggg....", "...gggggg...",
            "..ggkggkgg..", "..gggggggg..", ".ggggzzgggg.", ".gggggggggg.",
            "ggzggggggzgg", "zzzzzzzzzzzz", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GULL to listOf(
            "l..........l", "ll...YY...ll", "lll.lYYl.lll", ".llllkklllll",
            "..llllllll..", "...llllll...", "....lSSl....", "....SSSS....",
            ".....SS.....", "....Y..Y....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_URCHIN to listOf(
            ".....M......", "....xMx.....", "...xxMxx....", "..xxxMxxx...",
            ".xxxkxkxx...", ".xxxxMxxxx..", "..xxxMxxxx..", "...xxMxxx...",
            "....NNNN....", ".....NN.....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_OCTOPUS to listOf(
            "....rrrr....", "...rrrrrr...", "..rrkrrkrr..", "..rrrrrrrr..",
            "...rVrrVr...", ".r.rrrrrr.r.", "r..r.rr.r..r", "rr.r.rr.r.rr",
            ".RR.R..R.RR.", "..R......R..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_BOAR to listOf(
            "..D......D..", "..DD....DD..", "..DDDDDDDDD.", ".DDkDDDDkDDD",
            ".DDDDVVDDDD.", "..DDddddDD..", "...DDDDDD...", "..DDDDDDDD..",
            "..DD.DD.DD..", "..dd.dd.dd..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SERPENT to listOf(
            "......zzzz..", ".....zzkzzzz", "......zzzzY.", "......zz....",
            "...zzzz.....", "..zz..zz....", "..z....zz...", "...zz..zzz..",
            ".....JJJJJ..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_TREANT to listOf(
            "...TTTTTT...", "..TTFTTFTT..", ".TTTTTTTTTT.", ".TTFTTTTFTT.",
            "..TTTTTTTT..", "....kttk....", ".....tt.....", "....tttt....",
            "...tt..tt...", "..t......t..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GHOST_CAPTAIN to listOf(
            "....iiii....", "...iiiiii...", "..iikiikii..", "..iiiiiiii..",
            "..iiicciii..", "..iiiiiiii..", ".iiiiiiiiii.", ".iiCiiiiCii.",
            ".i.ii..ii.i.", ".c..c..c..c.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SNOW_WOLF to listOf(
            "..l......l..", "..ll....ll..", "..lllllllll.", ".llkllllklll",
            ".llllBBllll.", "..llvvvvll..", "...llllll...", "..llllllll..",
            "..ll.ll.ll..", "..vv.vv.vv..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_THUNDERBIRD to listOf(
            "N..........N", "NN...YY...NN", "NNN.NYYN.NNN", ".NNNNkkNNNNN",
            "..NNNNNNNN..", "...NNNNNN...", "....NBBN....", "....BBBB....",
            ".....BB.....", "....Y..Y....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MAGMA_SLIME to listOf(
            "............", ".....YY.....", "....FFFF....", "...FFFFFF...",
            "..FFkFFkFF..", "..FFFFFFFF..", ".FFFFUUFFFF.", ".FFFFFFFFFF.",
            "FFUFFFFFFUFF", "UUUUUUUUUUUU", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SKELETON to listOf(
            "....VVVV....", "...VVVVVV...", "..VVkVVkVV..", "..VVVVVVVV..",
            "..VVVllVVV..", "..VVVVVVVV..", ".VVVVVVVVVV.", ".VVRVVVVRVV.",
            ".V.VV..VV.V.", ".l..l..l..l.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_CRYSTAL_GOLEM to listOf(
            ".....b......", "....CbC.....", "...CCbCC....", "..CCCbCCC...",
            ".CCCBCBCC...", ".CCCCbCCCC..", "..CCCbCCCC..", "...CCbCCC...",
            "....cccc....", ".....cc.....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_IRON_CRAB to listOf(
            "............", ".v........v.", "vv........vv", ".v.k....k.v.",
            "..v.v..v.v..", "...vvvvvv...", "..vCvvvvCv..", "..vvvvvvvv..",
            ".s.s.ss.s.s.", "s..s....s..s", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SCORPION to listOf(
            "............", ".E........E.", "EE........EE", ".E.k....k.E.",
            "..E.E..E.E..", "...EEEEEE...", "..EREEEERE..", "..EEEEEEEE..",
            ".e.e.ee.e.e.", "e..e....e..e", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_JUNGLE_APE to listOf(
            "..d......d..", "..dd....dd..", "..ddddddddd.", ".ddkddddkddd",
            ".ddddggdddd.", "..ddDDDDdd..", "...dddddd...", "..dddddddd..",
            "..dd.dd.dd..", "..DD.DD.DD..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_BAT_KING to listOf(
            "K..........K", "KK...RR...KK", "KKK.KRRK.KKK", ".KKKKYYKKKKK",
            "..KKKKKKKK..", "...KKKKKK...", "....KkkK....", "....kkkk....",
            ".....kk.....", "....R..R....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SEA_DRAGON to listOf(
            "......BBBB..", ".....BBkBBBB", "......BBBBY.", "......BB....",
            "...BBBB.....", "..BB..BB....", "..B....BB...", "...BB..BBB..",
            ".....NNNNN..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_FROST_GIANT to listOf(
            "...bbbbbb...", "..bbkbbkbb..", "..bbbbbbbb..", "...bBBBBb...",
            ".bbbbbbbbbb.", "bbibbbbbbibb", "bb.bbbbbb.bb", "BB.bbiibb.BB",
            "...bb..bb...", "..BBB..BBB..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_THUNDER_TURTLE to listOf(
            "...zzzzzz...", "..zzkzzkzz..", "..zzzzzzzz..", "...zJJJJz...",
            ".zzzzzzzzzz.", "zzYzzzzzzYzz", "zz.zzzzzz.zz", "JJ.zzYYzz.JJ",
            "...zz..zz...", "..JJJ..JJJ..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GHOST_FOX to listOf(
            "..O......O..", "..OO....OO..", "..OOOOOOOOO.", ".OOkOOOOkOOO",
            ".OOOOCCOOOO.", "..OOUUUUOO..", "...OOOOOO...", "..OOOOOOOO..",
            "..OO.OO.OO..", "..UU.UU.UU..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_ELDER_TREE to listOf(
            "...tttttt...", "..ttGttGtt..", ".tttttttttt.", ".ttGttttGtt.",
            "..tttttttt..", "....kTTk....", ".....TT.....", "....TTTT....",
            "...TT..TT...", "..T......T..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_LEVIATHAN to listOf(
            "......NNNN..", ".....NNkNNNN", "......NNNNC.", "......NN....",
            "...NNNN.....", "..NN..NN....", "..N....NN...", "...NN..NNN..",
            ".....xxxxx..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_PHOENIX to listOf(
            "F..........F", "FF...YY...FF", "FFF.FYYF.FFF", ".FFFFkkFFFFF",
            "..FFFFFFFF..", "...FFFFFF...", "....FRRF....", "....RRRR....",
            ".....RR.....", "....Y..Y....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STORM_TITAN to listOf(
            "...NNNNNN...", "..NNkNNkNN..", "..NNNNNNNN..", "...NBBBBN...",
            ".NNNNNNNNNN.", "NNYNNNNNNYNN", "NN.NNNNNN.NN", "BB.NNYYNN.BB",
            "...NN..NN...", "..BBB..BBB..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SHADOW_DRAGON to listOf(
            "M.........M.", "MM.xxxx..MM.", ".MxxrxxxxM..", "..xxxxxxx...",
            ".KKxxxxxx...", "...xxxxxxx..", "..xMxxxxxxx.", ".xxxxxxx.xxx",
            "..xx..xx..x.", "..KK..KK....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_NINE_TAIL_FOX to listOf(
            "..V......V..", "..VV....VV..", "..VVVVVVVVV.", ".VVAVVVVAVVV",
            ".VVVVhhVVVV.", "..VVllllVV..", "...VVVVVV...", "..VVVVVVVV..",
            "..VV.VV.VV..", "..ll.ll.ll..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SNOW_QUEEN to listOf(
            "....iiii....", "...iiiiii...", "..iiNiiNii..", "..iiiiiiii..",
            "..iiibbiii..", "..iiiiiiii..", ".iiiiiiiiii.", ".iiCiiiiCii.",
            ".i.ii..ii.i.", ".b..b..b..b.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SKY_WHALE to listOf(
            "....bbbb....", "...bbbbbb...", "..bbkbbkbb..", "..bbbbbbbb..",
            "...bVbbVb...", ".b.bbbbbb.b.", "b..b.bb.b..b", "bb.b.bb.b.bb",
            ".BB.B..B.BB.", "..B......B..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SAND_WYRM to listOf(
            "......EEEE..", ".....EEkEEEE", "......EEEED.", "......EE....",
            "...EEEE.....", "..EE..EE....", "..E....EE...", "...EE..EEE..",
            ".....eeeee..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STAR_CRYSTAL to listOf(
            ".....A......", "....NAN.....", "...NNANN....", "..NNNANNN...",
            ".NNNkNkNN...", ".NNNNANNNN..", "..NNNANNNN..", "...NNANNN...",
            "....cccc....", ".....cc.....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MOON_JELLY to listOf(
            "....mmmm....", "...mmmmmm...", "..mmkmmkmm..", "..mmmmmmmm..",
            "...mimmim...", ".m.mmmmmm.m.", "m..m.mm.m..m", "mm.m.mm.m.mm",
            ".PP.P..P.PP.", "..P......P..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STAR_SLIME to listOf(
            "............", ".....AA.....", "....yyyy....", "...yyyyyy...",
            "..yykyykyy..", "..yyyyyyyy..", ".yyyyYYyyyy.", ".yyyyyyyyyy.",
            "yyYyyyyyyYyy", "YYYYYYYYYYYY", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GOLDEN_CRAB to listOf(
            "............", ".A........A.", "AA........AA", ".A.k....k.A.",
            "..A.A..A.A..", "...AAAAAA...", "..AHAAAAHA..", "..AAAAAAAA..",
            ".a.a.aa.a.a.", "a..a....a..a", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SAKURA_SPIRIT to listOf(
            "...hhhhhh...", "..hhThhThh..", ".hhhhhhhhhh.", ".hhThhhhThh.",
            "..hhhhhhhh..", "....kLLk....", ".....LL.....", "....LLLL....",
            "...LL..LL...", "..L......L..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_AURORA_FOX to listOf(
            "..V......V..", "..VV....VV..", "..VVVVVVVVV.", ".VVkVVVVkVVV",
            ".VVVVQQVVVV.", "..VVllllVV..", "...VVVVVV...", "..VVVVVVVV..",
            "..VV.VV.VV..", "..ll.ll.ll..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_TREASURE_GOLEM to listOf(
            "...AAAAAA...", "..AARAARAA..", "..AAAAAAAA..", "...AaaaaA...",
            ".AAAAAAAAAA.", "AAHAAAAAAHAA", "AA.AAAAAA.AA", "aa.AAHHAA.aa",
            "...AA..AA...", "..aaa..aaa..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_CORAL_DRAGON to listOf(
            "Q.........Q.", "QQ.oooo..QQ.", ".QookooooQ..", "..ooooooo...",
            ".OOoooooo...", "...ooooooo..", "..oQooooooo.", ".ooooooo.ooo",
            "..oo..oo..o.", "..OO..OO....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MIDNIGHT_GHOST to listOf(
            "....xxxx....", "...xxxxxx...", "..xxYxxYxx..", "..xxxxxxxx..",
            "..xxxMMxxx..", "..xxxxxxxx..", ".xxxxxxxxxx.", ".xxmxxxxmxx.",
            ".x.xx..xx.x.", ".M..M..M..M.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_AMETHYST_GOLEM to listOf(
            ".....m......", "....MmM.....", "...MMmMM....", "..MMMmMMM...",
            ".MMMVMVMM...", ".MMMMmMMMM..", "..MMMmMMMM..", "...MMmMMM...",
            "....xxxx....", ".....xx.....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STORM_EAGLE to listOf(
            "s..........s", "ss...YY...ss", "sss.sYYs.sss", ".sssskksssss",
            "..ssssssss..", "...ssssss...", "....sKKs....", "....KKKK....",
            ".....KK.....", "....Y..Y....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_ICE_DRAGON to listOf(
            "i.........i.", "ii.bbbb..ii.", ".ibbNbbbbi..", "..bbbbbbb...",
            ".BBbbbbbb...", "...bbbbbbb..", "..bibbbbbbb.", ".bbbbbbb.bbb",
            "..bb..bb..b.", "..BB..BB....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GOLDEN_APE to listOf(
            "..A......A..", "..AA....AA..", "..AAAAAAAAA.", ".AAkAAAAkAAA",
            ".AAAAEEAAAA.", "..AAaaaaAA..", "...AAAAAA...", "..AAAAAAAA..",
            "..AA.AA.AA..", "..aa.aa.aa..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_KING_SERPENT to listOf(
            "......jjjj..", ".....jjkjjjj", "......jjjjA.", "......jj....",
            "...jjjj.....", "..jj..jj....", "..j....jj...", "...jj..jjj..",
            ".....JJJJJ..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_LICH to listOf(
            "....llll....", "...llllll...", "..llCllCll..", "..llllllll..",
            "..lllsslll..", "..llllllll..", ".llllllllll.", ".llxllllxll.",
            ".l.ll..ll.l.", ".s..s..s..s.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MAGMA_GOLEM to listOf(
            "...XXXXXX...", "..XXYXXYXX..", "..XXXXXXXX..", "...XddddX...",
            ".XXXXXXXXXX.", "XXFXXXXXXFXX", "XX.XXXXXX.XX", "dd.XXFFXX.dd",
            "...XX..XX...", "..ddd..ddd..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STORM_DRAGON to listOf(
            "Y.........Y.", "YY.NNNN..YY.", ".YNNCNNNNY..", "..NNNNNNN...",
            ".xxNNNNNN...", "...NNNNNNN..", "..NYNNNNNNN.", ".NNNNNNN.NNN",
            "..NN..NN..N.", "..xx..xx....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_WORLD_TREE to listOf(
            "...jjjjjj...", "..jjhjjhjj..", ".jjjjjjjjjj.", ".jjhjjjjhjj.",
            "..jjjjjjjj..", "....kJJk....", ".....JJ.....", "....JJJJ....",
            "...JJ..JJ...", "..J......J..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_DIAMOND_GOLEM to listOf(
            ".....C......", "....iCi.....", "...iiCii....", "..iiiCiii...",
            ".iiiBiBii...", ".iiiiCiiii..", "..iiiCiiii..", "...iiCiii...",
            "....cccc....", ".....cc.....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_GOLDEN_DRAGON to listOf(
            "H.........H.", "HH.AAAA..HH.", ".HAARAAAAH..", "..AAAAAAA...",
            ".aaAAAAAA...", "...AAAAAAA..", "..AHAAAAAAA.", ".AAAAAAA.AAA",
            "..AA..AA..A.", "..aa..aa....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_STAR_KRAKEN to listOf(
            "....NNNN....", "...NNNNNN...", "..NNkNNkNN..", "..NNNNNNNN..",
            "...NYNNYN...", ".N.NNNNNN.N.", "N..N.NN.N..N", "NN.N.NN.N.NN",
            ".xx.x..x.xx.", "..x......x..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_NIAN to listOf(
            "..R......R..", "..RR....RR..", "..RRRRRRRRR.", ".RRkRRRRkRRR",
            ".RRRRYYRRRR.", "..RRnnnnRR..", "...RRRRRR...", "..RRRRRRRR..",
            "..RR.RR.RR..", "..nn.nn.nn..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_HEART_THIEF to listOf(
            "h..........h", "hh...YY...hh", "hhh.hYYh.hhh", ".hhhhkkhhhhh",
            "..hhhhhhhh..", "...hhhhhh...", "....hrrh....", "....rrrr....",
            ".....rr.....", "....Y..Y....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_POLLEN_QUEEN to listOf(
            "Y..........Y", "YY...AA...YY", "YYY.YAAY.YYY", ".YYYYkkYYYYY",
            "..YYYYYYYY..", "...YYYYYY...", "....YttY....", "....tttt....",
            ".....tt.....", "....A..A....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_TOY_KING to listOf(
            "...OOOOOO...", "..OOkOOkOO..", "..OOOOOOOO..", "...OBBBBO...",
            ".OOOOOOOOOO.", "OOYOOOOOOYOO", "OO.OOOOOO.OO", "BB.OOYYOO.BB",
            "...OO..OO...", "..BBB..BBB..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_CARNATION to listOf(
            "...rrrrrr...", "..rrgrrgrr..", ".rrrrrrrrrr.", ".rrgrrrrgrr.",
            "..rrrrrrrr..", "....kRRk....", ".....RR.....", "....RRRR....",
            "...RR..RR...", "..R......R..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_EXAM_GOLEM to listOf(
            "...llllll...", "..llkllkll..", "..llllllll..", "...lSSSSl...",
            ".llllllllll.", "llRllllllRll", "ll.llllll.ll", "SS.llRRll.SS",
            "...ll..ll...", "..SSS..SSS..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SHARK_KING to listOf(
            "......BBBB..", ".....BBkBBBB", "......BBBBl.", "......BB....",
            "...BBBB.....", "..BB..BB....", "..B....BB...", "...BB..BBB..",
            ".....NNNNN..", "............", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MILKY_DRAGON to listOf(
            "Q.........Q.", "QQ.NNNN..QQ.", ".QNNiNNNNQ..", "..NNNNNNN...",
            ".xxNNNNNN...", "...NNNNNNN..", "..NQNNNNNNN.", ".NNNNNNN.NNN",
            "..NN..NN..N.", "..xx..xx....", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_MOON_RABBIT to listOf(
            "..l......l..", "..ll....ll..", "..lllllllll.", ".llkllllklll",
            ".llllYYllll.", "..lliiiill..", "...llllll...", "..llllllll..",
            "..ll.ll.ll..", "..ii.ii.ii..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_PUMPKIN_KING to listOf(
            "............", ".....KK.....", "....EEEE....", "...EEEEEE...",
            "..EEYEEYEE..", "..EEEEEEEE..", ".EEEEeeEEEE.", ".EEEEEEEEEE.",
            "EEeEEEEEEeEE", "eeeeeeeeeeee", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_SCARECROW to listOf(
            "...YYYYYY...", "..YYkYYkYY..", "..YYYYYYYY..", "...YTTTTY...",
            ".YYYYYYYYYY.", "YYRYYYYYYRYY", "YY.YYYYYY.YY", "TT.YYRRYY.TT",
            "...YY..YY...", "..TTT..TTT..", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        BuildingType.RAID_BLIZZARD to listOf(
            "....llll....", "...llllll...", "..llkllkll..", "..llllllll..",
            "..lllbblll..", "..llllllll..", ".llllllllll.", ".llillllill.",
            ".l.ll..ll.l.", ".b..b..b..b.", "..SSSSSSSS..", ".SsSSSSSSsS.",
        ),
        // end 副本
    )
}
