package com.islandrebirth.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/**
 * One consistent icon family: 12×12 pixel glyphs drawn as vectors (crisp at any size,
 * tinted by theme). Replaces emoji, which render differently on every device.
 */
enum class Glyph(rows: List<String>) {
    ISLAND(listOf(
        "............", "...##.##....", "..#######...", ".##..#..##..", ".....#......", "......#.....",
        "......#.....", "..########..", ".##########.", "............", "#.##.##.##.#", "............",
    )),
    CALENDAR(listOf(
        "..#....#....", "############", "#..........#", "############", "#..........#", "#.##.##.##.#",
        "#..........#", "#.##.##.##.#", "#..........#", "#.##.......#", "#..........#", "############",
    )),
    HOURGLASS(listOf(
        ".##########.", "..#......#..", "..#......#..", "...#....#...", "....#..#....", ".....##.....",
        ".....##.....", "....#..#....", "...#.##.#...", "..#.####.#..", "..########..", ".##########.",
    )),
    CHEST(listOf(
        "............", "..########..", ".#........#.", "#..........#", "############", "#....##....#",
        "#....##....#", "############", "#..........#", "#..........#", "############", "............",
    )),
    GEAR(listOf(
        "............", ".....##.....", "..##.##.##..", "..########..", "..##....##..", "####....####",
        "####....####", "..##....##..", "..########..", "..##.##.##..", ".....##.....", "............",
    )),
    HAMMER(listOf(
        "............", "..######....", ".#######....", "..######....", "....##......", "....##......",
        "....##......", "....##......", "....##......", "....##......", "....##......", "............",
    )),
    FLAG(listOf(
        "..#.........", "..######....", "..#######...", "..########..", "..#######...", "..######....",
        "..#.........", "..#.........", "..#.........", "..#.........", ".###........", "............",
    )),
    PLAY(listOf(
        "............", "...#........", "...##.......", "...###......", "...####.....", "...#####....",
        "...#####....", "...####.....", "...###......", "...##.......", "...#........", "............",
    )),
    PAUSE(listOf(
        "............", "..###..###..", "..###..###..", "..###..###..", "..###..###..", "..###..###..",
        "..###..###..", "..###..###..", "..###..###..", "..###..###..", "..###..###..", "............",
    )),
    CHECK(listOf(
        "............", "............", "..........#.", ".........##.", "........##..", ".#.....##...",
        ".##...##....", "..##.##.....", "...###......", "....#.......", "............", "............",
    )),
    LOCK(listOf(
        "............", "....####....", "...#....#...", "...#....#...", "...#....#...", "..########..",
        "..########..", "..###..###..", "..###..###..", "..########..", "..########..", "............",
    )),
    BACK(listOf(
        "............", "............", "....#.......", "...##.......", "..##........", ".##########.",
        ".##########.", "..##........", "...##.......", "....#.......", "............", "............",
    )),
    CHEVRON(listOf(
        "............", "....#.......", "....##......", ".....##.....", "......##....", ".......##...",
        ".......##...", "......##....", ".....##.....", "....##......", "....#.......", "............",
    )),
    SHIELD(listOf(
        "............", ".##########.", ".#........#.", ".#...##...#.", ".#..####..#.", ".#...##...#.",
        "..#..##..#..", "..#......#..", "...#....#...", "....#..#....", ".....##.....", "............",
    )),
    BELL(listOf(
        ".....##.....", "....####....", "...######...", "...######...", "...######...", "..########..",
        "..########..", ".##########.", ".##########.", "............", ".....##.....", "............",
    )),
    CHART(listOf(
        "............", "#...........", "#.........##", "#.........##", "#.....##..##", "#.....##..##",
        "#..##.##..##", "#..##.##..##", "#..##.##..##", "############", "............", "............",
    )),
    TICKET(listOf(
        "............", "............", "############", "#....#.....#", "#....#.###.#", ".#...#.....#",
        ".#...#.###.#", "#....#.....#", "#....#.....#", "############", "............", "............",
    )),
    EYE(listOf(
        "............", "............", "....####....", "..##....##..", ".#...##...#.", "#...####...#",
        "#...####...#", ".#...##...#.", "..##....##..", "....####....", "............", "............",
    )),
    TRASH(listOf(
        "............", "....####....", "############", ".#........#.", ".#.#.##.#.#.", ".#.#.##.#.#.",
        ".#.#.##.#.#.", ".#.#.##.#.#.", ".#.#.##.#.#.", ".#........#.", "..########..", "............",
    )),
    UNDO(listOf(
        "............", "...#........", "..##........", ".#######....", "..##....#...", "...#.....#..",
        ".........#..", ".........#..", "........#...", "....#####...", "............", "............",
    )),
    PLUS(listOf(
        "............", "............", ".....##.....", ".....##.....", ".....##.....", "..########..",
        "..########..", ".....##.....", ".....##.....", ".....##.....", "............", "............",
    )),
    MINUS(listOf(
        "............", "............", "............", "............", "............", "..########..",
        "..########..", "............", "............", "............", "............", "............",
    )),
    BAG(listOf(
        "............", "....####....", "...#....#...", "...#....#...", ".##########.", ".##########.",
        ".###.##.###.", ".##########.", ".##########.", ".##########.", ".##########.", "............",
    )),
    TARGET(listOf(
        ".....##.....", "...######...", "..##.##.##..", ".#...##...#.", ".#........#.", "####.##.####",
        "####.##.####", ".#........#.", ".#...##...#.", "..##.##.##..", "...######...", ".....##.....",
    )),
    ;

