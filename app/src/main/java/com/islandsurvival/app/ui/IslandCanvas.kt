package com.islandsurvival.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.islandsurvival.app.domain.BuildingType
import com.islandsurvival.app.domain.FenceArm
import com.islandsurvival.app.domain.FencePiece
import com.islandsurvival.app.domain.Fences
import com.islandsurvival.app.domain.EconomyRules
import com.islandsurvival.app.domain.IslandRules
import com.islandsurvival.app.domain.PlacedBuilding
import com.islandsurvival.app.domain.Tile
import kotlin.math.floor

/** 12×12 pixel sprites; '.' is transparent. */
object Sprites {
    val palette = mapOf(
        'G' to Color(0xFF2E7D32), 'g' to Color(0xFF66BB6A),
        'T' to Color(0xFF8D5A2B), 't' to Color(0xFF5D3A1A),
        'R' to Color(0xFFC0392B), 'r' to Color(0xFFE57373),
        'Y' to Color(0xFFFFD54F), 'y' to Color(0xFFFFF59D),
        'P' to Color(0xFFCE93D8), 'D' to Color(0xFF6D4C41), 'd' to Color(0xFF4E342E),
        'S' to Color(0xFF9E9E9E), 's' to Color(0xFF757575), 'l' to Color(0xFFCFD8DC),
        'W' to Color(0xFFA1887F), 'w' to Color(0xFF6D4C41), 'K' to Color(0xFF37474F),
        'B' to Color(0xFF1E88E5), 'b' to Color(0xFF90CAF9),
        'h' to Color(0xFFF48FB1), 'V' to Color(0xFFFAFAFA),
        'O' to Color(0xFFFF8A65), 'o' to Color(0xFFFFCCBC),
        'Q' to Color(0xFF80CBC4), 'q' to Color(0xFFB2DFDB),
        'E' to Color(0xFFE9C46A), 'e' to Color(0xFFC9963A),
        'F' to Color(0xFFFF7043), 'f' to Color(0xFFFFCA28),
        // v0.7: gold, crystal, royal, pumpkin, cherry, brick, hay, bamboo, jade
        // v0.8: maroon, taupe, deep purple, ice, dark jade
        'v' to Color(0xFF90A4AE),
        'n' to Color(0xFF7B1F1F), 'u' to Color(0xFFBCAAA4), 'x' to Color(0xFF4A148C), 'i' to Color(0xFFE3F2FD), 'J' to Color(0xFF00695C),
        'A' to Color(0xFFFFC107), 'a' to Color(0xFFFF8F00), 'C' to Color(0xFF26C6DA), 'c' to Color(0xFFB2EBF2),
        'M' to Color(0xFFAB47BC), 'm' to Color(0xFFE1BEE7), 'N' to Color(0xFF283593), 'U' to Color(0xFFFB8C00),
        'k' to Color(0xFF212121), 'L' to Color(0xFFF8BBD0), 'X' to Color(0xFF8D3B2B), 'H' to Color(0xFFE6C35C),
        'Z' to Color(0xFF9CCC65), 'z' to Color(0xFF689F38), 'j' to Color(0xFF26A69A),
    )

