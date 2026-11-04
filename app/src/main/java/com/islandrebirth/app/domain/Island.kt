package com.islandrebirth.app.domain

data class Tile(val x: Int, val y: Int)

enum class BuildingType(
    val label: String,
    val cost: Int,
    val removable: Boolean = true,
    val purchasable: Boolean = true,
    /** Level needed to buy it (shop items only). */
    val unlockLevel: Int = 1,
    /** Premium items are bought with diamonds instead of coins. */
    val diamondCost: Int = 0,
    /** Only members (月卡) can buy it. */
    val subscriberOnly: Boolean = false,
) {
    HUT("島主小屋", 0, removable = false, purchasable = false),

    // Shop, in unlock order (Lv1 → Lv100). Coin prices grow with the level.
    PATH("石板路", 5),
    SAND_PATH("沙土小徑", 6),
    WOOD_FLOOR("木地板", 10),
    FENCE("木柵欄", 8),
    ROCK("岩石", 10),
    MUSHROOM("蘑菇", 12),
    FLOWERS("花圃", 15),
    BUSH("灌木叢", 15),
    PALM("椰子樹", 20),
    PINE("松樹", 25, unlockLevel = 2),
    SUNFLOWER("向日葵", 28, unlockLevel = 2),
    BENCH("長椅", 30, unlockLevel = 2),
    HAY("乾草堆", 35, unlockLevel = 2),
    GRASS_MAT("草皮地墊", 12, unlockLevel = 2),
    LAMP("路燈", 40, unlockLevel = 3),
    MAILBOX("信箱", 45, unlockLevel = 3),
    BARREL("木桶", 50, unlockLevel = 3),
    STONE_TILE("石磚地", 20, unlockLevel = 3),
    PICNIC_TABLE("野餐桌", 55, unlockLevel = 3),
    CRATE("木箱", 60, unlockLevel = 4),
    SCARECROW("稻草人", 70, unlockLevel = 4),
    TENT("帳篷", 80, unlockLevel = 4),
    BRICK_FLOOR("紅磚地", 25, unlockLevel = 4),
    CHERRY("櫻花樹", 110, unlockLevel = 5),
    WELL("水井", 120, unlockLevel = 5),
    POND("小池塘", 130, unlockLevel = 5),
    PARASOL("遮陽傘", 90, unlockLevel = 5),
    VEGGIE("菜園", 140, unlockLevel = 6),
    BIRDHOUSE("鳥屋", 150, unlockLevel = 6),
    MOSAIC_FLOOR("花磚地", 45, unlockLevel = 6),
    SWING("鞦韆", 180, unlockLevel = 7),
    FOUNTAIN("噴水池", 220, unlockLevel = 7),
    ROCKING_CHAIR("搖椅", 160, unlockLevel = 7),
    CART("手推車", 240, unlockLevel = 8),
    BEEHIVE("蜂箱", 260, unlockLevel = 8),
    PUMPKIN("南瓜田", 280, unlockLevel = 9),
    STATUE("石像", 320, unlockLevel = 9),
    HAMMOCK("吊床", 260, unlockLevel = 9),
    GAZEBO("涼亭", 400, unlockLevel = 10),
    COTTAGE("小木屋", 450, unlockLevel = 10),
    BANYAN("榕樹", 420, unlockLevel = 11),
    STALL("市集攤位", 480, unlockLevel = 11),
    BAMBOO("竹林", 450, unlockLevel = 12),
    DOCK("碼頭", 560, unlockLevel = 12),
    TORII("鳥居", 600, unlockLevel = 13),
    GREENHOUSE("溫室", 650, unlockLevel = 13),
    SAILBOAT("小帆船", 750, unlockLevel = 14),
    CLOCKTOWER("鐘塔", 800, unlockLevel = 14),
    ARCH("彩虹拱門", 900, unlockLevel = 15),
    CASTLE_TOWER("城堡塔樓", 1000, unlockLevel = 15),
    HOT_SPRING("溫泉", 1100, unlockLevel = 16),
    PAGODA("寶塔", 1400, unlockLevel = 17),
    TREEHOUSE("樹屋", 1700, unlockLevel = 18),
    OBSERVATORY("天文台", 1900, unlockLevel = 19),
    PALACE("島嶼宮殿", 2500, unlockLevel = 20),
    WORLD_TREE("世界樹", 3000, unlockLevel = 20),
    // Lv21 → Lv100: something new at every level (generated from docs/PLAN.md's table).
    APPLE_TREE("蘋果樹", 3850, unlockLevel = 21),
    BARN("紅色穀倉", 4130, unlockLevel = 22),
    LAVENDER("薰衣草田", 4410, unlockLevel = 23),
    SILO("穀倉塔", 4700, unlockLevel = 24),
    FARM_FLAG("農場旗", 4700, unlockLevel = 24),
    GOLDEN_APPLE("金蘋果樹", 5000, unlockLevel = 25),
    MILL_HOUSE("磨坊小屋", 5300, unlockLevel = 26),
    TULIP_BED("鬱金香花圃", 5610, unlockLevel = 27),
    WATER_TOWER("水塔", 5930, unlockLevel = 28),
    HONEY_STALL("蜂蜜攤", 5930, unlockLevel = 28),
    FARM_POND("農場水塘", 6250, unlockLevel = 29),
    HARVEST_STATUE("豐收女神像", 6570, unlockLevel = 30),
    HARBOR_LAMP("港口燈", 6900, unlockLevel = 31),
    FISH_HOUSE("漁夫小屋", 7240, unlockLevel = 32),
    SEA_SHRINE("海神祠", 7580, unlockLevel = 33),
    FISHING_BOAT("漁船", 7930, unlockLevel = 34),
    PEARL_FOUNTAIN("珍珠噴泉", 8280, unlockLevel = 35),
    HARBOR_TOWER("港口塔", 8640, unlockLevel = 36),
    NAVY_FLAG("航海旗", 9000, unlockLevel = 37),
    SEAFOOD_STALL("海鮮攤", 9370, unlockLevel = 38),
    CORAL_REEF("珊瑚礁", 9370, unlockLevel = 38),
    COCONUT_GROVE("椰林", 9740, unlockLevel = 39),
    MERMAID_STATUE("美人魚雕像", 10120, unlockLevel = 40),
    CAPTAIN_HOUSE("船長宅邸", 10120, unlockLevel = 40),
    STONE_LANTERN("石燈籠", 10500, unlockLevel = 41),
    TEA_HOUSE("茶屋", 10890, unlockLevel = 42),
    RED_MAPLE("紅楓", 11280, unlockLevel = 43),
    ZEN_GARDEN("枯山水", 11670, unlockLevel = 44),
    KOI_BANNER("鯉魚旗", 11670, unlockLevel = 44),
    SAKURA_GATE("櫻花鳥居", 12070, unlockLevel = 45),
    FIVE_STORY("五重塔", 12480, unlockLevel = 46),
    BONSAI("盆景松", 12890, unlockLevel = 47),
    IRIS_BED("菖蒲花圃", 13300, unlockLevel = 48),
    MOON_GATE("月門", 13300, unlockLevel = 48),
    BELL_TOWER("鐘樓", 13720, unlockLevel = 49),
    JIZO_STATUE("地藏石像", 14140, unlockLevel = 50),
    GOLD_PAVILION("金閣", 14140, unlockLevel = 50),
    MUSHROOM_HOUSE("蘑菇屋", 14570, unlockLevel = 51),
    ELF_TREE("精靈樹", 15000, unlockLevel = 52),
    FIREFLY_LAMP("螢火蟲燈", 15430, unlockLevel = 53),
    MOSS_STONE("苔石", 15870, unlockLevel = 54),
    FAIRY_RING("精靈花環", 15870, unlockLevel = 54),
    UNICORN_SPRING("獨角獸泉", 16320, unlockLevel = 55),
    OWL_TOWER("貓頭鷹塔", 16760, unlockLevel = 56),
    ANCIENT_OAK("古橡樹", 17210, unlockLevel = 57),
    VINE_ARCH("藤蔓拱門", 17670, unlockLevel = 58),
    DRUID_STATUE("德魯伊像", 17670, unlockLevel = 58),
    SPIRIT_CRYSTAL("森靈水晶", 18130, unlockLevel = 59),
    TREE_SHRINE("樹靈祠", 18590, unlockLevel = 60),
    SANDSTONE_HOUSE("砂岩屋", 19060, unlockLevel = 61),
    DATE_PALM("棗椰樹", 19530, unlockLevel = 62),
    OBELISK("方尖碑", 20000, unlockLevel = 63),
    OASIS("綠洲", 20480, unlockLevel = 64),
    DESERT_TENT("沙漠帳篷", 20480, unlockLevel = 64),
    SPHINX("獅身人面像", 20960, unlockLevel = 65),
    MINARET("宣禮塔", 21450, unlockLevel = 66),
    CACTUS_GARDEN("仙人掌花園", 21940, unlockLevel = 67),
    SUN_GATE("太陽門", 22430, unlockLevel = 68),
    SCARAB_BANNER("聖甲蟲旗", 22430, unlockLevel = 68),
    AMBER_CRYSTAL("琥珀晶", 22930, unlockLevel = 69),
    PHARAOH_SHRINE("法老神殿", 23430, unlockLevel = 70),
    CARAVAN_LAMP("商隊燈", 23430, unlockLevel = 70),
    SNOW_CABIN("雪屋", 23930, unlockLevel = 71),
    SNOW_PINE("雪松", 24440, unlockLevel = 72),
    ICE_LAMP("冰晶燈", 24950, unlockLevel = 73),
    FROZEN_LAKE("冰湖", 25460, unlockLevel = 74),
    ICE_BANNER("冰原旗", 25460, unlockLevel = 74),
    ICE_QUEEN("冰雪女王像", 25980, unlockLevel = 75),
    ICE_TOWER("冰塔", 26500, unlockLevel = 76),
    FROST_CRYSTAL("霜晶", 27030, unlockLevel = 77),
    AURORA_GATE("極光門", 27560, unlockLevel = 78),
    SNOWMAN_STATUE("雪人像", 27560, unlockLevel = 78),
    SNOW_SHRINE("雪神祠", 28090, unlockLevel = 79),
    FROST_TREE("冰霜樹", 28620, unlockLevel = 80),
    COCOA_STALL("熱可可攤", 28620, unlockLevel = 80),
    CLOUD_HOUSE("雲朵屋", 29160, unlockLevel = 81),
    MAGIC_LAMP("魔法燈", 29700, unlockLevel = 82),
    SKY_TREE("天空樹", 30250, unlockLevel = 83),
    WIZARD_TOWER("巫師塔", 30790, unlockLevel = 84),
    RUNE_STONE("符文石", 30790, unlockLevel = 84),
    WYVERN_STATUE("飛龍雕像", 31350, unlockLevel = 85),
    STAR_POOL("星光池", 31900, unlockLevel = 86),
    MANA_CRYSTAL("魔力水晶", 32460, unlockLevel = 87),
    PORTAL("傳送門", 33020, unlockLevel = 88),
    MAGIC_BANNER("魔法旗", 33020, unlockLevel = 88),
    SKY_SHRINE("天空神殿", 33580, unlockLevel = 89),
    FLOATING_GARDEN("浮空花園", 34150, unlockLevel = 90),
    MOON_HOUSE("月光屋", 34720, unlockLevel = 91),
    STAR_TREE("星之樹", 35300, unlockLevel = 92),
    COMET_LAMP("彗星燈", 35870, unlockLevel = 93),
    GALAXY_TOWER("銀河塔", 36450, unlockLevel = 94),
    STARDUST_BED("星塵花圃", 36450, unlockLevel = 94),
    CELESTIAL_STATUE("天神像", 37040, unlockLevel = 95),
    NEBULA_POOL("星雲池", 37620, unlockLevel = 96),
    COSMIC_CRYSTAL("宇宙水晶", 38210, unlockLevel = 97),
    ETERNAL_GATE("永恆之門", 38810, unlockLevel = 98),
    LEGEND_BANNER("傳說旗", 38810, unlockLevel = 98),
    TEMPLE_OF_STARS("星辰聖殿", 39400, unlockLevel = 99),
    HEART_OF_ISLAND("島之心", 40000, unlockLevel = 100),
    ETERNAL_TREE("永恆之樹", 40000, unlockLevel = 100),

    // Premium (diamonds). Removing one puts it back in the collection instead of refunding.
    UNICORN("獨角獸雕像", 0, unlockLevel = 3, diamondCost = 30),
    GOLD_STATUE("黃金雕像", 0, unlockLevel = 6, diamondCost = 50),
    AURORA_LAMP("極光燈", 0, unlockLevel = 8, diamondCost = 40),
    PHOENIX("鳳凰巢", 0, unlockLevel = 12, diamondCost = 80),
    STAR_TOWER("星辰塔", 0, unlockLevel = 18, diamondCost = 120),
    // Diamond-only collection: one every 2 levels up to Lv100.
    CRYSTAL_ROSE("水晶玫瑰", 0, unlockLevel = 2, diamondCost = 20),
    RUBY_TREE("紅寶石樹", 0, unlockLevel = 4, diamondCost = 30),
    SAPPHIRE_LAMP("藍寶石燈", 0, unlockLevel = 6, diamondCost = 30),
    EMERALD_STATUE("翡翠雕像", 0, unlockLevel = 8, diamondCost = 40),
    AMETHYST_TOWER("紫晶塔", 0, unlockLevel = 10, diamondCost = 40),
    TOPAZ_FOUNTAIN("黃玉噴泉", 0, unlockLevel = 12, diamondCost = 40),
    PEARL_GATE("珍珠門", 0, unlockLevel = 14, diamondCost = 50),
    OPAL_CLUSTER("蛋白石晶簇", 0, unlockLevel = 16, diamondCost = 50),
    JADE_SHRINE("玉之祠", 0, unlockLevel = 18, diamondCost = 60),
    DIAMOND_BANNER("鑽石旗", 0, unlockLevel = 20, diamondCost = 60),
    GOLDEN_HOUSE("黃金小屋", 0, unlockLevel = 22, diamondCost = 60),
    SILVER_TREE("白銀樹", 0, unlockLevel = 24, diamondCost = 70),
    ROYAL_LAMP("皇家燈台", 0, unlockLevel = 26, diamondCost = 70),
    KNIGHT_STATUE("騎士雕像", 0, unlockLevel = 28, diamondCost = 80),
    ROYAL_TOWER("皇家塔樓", 0, unlockLevel = 30, diamondCost = 80),
    ROYAL_BATH("皇家浴池", 0, unlockLevel = 32, diamondCost = 80),
    TRIUMPH_ARCH("凱旋門", 0, unlockLevel = 34, diamondCost = 90),
    CROWN_CRYSTAL("王冠水晶", 0, unlockLevel = 36, diamondCost = 90),
    ROYAL_CHAPEL("皇家禮拜堂", 0, unlockLevel = 38, diamondCost = 100),
    ROYAL_BANNER("皇家旗幟", 0, unlockLevel = 40, diamondCost = 100),
    FAIRY_HOUSE("妖精小屋", 0, unlockLevel = 42, diamondCost = 100),
    MOONLIGHT_TREE("月光樹", 0, unlockLevel = 44, diamondCost = 110),
    WISH_LAMP("許願燈", 0, unlockLevel = 46, diamondCost = 110),
    ANGEL_STATUE("天使雕像", 0, unlockLevel = 48, diamondCost = 120),
    ARCHMAGE_TOWER("大法師塔", 0, unlockLevel = 50, diamondCost = 120),
    WISHING_POOL("許願池", 0, unlockLevel = 52, diamondCost = 120),
    RAINBOW_GATE("彩虹之門", 0, unlockLevel = 54, diamondCost = 130),
    PHOENIX_STONE("鳳凰晶石", 0, unlockLevel = 56, diamondCost = 130),
    CLOUD_TEMPLE("雲上神殿", 0, unlockLevel = 58, diamondCost = 140),
    UNICORN_BANNER("獨角獸旗", 0, unlockLevel = 60, diamondCost = 140),
    CANDY_HOUSE("糖果屋", 0, unlockLevel = 62, diamondCost = 140),
    COTTON_CANDY_TREE("棉花糖樹", 0, unlockLevel = 64, diamondCost = 150),
    FESTIVAL_LANTERN("花燈", 0, unlockLevel = 66, diamondCost = 150),
    TEDDY_STATUE("泰迪熊雕像", 0, unlockLevel = 68, diamondCost = 160),
    TOY_TOWER("玩具塔", 0, unlockLevel = 70, diamondCost = 160),
    CHOCOLATE_POOL("巧克力池", 0, unlockLevel = 72, diamondCost = 160),
    CAKE_ARCH("蛋糕拱門", 0, unlockLevel = 74, diamondCost = 170),
    SUGAR_CRYSTAL("冰糖晶", 0, unlockLevel = 76, diamondCost = 170),
    DESSERT_TEMPLE("甜點神殿", 0, unlockLevel = 78, diamondCost = 180),
    CARNIVAL_BANNER("嘉年華旗", 0, unlockLevel = 80, diamondCost = 180),
    DRAGON_NEST("龍之巢", 0, unlockLevel = 82, diamondCost = 180),
    DRAGON_TREE("龍血樹", 0, unlockLevel = 84, diamondCost = 190),
    DRAGON_LAMP("龍火燈", 0, unlockLevel = 86, diamondCost = 190),
    DRAGON_KING("龍王像", 0, unlockLevel = 88, diamondCost = 200),
    DRAGON_TOWER("龍塔", 0, unlockLevel = 90, diamondCost = 200),
    DRAGON_SPRING("龍泉", 0, unlockLevel = 92, diamondCost = 200),
    DRAGON_GATE("龍門", 0, unlockLevel = 94, diamondCost = 210),
    DRAGON_PEARL("龍珠", 0, unlockLevel = 96, diamondCost = 210),
    DRAGON_TEMPLE("龍神殿", 0, unlockLevel = 98, diamondCost = 220),
    DRAGON_BANNER("龍旗", 0, unlockLevel = 100, diamondCost = 220),

    // Members only (月卡).
    MEMBER_TEMPLE("會員神殿", 500, subscriberOnly = true),
    MEMBER_GARDEN("會員花園", 500, subscriberOnly = true),

    // Daily chest (drift items)
    SHELL("貝殼", 0, purchasable = false),
    STARFISH("海星", 0, purchasable = false),
    CRAB("螃蟹", 0, purchasable = false),
    BOTTLE("漂流瓶", 0, purchasable = false),
    FLAG("小旗子", 0, purchasable = false),
    SANDCASTLE("沙堡", 0, purchasable = false),

    // Streak milestones
    CAMPFIRE("營火", 0, purchasable = false),
    LIGHTHOUSE("燈塔", 0, purchasable = false),
    WINDMILL("風車", 0, purchasable = false),
    ;

    /** Owned in the collection and placed from it instead of being bought. */
    val collectible: Boolean get() = !purchasable && removable

    val premium: Boolean get() = diamondCost > 0

    /** Removing it puts it back in the collection (drift items, milestones, premium items). */
    val returnsToCollection: Boolean get() = collectible || premium
}

