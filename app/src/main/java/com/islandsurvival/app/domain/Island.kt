package com.islandsurvival.app.domain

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
    /** Seasonal buildings are only sold while their season is open. */
    val season: Season? = null,
    /** Tiles per side: 1, or 2 for a big building that covers 2×2 tiles (0.58.0). */
    val size: Int = 1,
) {
    HUT("島主小屋", 0, removable = false, purchasable = false),

    // Shop, in unlock order (Lv1 → Lv100). Coin prices grow with the level.
    PATH("石板路", 5),
    SAND_PATH("沙土小徑", 6),
    WOOD_FLOOR("木地板", 10),
    FENCE("木柵欄（╲）", 8),
    FENCE_Y("木柵欄（╱）", 8),
    FENCE_CORNER_TOP("木柵欄轉角（上）", 10),
    FENCE_CORNER_BOTTOM("木柵欄轉角（下）", 10),
    FENCE_CORNER_LEFT("木柵欄轉角（左）", 10),
    FENCE_CORNER_RIGHT("木柵欄轉角（右）", 10),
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

    // 1.0: 80 more coin buildings across Lv1–Lv100.
    WOOD_CHAIR("木椅", 50, unlockLevel = 1),
    BOARDWALK("木棧道", 100, unlockLevel = 2),
    ROSE_BUSH("玫瑰叢", 240, unlockLevel = 4),
    PHONE_BOOTH("電話亭", 330, unlockLevel = 5),
    BAKERY("麵包店", 420, unlockLevel = 6),
    ICE_CREAM_TRUCK("冰淇淋車", 520, unlockLevel = 7),
    STRING_LIGHTS("串燈", 750, unlockLevel = 9),
    WATER_WHEEL("水車", 870, unlockLevel = 10),
    ROUND_TABLE("圓桌", 990, unlockLevel = 11),
    PEBBLE_FLOOR("鵝卵石地", 1100, unlockLevel = 12),
    HYDRANGEA("繡球花", 1400, unlockLevel = 14),
    SIGNPOST("路牌", 1550, unlockLevel = 15),
    FLOWER_SHOP("花店", 1700, unlockLevel = 16),
    CANDLE_STAND("燭台", 1850, unlockLevel = 17),
    LOTUS_POND("荷花池", 2150, unlockLevel = 19),
    BOOKSHELF("書架", 2350, unlockLevel = 20),
    MARBLE_FLOOR("大理石地", 2500, unlockLevel = 21),
    POTTED_PALM("棕櫚盆栽", 2650, unlockLevel = 22),
    BIRD_BATH("鳥浴盆", 3050, unlockLevel = 24),
    CAFE("咖啡廳", 3200, unlockLevel = 25),
    TORCH("火把", 3400, unlockLevel = 26),
    WATERFALL("小瀑布", 3600, unlockLevel = 27),
    WARDROBE("衣櫃", 4000, unlockLevel = 29),
    CHECKER_FLOOR("格紋地磚", 4200, unlockLevel = 30),
    POTTED_CACTUS("仙人掌盆栽", 4400, unlockLevel = 31),
    SUNDIAL("日晷", 4600, unlockLevel = 32),
    TACKLE_SHOP("漁具店", 5000, unlockLevel = 34),
    NEON_SIGN("霓虹燈牌", 5200, unlockLevel = 35),
    STONE_BASIN("洗手缽", 5450, unlockLevel = 36),
    OUTDOOR_BED("露天床", 5650, unlockLevel = 37),
    BLUESTONE_FLOOR("青石板", 6100, unlockLevel = 39),
    DANDELION("蒲公英", 6350, unlockLevel = 40),
    WEATHER_VANE("風向雞", 6550, unlockLevel = 41),
    LIBRARY("圖書館", 6800, unlockLevel = 42),
    PAPER_LANTERN("紙燈籠", 7250, unlockLevel = 44),
    CANAL_BRIDGE("拱橋", 7500, unlockLevel = 45),
    SOFA("沙發", 7750, unlockLevel = 46),
    GRAVEL("碎石地", 8000, unlockLevel = 47),
    GRAPE_VINE("葡萄藤", 8500, unlockLevel = 49),
    STONE_CAIRN("石堆", 8750, unlockLevel = 50),
    SCHOOL("學校", 9000, unlockLevel = 51),
    TEA_TABLE("茶几", 9250, unlockLevel = 52),
    MOSS_FLOOR("苔蘚地", 9750, unlockLevel = 54),
    ORANGE_TREE("橘子樹", 10000, unlockLevel = 55),
    TREE_STUMP("樹墩", 10300, unlockLevel = 56),
    POST_OFFICE("郵局", 10600, unlockLevel = 57),
    PIANO("鋼琴", 11100, unlockLevel = 59),
    RAINBOW_TILE("彩虹地磚", 11400, unlockLevel = 60),
    LEMON_TREE("檸檬樹", 11700, unlockLevel = 61),
    TOOL_RACK("工具架", 11900, unlockLevel = 62),
    FIRE_STATION("消防站", 12500, unlockLevel = 64),
    GRANDFATHER_CLOCK("落地鐘", 12800, unlockLevel = 65),
    STARRY_FLOOR("星空地板", 13100, unlockLevel = 66),
    WILLOW("柳樹", 13400, unlockLevel = 67),
    WHEELBARROW("獨輪車", 13900, unlockLevel = 69),
    CLINIC("診所", 14200, unlockLevel = 70),
    FLOWER_STAND("花架", 14500, unlockLevel = 71),
    SNOW_FLOOR("雪地", 14800, unlockLevel = 72),
    SUCCULENT("多肉盆栽", 15400, unlockLevel = 74),
    FIREWOOD("柴堆", 15700, unlockLevel = 75),
    FARMHOUSE("農舍", 16000, unlockLevel = 76),
    FIREPLACE("壁爐", 16300, unlockLevel = 77),
    BEACH_MAT("沙灘地墊", 17000, unlockLevel = 79),
    MORNING_GLORY("牽牛花架", 17300, unlockLevel = 80),
    SNOW_GLOBE("雪花球", 17600, unlockLevel = 81),
    INN("旅店", 17900, unlockLevel = 82),
    EASEL("畫架", 18500, unlockLevel = 84),
    PETAL_CARPET("花瓣地毯", 18800, unlockLevel = 85),
    STRAWBERRY_FIELD("草莓田", 19200, unlockLevel = 86),
    TELESCOPE("望遠鏡", 19500, unlockLevel = 87),
    TOWN_HALL("市政廳", 20100, unlockLevel = 89),
    ROCKING_HORSE("搖搖馬", 20500, unlockLevel = 90),
    CORN_FIELD("玉米田", 20800, unlockLevel = 91),
    HOT_AIR_BALLOON("熱氣球", 21100, unlockLevel = 92),
    MUSEUM("博物館", 21800, unlockLevel = 94),
    TOY_CHEST("玩具箱", 22100, unlockLevel = 95),
    TEA_GARDEN("茶園", 22500, unlockLevel = 96),
    GARDEN_GNOME("花園小矮人", 22800, unlockLevel = 97),
    RICE_FIELD("稻田", 23500, unlockLevel = 99),
    GINKGO("銀杏", 23800, unlockLevel = 100),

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

    // 1.0: 70 more diamond buildings.
    PEARL_SHELL("珍珠貝", 0, unlockLevel = 1, diamondCost = 20),
    ROCKET("火箭", 0, unlockLevel = 2, diamondCost = 25),
    PUMPKIN_CARRIAGE("南瓜馬車", 0, unlockLevel = 4, diamondCost = 30),
    STEAM_ENGINE("蒸汽機", 0, unlockLevel = 5, diamondCost = 30),
    STONE_HEAD("摩艾石像", 0, unlockLevel = 7, diamondCost = 35),
    SPRING_BLOSSOM("春櫻樹", 0, unlockLevel = 8, diamondCost = 40),
    QILIN("麒麟", 0, unlockLevel = 10, diamondCost = 45),
    SEAHORSE_STATUE("海馬雕像", 0, unlockLevel = 11, diamondCost = 45),
    UFO("幽浮", 0, unlockLevel = 12, diamondCost = 50),
    GLASS_SLIPPER("玻璃鞋", 0, unlockLevel = 14, diamondCost = 50),
    GEAR_TOWER("齒輪塔", 0, unlockLevel = 15, diamondCost = 55),
    JADE_DRAGON("玉龍", 0, unlockLevel = 17, diamondCost = 60),
    SURFBOARD("衝浪板", 0, unlockLevel = 18, diamondCost = 60),
    PEGASUS("天馬", 0, unlockLevel = 20, diamondCost = 65),
    WHALE_FOUNTAIN("鯨魚噴泉", 0, unlockLevel = 21, diamondCost = 70),
    PLANET_GLOBE("行星儀", 0, unlockLevel = 23, diamondCost = 75),
    MAGIC_MIRROR("魔鏡", 0, unlockLevel = 24, diamondCost = 75),
    CLOCKWORK_OWL("發條貓頭鷹", 0, unlockLevel = 25, diamondCost = 80),
    TERRACOTTA("兵馬俑", 0, unlockLevel = 27, diamondCost = 80),
    AUTUMN_GATE("秋楓門", 0, unlockLevel = 28, diamondCost = 85),
    GRIFFIN_NEST("獅鷲巢", 0, unlockLevel = 30, diamondCost = 90),
    CORAL_CASTLE("珊瑚城堡", 0, unlockLevel = 31, diamondCost = 90),
    SATELLITE("人造衛星", 0, unlockLevel = 33, diamondCost = 95),
    BEANSTALK("魔豆藤", 0, unlockLevel = 34, diamondCost = 100),
    AIRSHIP("飛行船", 0, unlockLevel = 35, diamondCost = 100),
    MAYAN_PYRAMID("馬雅金字塔", 0, unlockLevel = 37, diamondCost = 105),
    WINTER_SLED("雪橇", 0, unlockLevel = 38, diamondCost = 105),
    KITSUNE_SHRINE("狐神社", 0, unlockLevel = 40, diamondCost = 110),
    OCTOPUS_SLIDE("章魚溜滑梯", 0, unlockLevel = 41, diamondCost = 115),
    ASTRONAUT_STATUE("太空人雕像", 0, unlockLevel = 43, diamondCost = 120),
    GINGERBREAD_MAN("薑餅人", 0, unlockLevel = 44, diamondCost = 120),
    BRASS_LAMP("黃銅燈", 0, unlockLevel = 45, diamondCost = 125),
    GREEK_COLUMN("希臘神柱", 0, unlockLevel = 47, diamondCost = 130),
    SNOW_CASTLE("冰雪城堡", 0, unlockLevel = 48, diamondCost = 130),
    THUNDERBIRD("雷鳥", 0, unlockLevel = 50, diamondCost = 135),
    JELLYFISH_LAMP("水母燈", 0, unlockLevel = 51, diamondCost = 135),
    MOON_ROCK("月岩", 0, unlockLevel = 53, diamondCost = 140),
    PRINCESS_TOWER("公主塔", 0, unlockLevel = 54, diamondCost = 145),
    ROBOT("機器人", 0, unlockLevel = 56, diamondCost = 150),
    VIKING_SHIP("維京船", 0, unlockLevel = 57, diamondCost = 150),
    HARVEST_BASKET("豐收籃", 0, unlockLevel = 58, diamondCost = 155),
    KRAKEN("海怪", 0, unlockLevel = 60, diamondCost = 160),
    TREASURE_CHEST("寶藏箱", 0, unlockLevel = 61, diamondCost = 160),
    STAR_GATE("星門", 0, unlockLevel = 63, diamondCost = 165),
    FROG_PRINCE("青蛙王子", 0, unlockLevel = 64, diamondCost = 165),
    TESLA_COIL("特斯拉線圈", 0, unlockLevel = 66, diamondCost = 170),
    STONE_CIRCLE("巨石陣", 0, unlockLevel = 67, diamondCost = 175),
    EASTER_EGG("彩蛋", 0, unlockLevel = 68, diamondCost = 175),
    PHOENIX_FEATHER("鳳凰羽", 0, unlockLevel = 70, diamondCost = 180),
    SHIP_WRECK("沉船", 0, unlockLevel = 71, diamondCost = 185),
    METEOR("隕石", 0, unlockLevel = 73, diamondCost = 190),
    SPINNING_WHEEL("紡車", 0, unlockLevel = 74, diamondCost = 190),
    STEAM_TRAIN("蒸汽火車", 0, unlockLevel = 76, diamondCost = 195),
    ANCIENT_SCROLL("古卷軸", 0, unlockLevel = 77, diamondCost = 195),
    CHRISTMAS_TREE("聖誕樹", 0, unlockLevel = 78, diamondCost = 200),
    WHITE_TIGER("白虎", 0, unlockLevel = 80, diamondCost = 205),
    MERMAID_THRONE("人魚王座", 0, unlockLevel = 81, diamondCost = 205),
    SPACE_STATION("太空站", 0, unlockLevel = 83, diamondCost = 210),
    WISHING_STAR("許願星", 0, unlockLevel = 84, diamondCost = 215),
    PIPE_ORGAN("管風琴", 0, unlockLevel = 86, diamondCost = 220),
    GOLD_MASK("黃金面具", 0, unlockLevel = 87, diamondCost = 220),
    NEW_YEAR_DRUM("新年鼓", 0, unlockLevel = 89, diamondCost = 225),
    BLACK_TORTOISE("玄武", 0, unlockLevel = 90, diamondCost = 225),
    TRIDENT("三叉戟", 0, unlockLevel = 91, diamondCost = 230),
    ALIEN_PLANT("外星植物", 0, unlockLevel = 93, diamondCost = 235),
    BOOK_HOUSE("故事書屋", 0, unlockLevel = 94, diamondCost = 235),
    INVENTOR_LAB("發明家實驗室", 0, unlockLevel = 96, diamondCost = 240),
    ZIGGURAT("塔廟", 0, unlockLevel = 97, diamondCost = 245),
    FIREWORKS("煙火台", 0, unlockLevel = 99, diamondCost = 250),
    AZURE_DRAGON("青龍", 0, unlockLevel = 100, diamondCost = 250),

    // Members only (月卡).
    MEMBER_TEMPLE("會員神殿", 500, subscriberOnly = true),
    MEMBER_GARDEN("會員花園", 500, subscriberOnly = true),

    // 1.0: 50 more members-only buildings.
    MEMBER_GATE("會員之門", 180, unlockLevel = 1, subscriberOnly = true),
    AURORA_HOUSE("極光小屋", 220, unlockLevel = 3, subscriberOnly = true),
    SAKURA_HOUSE("櫻花小屋", 280, unlockLevel = 5, subscriberOnly = true),
    SUN_THRONE("太陽王座", 320, unlockLevel = 7, subscriberOnly = true),
    GOLD_FOUNTAIN("黃金噴泉", 380, unlockLevel = 9, subscriberOnly = true),
    MEMBER_FOUNTAIN("會員噴泉", 420, unlockLevel = 11, subscriberOnly = true),
    AURORA_TREE("極光樹", 480, unlockLevel = 13, subscriberOnly = true),
    SAKURA_BRIDGE("櫻花橋", 520, unlockLevel = 15, subscriberOnly = true),
    MOON_SWING("月亮鞦韆", 580, unlockLevel = 17, subscriberOnly = true),
    GOLD_PIANO("黃金鋼琴", 620, unlockLevel = 19, subscriberOnly = true),
    MEMBER_STATUE("會員雕像", 680, unlockLevel = 21, subscriberOnly = true),
    AURORA_POOL("極光池", 720, unlockLevel = 23, subscriberOnly = true),
    SAKURA_LANTERN("櫻花燈籠", 780, unlockLevel = 25, subscriberOnly = true),
    STAR_FOUNTAIN("星之泉", 820, unlockLevel = 27, subscriberOnly = true),
    GOLD_GAZEBO("黃金涼亭", 880, unlockLevel = 29, subscriberOnly = true),
    MEMBER_TOWER("會員塔", 920, unlockLevel = 31, subscriberOnly = true),
    AURORA_TOWER("極光塔", 980, unlockLevel = 33, subscriberOnly = true),
    SAKURA_SWING("櫻花鞦韆", 1000, unlockLevel = 35, subscriberOnly = true),
    ZODIAC_WHEEL("星座輪", 1100, unlockLevel = 37, subscriberOnly = true),
    GOLD_LION("黃金獅子", 1100, unlockLevel = 39, subscriberOnly = true),
    MEMBER_LAMP("會員燈", 1200, unlockLevel = 41, subscriberOnly = true),
    AURORA_ARCH("極光拱門", 1200, unlockLevel = 43, subscriberOnly = true),
    SAKURA_FOUNTAIN("櫻花噴泉", 1300, unlockLevel = 45, subscriberOnly = true),
    CELESTIAL_GLOBE("天球儀", 1300, unlockLevel = 47, subscriberOnly = true),
    GOLD_CLOCK("黃金時鐘", 1400, unlockLevel = 49, subscriberOnly = true),
    MEMBER_TREE("會員之樹", 1450, unlockLevel = 52, subscriberOnly = true),
    AURORA_CRYSTAL("極光水晶", 1500, unlockLevel = 54, subscriberOnly = true),
    SAKURA_PAVILION("櫻花亭", 1550, unlockLevel = 56, subscriberOnly = true),
    MOON_RABBIT("玉兔", 1600, unlockLevel = 58, subscriberOnly = true),
    GOLD_FLOOR("黃金地磚", 1650, unlockLevel = 60, subscriberOnly = true),
    MEMBER_BANNER("會員旗", 1700, unlockLevel = 62, subscriberOnly = true),
    AURORA_BENCH("極光長椅", 1750, unlockLevel = 64, subscriberOnly = true),
    SAKURA_FLOOR("櫻花地毯", 1800, unlockLevel = 66, subscriberOnly = true),
    STAR_BRIDGE("星橋", 1850, unlockLevel = 68, subscriberOnly = true),
    GOLD_LEAF_TREE("金葉樹", 1900, unlockLevel = 70, subscriberOnly = true),
    MEMBER_THRONE("會員王座", 1950, unlockLevel = 72, subscriberOnly = true),
    AURORA_FLOOR("極光地板", 2000, unlockLevel = 74, subscriberOnly = true),
    SAKURA_BENCH("櫻花長椅", 2050, unlockLevel = 76, subscriberOnly = true),
    SOLAR_LAMP("太陽燈", 2100, unlockLevel = 78, subscriberOnly = true),
    GOLD_VAULT("金庫", 2150, unlockLevel = 80, subscriberOnly = true),
    MEMBER_CARRIAGE("會員馬車", 2200, unlockLevel = 82, subscriberOnly = true),
    AURORA_BANNER("極光旗", 2250, unlockLevel = 84, subscriberOnly = true),
    SAKURA_SHRINE("櫻花神社", 2300, unlockLevel = 86, subscriberOnly = true),
    ECLIPSE_GATE("日蝕之門", 2350, unlockLevel = 88, subscriberOnly = true),
    GOLD_HARP("黃金豎琴", 2400, unlockLevel = 90, subscriberOnly = true),
    MEMBER_CRYSTAL("會員水晶", 2450, unlockLevel = 92, subscriberOnly = true),
    AURORA_STATUE("極光雕像", 2500, unlockLevel = 94, subscriberOnly = true),
    SAKURA_GOLD_TREE("金櫻樹", 2550, unlockLevel = 96, subscriberOnly = true),
    NEBULA_TREE("星雲樹", 2600, unlockLevel = 98, subscriberOnly = true),
    CROWN_STATUE("皇冠雕像", 2650, unlockLevel = 100, subscriberOnly = true),
    // Winter-limited (冬季限定): sold only while Season.WINTER is open
    WINTER_SNOWBALLS("雪球堆", 15, unlockLevel = 1, season = Season.WINTER),
    WINTER_ICICLE_FENCE("冰柱圍籬（╲）", 40, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_Y("冰柱圍籬（╱）", 40, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_TOP("冰柱圍籬轉角（上）", 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_BOTTOM("冰柱圍籬轉角（下）", 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_LEFT("冰柱圍籬轉角（左）", 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_RIGHT("冰柱圍籬轉角（右）", 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_MITTEN_LINE("手套曬衣繩", 60, unlockLevel = 3, season = Season.WINTER),
    WINTER_COCOA_STALL("熱可可小舖", 150, unlockLevel = 5, season = Season.WINTER),
    WINTER_SNOW_LANTERN("雪燈籠", 300, unlockLevel = 8, season = Season.WINTER),
    WINTER_HOLLY_BUSH("冬青叢", 320, unlockLevel = 9, season = Season.WINTER),
    WINTER_SLED_RACK("雪橇架", 520, unlockLevel = 11, season = Season.WINTER),
    WINTER_CHESTNUT_STALL("糖炒栗子攤", 1100, unlockLevel = 15, season = Season.WINTER),
    WINTER_PENGUIN("企鵝", 1700, unlockLevel = 17, season = Season.WINTER),
    WINTER_IGLOO("冰屋", 2300, unlockLevel = 19, season = Season.WINTER),
    WINTER_WREATH_GATE("花圈拱門", 3000, unlockLevel = 21, season = Season.WINTER),
    WINTER_CANDY_LAMP("拐杖糖燈柱", 4400, unlockLevel = 23, season = Season.WINTER),
    WINTER_SKI_LODGE("滑雪小屋", 3800, unlockLevel = 25, season = Season.WINTER),
    WINTER_FROST_FERN("霜蕨", 4300, unlockLevel = 27, season = Season.WINTER),
    WINTER_ICE_FOUNTAIN("冰噴泉", 5000, unlockLevel = 30, season = Season.WINTER),
    WINTER_REINDEER("麋鹿", 5500, unlockLevel = 32, season = Season.WINTER),
    WINTER_STOCKING_BANNER("聖誕襪旗", 6000, unlockLevel = 34, season = Season.WINTER),
    WINTER_HOTPOT_STALL("火鍋攤", 6800, unlockLevel = 37, season = Season.WINTER),
    WINTER_CABIN_STOVE("柴火暖爐", 11500, unlockLevel = 43, season = Season.WINTER),
    WINTER_POLAR_BEAR("北極熊", 9300, unlockLevel = 46, season = Season.WINTER),
    WINTER_SKATE_RINK("溜冰場", 10500, unlockLevel = 50, season = Season.WINTER),
    WINTER_BELL_TOWER("聖誕鐘樓", 11700, unlockLevel = 54, season = Season.WINTER),
    WINTER_PLUM_TREE("冬梅樹", 13000, unlockLevel = 58, season = Season.WINTER),
    WINTER_GIFT_PILE("禮物堆", 14300, unlockLevel = 62, season = Season.WINTER),
    WINTER_SNOW_OWL("雪鴞", 16000, unlockLevel = 67, season = Season.WINTER),
    WINTER_ICE_PALACE_GATE("冰宮之門", 29800, unlockLevel = 73, season = Season.WINTER),
    WINTER_STAR_TREE("星光冬樹", 34000, unlockLevel = 80, season = Season.WINTER),
    WINTER_ICE_PATH("冰面小徑", 170, unlockLevel = 6, season = Season.WINTER),
    WINTER_WOOL_RUG("毛毯地墊", 780, unlockLevel = 13, season = Season.WINTER),
    WINTER_SNOWFLAKE_TILE("雪花地磚", 7600, unlockLevel = 40, season = Season.WINTER),
    WINTER_CRYSTAL_SNOWMAN("水晶雪人", 0, unlockLevel = 4, diamondCost = 30, season = Season.WINTER),
    WINTER_MUSIC_BOX("冬日音樂盒", 0, unlockLevel = 9, diamondCost = 40, season = Season.WINTER),
    WINTER_SANTA_SLEIGH("耶誕雪橇", 0, unlockLevel = 15, diamondCost = 55, season = Season.WINTER),
    WINTER_ICE_DRAGON("冰龍", 0, unlockLevel = 22, diamondCost = 70, season = Season.WINTER),
    WINTER_SNOW_FAIRY("雪精靈", 0, unlockLevel = 28, diamondCost = 85, season = Season.WINTER),
    WINTER_GINGER_HOUSE("薑餅屋", 0, unlockLevel = 34, diamondCost = 100, season = Season.WINTER),
    WINTER_AURORA_WHALE("極光鯨", 0, unlockLevel = 40, diamondCost = 115, season = Season.WINTER),
    WINTER_ICE_CAROUSEL("冰雪旋轉木馬", 0, unlockLevel = 46, diamondCost = 130, season = Season.WINTER),
    WINTER_FROST_PHOENIX("霜鳳凰", 0, unlockLevel = 52, diamondCost = 145, season = Season.WINTER),
    WINTER_TRAIN("冬季小火車", 0, unlockLevel = 58, diamondCost = 160, season = Season.WINTER),
    WINTER_CRYSTAL_TREE("冰晶聖誕樹", 0, unlockLevel = 64, diamondCost = 175, season = Season.WINTER),
    WINTER_SNOW_LION("雪獅", 0, unlockLevel = 70, diamondCost = 190, season = Season.WINTER),
    WINTER_ICE_LIGHTHOUSE("冰燈塔", 0, unlockLevel = 77, diamondCost = 205, season = Season.WINTER),
    WINTER_NORTH_STAR("北極星台", 0, unlockLevel = 85, diamondCost = 225, season = Season.WINTER),
    WINTER_PALACE("冬宮", 0, unlockLevel = 93, diamondCost = 245, season = Season.WINTER),
    WINTER_MEMBER_GLOBE("會員雪景球", 220, unlockLevel = 1, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_CHALET("會員木屋", 700, unlockLevel = 20, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_THRONE("冰晶王座", 1350, unlockLevel = 45, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_CROWN("冬之皇冠", 2600, unlockLevel = 95, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_AURORA_RUG("極光雪毯", 1950, unlockLevel = 70, subscriberOnly = true, season = Season.WINTER),

    // 0.58.0: big buildings (2×2 tiles), funny ones, and animals that walk around once placed.
    BIG_WINDMILL("大風車", 3000, unlockLevel = 15, size = 2),
    GIANT_TREE("巨木", 4000, unlockLevel = 20, size = 2),
    CAROUSEL("旋轉木馬", 6500, unlockLevel = 25, size = 2),
    FERRIS_WHEEL("摩天輪", 9000, unlockLevel = 30, size = 2),
    GRAND_CASTLE("大城堡", 18000, unlockLevel = 45, size = 2),
    BIG_TEMPLE("大神殿", 26000, unlockLevel = 60, size = 2),
    GIANT_DUCK("巨型小鴨", 120, unlockLevel = 2),
    BANANA_PEEL("香蕉皮陷阱", 60, unlockLevel = 1),
    SALTED_FISH("鹹魚翻身", 200, unlockLevel = 4),
    TOILET_THRONE("馬桶王座", 300, unlockLevel = 5),
    DANCING_CACTUS("跳舞仙人掌", 450, unlockLevel = 7),
    GOLDEN_POOP("黃金便便", 500, unlockLevel = 8),
    SLEEPY_CAT_PILE("貓咪疊疊樂", 700, unlockLevel = 10),
    FLYING_PIG("會飛的豬", 900, unlockLevel = 12),
    CHICKEN_LEG("雞腿雕像", 1100, unlockLevel = 15),
    BOBA_TOWER("珍奶塔", 1500, unlockLevel = 18),
    UFO_COW("外星人抓牛", 2500, unlockLevel = 25),
    MOAI_SUNGLASSES("戴墨鏡石像", 4000, unlockLevel = 32),
    DUCKLING("小鴨", 150, unlockLevel = 2),
    PIGLET("小豬", 250, unlockLevel = 4),
    SHIBA("柴犬", 300, unlockLevel = 3),
    TURTLE("烏龜", 350, unlockLevel = 5),
    CORGI("柯基", 450, unlockLevel = 6),
    HEDGEHOG("刺蝟", 500, unlockLevel = 8),
    PENGUIN("企鵝", 600, unlockLevel = 9),
    CAPYBARA("水豚", 800, unlockLevel = 12),
    FOX("狐狸", 1000, unlockLevel = 14),
    ALPACA("羊駝", 1200, unlockLevel = 16),
    PANDA("熊貓", 2200, unlockLevel = 22),
    DINO("小恐龍", 5000, unlockLevel = 35),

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

/** [flipped]: left from the 0.21 turning feature (removed in 0.23.0); kept in storage, not drawn. */
data class PlacedBuilding(val id: Long, val type: BuildingType, val x: Int, val y: Int, val flipped: Boolean = false) {
    /** Every tile it stands on: just (x, y), or x..x+1 × y..y+1 for a big building. */
    val tiles: List<Tile> get() = IslandRules.footprint(type, x, y)

    fun covers(tx: Int, ty: Int): Boolean = tx in x until x + type.size && ty in y until y + type.size
}

enum class PlaceCheck(val message: String) {
    OK("OK"),
    OUT_OF_BOUNDS("這裡還不是你的領土"),
    OCCUPIED("這格已經有建築"),
    OUT_OF_SEASON("季節限定建築，現在不是販售季節"),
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

    /** The tiles a [type] placed at (x, y) covers: (x, y) and, for a big one, the tiles right and below it. */
    fun footprint(type: BuildingType, x: Int, y: Int): List<Tile> =
        if (type.size <= 1) listOf(Tile(x, y)) else (0 until type.size).flatMap { dx -> (0 until type.size).map { dy -> Tile(x + dx, y + dy) } }

    /** All of a [type] at (x, y) is on the player's land. */
    fun fits(type: BuildingType, x: Int, y: Int, land: Set<Tile>?): Boolean = footprint(type, x, y).all { onLand(it.x, it.y, land) }

    /** Any tile a [type] at (x, y) would cover is burnt. */
    fun onDamaged(type: BuildingType, x: Int, y: Int, damaged: Set<Tile>): Boolean = footprint(type, x, y).any { it in damaged }

    /**
     * Taken for [type]: a floor only clashes with another floor, anything else with a non-floor;
     * big buildings clash on any tile they share.
     */
    fun occupied(x: Int, y: Int, buildings: List<PlacedBuilding>, ignoreId: Long?, type: BuildingType): Boolean {
        val mine = footprint(type, x, y)
        return buildings.any { b ->
            b.id != ignoreId && b.type.isFloor == type.isFloor && mine.any { b.covers(it.x, it.y) }
        }
    }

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
        today: java.time.LocalDate? = null,
    ): PlaceCheck = when {
        !type.purchasable -> PlaceCheck.NOT_PURCHASABLE
        // level left at Int.MAX_VALUE means "not checked": the season still applies then.
        !inSeason(type, today, if (level == Int.MAX_VALUE) 0 else level) -> PlaceCheck.OUT_OF_SEASON
        type.subscriberOnly && !subscribed -> PlaceCheck.MEMBERS_ONLY
        level < type.unlockLevel -> PlaceCheck.LOCKED
        !fits(type, x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null, type) -> PlaceCheck.OCCUPIED
        onDamaged(type, x, y, damaged) -> PlaceCheck.DAMAGED_TILE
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
        !fits(type, x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null, type) -> PlaceCheck.OCCUPIED
        onDamaged(type, x, y, damaged) -> PlaceCheck.DAMAGED_TILE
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
        !fits(building.type, x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, building.id, building.type) -> PlaceCheck.OCCUPIED
        onDamaged(building.type, x, y, damaged) -> PlaceCheck.DAMAGED_TILE
        else -> PlaceCheck.OK
    }

    /** Seasonal buildings are only sold in their season ([today] null = not checked). */
    /** From this level, seasonal buildings are sold all year (0.56.0). */
    const val SEASON_FREE_LEVEL = 30

    fun inSeason(type: BuildingType, today: java.time.LocalDate?, level: Int = 0): Boolean =
        type.season == null || today == null || level >= SEASON_FREE_LEVEL || type.season.isOpen(today)

    fun checkRemove(building: PlacedBuilding): PlaceCheck =
        if (building.type.removable) PlaceCheck.OK else PlaceCheck.NOT_REMOVABLE

    /** Shop items refund half; collected and premium items go back to the collection instead. */
    fun removeRefund(type: BuildingType): Int = if (type.returnsToCollection) 0 else type.cost / 2

    data class RepairCost(val coins: Int, val diamonds: Int) {
        override fun toString() = if (diamonds > 0) "$coins 金幣 + $diamonds 鑽石" else "$coins 金幣"
    }

    /** Buildings worth more than this (in coins) make their scorched tile cost diamonds to repair. */
    const val REPAIR_DIAMOND_THRESHOLD = 500

    /** What a building is worth in coins; anything bought with diamonds always counts as valuable. */
    fun coinValue(building: BuildingType?): Int = when {
        building == null -> 0
        building.premium -> Int.MAX_VALUE
        else -> building.cost
    }

    fun needsDiamondsToRepair(building: BuildingType?): Boolean = coinValue(building) > REPAIR_DIAMOND_THRESHOLD

    /** Of the things on one tile (a floor and what stands on it), the one that sets the repair price. */
    fun mostValuable(types: List<BuildingType>): BuildingType? = types.maxByOrNull { coinValue(it) }

    /** 0 = bare land … 1 = the most valuable buildings. */
    private fun repairValue(building: BuildingType?): Float = when {
        building == null -> 0f
        building.premium -> 1f
        building == BuildingType.HUT -> 0.4f
        !building.purchasable -> 0.2f // drift items, streak milestones
        else -> (building.unlockLevel - 1f) / (Progression.MAX_LEVEL - 1)
    }

    /**
     * Repairing a tile costs 10–50 coins by what stands on it: bare land is the cheapest, shop
     * buildings rise with their unlock level, diamond buildings cost the most. Only a tile whose
     * building is worth more than 500 coins (or was bought with diamonds) also costs 5–10
     * diamonds. Members pay half of each (rounded up).
     */
    fun repairCost(building: BuildingType?, subscribed: Boolean = false, level: Int = 1): RepairCost {
        val v = repairValue(building).coerceIn(0f, 1f)
        val baseCoins = REPAIR_MIN_COINS + (REPAIR_MAX_COINS - REPAIR_MIN_COINS) * v
        val coins = Math.round(baseCoins * repairLevelFactor(level))
        val diamonds = if (needsDiamondsToRepair(building)) {
            val baseDiamonds = REPAIR_MIN_DIAMONDS + (REPAIR_MAX_DIAMONDS - REPAIR_MIN_DIAMONDS) * v
            Math.round(baseDiamonds * repairDiamondLevelFactor(level))
        } else {
            0
        }
        return if (subscribed) RepairCost((coins + 1) / 2, (diamonds + 1) / 2) else RepairCost(coins, diamonds)
    }

    /**
     * The player's level slowly raises repair prices (0.17.0): coins +2% per level
     * (Lv10 ×1.18, Lv50 ×1.98, Lv100 ×2.98), diamonds +1% per level (Lv100 ×1.99).
     */
    fun repairLevelFactor(level: Int): Float = 1f + (level.coerceIn(1, Progression.MAX_LEVEL) - 1) * 0.02f

    fun repairDiamondLevelFactor(level: Int): Float = 1f + (level.coerceIn(1, Progression.MAX_LEVEL) - 1) * 0.01f

    fun checkRepair(tile: Tile, damaged: Set<Tile>, coins: Int, diamonds: Int, cost: RepairCost): PlaceCheck = when {
        tile !in damaged -> PlaceCheck.NOT_DAMAGED
        coins < cost.coins -> PlaceCheck.NOT_ENOUGH_COINS
        diamonds < cost.diamonds -> PlaceCheck.NOT_ENOUGH_DIAMONDS
        else -> PlaceCheck.OK
    }

    fun allTiles(): List<Tile> = (START_MIN..START_MAX).flatMap { y -> (START_MIN..START_MAX).map { x -> Tile(x, y) } }
}

/**
 * What one level-up gave (for the level-up celebration): coins, flags, diamonds (every fifth
 * level), items, and a permanent extra max HP and hunger cap on top of the level's own rise.
 * [member]: given with the 島主月卡 bonus.
 */
data class LevelUpGift(
    val level: Int,
    val coins: Int,
    val flags: Int,
    val items: List<Pair<ShopItem, Int>>,
    val diamonds: Int = 0,
    val maxHp: Int = 0,
    val hungerCap: Int = 0,
    val member: Boolean = false,
)

/**
 * Gifts for reaching a level. Everything grows with the level; 島主月卡 members get a little
 * more of each, and better items.
 */
object LevelRewards {
    fun coins(level: Int, member: Boolean = false): Int = (30 + 10 * level).let { if (member) it * 5 / 4 else it }
    fun flags(level: Int, member: Boolean = false): Int = (if (level % 5 == 0) 3 else 1) + if (member && level % 5 == 0) 1 else 0

    /** A few diamonds every fifth level: Lv5 3, Lv50 8, Lv100 13 (members half again as many). */
    fun diamonds(level: Int, member: Boolean = false): Int {
        if (level % 5 != 0) return 0
        val base = 3 + level / 10
        return if (member) (base * 3 + 1) / 2 else base
    }

    /** Permanent extra max HP: 1 a level (2 from Lv50); members one more. */
    fun maxHp(level: Int, member: Boolean = false): Int = (if (level >= 50) 2 else 1) + if (member) 1 else 0

    /** Permanent extra hunger cap: 2 a level (3 from Lv50); members two more. */
    fun hungerCap(level: Int, member: Boolean = false): Int = (if (level >= 50) 3 else 2) + if (member) 2 else 0

    /** How many different items a level gives: 1 below Lv20, then one more every 20 levels (up to 5); members one more. */
    fun itemKinds(level: Int, member: Boolean = false): Int = (1 + level / 20).coerceIn(1, 5) + if (member) 1 else 0

    /** How many of each: 1 below Lv30, then one more every 30 levels (up to 4). */
    fun itemCount(level: Int): Int = (1 + level / 30).coerceIn(1, 4)

    /**
     * Random bag items for reaching [level]: [itemKinds] different ones, [itemCount] of each,
     * from the items already unlocked at that level (vacation tickets excluded). Members draw
     * from the pricier half. The same for a given island and level.
     */
    fun items(level: Int, seed: Long, member: Boolean = false): List<Pair<ShopItem, Int>> {
        val unlocked = ShopItem.entries.filter { it.stored && it.kind != ItemKind.VACATION && it.unlockLevel <= level }
        val pool = if (member && unlocked.size >= 4) unlocked.sortedByDescending { it.coinCost }.take(maxOf(itemKinds(level, true), unlocked.size / 2)) else unlocked
        return pool.shuffled(kotlin.random.Random(seed * 31 + level))
            .take(itemKinds(level, member))
            .map { it to itemCount(level) }
    }

    /** Everything [level] gives, with or without the member bonus. */
    fun gift(level: Int, seed: Long, member: Boolean): LevelUpGift = LevelUpGift(
        level = level,
        coins = coins(level, member),
        flags = flags(level, member),
        items = items(level, seed, member),
        diamonds = diamonds(level, member),
        maxHp = maxHp(level, member),
        hungerCap = hungerCap(level, member),
        member = member,
    )

    /** One line per reward, for the result page. */
    fun lines(g: LevelUpGift): List<String> = buildList {
        add("金幣 +${g.coins}")
        add("開拓旗 +${g.flags}")
        if (g.diamonds > 0) add("鑽石 +${g.diamonds}")
        add("HP 上限 +${g.maxHp}")
        add("飢餓上限 +${g.hungerCap}")
        g.items.forEach { (item, n) -> add("${item.label} ×$n") }
    }

    /** Levels newly reached going from [fromXp] to [toXp]. */

    fun reached(fromXp: Int, toXp: Int): IntRange =
        (Progression.levelFor(fromXp) + 1)..Progression.levelFor(toXp)

    fun key(level: Int) = "levelup:$level"
}

object Progression {
    const val MAX_LEVEL = 100
    const val XP_BASE = 60
    /** 0.56.0: 1.25 (was 1.35), so 60 minutes a day reaches Lv100 in about 2–3 years instead of ~5. */
    const val XP_EXPONENT = 1.25

    /**
     * XP from [level] to the next: 60·L^1.35 → 60, 153, 265, 390, 527 ...
     * One completed 25-minute session (60 XP with the length bonus) reaches Lv2; later levels
     * grow faster than linear, matching the bigger rewards of long sessions.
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