    /** Normalised to 12×12 so a typo can never shift the grid. */
    val grid: List<String> = rows.map { it.padEnd(12, '.').take(12) }.let { it + List(12 - it.size) { "............" } }.take(12)
}

@Composable
fun GlyphIcon(
    glyph: Glyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = IconSize.lg,
    tint: Color = LocalContentColor.current,
) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image }
    } else {
        Modifier
    }
    Canvas(modifier.size(size).then(semantics)) {
        val px = this.size.width / 12f
        glyph.grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                if (c == '#') drawRect(tint, Offset(x * px, y * px), Size(px + 0.5f, px + 0.5f))
            }
        }
    }
}

/** Full-colour pixel badges for game values (coins, streak, HP, XP, flags, chest). */
enum class Badge(rows: List<String>) {
    COIN(listOf(
        "............", "...eeeeee...", "..eYYYYYYe..", ".eYYyyyYYYe.", ".eYyYYYYYYe.", ".eYyYeeYYYe.",
        ".eYyYeeYYYe.", ".eYYYYYYYYe.", ".eYYYYYYYYe.", "..eYYYYYYe..", "...eeeeee...", "............",
    )),
    FLAME(listOf(
        ".....F......", "....FF......", "....FFF.....", "...FFfF.....", "...FFffF....", "..FFffffF...",
        "..FFfyyfFF..", ".FFfyyyyfF..", ".FFfyyyyfF..", ".FFffyyffF..", "..FFffffF...", "...FFFFF....",
    )),
    HEART(listOf(
        "............", ".RRR..RRR...", "RRrrRRRRRR..", "RrrRRRRRRR..", "RRRRRRRRRR..", "RRRRRRRRRR..",
        ".RRRRRRRR...", "..RRRRRR....", "...RRRR.....", "....RR......", "............", "............",
    )),
    STAR(listOf(
        ".....YY.....", ".....YY.....", "....YYYY....", "YYYYYyyYYYYY", ".YYYyyyyYYY.", "..YYYyyYYY..",
        "...YYYYYY...", "...YYYYYY...", "..YYY..YYY..", "..YY....YY..", ".YY......YY.", "............",
    )),
    FLAG(listOf(
        "..K.........", "..KRRRRR....", "..KRRrRRR...", "..KRRRRRRR..", "..KRRRRRR...", "..KRRRRR....",
        "..K.........", "..K.........", "..K.........", "..K.........", ".KKK........", "............",
    )),
    CHEST(listOf(
        "............", "..WWWWWWWW..", ".WwwwwwwwwW.", "WwwwwwwwwwwW", "WWWWWYYWWWWW", "WwwwwYYwwwwW",
        "WwwwwwwwwwwW", "WWWWWWWWWWWW", "WwwwwwwwwwwW", "WwwwwwwwwwwW", "WWWWWWWWWWWW", "............",
    )),
    DIAMOND(listOf(
        "............", "...NNNNNN...", "..NccCcCcN..", ".NcCCcCCcCN.", "NNNNNNNNNNNN", ".NCCcCCcCCN.",
        "..NCcCCcCN..", "...NCcCcN...", "....NCCN....", ".....NN.....", "............", "............",
    )),
    POTION(listOf(
        "....KKKK....", ".....WW.....", ".....WW.....", "....VVVV....", "...VrRRRV...", "..VRRRRRRV..",
        "..VRrRRRRV..", "..VRRRRRRV..", "..VRRRRRRV..", "...VRRRRV...", "....VVVV....", "............",
    )),
    SPROUT(listOf(
        ".....g.g....", "....gGgGg...", ".....GG.....", ".....G......", "...WWWWWW...", "..WwwwwwwW..",
        "..WwGGGGwW..", "..WwGggGwW..", "..WwGGGGwW..", "..WwwwwwwW..", "...WWWWWW...", "............",
    )),
    TICKET(listOf(
        "............", "............", "YYYYYYYYYYYY", "YyyyyYyyyyyY", "YyRRyYyyyyyY", ".yRRyYyKKKy.",
        ".yyyyYyyyyy.", "YyyyyYyKKKyY", "YyyyyYyyyyyY", "YYYYYYYYYYYY", "............", "............",
    )),
    CHARM(listOf(
        "....KKKK....", "....K..K....", "...PPPPPP...", "...PyyyyP...", "...PyRRyP...", "...PyRRyP...",
        "...PyyyyP...", "...PyRRyP...", "...PyyyyP...", "...PPPPPP...", "....R..R....", "....R..R....",
    )),
    CROWN(listOf(
        "............", "............", "Y....Y....Y.", "YY..YYY..YY.", "YYYYYYYYYYY.", "YyYYYRYYYyY.",
        "YYYYYYYYYYY.", "YRYYYYYYYRY.", "YYYYYYYYYYY.", "eeeeeeeeeee.", "............", "............",
    )),
    FOOD(listOf(
        "............", "......WWW...", ".....WwwwW..", "....WwwwwwW.", "....WwwwwwW.", "....WwwwwW..",
        "...VWwwwW...", "..VVVWWW....", ".VV.V.......", "VV..........", ".V..........", "............",
    )),
    ;