data class PlacedBuilding(val id: Long, val type: BuildingType, val x: Int, val y: Int)

enum class PlaceCheck(val message: String) {
    OK("OK"),
    OUT_OF_BOUNDS("這裡還不是你的領土"),
    OCCUPIED("這格已經有建築"),
    DAMAGED_TILE("這塊地燒焦了，先修復才能建造"),
    NOT_ENOUGH_COINS("金幣不足"),
    NOT_ENOUGH_DIAMONDS("鑽石不足"),
    MEMBERS_ONLY("會員限定：開通月卡才能購買"),
    NOT_PURCHASABLE("這個建築不能購買"),
    NOT_REMOVABLE("島主小屋不能移除"),
    NOT_DAMAGED("這塊地沒有受損"),
    LOCKED("等級不夠，還沒解鎖"),
    NOT_IN_COLLECTION("收藏裡沒有這個了"),
}

object IslandRules {
    /** Side of the starting island. It sits in the middle of the world, at [START_MIN]..[START_MAX]. */
    const val SIZE = 5
    const val START_MIN = 2
    const val START_MAX = START_MIN + SIZE - 1
    /** Repairing a scorched tile costs coins and diamonds, more with a valuable building on it. */
    const val REPAIR_MIN_COINS = 10
    const val REPAIR_MAX_COINS = 50
    const val REPAIR_MIN_DIAMONDS = 5
    const val REPAIR_MAX_DIAMONDS = 10
    val HUT_START = Tile(4, 4)

