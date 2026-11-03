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

private val Water = Color(0xFF1B6CA8)
private val WaterLight = Color(0xFF5FB3E8)
private val Sand = Color(0xFFE9C46A)
private val SandDark = Color(0xFFD4A84B)
private val Grass1 = Color(0xFF7CB342)
private val Grass2 = Color(0xFF8BC34A)
private val Burnt = Color(0xFF3E2723)
private val Ember = Color(0xFFFF7043)

/**
 * 8×8 island drawn top-down with a one-tile beach/water margin (10×10 units total).
 */
@Composable
fun IslandCanvas(
    buildings: List<PlacedBuilding>,
    damaged: Set<Tile>,
    hp: Int,
    modifier: Modifier = Modifier,
    showGrid: Boolean = false,
    highlightId: Long? = null,
    onTileTap: ((Int, Int) -> Unit)? = null,
) {
    val transition = rememberInfiniteTransition(label = "island")
    val t by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "t",
    )
    val tapModifier = if (onTileTap != null) {
        Modifier.pointerInput(Unit) {
            detectTapGestures { off ->
                val unit = size.width / 10f
                val x = floor(off.x / unit).toInt() - 1
                val y = floor(off.y / unit).toInt() - 1
                if (IslandRules.inBounds(x, y)) onTileTap(x, y)
            }
        }
    } else {
        Modifier
    }

    Canvas(modifier.aspectRatio(1f).then(tapModifier)) {
        val u = size.width / 10f
        val px = u / 12f

        // water + waves
        drawRect(Water)
        for (i in 0 until 14) {
            val wx = ((i * 37) % 10) * u + ((t * u * 2 + i * 13) % (u * 2)) - u
            val wy = ((i * 53) % 10) * u + u * 0.3f
            drawRect(WaterLight, Offset(wx, wy), Size(px * 5, px), alpha = 0.6f)
        }

        // beach ring (stepped corners for a pixel look)
        drawRect(SandDark, Offset(u * 0.55f, u * 0.75f), Size(u * 8.9f, u * 8.9f))
        drawRect(Sand, Offset(u * 0.55f, u * 0.55f), Size(u * 8.9f, u * 8.9f))
        drawRect(Water, Offset(u * 0.55f, u * 0.55f), Size(px * 4, px * 4))
        drawRect(Water, Offset(u * 9.45f - px * 4, u * 0.55f), Size(px * 4, px * 4))

        // tiles
        for (y in 0 until IslandRules.SIZE) for (x in 0 until IslandRules.SIZE) {
            val o = Offset((x + 1) * u, (y + 1) * u)
            if (Tile(x, y) in damaged) {
                drawRect(Burnt, o, Size(u, u))
                for (k in 0 until 3) {
                    val ex = o.x + ((x * 5 + y * 3 + k * 4) % 10 + 1) * px
                    val ey = o.y + ((x * 7 + y * 11 + k * 3) % 10 + 1) * px
                    val glow = if (((t * 3 + k * 0.33f) % 1f) > 0.5f) 1f else 0.4f
                    drawRect(Ember, Offset(ex, ey), Size(px, px), alpha = glow)
                }
            } else {
                drawRect(if ((x + y) % 2 == 0) Grass1 else Grass2, o, Size(u, u))
                // grass tufts
                drawRect(Color(0xFF689F38), Offset(o.x + ((x * 3 + y) % 8 + 2) * px, o.y + ((y * 5 + x) % 8 + 2) * px), Size(px, px * 2))
            }
            if (showGrid) {
                drawRect(Color.White, o, Size(u, u), alpha = 0.18f, style = Stroke(width = 1f))
            }
        }

        // buildings
        for (b in buildings.sortedBy { it.y }) {
            val o = Offset((b.x + 1) * u, (b.y + 1) * u)
            with(Sprites) { drawSprite(b.type, o, u) }
            if (b.id == highlightId) {
                drawRect(Color(0xFFFFEB3B), o, Size(u, u), style = Stroke(width = px * 1.2f))
            }
        }

        // HP effects
        val hut = buildings.firstOrNull { it.type == BuildingType.HUT }
        if (hp < EconomyRules.HP_SMOKE_BELOW && hut != null) {
            val base = Offset((hut.x + 1) * u + u * 0.6f, (hut.y + 1) * u)
            for (k in 0 until 3) {
                val phase = (t + k / 3f) % 1f
                val s = px * (2 + phase * 3)
                drawRect(
                    Color(0xFF9E9E9E),
                    Offset(base.x + phase * px * 4 - s / 2, base.y - phase * u * 1.4f),
                    Size(s, s),
                    alpha = (1f - phase) * 0.8f,
                )
            }
        }
        if (hp < EconomyRules.HP_FIRE_BELOW) {
            val fireTiles = listOf(Tile(1, 6), Tile(6, 1), Tile(6, 6))
            for ((i, ft) in fireTiles.withIndex()) {
                val o = Offset((ft.x + 1) * u, (ft.y + 1) * u)
                val flick = if (((t * 4 + i * 0.3f) % 1f) > 0.5f) 1f else 0f
                drawRect(Color(0xFFFF5722), Offset(o.x + px * 3, o.y + px * (5 - flick)), Size(px * 6, px * (6 + flick)))
                drawRect(Color(0xFFFFC107), Offset(o.x + px * 4.5f, o.y + px * (7 - flick)), Size(px * 3, px * (4 + flick)))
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