    val grid: List<String> = rows.map { it.padEnd(12, '.').take(12) }

    companion object {
        val palette = mapOf(
            'Y' to Color(0xFFFFC83D), 'y' to Color(0xFFFFF1A8), 'e' to Color(0xFFC07A12),
            'F' to Color(0xFFF4511E), 'f' to Color(0xFFFFA726),
            'R' to Color(0xFFE53935), 'r' to Color(0xFFFFCDD2), 'K' to Color(0xFF5D4037),
            'W' to Color(0xFF8D5A2B), 'w' to Color(0xFFB07A44),
            'N' to Color(0xFF1565C0), 'C' to Color(0xFF4FC3F7), 'c' to Color(0xFFE1F5FE), 'V' to Color(0xFFFAFAFA),
            'G' to Color(0xFF2E7D32), 'g' to Color(0xFF81C784), 'P' to Color(0xFF7E57C2),
        )
    }
}

@Composable
fun BadgeIcon(badge: Badge, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = IconSize.md) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription; role = Role.Image }
    } else {
        Modifier
    }
    Canvas(modifier.size(size).then(semantics)) {
        val px = this.size.width / 12f
        badge.grid.forEachIndexed { y, row ->
            row.forEachIndexed { x, c ->
                val color = Badge.palette[c] ?: return@forEachIndexed
                drawRect(color, Offset(x * px, y * px), Size(px + 0.5f, px + 0.5f))
            }
        }
    }
}
