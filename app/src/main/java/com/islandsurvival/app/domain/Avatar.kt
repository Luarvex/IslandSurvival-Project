package com.islandsurvival.app.domain

/** The island owner's hairstyle (pixel rows 0–5 of the figure). */
enum class HairStyle(val label: String) {
    SHORT("短髮"),
    LONG("長髮"),
    PONYTAIL("馬尾"),
    SPIKY("刺蝟頭"),
    STRAW_HAT("草帽"),
    BALD("光頭"),
    AFRO("爆炸頭"),
}

/** Something extra on the face. */
enum class FaceExtra(val label: String) {
    NONE("無"),
    GLASSES("眼鏡"),
    MUSTACHE("八字鬍"),
    BLUSH("腮紅"),
}

/** A colour choice: a sprite-palette letter and its name. */
data class AvatarColour(val key: Char, val label: String)

/**
 * The island owner (主角) walking on the island, as the player dressed them (設定 → 我的島).
 * Colours are sprite-palette letters, so the figure draws like every other sprite.
 */
data class Avatar(
    val hair: HairStyle = HairStyle.SHORT,
    val hairColour: Char = 'd',
    val skin: Char = 'o',
    val shirt: Char = 'B',
    val pants: Char = 'N',
    val extra: FaceExtra = FaceExtra.NONE,
) {
    fun encode(): String = listOf(hair.name, hairColour, skin, shirt, pants, extra.name).joinToString(",")

    companion object {
        val HAIR_COLOURS = listOf(
            AvatarColour('k', "黑"), AvatarColour('d', "深棕"), AvatarColour('T', "棕"), AvatarColour('H', "金"),
            AvatarColour('R', "紅"), AvatarColour('M', "紫"), AvatarColour('C', "藍"), AvatarColour('l', "銀白"),
        )
        val SKINS = listOf(AvatarColour('o', "白皙"), AvatarColour('u', "自然"), AvatarColour('O', "健康"), AvatarColour('W', "小麥"), AvatarColour('w', "深"))
        val SHIRTS = listOf(
            AvatarColour('B', "藍"), AvatarColour('R', "紅"), AvatarColour('G', "綠"), AvatarColour('Y', "黃"),
            AvatarColour('M', "紫"), AvatarColour('V', "白"), AvatarColour('h', "粉紅"), AvatarColour('Q', "薄荷"),
        )
        val PANTS = listOf(AvatarColour('N', "深藍"), AvatarColour('K', "灰黑"), AvatarColour('D', "咖啡"), AvatarColour('b', "淺藍"), AvatarColour('S', "灰"))

        fun decode(s: String?): Avatar {
            val p = s?.split(',') ?: return Avatar()
            if (p.size < 6) return Avatar()
            fun pick(c: String, from: List<AvatarColour>, default: Char) = c.singleOrNull()?.takeIf { ch -> from.any { it.key == ch } } ?: default
            return Avatar(
                hair = runCatching { HairStyle.valueOf(p[0]) }.getOrDefault(HairStyle.SHORT),
                hairColour = pick(p[1], HAIR_COLOURS, 'd'),
                skin = pick(p[2], SKINS, 'o'),
                shirt = pick(p[3], SHIRTS, 'B'),
                pants = pick(p[4], PANTS, 'N'),
                extra = runCatching { FaceExtra.valueOf(p[5]) }.getOrDefault(FaceExtra.NONE),
            )
        }

        fun random(r: kotlin.random.Random = kotlin.random.Random.Default) = Avatar(
            hair = HairStyle.entries.random(r),
            hairColour = HAIR_COLOURS.random(r).key,
            skin = SKINS.random(r).key,
            shirt = SHIRTS.random(r).key,
            pants = PANTS.random(r).key,
            extra = FaceExtra.entries.random(r),
        )

        /**
         * The figure, 10×12, in placeholder letters: 1 hair, 2 skin, 3 shirt, 4 pants; k eyes and shoes.
         * Rows 0–5 are the head (they change with the hairstyle), 6–11 the body.
         */
        private val BODY = listOf(
            "..333333..",
            ".23333332.",
            ".23333332.",
            "..444444..",
        )
        private val LEGS_A = listOf("..44..44..", "..kk..kk..")
        private val LEGS_B = listOf("...44.44..", "...kk.kk..")

        private fun head(style: HairStyle): List<String> = when (style) {
            HairStyle.SHORT -> listOf("...1111...", "..111111..", "..122221..", "..2k22k2..", "..222222..", "...2222...")
            HairStyle.LONG -> listOf("...1111...", "..111111..", ".11222211.", ".12k22k21.", ".12222221.", ".1.2222.1.")
            HairStyle.PONYTAIL -> listOf("...1111...", "..1111111.", "..1222211.", "..2k22k2.1", "..222222.1", "...2222...")
            HairStyle.SPIKY -> listOf("..1.11.1..", "..111111..", "..122221..", "..2k22k2..", "..222222..", "...2222...")
            HairStyle.STRAW_HAT -> listOf("...YYYY...", ".YYYYYYYY.", "..122221..", "..2k22k2..", "..222222..", "...2222...")
            HairStyle.BALD -> listOf("..........", "...2222...", "..222222..", "..2k22k2..", "..222222..", "...2222...")
            HairStyle.AFRO -> listOf(".11111111.", "1111111111", "1112222111", ".12k22k21.", "..222222..", "...2222...")
        }

        /** The finished rows in sprite-palette letters; [step] is the second walking frame. */
        fun rows(a: Avatar, step: Boolean = false): List<String> {
            val face = head(a.hair).toMutableList()
            when (a.extra) {
                FaceExtra.NONE -> Unit
                // Rims around the eyes (not a solid bar across the face).
                FaceExtra.GLASSES -> face[3] = face[3].replace("2k22k2", "vkvvkv")
                FaceExtra.MUSTACHE -> face[4] = face[4].replace("222222", "211112")
                FaceExtra.BLUSH -> face[4] = face[4].replace("222222", "r2222r")
            }
            return (face + BODY + if (step) LEGS_B else LEGS_A).map { row ->
                row.map { ch ->
                    when (ch) {
                        '1' -> a.hairColour
                        '2' -> a.skin
                        '3' -> a.shirt
                        '4' -> a.pants
                        else -> ch
                    }
                }.joinToString("")
            }
        }
    }
}