    fun inBounds(x: Int, y: Int): Boolean = x in START_MIN..START_MAX && y in START_MIN..START_MAX

    /** On the player's land: the owned tiles when known, otherwise the starting 5×5. */
    fun onLand(x: Int, y: Int, land: Set<Tile>?): Boolean = land?.contains(Tile(x, y)) ?: inBounds(x, y)

    private fun occupied(x: Int, y: Int, buildings: List<PlacedBuilding>, ignoreId: Long?): Boolean =
        buildings.any { it.id != ignoreId && it.x == x && it.y == y }

    fun checkPlace(
        type: BuildingType,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        coins: Int,
        level: Int = Int.MAX_VALUE,
        land: Set<Tile>? = null,
        diamonds: Int = Int.MAX_VALUE,
        subscribed: Boolean = true,
    ): PlaceCheck = when {
        !type.purchasable -> PlaceCheck.NOT_PURCHASABLE
        type.subscriberOnly && !subscribed -> PlaceCheck.MEMBERS_ONLY
        level < type.unlockLevel -> PlaceCheck.LOCKED
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        coins < type.cost -> PlaceCheck.NOT_ENOUGH_COINS
        diamonds < type.diamondCost -> PlaceCheck.NOT_ENOUGH_DIAMONDS
        else -> PlaceCheck.OK
    }

