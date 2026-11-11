package com.islandsurvival.app.domain

/** The island owner's hairstyle (pixel rows 0–5 of the figure). */
enum class HairStyle(private val labelText: Txt) {
    SHORT(Txt("短髮", "Short")),
    LONG(Txt("長髮", "Long")),
    PONYTAIL(Txt("馬尾", "Ponytail")),
    SPIKY(Txt("刺蝟頭", "Spiky")),
    STRAW_HAT(Txt("草帽", "Straw hat")),
    BALD(Txt("光頭", "Bald")),
    AFRO(Txt("爆炸頭", "Afro")),
    ;

    val label: String get() = labelText.toString()

}

/** Something extra on the face. */
enum class FaceExtra(private val labelText: Txt) {
    NONE(Txt("無", "None")),
    GLASSES(Txt("眼鏡", "Glasses")),
    MUSTACHE(Txt("八字鬍", "Moustache")),
    BLUSH(Txt("腮紅", "Blush")),
    ;

    val label: String get() = labelText.toString()

}

/** A colour choice: a sprite-palette letter and its name. */
data class AvatarColour(val key: Char, private val labelText: Txt) {
    val label: String get() = labelText.toString()
}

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
            AvatarColour('k', Txt("黑", "Black")), AvatarColour('d', Txt("深棕", "Dark brown")), AvatarColour('T', Txt("棕", "Brown")), AvatarColour('H', Txt("金", "Blond")),
            AvatarColour('R', Txt("紅", "Red")), AvatarColour('M', Txt("紫", "Purple")), AvatarColour('C', Txt("藍", "Blue")), AvatarColour('l', Txt("銀白", "Silver")),
        )
        val SKINS = listOf(AvatarColour('o', Txt("白皙", "Fair")), AvatarColour('u', Txt("自然", "Natural")), AvatarColour('O', Txt("健康", "Tan")), AvatarColour('W', Txt("小麥", "Olive")), AvatarColour('w', Txt("深", "Deep")))
        val SHIRTS = listOf(
            AvatarColour('B', Txt("藍", "Blue")), AvatarColour('R', Txt("紅", "Red")), AvatarColour('G', Txt("綠", "Green")), AvatarColour('Y', Txt("黃", "Yellow")),
            AvatarColour('M', Txt("紫", "Purple")), AvatarColour('V', Txt("白", "White")), AvatarColour('h', Txt("粉紅", "Pink")), AvatarColour('Q', Txt("薄荷", "Mint")),
        )
        val PANTS = listOf(AvatarColour('N', Txt("深藍", "Navy")), AvatarColour('K', Txt("灰黑", "Charcoal")), AvatarColour('D', Txt("咖啡", "Coffee")), AvatarColour('b', Txt("淺藍", "Light blue")), AvatarColour('S', Txt("灰", "Grey")))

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
