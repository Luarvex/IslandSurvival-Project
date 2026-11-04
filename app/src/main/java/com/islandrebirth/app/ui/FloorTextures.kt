package com.islandrebirth.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import com.islandrebirth.app.domain.BuildingType

/**
 * Floors are drawn flat on the tile's top face instead of standing up like other buildings.
 * Each texture is an 8×8 top-down pattern (palette letters as in [Sprites]); a column runs along
 * the tile's upper-right edge and a row along its upper-left edge, so the pattern lies on the
 * diamond in perspective.
 */
object FloorTextures {
    const val SIZE = 8

    val textures: Map<BuildingType, List<String>> = mapOf(
        BuildingType.PATH to listOf(
            "SSSslllS", "SSSslllS", "SSSsssss", "ssssSSSs", "lllsSSSs", "lllsSSSs", "lllsssss", "sssslllS",
        ),
        BuildingType.ZEN_GARDEN to listOf(
            "llllllll", "VVVVVVVV", "llllllll", "VVVSSVVV", "llSssSll", "VVVSSVVV", "llllllll", "VVVVVVVV",
        ),
        BuildingType.SAND_PATH to listOf(
            "EEEeEEEE", "EEEEEEeE", "EeEEEEEE", "EEEEeEEE", "EEEEEEEE", "eEEEEeEE", "EEEeEEEE", "EEEEEEEe",
        ),
        BuildingType.WOOD_FLOOR to listOf(
            "WWWWWwWW", "WWWWWwWW", "wwwwwwww", "WWwWWWWW", "WWwWWWWW", "wwwwwwww", "WWWWWWwW", "WWWWWWwW",
        ),
        BuildingType.GRASS_MAT to listOf(
            "ZZzZZZzZ", "ZZZZhZZZ", "zZZZZZZz", "ZZZzZZZZ", "ZhZZZZzZ", "ZZZZZZZZ", "zZZzZZhZ", "ZZZZZzZZ",
        ),
        BuildingType.STONE_TILE to listOf(
            "lllSlllS", "lllSlllS", "lllSlllS", "SSSSSSSS", "lllSlllS", "lllSlllS", "lllSlllS", "SSSSSSSS",
        ),
        BuildingType.BRICK_FLOOR to listOf(
            "XXXuXXXu", "uuuuuuuu", "XuXXXuXX", "uuuuuuuu", "XXXuXXXu", "uuuuuuuu", "XuXXXuXX", "uuuuuuuu",
        ),
        BuildingType.MOSAIC_FLOOR to listOf(
            "VRRVVBBV", "RYYRBYYB", "RYYRBYYB", "VRRVVBBV", "VBBVVRRV", "BYYBRYYR", "BYYBRYYR", "VBBVVRRV",
        ),
        BuildingType.BOARDWALK to listOf(
            "WWdWWdWW", "WkdWWdWk", "WWdWWdWW", "WWdWWdWW", "WWdWkdWW", "WWdWWdWW", "WkdWWdWk", "WWdWWdWW",
        ),
        BuildingType.PEBBLE_FLOOR to listOf(
            "luSlsuSl", "uSlusSlu", "SlusluSs", "lsuSluSl", "uSlsSulu", "lusluSsl", "SluSlusu", "usSlulSl",
        ),
        BuildingType.MARBLE_FLOOR to listOf(
            "VVVVVlVV", "VVVVlVVV", "VVVlVVVV", "VVlVVVVS", "VlVVVVSV", "lVVVVSVV", "VVVVSVVV", "VVVVVVVV",
        ),
        BuildingType.CHECKER_FLOOR to listOf(
            "kkVVkkVV", "kkVVkkVV", "VVkkVVkk", "VVkkVVkk", "kkVVkkVV", "kkVVkkVV", "VVkkVVkk", "VVkkVVkk",
        ),
        BuildingType.BLUESTONE_FLOOR to listOf(
            "vvvvSvvv", "vvvvSvvv", "vvvvSvvv", "SSSSSSSS", "vvSvvvvv", "vvSvvvvv", "vvSvvvvv", "SSSSSSSS",
        ),
        BuildingType.GRAVEL to listOf(
            "SsuSSsSu", "sSSusSsS", "uSsSSuSs", "SsSusSSu", "SuSsSsuS", "sSuSSsSs", "SsSsuSuS", "uSSsSsSs",
        ),
        BuildingType.MOSS_FLOOR to listOf(
            "zzGzzZzz", "zZzzGzzG", "Gzzzzzzz", "zzZzGzZz", "zGzzzzzz", "zzzGzZzG", "ZzzzzzGz", "zGzZzzzz",
        ),
        BuildingType.RAINBOW_TILE to listOf(
            "RUYGBMRU", "UYGBMRUY", "YGBMRUYG", "GBMRUYGB", "BMRUYGBM", "MRUYGBMR", "RUYGBMRU", "UYGBMRUY",
        ),
        BuildingType.STARRY_FLOOR to listOf(
            "NNNNNYNN", "NxNNNNNN", "NNNYNNxN", "NNNNNNNN", "YNNNxNNN", "NNNNNNNY", "NxNNYNNN", "NNNNNNNN",
        ),
        BuildingType.SNOW_FLOOR to listOf(
            "VVVVcVVV", "ViVVVVVi", "VVVVVVVV", "VVcVViVV", "VVVVVVVV", "iVVVVVcV", "VVViVVVV", "VcVVVVVV",
        ),
        BuildingType.BEACH_MAT to listOf(
            "BBBBBBBB", "VVVVVVVV", "BBBBBBBB", "VVVVVVVV", "BBBBBBBB", "VVVVVVVV", "BBBBBBBB", "VVVVVVVV",
        ),
        BuildingType.PETAL_CARPET to listOf(
            "LLhLLLRL", "LRLLhLLL", "LLLLLLhL", "hLLRLLLL", "LLLLLhLR", "LhLLLLLL", "LLLRLLhL", "RLLLhLLL",
        ),
        BuildingType.GOLD_FLOOR to listOf(
            "yAAayAAa", "AAAaAAAa", "AAAaAAAa", "aaaaaaaa", "yAAayAAa", "AAAaAAAa", "AAAaAAAa", "aaaaaaaa",
        ),
        BuildingType.SAKURA_FLOOR to listOf(
            "LLLLLLLL", "LLhLLLLL", "LhYhLLLL", "LLhLLLhL", "LLLLLhYh", "LLLLLLhL", "LLLLLLLL", "hLLLLLLL",
        ),
        BuildingType.AURORA_FLOOR to listOf(
            "NNgCCMmN", "NgCCMmNN", "gCCMmNNg", "CCMmNNgC", "CMmNNgCC", "MmNNgCCM", "mNNgCCMm", "NNgCCMmN",
        ),
        BuildingType.WINTER_ICE_PATH to listOf(
            "cciccicc", "icccicci", "ccicccic", "cicciccc", "ccccicci", "iccicccc", "cicccicc", "ccicciic",
        ),
        BuildingType.WINTER_WOOL_RUG to listOf(
            "RRRRRRRR", "RVRVRVRV", "RRRRRRRR", "GGGGGGGG", "GVGVGVGV", "GGGGGGGG", "RRRRRRRR", "RVRVRVRV",
        ),
        BuildingType.WINTER_SNOWFLAKE_TILE to listOf(
            "bbbVbbbb", "bVbVbVbb", "bbVVVbbb", "VVVcVVVb", "bbVVVbbb", "bVbVbVbb", "bbbVbbbb", "bbbbbbbb",
        ),
        BuildingType.WINTER_MEMBER_AURORA_RUG to listOf(
            "iiiiiiii", "igiCiMii", "iiiiiiii", "CiMiiigi", "iiiiiiii", "iMiigiCi", "iiiiiiii", "giiCiiMi",
        ),
    )