    /** Placing anything from the collection (bag) costs nothing but one copy of it. */
    fun checkPlaceCollected(
        type: BuildingType,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        owned: Int,
        land: Set<Tile>? = null,
    ): PlaceCheck = when {
        !type.removable -> PlaceCheck.NOT_PURCHASABLE
        owned <= 0 -> PlaceCheck.NOT_IN_COLLECTION
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        else -> PlaceCheck.OK
    }

    /** Moving an owned building is always free. */
    fun checkMove(
        building: PlacedBuilding,
        x: Int,
        y: Int,
        buildings: List<PlacedBuilding>,
        damaged: Set<Tile>,
        land: Set<Tile>? = null,
    ): PlaceCheck = when {
        !onLand(x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, building.id) -> PlaceCheck.OCCUPIED
        Tile(x, y) in damaged -> PlaceCheck.DAMAGED_TILE
        else -> PlaceCheck.OK
    }

    fun checkRemove(building: PlacedBuilding): PlaceCheck =
        if (building.type.removable) PlaceCheck.OK else PlaceCheck.NOT_REMOVABLE

    /** Shop items refund half; collected and premium items go back to the collection instead. */
    fun removeRefund(type: BuildingType): Int = if (type.returnsToCollection) 0 else type.cost / 2

    data class RepairCost(val coins: Int, val diamonds: Int) {
        override fun toString() = "$coins 金幣 + $diamonds 鑽石"
    }