    val sprites: Map<BuildingType, List<String>> = mapOf(
        BuildingType.HUT to listOf(
            ".....RR.....", "....RRRR....", "...RrRRrR...", "..RRRRRRRR..",
            ".RrRRRRRRrR.", "RRRRRRRRRRRR", ".WWWWWWWWWW.", ".WwwWWWWwwW.",
            ".WbbWKKWbbW.", ".WbbWKKWbbW.", ".WWWWKKWWWW.", ".wwwwwwwwww.",
        ),
        BuildingType.PALM to listOf(
            "....GGGG....", "..GGgGGgGG..", ".GgG.GG.GgG.", "Gg...TT...gG",
            ".....TT.....", "....TT......", "....TT......", "....TT......",
            ".....TT.....", ".....TT.....", "....tTTt....", "............",
        ),
        BuildingType.PINE to listOf(
            ".....GG.....", "....GggG....", "....GGGG....", "...GgggGG...",
            "...GGGGGG...", "..GgggggGG..", "..GGGGGGGG..", ".GgggggggGG.",
            ".GGGGGGGGGG.", ".....TT.....", ".....TT.....", "....tttt....",
        ),
        BuildingType.FLOWERS to listOf(
            "............", "............", "..R.....Y...", ".RyR...YyY..",
            "..R..P..Y...", "..g.PyP.g...", "..g..P..g...", ".gg..g.gg...",
            "..ggggggg...", ".DDDDDDDDDD.", ".dddddddddd.", "............",
        ),
        BuildingType.PATH to listOf(
            "SSSSs.SSSSSs", "SlSSs.SlSSSs", "SSSSs.SSSSSs", "sssss.ssssss",
            "............", "SSs.SSSSSSs.", "Sls.SlSSSSs.", "SSs.SSSSSSs.",
            "sss.sssssss.", "............", "SSSSSSs.SSSs", "ssssss..ssss",
        ),
        BuildingType.FENCE to listOf(
            "............", "............", "..W......W..", ".WWW....WWW.",
            ".WwW....WwW.", "WWWWWWWWWWWW", "wwwwwwwwwwww", ".WwW....WwW.",
            "WWWWWWWWWWWW", "wwwwwwwwwwww", ".WwW....WwW.", ".www....www.",
        ),
        BuildingType.ROCK to listOf(
            "............", "............", "............", "....SSSS....",
            "...SSlSSS...", "..SSllSSSs..", "..SSlSSSSs..", ".SSSSSSSSss.",
            ".SSSSSSSsss.", "..ssssssss..", "............", "............",
        ),
        BuildingType.BENCH to listOf(
            "............", "............", "............", ".WWWWWWWWWW.",
            ".wwwwwwwwww.", "............", "WWWWWWWWWWWW", "wwwwwwwwwwww",
            ".K........K.", ".K........K.", ".K........K.", "............",
        ),
        BuildingType.LAMP to listOf(
            "....KKKK....", "...KYYYYK...", "...KYyyYK...", "...KYYYYK...",
            "....KKKK....", ".....KK.....", ".....KK.....", ".....KK.....",
            ".....KK.....", ".....KK.....", "....KKKK....", "...KKKKKK...",
        ),
        BuildingType.TENT to listOf(
            "............", ".....RR.....", "....RrrR....", "...RrrrrR...",
            "...RrrrrR...", "..RrrKKrrR..", "..RrKKKKrR..", ".RrrKKKKrrR.",
            ".RrrKKKKrrR.", "RrrrKKKKrrrR", "RRRRRRRRRRRR", "............",
        ),
        BuildingType.SHELL to listOf(
            "............", "............", "............", ".....hh.....",
            "...hVhVhh...", "..hVhVhVhh..", "..hVhVhVhh..", "..hhVhVhhh..",
            "...hhhhhh...", "....hhhh....", ".....hh.....", "............",
        ),
        BuildingType.STARFISH to listOf(
            "............", ".....OO.....", ".....OO.....", "....OOOO....",
            "OOOOOooOOOOO", ".OOOooooOOO.", "..OOOooOOO..", "...OOOOOO...",
            "..OOO..OOO..", "..OO....OO..", ".OO......OO.", "............",
        ),
        BuildingType.CRAB to listOf(
            "............", "............", ".RR......RR.", "R.R......R.R",
            ".R..V..V..R.", "..RRKRRKRR..", ".RRRRRRRRRR.", "..RrRRRRrR..",
            ".R.R....R.R.", "R..R....R..R", "............", "............",
        ),
        BuildingType.BOTTLE to listOf(
            "............", ".....TT.....", ".....QQ.....", ".....QQ.....",
            "....QqqQ....", "...QqVVqQ...", "...QqVVqQ...", "...QqVVqQ...",
            "...QqqqqQ...", "...QQQQQQ...", "....eeee....", "............",
        ),
        BuildingType.FLAG to listOf(
            "...KRRRRR...", "...KRRrRR...", "...KRRRRR...", "...KRRR.....",
            "...K........", "...K........", "...K........", "...K........",
            "...K........", "..eKe.......", ".eeeee......", "............",
        ),
        BuildingType.SANDCASTLE to listOf(
            "..E.E..E.E..", "..EEE..EEE..", "..EEE..EEE..", "..EEEEEEEE..",
            "..EEeEEeEE..", "..EEEEEEEE..", ".EEEEEEEEEE.", ".EEEEwwEEEE.",
            ".EEEEwwEEEE.", "eeeeeeeeeeee", "............", "............",
        ),
        BuildingType.CAMPFIRE to listOf(
            "............", "......f.....", ".....fF.....", ".....FFf....",
            "....fFFFf...", "....FFfFF...", "...fFFffFF..", "....FFFFF...",
            "...TtTTtTT..", "..TTtTTTtTT.", "...SS...SS..", "............",
        ),
        BuildingType.LIGHTHOUSE to listOf(
            ".....ff.....", "....KffK....", "....KKKK....", "....RRRR....",
            "....VVVV....", "...RRRRRR...", "...VVVVVV...", "...RRRRRR...",
            "..VVVVVVVV..", "..RRRwwRRR..", ".SSSSSSSSSS.", "ssssssssssss",
        ),
        BuildingType.WINDMILL to listOf(
            "W.........W.", ".W.......W..", "..W.....W...", "...W.R.W....",
            "....RRR.....", "...W.R.W....", "..W.VVV.W...", ".W..VVV..W..",
            "W...VwV...W.", "....VwV.....", "...VVVVV....", "..ssssssss..",
        ),
        BuildingType.WELL to listOf(
            ".WWWWWWWWWW.", ".W........W.", ".W...KK...W.", ".W...KK...W.",
            ".W...KK...W.", "SSSSSSSSSSSS", "SlSSlSSlSSlS", "SBBBBBBBBBBS",
            "SBbBBBBBbBBS", "SSSSSSSSSSSS", "ssssssssssss", "............",
        ),
        BuildingType.MUSHROOM to listOf(
            "............", "............", "....RRRR....", "..RRVRRVRR..",
            ".RRRRRRRRRR.", ".RVRRRRRVRR.", "..RRRRRRRR..", ".....VV.....",
            ".....VV.....", "....VVVV....", "...gggggg...", "............",
        ),
        BuildingType.BUSH to listOf(
            "............", "............", "....GGG.....", "..GGgGGGG...",
            ".GGgggGgGG..", ".GgGGGGggGG.", "GGGGgGGGGGG.", "GgGGGGGgGGGG",
            "GGGgGGGGGgGG", ".GGGGGGGGGG.", "..dddddddd..", "............",
        ),
        BuildingType.SUNFLOWER to listOf(
            "....Y.Y.....", "...YYYYY....", "..YYddDYY...", "...YdDdY....",
            "..YYYYYYY...", "....YgY.....", ".....g......", "..gg.g......",
            "...ggg..gg..", ".....g.gg...", ".....g......", "....ddd.....",
        ),
        BuildingType.HAY to listOf(
            "............", "............", "............", "...HHHHHH...",
            "..HHeHHeHH..", ".HHHHHHHHHH.", ".HeHHHeHHHH.", "HHHHHHHHHHHH",
            "HHeHHHHHeHHH", "HHHHHeHHHHHH", ".eeeeeeeeee.", "............",
        ),
        BuildingType.MAILBOX to listOf(
            "............", "...........R", "..BBBBBB..RR", "..BbbbbbB.RR",
            "..BbbbbbB..K", "..BBBBBBBB.K", "..BBBBBBBB.K", ".....TT.....",
            ".....TT.....", ".....TT.....", "....tTTt....", "............",
        ),
        BuildingType.BARREL to listOf(
            "............", "............", "...WWWWWW...", "..WwwwwwwW..",
            "..KKKKKKKK..", "..WwWwWwWW..", "..WwWwWwWW..", "..KKKKKKKK..",
            "..WwWwWwWW..", "..WwwwwwwW..", "...WWWWWW...", "............",
        ),
        BuildingType.CRATE to listOf(
            "............", "............", ".WWWWWWWWWW.", ".WwwwwwwwwW.",
            ".WwWwwwwWwW.", ".WwwWwwWwwW.", ".WwwwWWwwwW.", ".WwwWwwWwwW.",
            ".WwWwwwwWwW.", ".WwwwwwwwwW.", ".WWWWWWWWWW.", "............",
        ),
        BuildingType.SCARECROW to listOf(
            ".....HH.....", "....HHHH....", "....EkkE....", "....EEEE....",
            "TTTTRRRRTTTT", "H...RRRR...H", "....RRRR....", "....BBBB....",
            "....B..B....", ".....TT.....", ".....TT.....", "....tttt....",
        ),
        BuildingType.CHERRY to listOf(
            "...LLLL.....", ".LLhLLLLL...", "LLLLLhLLLL..", "LhLLLLLLhLL.",
            "LLLLhLLLLLL.", ".LLLLLLhLL..", "...LLTLL....", ".....TT.....",
            ".....TT.....", "....TTT.....", "....tTTt....", "............",
        ),
        BuildingType.POND to listOf(
            "............", "............", "............", "...SSSSSS...",
            "..SBBBBBBS..", ".SBbBBBBBBS.", "SBBBBBbBBBBS", "SBBbBBBBBbBS",
            ".SBBBBBBBBS.", "..SSgSSgSS..", "...g....g...", "............",
        ),
        BuildingType.VEGGIE to listOf(
            "............", "............", ".g.g.g.g.g..", "gGgGgGgGgG..",
            ".G.G.G.G.G..", "DDDDDDDDDDDD", "DdDdDdDdDdDd", ".g.g.g.g.g..",
            "gRgRgRgRgR..", ".R.R.R.R.R..", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.BIRDHOUSE to listOf(
            ".....RR.....", "....RRRR....", "...RRRRRR...", "..RRRRRRRR..",
            "...WWWWWW...", "...WWkkWW...", "...WWkkWW...", "...WWWWWW...",
            "...WTTTTW...", ".....TT.....", ".....TT.....", "....tttt....",
        ),
        BuildingType.SWING to listOf(
            "TTTTTTTTTTTT", "T..K....K..T", "T..K....K..T", "T..K....K..T",
            "T..K....K..T", "T..K....K..T", "T..WWWWWW..T", "T..........T",
            "T..........T", "T..........T", "T..........T", "t..........t",
        ),
        BuildingType.FOUNTAIN to listOf(
            ".....bb.....", "....b..b....", "...b.bb.b...", "..b..SS..b..",
            ".....SS.....", "...SSSSSS...", "..SBBbBBBS..", "..SSSSSSSS..",
            ".....SS.....", ".SSSSSSSSSS.", "SBBbBBBBbBBS", "SSSSSSSSSSSS",
        ),
        BuildingType.CART to listOf(
            "............", "............", "............", "WWWWWWWWW...",
            "WwHHHHHwW...", "WwHHHHHwW...", "WWWWWWWWWTTT", "..........TT",
            ".KK....KK...", "KlKK..KlKK..", ".KK....KK...", "............",
        ),
        BuildingType.BEEHIVE to listOf(
            "............", ".....T......", "....HHHH....", "...HHHHHH...",
            "..eeeeeeee..", "..HHHHHHHH..", ".eeeeeeeeee.", ".HHHHkkHHHH.",
            ".eeeekkeeee.", "..HHHHHHHH..", "...TTTTTT...", "............",
        ),
        BuildingType.PUMPKIN to listOf(
            "............", "............", "...g....g...", "..gTg..gTg..",
            ".UUTUU.UTUU.", "UUaUaUUaUaUU", "UUaUaUUaUaUU", ".UUUU..UUUU.",
            "............", "..gg..gg.gg.", "DDDDDDDDDDDD", "dddddddddddd",
        ),
        BuildingType.STATUE to listOf(
            ".....ll.....", "....llll....", "....lSSl....", ".....ll.....",
            "...llllll...", "..lllSSlll..", "....llll....", "....lSSl....",
            "....l..l....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.GAZEBO to listOf(
            ".....RR.....", "....RRRR....", "...RRrrRR...", "..RRRRRRRR..",
            ".RRRRRRRRRR.", "RRRRRRRRRRRR", ".V........V.", ".V..WWWW..V.",
            ".V........V.", ".V........V.", "WWWWWWWWWWWW", "wwwwwwwwwwww",
        ),
        BuildingType.COTTAGE to listOf(
            "........SS..", "....XXXXSS..", "...XXXXXXX..", "..XXXXXXXXX.",
            ".XXXXXXXXXXX", "XXXXXXXXXXXX", ".WWWWWWWWWW.", ".WbbWWWWbbW.",
            ".WbbWKKWbbW.", ".WWWWKKWWWW.", ".WWWWKKWWWW.", ".wwwwwwwwww.",
        ),
        BuildingType.BANYAN to listOf(
            "..GGGGGGGG..", ".GGgGGGGgGG.", "GGGGGgGGGGGG", "GgGGGGGGGgGG",
            "GGGGgGGgGGGG", ".GGGGTTGGGG.", "..T.TTTT.T..", "..T..TT..T..",
            "..T.TTTT.T..", ".....TT.....", "...TTTTTT...", "..tt.tt.tt..",
        ),
        BuildingType.STALL to listOf(
            "RVRVRVRVRVRV", "RVRVRVRVRVRV", ".VRVRVRVRVR.", ".W........W.",
            ".W.U.Y.R..W.", ".W........W.", "WWWWWWWWWWWW", "WwwwwwwwwwwW",
            "WwUUwYYwRRwW", "WwwwwwwwwwwW", "WWWWWWWWWWWW", "............",
        ),
        BuildingType.BAMBOO to listOf(
            "..g...g..g..", ".Zg..Zg.Zg..", ".Z...Z..Z...", ".z...z..z...",
            ".Z.g.Z..Z.g.", ".Z...Zg.Z...", ".z...z..z...", ".Z...Z..Zg..",
            ".Z.g.Z..Z...", ".z...z..z...", ".Z...Z..Z...", "gggggggggggg",
        ),
        BuildingType.DOCK to listOf(
            "............", "............", "............", "............",
            "WWWWWWWWWWWW", "wWwwWwwWwwWw", "WWWWWWWWWWWW", ".T..T..T..T.",
            ".T..T..T..T.", "BTBBTBBTBBTB", "bBBbBBbBBbBB", "BBBBBBBBBBBB",
        ),
        BuildingType.TORII to listOf(
            "RRRRRRRRRRRR", ".RRRRRRRRRR.", "..R......R..", "RRRRRRRRRRRR",
            "..R......R..", "..R......R..", "..R......R..", "..R......R..",
            "..R......R..", "..R......R..", ".kkk....kkk.", "............",
        ),
        BuildingType.GREENHOUSE to listOf(
            ".....cc.....", "....cCCc....", "...cCccCc...", "..cCcccccC..",
            ".cCccccccCc.", "cCcgcccgccCc", "cCcgGccgGcCc", "cCcGgccGgcCc",
            "cCcccccccCcC", "cCCCCCCCCCCc", "SSSSSSSSSSSS", "............",
        ),
        BuildingType.SAILBOAT to listOf(
            ".....V......", ".....VV.....", ".....VVV....", ".....VVVV...",
            ".....VVVVV..", ".....VVVVVV.", ".....K......", "RRRRRRRRRRRR",
            ".RrRRRRRRrR.", "..RRRRRRRR..", "BBbBBBBbBBBB", "bBBBBbBBBBbB",
        ),
        BuildingType.CLOCKTOWER to listOf(
            ".....RR.....", "....RRRR....", "...RRRRRR...", "...XXXXXX...",
            "...XVVVVX...", "...XVkVVX...", "...XVVkVX...", "...XXXXXX...",
            "...XXbbXX...", "...XXXXXX...", "...XXKKXX...", "..SSSSSSSS..",
        ),
        BuildingType.ARCH to listOf(
            "...RRRRRR...", "..RRUUUURR..", ".RUUYYYYUUR.", "RUYYggggYYUR",
            "RUYgBBBBgYUR", "RUYgB..BgYUR", "RUYgB..BgYUR", "RUYgB..BgYUR",
            "RUYgB..BgYUR", "RUYgB..BgYUR", "SSSSS..SSSSS", "............",
        ),
        BuildingType.CASTLE_TOWER to listOf(
            "..S.S..S.S..", "..SSSSSSSS..", "..SlSSSSlS..", "..SSSSSSSS..",
            "..SSSkkSSS..", "..SSSkkSSS..", "..SlSSSSlS..", "..SSSSSSSS..",
            "..SSSWWSSS..", "..SSSWWSSS..", ".ssssssssss.", "............",
        ),
        BuildingType.HOT_SPRING to listOf(
            "...V....V...", "..V..V.V..V.", "...V..V..V..", "............",
            "..SSSSSSSS..", ".SccccccccS.", "SccCcccCcccS", "SccccCccccCS",
            ".SccccccccS.", "..SSSSSSSS..", "...ssssss...", "............",
        ),
        BuildingType.PAGODA to listOf(
            ".....A......", "....RRRR....", "..RRRRRRRR..", "....XXXX....",
            "...RRRRRR...", ".RRRRRRRRRR.", "....XXXX....", "..RRRRRRRR..",
            "RRRRRRRRRRRR", "...XXkkXX...", "...XXkkXX...", "..SSSSSSSS..",
        ),
        BuildingType.TREEHOUSE to listOf(
            "..GGGGGGGG..", ".GGgGRRGgGG.", "GGGGRRRRGGGG", "GGgRRRRRRgGG",
            "GGGWWWWWWGGG", ".GGWbbkkWGG.", "...WWWWWW...", ".....TT.T...",
            ".....TT.T...", ".....TT.T...", "....TTTTT...", "...tt.tt....",
        ),
        BuildingType.OBSERVATORY to listOf(
            "............", "....llll..K.", "...lllllK...", "..lllllK....",
            "..llllllll..", "..SSSSSSSS..", "..SbSSSSbS..", "..SSSSSSSS..",
            "..SSSkkSSS..", "..SSSkkSSS..", ".ssssssssss.", "............",
        ),
        BuildingType.PALACE to listOf(
            ".....AA.....", "....AaaA....", "..A.MMMM.A..", ".AaAMmmMAaA.",
            ".MMMMMMMMMM.", ".VVVVVVVVVV.", ".VAVVAAVVAV.", ".VVVVVVVVVV.",
            ".VbVVkkVVbV.", ".VVVVkkVVVV.", "SSSSSSSSSSSS", "ssssssssssss",
        ),
        BuildingType.WORLD_TREE to listOf(
            "..GgGGGGgG..", ".GGGjGGjGGG.", "GGjGGGGGGjGG", "GgGGGjjGGGgG",
            "GGGjGGGGjGGG", ".GGGGTTGGGG.", "..GGTTTTGG..", ".....TT.....",
            "....TTTT....", "...TTTTTT...", "..TTtTTtTT..", ".tt.tttt.tt.",
        ),
        BuildingType.UNICORN to listOf(
            "..........A.", ".........Aa.", "........VVV.", ".......VVkV.",
            "..mMm..VVVV.", ".mVVVVVVVV..", ".VVVVVVVVV..", "..VVVVVVVV..",
            "..V.V..V.V..", "..V.V..V.V..", ".SSSSSSSSSS.", ".ssssssssss.",
        ),
        BuildingType.GOLD_STATUE to listOf(
            ".....AA.....", "....AaaA....", "....AAAA....", ".....AA.....",
            "..AAAAAAAA..", "..A.AAAA.A..", "....AaaA....", "....A..A....",
            "....A..A....", "..SSSSSSSS..", "..ssssssss..", ".SSSSSSSSSS.",
        ),
        BuildingType.AURORA_LAMP to listOf(
            "...mMMMMm...", "..cCCCCCCc..", "..CcjjjjcC..", "..CjccccjC..",
            "..cCCCCCCc..", "...mMMMMm...", ".....KK.....", ".....KK.....",
            ".....KK.....", ".....KK.....", "....KKKK....", "...KKKKKK...",
        ),
        BuildingType.PHOENIX to listOf(
            "..F......F..", ".FfF....FfF.", "FfYfF..FfYfF", ".FfYfFFfYfF.",
            "..FfYffYfF..", "...FfYYfF...", "....FffF....", "...TTTTTT...",
            "..TtTTTTtT..", ".TTTTTTTTTT.", "..tttttttt..", "............",
        ),
        BuildingType.STAR_TOWER to listOf(
            ".....Y......", "....YYY.....", "..YYYYYYY...", "....YYY.....",
            "...Y.N.Y....", ".....NN.....", "....NmmN....", "....NNNN....",
            "...NNmmNN...", "...NNNNNN...", "..NNNkkNNN..", ".SSSSSSSSSS.",
        ),
    ) + ExtraSprites.sprites

    /**
     * Draws a building straight on. Fence pieces ([Fences]) are the exception: they borrow their
     * fence's art and draw each arm along a tile edge (every pixel column shifted by the isometric
     * slope), so straight runs and corners on neighbouring tiles join up.
     */
    fun DrawScope.drawSprite(type: BuildingType, topLeft: Offset, size: Float, alpha: Float = 1f) {
        if (FloorTextures.has(type)) {
            with(FloorTextures) { drawFloorIcon(type, topLeft, size, alpha) }
            return
        }
        Fences.of(type)?.let { piece ->
            drawFence(piece, topLeft, size, alpha)
            return
        }
        val bmp = bitmapOf(type) ?: return
        // One scaled image instead of up to 144 squares: pixel art stays sharp (no filtering).
        val px = size / 12f
        translate(topLeft.x, topLeft.y) {
            scale(px, px, pivot = Offset.Zero) {
                drawImage(
                    bmp,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bmp.width, bmp.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(bmp.width, bmp.height),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    /** Each sprite drawn once into a tiny bitmap (1 pixel per art pixel), kept for good. */
    private val bitmaps = java.util.concurrent.ConcurrentHashMap<BuildingType, ImageBitmap>()

    fun bitmapOf(type: BuildingType): ImageBitmap? {
        bitmaps[type]?.let { return it }
        val rows = sprites[type] ?: return null
        val w = rows.maxOf { it.length }.coerceAtLeast(1)
        val h = rows.size.coerceAtLeast(1)
        val bmp = ImageBitmap(w, h)
        val canvas = androidx.compose.ui.graphics.Canvas(bmp)
        val paint = Paint()
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = palette[c] ?: return@forEachIndexed
                paint.color = color
                canvas.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, paint)
            }
        }
        bitmaps[type] = bmp
        return bmp
    }

    /**
     * One fence piece: each arm is half of the fence's 12-px art, from the tile centre out to one
     * edge. Arms along x slope down to the right (╲); arms along y slope down to the left (╱) and
     * use the art mirrored. Back arms (towards the top of the screen) are drawn first.
     */
    private fun DrawScope.drawFence(piece: FencePiece, topLeft: Offset, size: Float, alpha: Float) {
        val rows = sprites[piece.art] ?: return
        val px = size / 12f
        for (arm in FenceArm.entries) {
            if (arm !in piece.shape.arms) continue
            val alongX = arm == FenceArm.MINUS_X || arm == FenceArm.PLUS_X
            // Screen columns this arm covers: the left or the right half.
            val cols = when (arm) {
                FenceArm.MINUS_X, FenceArm.PLUS_Y -> 0 until 6
                FenceArm.PLUS_X, FenceArm.MINUS_Y -> 6 until 12
            }
            val slope = if (alongX) ISO_SLOPE else -ISO_SLOPE
            rows.forEachIndexed { y, row ->
                for (col in cols) {
                    val src = if (alongX) col else row.length - 1 - col
                    val color = palette[row[src]] ?: continue
                    val dy = (col + 0.5f - row.length / 2f) * px * slope
                    drawRect(
                        color = color,
                        topLeft = Offset(topLeft.x + col * px, topLeft.y + y * px + dy),
                        size = Size(px + 0.6f, px + 0.6f),
                        alpha = alpha,
                    )
                }
            }
        }
    }
}

/** Single sprite preview for the build palette. */
@Composable
fun SpriteIcon(type: BuildingType, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        // Fence pieces slant along tile edges: leave room for that.
        val s = if (Fences.of(type) != null) size.width * 0.8f else size.width
        with(Sprites) { drawSprite(type, Offset((size.width - s) / 2f, (size.width - s) / 2f), s) }
    }
}

/** Isometric slope: one pixel down for every two to the right along a tile edge. */
private const val ISO_SLOPE = 0.5f
