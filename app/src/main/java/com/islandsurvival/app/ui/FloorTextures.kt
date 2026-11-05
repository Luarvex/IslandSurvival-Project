package com.islandsurvival.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.islandsurvival.app.domain.BuildingType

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
    fun DrawScope.drawFloor(type: BuildingType, c: Offset, w: Float, alpha: Float = 1f) {
        val bmp = bitmapOf(type) ?: return
        // The 8×8 texture lies on the diamond: one cell steps (w/16, w/32) along the upper-right
        // edge and (−w/16, w/32) along the upper-left edge, from the diamond's top corner. One
        // skewed image instead of 64 little paths a tile; unfiltered, so the pixels stay sharp.
        val m = matrix.apply {
            reset()
            values[androidx.compose.ui.graphics.Matrix.ScaleX] = w / 2f / SIZE
            values[androidx.compose.ui.graphics.Matrix.SkewY] = w / 4f / SIZE
            values[androidx.compose.ui.graphics.Matrix.SkewX] = -w / 2f / SIZE
            values[androidx.compose.ui.graphics.Matrix.ScaleY] = w / 4f / SIZE
            values[androidx.compose.ui.graphics.Matrix.TranslateX] = c.x
            values[androidx.compose.ui.graphics.Matrix.TranslateY] = c.y - w / 4f
        }
        withTransform({ transform(m) }) {
            drawImage(
                bmp,
                srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                srcSize = androidx.compose.ui.unit.IntSize(SIZE, SIZE),
                dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                dstSize = androidx.compose.ui.unit.IntSize(SIZE, SIZE),
                alpha = alpha,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
            )
        }
    }

    /** Reused for every floor drawn (drawing happens on one thread at a time). */
    private val matrix = androidx.compose.ui.graphics.Matrix()

    /** Each texture drawn once into an 8×8 bitmap; empty cells take the base colour. */
    private val bitmaps = java.util.concurrent.ConcurrentHashMap<BuildingType, androidx.compose.ui.graphics.ImageBitmap>()

    fun bitmapOf(type: BuildingType): androidx.compose.ui.graphics.ImageBitmap? {
        bitmaps[type]?.let { return it }
        val rows = textures[type] ?: return null
        val base = Sprites.palette[rows[0][0]] ?: Color.Gray
        val bmp = androidx.compose.ui.graphics.ImageBitmap(SIZE, SIZE)
        val canvas = androidx.compose.ui.graphics.Canvas(bmp)
        val paint = androidx.compose.ui.graphics.Paint()
        for (v in 0 until SIZE) for (u in 0 until SIZE) {
            // Row v runs along the upper-left edge, column u along the upper-right edge.
            paint.color = rows.getOrNull(v)?.getOrNull(u)?.let { Sprites.palette[it] } ?: base
            canvas.drawRect(u.toFloat(), v.toFloat(), u + 1f, v + 1f, paint)
        }
        bitmaps[type] = bmp
        return bmp
    }

    /** Shop and palette icon: the floor as a small raised slab, seen from the same angle. */
    fun DrawScope.drawFloorIcon(type: BuildingType, topLeft: Offset, size: Float, alpha: Float = 1f) {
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
        drawFloor(type, c, w, alpha)
    }
}