    /** 0 = bare land … 1 = the most valuable buildings. */
    private fun repairValue(building: BuildingType?): Float = when {
        building == null -> 0f
        building.premium -> 1f
        building == BuildingType.HUT -> 0.4f
        !building.purchasable -> 0.2f // drift items, streak milestones
        else -> (building.unlockLevel - 1f) / (Progression.MAX_LEVEL - 1)
    }

    /**
     * Repairing a tile costs 10–50 coins plus 5–10 diamonds, by what stands on it: bare land is
     * the cheapest (10 + 5), shop buildings rise with their unlock level, diamond buildings cost
     * the most (50 + 10). Members pay half of each (rounded up).
     */
    fun repairCost(building: BuildingType?, subscribed: Boolean = false): RepairCost {
        val v = repairValue(building).coerceIn(0f, 1f)
        val coins = REPAIR_MIN_COINS + Math.round((REPAIR_MAX_COINS - REPAIR_MIN_COINS) * v)
        val diamonds = REPAIR_MIN_DIAMONDS + Math.round((REPAIR_MAX_DIAMONDS - REPAIR_MIN_DIAMONDS) * v)
        return if (subscribed) RepairCost((coins + 1) / 2, (diamonds + 1) / 2) else RepairCost(coins, diamonds)
    }