    fun has(type: BuildingType): Boolean = type in textures

    /** The texture laid on the iso diamond whose centre is [c] and width is [w]. */
    fun DrawScope.drawFloor(type: BuildingType, c: Offset, w: Float, alpha: Float = 1f, flipped: Boolean = false) {
        val rows = textures[type] ?: return
        val top = Offset(c.x, c.y - w / 4f)
        val du = Offset(w / 2f / SIZE, w / 4f / SIZE) // one cell along the upper-right edge
        val dv = Offset(-w / 2f / SIZE, w / 4f / SIZE) // one cell along the upper-left edge
        // Base colour first so the cells never show seams.
        Sprites.palette[rows[0][0]]?.let { base ->
            drawPath(Path().apply {
                moveTo(top.x, top.y)
                lineTo(top.x + du.x * SIZE, top.y + du.y * SIZE)
                lineTo(top.x + (du.x + dv.x) * SIZE, top.y + (du.y + dv.y) * SIZE)
                lineTo(top.x + dv.x * SIZE, top.y + dv.y * SIZE)
                close()
            }, base, alpha = alpha)
        }
        val grow = 1.04f // a hair larger than the cell to hide anti-aliasing gaps
        rows.forEachIndexed { v, row ->
            row.forEachIndexed { u, ch ->
                val color = Sprites.palette[ch] ?: return@forEachIndexed
                // Turned 90°: the pattern rotates a quarter turn on the tile, so stripes along one
                // edge now run along the other.
                val (a, b) = if (flipped) (SIZE - 1 - v) to u else u to v
                val o = Offset(top.x + du.x * a + dv.x * b, top.y + du.y * a + dv.y * b)
                drawPath(Path().apply {
                    moveTo(o.x, o.y)
                    lineTo(o.x + du.x * grow, o.y + du.y * grow)
                    lineTo(o.x + (du.x + dv.x) * grow, o.y + (du.y + dv.y) * grow)
                    lineTo(o.x + dv.x * grow, o.y + dv.y * grow)
                    close()
                }, color, alpha = alpha)
            }
        }
    }

    /** Shop and palette icon: the floor as a small raised slab, seen from the same angle. */
    fun DrawScope.drawFloorIcon(type: BuildingType, topLeft: Offset, size: Float, alpha: Float = 1f, flipped: Boolean = false) {
        val rows = textures[type] ?: return
        val w = size * 0.96f
        val c = Offset(topLeft.x + size / 2f, topLeft.y + size * 0.5f)
        val depth = size * 0.08f
        val base = Sprites.palette[rows[0][0]] ?: Color.Gray
        val left = lerp(base, Color.Black, 0.3f)
        val right = lerp(base, Color.Black, 0.45f)
        drawPath(Path().apply {
            moveTo(c.x - w / 2f, c.y); lineTo(c.x, c.y + w / 4f); lineTo(c.x, c.y + w / 4f + depth); lineTo(c.x - w / 2f, c.y + depth); close()
        }, left, alpha = alpha)
        drawPath(Path().apply {
            moveTo(c.x, c.y + w / 4f); lineTo(c.x + w / 2f, c.y); lineTo(c.x + w / 2f, c.y + depth); lineTo(c.x, c.y + w / 4f + depth); close()
        }, right, alpha = alpha)
        drawFloor(type, c, w, alpha, flipped)
    }
}
