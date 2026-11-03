package com.islandrebirth.app.ui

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.islandrebirth.app.domain.BuildingType
import com.islandrebirth.app.domain.EconomyRules
import com.islandrebirth.app.domain.IslandRules
import com.islandrebirth.app.domain.PlacedBuilding
import com.islandrebirth.app.domain.Tile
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
    )

    fun DrawScope.drawSprite(type: BuildingType, topLeft: Offset, size: Float, alpha: Float = 1f) {
        val rows = sprites[type] ?: return
        val px = size / 12f
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = palette[c] ?: return@forEachIndexed
                drawRect(
                    color = color,
                    topLeft = Offset(topLeft.x + x * px, topLeft.y + y * px),
                    size = Size(px + 0.6f, px + 0.6f),
                    alpha = alpha,
                )
            }
        }
    }
}

/** Single sprite preview for the build palette. */
@Composable
fun SpriteIcon(type: BuildingType, modifier: Modifier = Modifier) {
    Canvas(modifier.aspectRatio(1f)) {
        with(Sprites) { drawSprite(type, Offset.Zero, size.width) }
    }
}