    fun checkRepair(tile: Tile, damaged: Set<Tile>, coins: Int, diamonds: Int, cost: RepairCost): PlaceCheck = when {
        tile !in damaged -> PlaceCheck.NOT_DAMAGED
        coins < cost.coins -> PlaceCheck.NOT_ENOUGH_COINS
        diamonds < cost.diamonds -> PlaceCheck.NOT_ENOUGH_DIAMONDS
        else -> PlaceCheck.OK
    }

    fun allTiles(): List<Tile> = (START_MIN..START_MAX).flatMap { y -> (START_MIN..START_MAX).map { x -> Tile(x, y) } }
}

object Progression {
    const val MAX_LEVEL = 100
    const val XP_BASE = 60
    const val XP_EXPONENT = 1.3

    /**
     * XP from [level] to the next: 60·L^1.3 → 60, 148, 250, 364, 486 ...
     * The first level comes after one 30-minute session; later ones grow a little faster than linear.
     */
    fun xpToNext(level: Int): Int = Math.round(XP_BASE * Math.pow(level.toDouble(), XP_EXPONENT)).toInt()

    /** Total XP needed to reach [level]: L1=0, L2=60, L3=208, L4=458, L5=822, L10=4617 ... */
    fun xpForLevel(level: Int): Int = (1 until level).sumOf { xpToNext(it) }

    fun levelFor(xp: Int): Int {
        var level = 1
        var total = 0
        while (level < MAX_LEVEL && total + xpToNext(level) <= xp) {
            total += xpToNext(level)
            level++
        }
        return level
    }

    /** Progress inside the current level in [0, 1). */
    fun progress(xp: Int): Float {
        val level = levelFor(xp)
        if (level >= MAX_LEVEL) return 1f
        val base = xpForLevel(level)
        val next = xpForLevel(level + 1)
        return (xp - base).toFloat() / (next - base)
    }
}
