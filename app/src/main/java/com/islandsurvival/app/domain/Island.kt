package com.islandsurvival.app.domain

data class Tile(val x: Int, val y: Int)

enum class BuildingType(
    private val labelText: Txt,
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
    HUT(Txt("島主小屋", "Owner's Hut"), 0, removable = false, purchasable = false),

    // Shop, in unlock order (Lv1 → Lv100). Coin prices grow with the level.
    PATH(Txt("石板路", "Stone Path"), 5),
    SAND_PATH(Txt("沙土小徑", "Sandy Trail"), 6),
    WOOD_FLOOR(Txt("木地板", "Wood Floor"), 10),
    FENCE(Txt("木柵欄（╲）", "Wooden Fence (╲)"), 8),
    FENCE_Y(Txt("木柵欄（╱）", "Wooden Fence (╱)"), 8),
    FENCE_CORNER_TOP(Txt("木柵欄轉角（上）", "Fence Corner (Top)"), 10),
    FENCE_CORNER_BOTTOM(Txt("木柵欄轉角（下）", "Fence Corner (Bottom)"), 10),
    FENCE_CORNER_LEFT(Txt("木柵欄轉角（左）", "Fence Corner (Left)"), 10),
    FENCE_CORNER_RIGHT(Txt("木柵欄轉角（右）", "Fence Corner (Right)"), 10),
    ROCK(Txt("岩石", "Rock"), 10),
    MUSHROOM(Txt("蘑菇", "Mushroom"), 12),
    FLOWERS(Txt("花圃", "Flower Bed"), 15),
    BUSH(Txt("灌木叢", "Bush"), 15),
    PALM(Txt("椰子樹", "Coconut Palm"), 20),
    PINE(Txt("松樹", "Pine Tree"), 25, unlockLevel = 2),
    SUNFLOWER(Txt("向日葵", "Sunflower"), 28, unlockLevel = 2),
    BENCH(Txt("長椅", "Bench"), 30, unlockLevel = 2),
    HAY(Txt("乾草堆", "Haystack"), 35, unlockLevel = 2),
    GRASS_MAT(Txt("草皮地墊", "Grass Mat"), 12, unlockLevel = 2),
    LAMP(Txt("路燈", "Street Lamp"), 40, unlockLevel = 3),
    MAILBOX(Txt("信箱", "Mailbox"), 45, unlockLevel = 3),
    BARREL(Txt("木桶", "Barrel"), 50, unlockLevel = 3),
    STONE_TILE(Txt("石磚地", "Stone Tiles"), 20, unlockLevel = 3),
    PICNIC_TABLE(Txt("野餐桌", "Picnic Table"), 55, unlockLevel = 3),
    CRATE(Txt("木箱", "Crate"), 60, unlockLevel = 4),
    SCARECROW(Txt("稻草人", "Scarecrow"), 70, unlockLevel = 4),
    TENT(Txt("帳篷", "Tent"), 80, unlockLevel = 4),
    BRICK_FLOOR(Txt("紅磚地", "Red Brick Floor"), 25, unlockLevel = 4),
    CHERRY(Txt("櫻花樹", "Cherry Blossom Tree"), 110, unlockLevel = 5),
    WELL(Txt("水井", "Well"), 120, unlockLevel = 5),
    POND(Txt("小池塘", "Little Pond"), 130, unlockLevel = 5),
    PARASOL(Txt("遮陽傘", "Parasol"), 90, unlockLevel = 5),
    VEGGIE(Txt("菜園", "Vegetable Patch"), 140, unlockLevel = 6),
    BIRDHOUSE(Txt("鳥屋", "Birdhouse"), 150, unlockLevel = 6),
    MOSAIC_FLOOR(Txt("花磚地", "Flower Tiles"), 45, unlockLevel = 6),
    SWING(Txt("鞦韆", "Swing"), 180, unlockLevel = 7),
    FOUNTAIN(Txt("噴水池", "Fountain"), 220, unlockLevel = 7),
    ROCKING_CHAIR(Txt("搖椅", "Rocking Chair"), 160, unlockLevel = 7),
    CART(Txt("手推車", "Handcart"), 240, unlockLevel = 8),
    BEEHIVE(Txt("蜂箱", "Beehive"), 260, unlockLevel = 8),
    PUMPKIN(Txt("南瓜田", "Pumpkin Patch"), 280, unlockLevel = 9),
    STATUE(Txt("石像", "Stone Statue"), 320, unlockLevel = 9),
    HAMMOCK(Txt("吊床", "Hammock"), 260, unlockLevel = 9),
    GAZEBO(Txt("涼亭", "Gazebo"), 400, unlockLevel = 10),
    COTTAGE(Txt("小木屋", "Log Cabin"), 450, unlockLevel = 10),
    BANYAN(Txt("榕樹", "Banyan Tree"), 420, unlockLevel = 11),
    STALL(Txt("市集攤位", "Market Stall"), 480, unlockLevel = 11),
    BAMBOO(Txt("竹林", "Bamboo Grove"), 450, unlockLevel = 12),
    DOCK(Txt("碼頭", "Pier"), 560, unlockLevel = 12),
    TORII(Txt("鳥居", "Torii Gate"), 600, unlockLevel = 13),
    GREENHOUSE(Txt("溫室", "Greenhouse"), 650, unlockLevel = 13),
    SAILBOAT(Txt("小帆船", "Little Sailboat"), 750, unlockLevel = 14),
    CLOCKTOWER(Txt("鐘塔", "Clock Tower"), 800, unlockLevel = 14),
    ARCH(Txt("彩虹拱門", "Rainbow Arch"), 900, unlockLevel = 15),
    CASTLE_TOWER(Txt("城堡塔樓", "Castle Turret"), 1000, unlockLevel = 15),
    HOT_SPRING(Txt("溫泉", "Hot Spring"), 1100, unlockLevel = 16),
    PAGODA(Txt("寶塔", "Pagoda"), 1400, unlockLevel = 17),
    TREEHOUSE(Txt("樹屋", "Treehouse"), 1700, unlockLevel = 18),
    OBSERVATORY(Txt("天文台", "Observatory"), 1900, unlockLevel = 19),
    PALACE(Txt("島嶼宮殿", "Island Palace"), 2500, unlockLevel = 20),
    WORLD_TREE(Txt("世界樹", "World Tree"), 3000, unlockLevel = 20),
    // Lv21 → Lv100: something new at every level (generated from docs/PLAN.md's table).
    APPLE_TREE(Txt("蘋果樹", "Apple Tree"), 3850, unlockLevel = 21),
    BARN(Txt("紅色穀倉", "Red Barn"), 4130, unlockLevel = 22),
    LAVENDER(Txt("薰衣草田", "Lavender Field"), 4410, unlockLevel = 23),
    SILO(Txt("穀倉塔", "Silo"), 4700, unlockLevel = 24),
    FARM_FLAG(Txt("農場旗", "Farm Flag"), 4700, unlockLevel = 24),
    GOLDEN_APPLE(Txt("金蘋果樹", "Golden Apple Tree"), 5000, unlockLevel = 25),
    MILL_HOUSE(Txt("磨坊小屋", "Mill House"), 5300, unlockLevel = 26),
    TULIP_BED(Txt("鬱金香花圃", "Tulip Bed"), 5610, unlockLevel = 27),
    WATER_TOWER(Txt("水塔", "Water Tower"), 5930, unlockLevel = 28),
    HONEY_STALL(Txt("蜂蜜攤", "Honey Stall"), 5930, unlockLevel = 28),
    FARM_POND(Txt("農場水塘", "Farm Pond"), 6250, unlockLevel = 29),
    HARVEST_STATUE(Txt("豐收女神像", "Harvest Goddess Statue"), 6570, unlockLevel = 30),
    HARBOR_LAMP(Txt("港口燈", "Harbour Light"), 6900, unlockLevel = 31),
    FISH_HOUSE(Txt("漁夫小屋", "Fisher's Hut"), 7240, unlockLevel = 32),
    SEA_SHRINE(Txt("海神祠", "Sea God Shrine"), 7580, unlockLevel = 33),
    FISHING_BOAT(Txt("漁船", "Fishing Boat"), 7930, unlockLevel = 34),
    PEARL_FOUNTAIN(Txt("珍珠噴泉", "Pearl Fountain"), 8280, unlockLevel = 35),
    HARBOR_TOWER(Txt("港口塔", "Harbour Tower"), 8640, unlockLevel = 36),
    NAVY_FLAG(Txt("航海旗", "Sailing Flag"), 9000, unlockLevel = 37),
    SEAFOOD_STALL(Txt("海鮮攤", "Seafood Stall"), 9370, unlockLevel = 38),
    CORAL_REEF(Txt("珊瑚礁", "Coral Reef"), 9370, unlockLevel = 38),
    COCONUT_GROVE(Txt("椰林", "Palm Grove"), 9740, unlockLevel = 39),
    MERMAID_STATUE(Txt("美人魚雕像", "Mermaid Statue"), 10120, unlockLevel = 40),
    CAPTAIN_HOUSE(Txt("船長宅邸", "Captain's Manor"), 10120, unlockLevel = 40),
    STONE_LANTERN(Txt("石燈籠", "Stone Lantern"), 10500, unlockLevel = 41),
    TEA_HOUSE(Txt("茶屋", "Teahouse"), 10890, unlockLevel = 42),
    RED_MAPLE(Txt("紅楓", "Red Maple"), 11280, unlockLevel = 43),
    ZEN_GARDEN(Txt("枯山水", "Rock Garden"), 11670, unlockLevel = 44),
    KOI_BANNER(Txt("鯉魚旗", "Carp Streamer"), 11670, unlockLevel = 44),
    SAKURA_GATE(Txt("櫻花鳥居", "Blossom Torii"), 12070, unlockLevel = 45),
    FIVE_STORY(Txt("五重塔", "Five-Storey Pagoda"), 12480, unlockLevel = 46),
    BONSAI(Txt("盆景松", "Bonsai Pine"), 12890, unlockLevel = 47),
    IRIS_BED(Txt("菖蒲花圃", "Iris Bed"), 13300, unlockLevel = 48),
    MOON_GATE(Txt("月門", "Moon Gate"), 13300, unlockLevel = 48),
    BELL_TOWER(Txt("鐘樓", "Bell Tower"), 13720, unlockLevel = 49),
    JIZO_STATUE(Txt("地藏石像", "Jizo Statue"), 14140, unlockLevel = 50),
    GOLD_PAVILION(Txt("金閣", "Golden Pavilion"), 14140, unlockLevel = 50),
    MUSHROOM_HOUSE(Txt("蘑菇屋", "Mushroom House"), 14570, unlockLevel = 51),
    ELF_TREE(Txt("精靈樹", "Fairy Tree"), 15000, unlockLevel = 52),
    FIREFLY_LAMP(Txt("螢火蟲燈", "Firefly Lamp"), 15430, unlockLevel = 53),
    MOSS_STONE(Txt("苔石", "Mossy Stone"), 15870, unlockLevel = 54),
    FAIRY_RING(Txt("精靈花環", "Fairy Ring"), 15870, unlockLevel = 54),
    UNICORN_SPRING(Txt("獨角獸泉", "Unicorn Spring"), 16320, unlockLevel = 55),
    OWL_TOWER(Txt("貓頭鷹塔", "Owl Tower"), 16760, unlockLevel = 56),
    ANCIENT_OAK(Txt("古橡樹", "Ancient Oak"), 17210, unlockLevel = 57),
    VINE_ARCH(Txt("藤蔓拱門", "Vine Arch"), 17670, unlockLevel = 58),
    DRUID_STATUE(Txt("德魯伊像", "Druid Statue"), 17670, unlockLevel = 58),
    SPIRIT_CRYSTAL(Txt("森靈水晶", "Forest Crystal"), 18130, unlockLevel = 59),
    TREE_SHRINE(Txt("樹靈祠", "Tree Spirit Shrine"), 18590, unlockLevel = 60),
    SANDSTONE_HOUSE(Txt("砂岩屋", "Sandstone House"), 19060, unlockLevel = 61),
    DATE_PALM(Txt("棗椰樹", "Date Palm"), 19530, unlockLevel = 62),
    OBELISK(Txt("方尖碑", "Obelisk"), 20000, unlockLevel = 63),
    OASIS(Txt("綠洲", "Oasis"), 20480, unlockLevel = 64),
    DESERT_TENT(Txt("沙漠帳篷", "Desert Tent"), 20480, unlockLevel = 64),
    SPHINX(Txt("獅身人面像", "Sphinx"), 20960, unlockLevel = 65),
    MINARET(Txt("宣禮塔", "Minaret"), 21450, unlockLevel = 66),
    CACTUS_GARDEN(Txt("仙人掌花園", "Cactus Garden"), 21940, unlockLevel = 67),
    SUN_GATE(Txt("太陽門", "Sun Gate"), 22430, unlockLevel = 68),
    SCARAB_BANNER(Txt("聖甲蟲旗", "Scarab Flag"), 22430, unlockLevel = 68),
    AMBER_CRYSTAL(Txt("琥珀晶", "Amber Crystal"), 22930, unlockLevel = 69),
    PHARAOH_SHRINE(Txt("法老神殿", "Pharaoh's Temple"), 23430, unlockLevel = 70),
    CARAVAN_LAMP(Txt("商隊燈", "Caravan Lamp"), 23430, unlockLevel = 70),
    SNOW_CABIN(Txt("雪屋", "Igloo"), 23930, unlockLevel = 71),
    SNOW_PINE(Txt("雪松", "Cedar"), 24440, unlockLevel = 72),
    ICE_LAMP(Txt("冰晶燈", "Ice Crystal Lamp"), 24950, unlockLevel = 73),
    FROZEN_LAKE(Txt("冰湖", "Frozen Lake"), 25460, unlockLevel = 74),
    ICE_BANNER(Txt("冰原旗", "Tundra Flag"), 25460, unlockLevel = 74),
    ICE_QUEEN(Txt("冰雪女王像", "Snow Queen Statue"), 25980, unlockLevel = 75),
    ICE_TOWER(Txt("冰塔", "Ice Tower"), 26500, unlockLevel = 76),
    FROST_CRYSTAL(Txt("霜晶", "Frost Crystal"), 27030, unlockLevel = 77),
    AURORA_GATE(Txt("極光門", "Aurora Gate"), 27560, unlockLevel = 78),
    SNOWMAN_STATUE(Txt("雪人像", "Snowman Statue"), 27560, unlockLevel = 78),
    SNOW_SHRINE(Txt("雪神祠", "Snow God Shrine"), 28090, unlockLevel = 79),
    FROST_TREE(Txt("冰霜樹", "Frost Tree"), 28620, unlockLevel = 80),
    COCOA_STALL(Txt("熱可可攤", "Hot Cocoa Stall"), 28620, unlockLevel = 80),
    CLOUD_HOUSE(Txt("雲朵屋", "Cloud House"), 29160, unlockLevel = 81),
    MAGIC_LAMP(Txt("魔法燈", "Magic Lamp"), 29700, unlockLevel = 82),
    SKY_TREE(Txt("天空樹", "Sky Tree"), 30250, unlockLevel = 83),
    WIZARD_TOWER(Txt("巫師塔", "Wizard Tower"), 30790, unlockLevel = 84),
    RUNE_STONE(Txt("符文石", "Rune Stone"), 30790, unlockLevel = 84),
    WYVERN_STATUE(Txt("飛龍雕像", "Wyvern Statue"), 31350, unlockLevel = 85),
    STAR_POOL(Txt("星光池", "Starlight Pool"), 31900, unlockLevel = 86),
    MANA_CRYSTAL(Txt("魔力水晶", "Mana Crystal"), 32460, unlockLevel = 87),
    PORTAL(Txt("傳送門", "Portal"), 33020, unlockLevel = 88),
    MAGIC_BANNER(Txt("魔法旗", "Magic Flag"), 33020, unlockLevel = 88),
    SKY_SHRINE(Txt("天空神殿", "Sky Temple"), 33580, unlockLevel = 89),
    FLOATING_GARDEN(Txt("浮空花園", "Floating Garden"), 34150, unlockLevel = 90),
    MOON_HOUSE(Txt("月光屋", "Moonlight House"), 34720, unlockLevel = 91),
    STAR_TREE(Txt("星之樹", "Star Tree"), 35300, unlockLevel = 92),
    COMET_LAMP(Txt("彗星燈", "Comet Lamp"), 35870, unlockLevel = 93),
    GALAXY_TOWER(Txt("銀河塔", "Galaxy Tower"), 36450, unlockLevel = 94),
    STARDUST_BED(Txt("星塵花圃", "Stardust Bed"), 36450, unlockLevel = 94),
    CELESTIAL_STATUE(Txt("天神像", "Sky God Statue"), 37040, unlockLevel = 95),
    NEBULA_POOL(Txt("星雲池", "Nebula Pool"), 37620, unlockLevel = 96),
    COSMIC_CRYSTAL(Txt("宇宙水晶", "Cosmic Crystal"), 38210, unlockLevel = 97),
    ETERNAL_GATE(Txt("永恆之門", "Eternal Gate"), 38810, unlockLevel = 98),
    LEGEND_BANNER(Txt("傳說旗", "Legend Flag"), 38810, unlockLevel = 98),
    TEMPLE_OF_STARS(Txt("星辰聖殿", "Star Sanctuary"), 39400, unlockLevel = 99),
    HEART_OF_ISLAND(Txt("島之心", "Heart of the Island"), 40000, unlockLevel = 100),
    ETERNAL_TREE(Txt("永恆之樹", "Eternal Tree"), 40000, unlockLevel = 100),

    // 1.0: 80 more coin buildings across Lv1–Lv100.
    WOOD_CHAIR(Txt("木椅", "Wooden Chair"), 50, unlockLevel = 1),
    BOARDWALK(Txt("木棧道", "Boardwalk"), 100, unlockLevel = 2),
    ROSE_BUSH(Txt("玫瑰叢", "Rose Bush"), 240, unlockLevel = 4),
    PHONE_BOOTH(Txt("電話亭", "Phone Booth"), 330, unlockLevel = 5),
    BAKERY(Txt("麵包店", "Bakery"), 420, unlockLevel = 6),
    ICE_CREAM_TRUCK(Txt("冰淇淋車", "Ice Cream Truck"), 520, unlockLevel = 7),
    STRING_LIGHTS(Txt("串燈", "String Lights"), 750, unlockLevel = 9),
    WATER_WHEEL(Txt("水車", "Water Wheel"), 870, unlockLevel = 10),
    ROUND_TABLE(Txt("圓桌", "Round Table"), 990, unlockLevel = 11),
    PEBBLE_FLOOR(Txt("鵝卵石地", "Cobblestones"), 1100, unlockLevel = 12),
    HYDRANGEA(Txt("繡球花", "Hydrangea"), 1400, unlockLevel = 14),
    SIGNPOST(Txt("路牌", "Signpost"), 1550, unlockLevel = 15),
    FLOWER_SHOP(Txt("花店", "Flower Shop"), 1700, unlockLevel = 16),
    CANDLE_STAND(Txt("燭台", "Candlestick"), 1850, unlockLevel = 17),
    LOTUS_POND(Txt("荷花池", "Lotus Pond"), 2150, unlockLevel = 19),
    BOOKSHELF(Txt("書架", "Bookshelf"), 2350, unlockLevel = 20),
    MARBLE_FLOOR(Txt("大理石地", "Marble Floor"), 2500, unlockLevel = 21),
    POTTED_PALM(Txt("棕櫚盆栽", "Potted Palm"), 2650, unlockLevel = 22),
    BIRD_BATH(Txt("鳥浴盆", "Birdbath"), 3050, unlockLevel = 24),
    CAFE(Txt("咖啡廳", "Café"), 3200, unlockLevel = 25),
    TORCH(Txt("火把", "Torch"), 3400, unlockLevel = 26),
    WATERFALL(Txt("小瀑布", "Little Waterfall"), 3600, unlockLevel = 27),
    WARDROBE(Txt("衣櫃", "Wardrobe"), 4000, unlockLevel = 29),
    CHECKER_FLOOR(Txt("格紋地磚", "Checkered Tiles"), 4200, unlockLevel = 30),
    POTTED_CACTUS(Txt("仙人掌盆栽", "Potted Cactus"), 4400, unlockLevel = 31),
    SUNDIAL(Txt("日晷", "Sundial"), 4600, unlockLevel = 32),
    TACKLE_SHOP(Txt("漁具店", "Tackle Shop"), 5000, unlockLevel = 34),
    NEON_SIGN(Txt("霓虹燈牌", "Neon Sign"), 5200, unlockLevel = 35),
    STONE_BASIN(Txt("洗手缽", "Stone Basin"), 5450, unlockLevel = 36),
    OUTDOOR_BED(Txt("露天床", "Outdoor Bed"), 5650, unlockLevel = 37),
    BLUESTONE_FLOOR(Txt("青石板", "Bluestone Slabs"), 6100, unlockLevel = 39),
    DANDELION(Txt("蒲公英", "Dandelion"), 6350, unlockLevel = 40),
    WEATHER_VANE(Txt("風向雞", "Weathercock"), 6550, unlockLevel = 41),
    LIBRARY(Txt("圖書館", "Library"), 6800, unlockLevel = 42),
    PAPER_LANTERN(Txt("紙燈籠", "Paper Lantern"), 7250, unlockLevel = 44),
    CANAL_BRIDGE(Txt("拱橋", "Arched Bridge"), 7500, unlockLevel = 45),
    SOFA(Txt("沙發", "Sofa"), 7750, unlockLevel = 46),
    GRAVEL(Txt("碎石地", "Gravel"), 8000, unlockLevel = 47),
    GRAPE_VINE(Txt("葡萄藤", "Grapevine"), 8500, unlockLevel = 49),
    STONE_CAIRN(Txt("石堆", "Cairn"), 8750, unlockLevel = 50),
    SCHOOL(Txt("學校", "School"), 9000, unlockLevel = 51),
    TEA_TABLE(Txt("茶几", "Coffee Table"), 9250, unlockLevel = 52),
    MOSS_FLOOR(Txt("苔蘚地", "Moss Ground"), 9750, unlockLevel = 54),
    ORANGE_TREE(Txt("橘子樹", "Orange Tree"), 10000, unlockLevel = 55),
    TREE_STUMP(Txt("樹墩", "Tree Stump"), 10300, unlockLevel = 56),
    POST_OFFICE(Txt("郵局", "Post Office"), 10600, unlockLevel = 57),
    PIANO(Txt("鋼琴", "Piano"), 11100, unlockLevel = 59),
    RAINBOW_TILE(Txt("彩虹地磚", "Rainbow Tiles"), 11400, unlockLevel = 60),
    LEMON_TREE(Txt("檸檬樹", "Lemon Tree"), 11700, unlockLevel = 61),
    TOOL_RACK(Txt("工具架", "Tool Rack"), 11900, unlockLevel = 62),
    FIRE_STATION(Txt("消防站", "Fire Station"), 12500, unlockLevel = 64),
    GRANDFATHER_CLOCK(Txt("落地鐘", "Grandfather Clock"), 12800, unlockLevel = 65),
    STARRY_FLOOR(Txt("星空地板", "Starry Floor"), 13100, unlockLevel = 66),
    WILLOW(Txt("柳樹", "Willow"), 13400, unlockLevel = 67),
    WHEELBARROW(Txt("獨輪車", "Wheelbarrow"), 13900, unlockLevel = 69),
    CLINIC(Txt("診所", "Clinic"), 14200, unlockLevel = 70),
    FLOWER_STAND(Txt("花架", "Flower Trellis"), 14500, unlockLevel = 71),
    SNOW_FLOOR(Txt("雪地", "Snowy Ground"), 14800, unlockLevel = 72),
    SUCCULENT(Txt("多肉盆栽", "Potted Succulent"), 15400, unlockLevel = 74),
    FIREWOOD(Txt("柴堆", "Woodpile"), 15700, unlockLevel = 75),
    FARMHOUSE(Txt("農舍", "Farmhouse"), 16000, unlockLevel = 76),
    FIREPLACE(Txt("壁爐", "Fireplace"), 16300, unlockLevel = 77),
    BEACH_MAT(Txt("沙灘地墊", "Beach Mat"), 17000, unlockLevel = 79),
    MORNING_GLORY(Txt("牽牛花架", "Morning Glory Trellis"), 17300, unlockLevel = 80),
    SNOW_GLOBE(Txt("雪花球", "Snow Globe"), 17600, unlockLevel = 81),
    INN(Txt("旅店", "Inn"), 17900, unlockLevel = 82),
    EASEL(Txt("畫架", "Easel"), 18500, unlockLevel = 84),
    PETAL_CARPET(Txt("花瓣地毯", "Petal Carpet"), 18800, unlockLevel = 85),
    STRAWBERRY_FIELD(Txt("草莓田", "Strawberry Field"), 19200, unlockLevel = 86),
    TELESCOPE(Txt("望遠鏡", "Telescope"), 19500, unlockLevel = 87),
    TOWN_HALL(Txt("市政廳", "Town Hall"), 20100, unlockLevel = 89),
    ROCKING_HORSE(Txt("搖搖馬", "Rocking Horse"), 20500, unlockLevel = 90),
    CORN_FIELD(Txt("玉米田", "Cornfield"), 20800, unlockLevel = 91),
    HOT_AIR_BALLOON(Txt("熱氣球", "Hot-Air Balloon"), 21100, unlockLevel = 92),
    MUSEUM(Txt("博物館", "Museum"), 21800, unlockLevel = 94),
    TOY_CHEST(Txt("玩具箱", "Toy Chest"), 22100, unlockLevel = 95),
    TEA_GARDEN(Txt("茶園", "Tea Garden"), 22500, unlockLevel = 96),
    GARDEN_GNOME(Txt("花園小矮人", "Garden Gnome"), 22800, unlockLevel = 97),
    RICE_FIELD(Txt("稻田", "Rice Paddy"), 23500, unlockLevel = 99),
    GINKGO(Txt("銀杏", "Ginkgo"), 23800, unlockLevel = 100),

    // Premium (diamonds). Removing one puts it back in the collection instead of refunding.
    UNICORN(Txt("獨角獸雕像", "Unicorn Statue"), 0, unlockLevel = 3, diamondCost = 30),
    GOLD_STATUE(Txt("黃金雕像", "Golden Statue"), 0, unlockLevel = 6, diamondCost = 50),
    AURORA_LAMP(Txt("極光燈", "Aurora Lamp"), 0, unlockLevel = 8, diamondCost = 40),
    PHOENIX(Txt("鳳凰巢", "Phoenix Nest"), 0, unlockLevel = 12, diamondCost = 80),
    STAR_TOWER(Txt("星辰塔", "Star Tower"), 0, unlockLevel = 18, diamondCost = 120),
    // Diamond-only collection: one every 2 levels up to Lv100.
    CRYSTAL_ROSE(Txt("水晶玫瑰", "Crystal Rose"), 0, unlockLevel = 2, diamondCost = 20),
    RUBY_TREE(Txt("紅寶石樹", "Ruby Tree"), 0, unlockLevel = 4, diamondCost = 30),
    SAPPHIRE_LAMP(Txt("藍寶石燈", "Sapphire Lamp"), 0, unlockLevel = 6, diamondCost = 30),
    EMERALD_STATUE(Txt("翡翠雕像", "Emerald Statue"), 0, unlockLevel = 8, diamondCost = 40),
    AMETHYST_TOWER(Txt("紫晶塔", "Amethyst Tower"), 0, unlockLevel = 10, diamondCost = 40),
    TOPAZ_FOUNTAIN(Txt("黃玉噴泉", "Topaz Fountain"), 0, unlockLevel = 12, diamondCost = 40),
    PEARL_GATE(Txt("珍珠門", "Pearl Gate"), 0, unlockLevel = 14, diamondCost = 50),
    OPAL_CLUSTER(Txt("蛋白石晶簇", "Opal Cluster"), 0, unlockLevel = 16, diamondCost = 50),
    JADE_SHRINE(Txt("玉之祠", "Jade Shrine"), 0, unlockLevel = 18, diamondCost = 60),
    DIAMOND_BANNER(Txt("鑽石旗", "Diamond Flag"), 0, unlockLevel = 20, diamondCost = 60),
    GOLDEN_HOUSE(Txt("黃金小屋", "Golden Cottage"), 0, unlockLevel = 22, diamondCost = 60),
    SILVER_TREE(Txt("白銀樹", "Silver Tree"), 0, unlockLevel = 24, diamondCost = 70),
    ROYAL_LAMP(Txt("皇家燈台", "Royal Lampstand"), 0, unlockLevel = 26, diamondCost = 70),
    KNIGHT_STATUE(Txt("騎士雕像", "Knight Statue"), 0, unlockLevel = 28, diamondCost = 80),
    ROYAL_TOWER(Txt("皇家塔樓", "Royal Tower"), 0, unlockLevel = 30, diamondCost = 80),
    ROYAL_BATH(Txt("皇家浴池", "Royal Bath"), 0, unlockLevel = 32, diamondCost = 80),
    TRIUMPH_ARCH(Txt("凱旋門", "Triumphal Arch"), 0, unlockLevel = 34, diamondCost = 90),
    CROWN_CRYSTAL(Txt("王冠水晶", "Crown Crystal"), 0, unlockLevel = 36, diamondCost = 90),
    ROYAL_CHAPEL(Txt("皇家禮拜堂", "Royal Chapel"), 0, unlockLevel = 38, diamondCost = 100),
    ROYAL_BANNER(Txt("皇家旗幟", "Royal Banner"), 0, unlockLevel = 40, diamondCost = 100),
    FAIRY_HOUSE(Txt("妖精小屋", "Fairy Cottage"), 0, unlockLevel = 42, diamondCost = 100),
    MOONLIGHT_TREE(Txt("月光樹", "Moonlight Tree"), 0, unlockLevel = 44, diamondCost = 110),
    WISH_LAMP(Txt("許願燈", "Wishing Lantern"), 0, unlockLevel = 46, diamondCost = 110),
    ANGEL_STATUE(Txt("天使雕像", "Angel Statue"), 0, unlockLevel = 48, diamondCost = 120),
    ARCHMAGE_TOWER(Txt("大法師塔", "Archmage Tower"), 0, unlockLevel = 50, diamondCost = 120),
    WISHING_POOL(Txt("許願池", "Wishing Well"), 0, unlockLevel = 52, diamondCost = 120),
    RAINBOW_GATE(Txt("彩虹之門", "Rainbow Gate"), 0, unlockLevel = 54, diamondCost = 130),
    PHOENIX_STONE(Txt("鳳凰晶石", "Phoenix Stone"), 0, unlockLevel = 56, diamondCost = 130),
    CLOUD_TEMPLE(Txt("雲上神殿", "Temple in the Clouds"), 0, unlockLevel = 58, diamondCost = 140),
    UNICORN_BANNER(Txt("獨角獸旗", "Unicorn Flag"), 0, unlockLevel = 60, diamondCost = 140),
    CANDY_HOUSE(Txt("糖果屋", "Candy House"), 0, unlockLevel = 62, diamondCost = 140),
    COTTON_CANDY_TREE(Txt("棉花糖樹", "Cotton Candy Tree"), 0, unlockLevel = 64, diamondCost = 150),
    FESTIVAL_LANTERN(Txt("花燈", "Flower Lantern"), 0, unlockLevel = 66, diamondCost = 150),
    TEDDY_STATUE(Txt("泰迪熊雕像", "Teddy Bear Statue"), 0, unlockLevel = 68, diamondCost = 160),
    TOY_TOWER(Txt("玩具塔", "Toy Tower"), 0, unlockLevel = 70, diamondCost = 160),
    CHOCOLATE_POOL(Txt("巧克力池", "Chocolate Pool"), 0, unlockLevel = 72, diamondCost = 160),
    CAKE_ARCH(Txt("蛋糕拱門", "Cake Arch"), 0, unlockLevel = 74, diamondCost = 170),
    SUGAR_CRYSTAL(Txt("冰糖晶", "Rock Candy Crystal"), 0, unlockLevel = 76, diamondCost = 170),
    DESSERT_TEMPLE(Txt("甜點神殿", "Dessert Temple"), 0, unlockLevel = 78, diamondCost = 180),
    CARNIVAL_BANNER(Txt("嘉年華旗", "Carnival Flag"), 0, unlockLevel = 80, diamondCost = 180),
    DRAGON_NEST(Txt("龍之巢", "Dragon's Nest"), 0, unlockLevel = 82, diamondCost = 180),
    DRAGON_TREE(Txt("龍血樹", "Dragon Blood Tree"), 0, unlockLevel = 84, diamondCost = 190),
    DRAGON_LAMP(Txt("龍火燈", "Dragonfire Lamp"), 0, unlockLevel = 86, diamondCost = 190),
    DRAGON_KING(Txt("龍王像", "Dragon King Statue"), 0, unlockLevel = 88, diamondCost = 200),
    DRAGON_TOWER(Txt("龍塔", "Dragon Tower"), 0, unlockLevel = 90, diamondCost = 200),
    DRAGON_SPRING(Txt("龍泉", "Dragon Spring"), 0, unlockLevel = 92, diamondCost = 200),
    DRAGON_GATE(Txt("龍門", "Dragon Gate"), 0, unlockLevel = 94, diamondCost = 210),
    DRAGON_PEARL(Txt("龍珠", "Dragon Pearl"), 0, unlockLevel = 96, diamondCost = 210),
    DRAGON_TEMPLE(Txt("龍神殿", "Dragon Temple"), 0, unlockLevel = 98, diamondCost = 220),
    DRAGON_BANNER(Txt("龍旗", "Dragon Flag"), 0, unlockLevel = 100, diamondCost = 220),

    // 1.0: 70 more diamond buildings.
    PEARL_SHELL(Txt("珍珠貝", "Pearl Oyster"), 0, unlockLevel = 1, diamondCost = 20),
    ROCKET(Txt("火箭", "Rocket"), 0, unlockLevel = 2, diamondCost = 25),
    PUMPKIN_CARRIAGE(Txt("南瓜馬車", "Pumpkin Carriage"), 0, unlockLevel = 4, diamondCost = 30),
    STEAM_ENGINE(Txt("蒸汽機", "Steam Engine"), 0, unlockLevel = 5, diamondCost = 30),
    STONE_HEAD(Txt("摩艾石像", "Moai"), 0, unlockLevel = 7, diamondCost = 35),
    SPRING_BLOSSOM(Txt("春櫻樹", "Spring Cherry Tree"), 0, unlockLevel = 8, diamondCost = 40),
    QILIN(Txt("麒麟", "Qilin"), 0, unlockLevel = 10, diamondCost = 45),
    SEAHORSE_STATUE(Txt("海馬雕像", "Seahorse Statue"), 0, unlockLevel = 11, diamondCost = 45),
    UFO(Txt("幽浮", "UFO"), 0, unlockLevel = 12, diamondCost = 50),
    GLASS_SLIPPER(Txt("玻璃鞋", "Glass Slipper"), 0, unlockLevel = 14, diamondCost = 50),
    GEAR_TOWER(Txt("齒輪塔", "Gear Tower"), 0, unlockLevel = 15, diamondCost = 55),
    JADE_DRAGON(Txt("玉龍", "Jade Dragon"), 0, unlockLevel = 17, diamondCost = 60),
    SURFBOARD(Txt("衝浪板", "Surfboard"), 0, unlockLevel = 18, diamondCost = 60),
    PEGASUS(Txt("天馬", "Pegasus"), 0, unlockLevel = 20, diamondCost = 65),
    WHALE_FOUNTAIN(Txt("鯨魚噴泉", "Whale Fountain"), 0, unlockLevel = 21, diamondCost = 70),
    PLANET_GLOBE(Txt("行星儀", "Orrery"), 0, unlockLevel = 23, diamondCost = 75),
    MAGIC_MIRROR(Txt("魔鏡", "Magic Mirror"), 0, unlockLevel = 24, diamondCost = 75),
    CLOCKWORK_OWL(Txt("發條貓頭鷹", "Clockwork Owl"), 0, unlockLevel = 25, diamondCost = 80),
    TERRACOTTA(Txt("兵馬俑", "Terracotta Warrior"), 0, unlockLevel = 27, diamondCost = 80),
    AUTUMN_GATE(Txt("秋楓門", "Autumn Maple Gate"), 0, unlockLevel = 28, diamondCost = 85),
    GRIFFIN_NEST(Txt("獅鷲巢", "Griffin's Nest"), 0, unlockLevel = 30, diamondCost = 90),
    CORAL_CASTLE(Txt("珊瑚城堡", "Coral Castle"), 0, unlockLevel = 31, diamondCost = 90),
    SATELLITE(Txt("人造衛星", "Satellite"), 0, unlockLevel = 33, diamondCost = 95),
    BEANSTALK(Txt("魔豆藤", "Magic Beanstalk"), 0, unlockLevel = 34, diamondCost = 100),
    AIRSHIP(Txt("飛行船", "Airship"), 0, unlockLevel = 35, diamondCost = 100),
    MAYAN_PYRAMID(Txt("馬雅金字塔", "Maya Pyramid"), 0, unlockLevel = 37, diamondCost = 105),
    WINTER_SLED(Txt("雪橇", "Sled"), 0, unlockLevel = 38, diamondCost = 105),
    KITSUNE_SHRINE(Txt("狐神社", "Fox Shrine"), 0, unlockLevel = 40, diamondCost = 110),
    OCTOPUS_SLIDE(Txt("章魚溜滑梯", "Octopus Slide"), 0, unlockLevel = 41, diamondCost = 115),
    ASTRONAUT_STATUE(Txt("太空人雕像", "Astronaut Statue"), 0, unlockLevel = 43, diamondCost = 120),
    GINGERBREAD_MAN(Txt("薑餅人", "Gingerbread Man"), 0, unlockLevel = 44, diamondCost = 120),
    BRASS_LAMP(Txt("黃銅燈", "Brass Lamp"), 0, unlockLevel = 45, diamondCost = 125),
    GREEK_COLUMN(Txt("希臘神柱", "Greek Column"), 0, unlockLevel = 47, diamondCost = 130),
    SNOW_CASTLE(Txt("冰雪城堡", "Ice Castle"), 0, unlockLevel = 48, diamondCost = 130),
    THUNDERBIRD(Txt("雷鳥", "Thunderbird"), 0, unlockLevel = 50, diamondCost = 135),
    JELLYFISH_LAMP(Txt("水母燈", "Jellyfish Lamp"), 0, unlockLevel = 51, diamondCost = 135),
    MOON_ROCK(Txt("月岩", "Moon Rock"), 0, unlockLevel = 53, diamondCost = 140),
    PRINCESS_TOWER(Txt("公主塔", "Princess Tower"), 0, unlockLevel = 54, diamondCost = 145),
    ROBOT(Txt("機器人", "Robot"), 0, unlockLevel = 56, diamondCost = 150),
    VIKING_SHIP(Txt("維京船", "Viking Ship"), 0, unlockLevel = 57, diamondCost = 150),
    HARVEST_BASKET(Txt("豐收籃", "Harvest Basket"), 0, unlockLevel = 58, diamondCost = 155),
    KRAKEN(Txt("海怪", "Sea Monster"), 0, unlockLevel = 60, diamondCost = 160),
    TREASURE_CHEST(Txt("寶藏箱", "Treasure Chest"), 0, unlockLevel = 61, diamondCost = 160),
    STAR_GATE(Txt("星門", "Stargate"), 0, unlockLevel = 63, diamondCost = 165),
    FROG_PRINCE(Txt("青蛙王子", "Frog Prince"), 0, unlockLevel = 64, diamondCost = 165),
    TESLA_COIL(Txt("特斯拉線圈", "Tesla Coil"), 0, unlockLevel = 66, diamondCost = 170),
    STONE_CIRCLE(Txt("巨石陣", "Stonehenge"), 0, unlockLevel = 67, diamondCost = 175),
    EASTER_EGG(Txt("彩蛋", "Easter Egg"), 0, unlockLevel = 68, diamondCost = 175),
    PHOENIX_FEATHER(Txt("鳳凰羽", "Phoenix Feather"), 0, unlockLevel = 70, diamondCost = 180),
    SHIP_WRECK(Txt("沉船", "Shipwreck"), 0, unlockLevel = 71, diamondCost = 185),
    METEOR(Txt("隕石", "Meteorite"), 0, unlockLevel = 73, diamondCost = 190),
    SPINNING_WHEEL(Txt("紡車", "Spinning Wheel"), 0, unlockLevel = 74, diamondCost = 190),
    STEAM_TRAIN(Txt("蒸汽火車", "Steam Train"), 0, unlockLevel = 76, diamondCost = 195),
    ANCIENT_SCROLL(Txt("古卷軸", "Ancient Scroll"), 0, unlockLevel = 77, diamondCost = 195),
    CHRISTMAS_TREE(Txt("聖誕樹", "Christmas Tree"), 0, unlockLevel = 78, diamondCost = 200),
    WHITE_TIGER(Txt("白虎", "White Tiger"), 0, unlockLevel = 80, diamondCost = 205),
    MERMAID_THRONE(Txt("人魚王座", "Mermaid Throne"), 0, unlockLevel = 81, diamondCost = 205),
    SPACE_STATION(Txt("太空站", "Space Station"), 0, unlockLevel = 83, diamondCost = 210),
    WISHING_STAR(Txt("許願星", "Wishing Star"), 0, unlockLevel = 84, diamondCost = 215),
    PIPE_ORGAN(Txt("管風琴", "Pipe Organ"), 0, unlockLevel = 86, diamondCost = 220),
    GOLD_MASK(Txt("黃金面具", "Golden Mask"), 0, unlockLevel = 87, diamondCost = 220),
    NEW_YEAR_DRUM(Txt("新年鼓", "New Year Drum"), 0, unlockLevel = 89, diamondCost = 225),
    BLACK_TORTOISE(Txt("玄武", "Black Tortoise"), 0, unlockLevel = 90, diamondCost = 225),
    TRIDENT(Txt("三叉戟", "Trident"), 0, unlockLevel = 91, diamondCost = 230),
    ALIEN_PLANT(Txt("外星植物", "Alien Plant"), 0, unlockLevel = 93, diamondCost = 235),
    BOOK_HOUSE(Txt("故事書屋", "Storybook House"), 0, unlockLevel = 94, diamondCost = 235),
    INVENTOR_LAB(Txt("發明家實驗室", "Inventor's Lab"), 0, unlockLevel = 96, diamondCost = 240),
    ZIGGURAT(Txt("塔廟", "Ziggurat"), 0, unlockLevel = 97, diamondCost = 245),
    FIREWORKS(Txt("煙火台", "Fireworks Stand"), 0, unlockLevel = 99, diamondCost = 250),
    AZURE_DRAGON(Txt("青龍", "Azure Dragon"), 0, unlockLevel = 100, diamondCost = 250),

    // 競賽版: twelve more stalls, unlocked along the way to Lv98 (StallRules: later = slower bar, bigger pay).
    LEMONADE_STAND(Txt("檸檬水攤", "Lemonade Stand"), 620, unlockLevel = 13),
    NOODLE_STALL(Txt("拉麵攤", "Ramen Stall"), 1600, unlockLevel = 18),
    TAKOYAKI_STALL(Txt("章魚燒攤", "Takoyaki Stall"), 3000, unlockLevel = 22),
    BOBA_STALL(Txt("珍奶攤", "Bubble Tea Stall"), 7600, unlockLevel = 33),
    FLOWER_STALL(Txt("花束攤", "Bouquet Stall"), 9000, unlockLevel = 45),
    BBQ_STALL(Txt("燒烤攤", "BBQ Stall"), 12000, unlockLevel = 52),
    TEA_HOUSE_STALL(Txt("茶屋", "Tea House"), 17000, unlockLevel = 58),
    SPICE_BAZAAR(Txt("香料市集", "Spice Market"), 23000, unlockLevel = 70),
    CANDY_FLOSS_CART(Txt("棉花糖車", "Cotton Candy Cart"), 20000, unlockLevel = 75),
    PASTRY_STALL(Txt("甜點舖", "Sweet Shop"), 30000, unlockLevel = 86),
    STARGAZE_CAFE(Txt("星空咖啡車", "Starry Coffee Cart"), 34000, unlockLevel = 92),
    GOLDEN_FEAST_STALL(Txt("黃金盛宴攤", "Golden Feast Stall"), 38000, unlockLevel = 98),

    // Glory series (榮耀系列): members only (島主月卡) in the store build; the competition build sold them for coins.
    MEMBER_TEMPLE(Txt("榮耀神殿", "Temple of Glory"), 500, subscriberOnly = true),
    MEMBER_GARDEN(Txt("榮耀花園", "Garden of Glory"), 500, subscriberOnly = true),

    // 1.0: 50 more of the glory series.
    MEMBER_GATE(Txt("榮耀之門", "Gate of Glory"), 180, unlockLevel = 1, subscriberOnly = true),
    AURORA_HOUSE(Txt("極光小屋", "Aurora Cabin"), 220, unlockLevel = 3, subscriberOnly = true),
    SAKURA_HOUSE(Txt("櫻花小屋", "Sakura Cabin"), 280, unlockLevel = 5, subscriberOnly = true),
    SUN_THRONE(Txt("太陽王座", "Sun Throne"), 320, unlockLevel = 7, subscriberOnly = true),
    GOLD_FOUNTAIN(Txt("黃金噴泉", "Golden Fountain"), 380, unlockLevel = 9, subscriberOnly = true),
    MEMBER_FOUNTAIN(Txt("榮耀噴泉", "Fountain of Glory"), 420, unlockLevel = 11, subscriberOnly = true),
    AURORA_TREE(Txt("極光樹", "Aurora Tree"), 480, unlockLevel = 13, subscriberOnly = true),
    SAKURA_BRIDGE(Txt("櫻花橋", "Sakura Bridge"), 520, unlockLevel = 15, subscriberOnly = true),
    MOON_SWING(Txt("月亮鞦韆", "Moon Swing"), 580, unlockLevel = 17, subscriberOnly = true),
    GOLD_PIANO(Txt("黃金鋼琴", "Golden Piano"), 620, unlockLevel = 19, subscriberOnly = true),
    MEMBER_STATUE(Txt("榮耀雕像", "Statue of Glory"), 680, unlockLevel = 21, subscriberOnly = true),
    AURORA_POOL(Txt("極光池", "Aurora Pool"), 720, unlockLevel = 23, subscriberOnly = true),
    SAKURA_LANTERN(Txt("櫻花燈籠", "Sakura Lantern"), 780, unlockLevel = 25, subscriberOnly = true),
    STAR_FOUNTAIN(Txt("星之泉", "Star Spring"), 820, unlockLevel = 27, subscriberOnly = true),
    GOLD_GAZEBO(Txt("黃金涼亭", "Golden Gazebo"), 880, unlockLevel = 29, subscriberOnly = true),
    MEMBER_TOWER(Txt("榮耀塔", "Tower of Glory"), 920, unlockLevel = 31, subscriberOnly = true),
    AURORA_TOWER(Txt("極光塔", "Aurora Tower"), 980, unlockLevel = 33, subscriberOnly = true),
    SAKURA_SWING(Txt("櫻花鞦韆", "Sakura Swing"), 1000, unlockLevel = 35, subscriberOnly = true),
    ZODIAC_WHEEL(Txt("星座輪", "Zodiac Wheel"), 1100, unlockLevel = 37, subscriberOnly = true),
    GOLD_LION(Txt("黃金獅子", "Golden Lion"), 1100, unlockLevel = 39, subscriberOnly = true),
    MEMBER_LAMP(Txt("榮耀燈", "Lamp of Glory"), 1200, unlockLevel = 41, subscriberOnly = true),
    AURORA_ARCH(Txt("極光拱門", "Aurora Arch"), 1200, unlockLevel = 43, subscriberOnly = true),
    SAKURA_FOUNTAIN(Txt("櫻花噴泉", "Sakura Fountain"), 1300, unlockLevel = 45, subscriberOnly = true),
    CELESTIAL_GLOBE(Txt("天球儀", "Celestial Globe"), 1300, unlockLevel = 47, subscriberOnly = true),
    GOLD_CLOCK(Txt("黃金時鐘", "Golden Clock"), 1400, unlockLevel = 49, subscriberOnly = true),
    MEMBER_TREE(Txt("榮耀之樹", "Tree of Glory"), 1450, unlockLevel = 52, subscriberOnly = true),
    AURORA_CRYSTAL(Txt("極光水晶", "Aurora Crystal"), 1500, unlockLevel = 54, subscriberOnly = true),
    SAKURA_PAVILION(Txt("櫻花亭", "Sakura Pavilion"), 1550, unlockLevel = 56, subscriberOnly = true),
    MOON_RABBIT(Txt("玉兔", "Moon Rabbit"), 1600, unlockLevel = 58, subscriberOnly = true),
    GOLD_FLOOR(Txt("黃金地磚", "Golden Tiles"), 1650, unlockLevel = 60, subscriberOnly = true),
    MEMBER_BANNER(Txt("榮耀旗", "Flag of Glory"), 1700, unlockLevel = 62, subscriberOnly = true),
    AURORA_BENCH(Txt("極光長椅", "Aurora Bench"), 1750, unlockLevel = 64, subscriberOnly = true),
    SAKURA_FLOOR(Txt("櫻花地毯", "Sakura Carpet"), 1800, unlockLevel = 66, subscriberOnly = true),
    STAR_BRIDGE(Txt("星橋", "Star Bridge"), 1850, unlockLevel = 68, subscriberOnly = true),
    GOLD_LEAF_TREE(Txt("金葉樹", "Gold Leaf Tree"), 1900, unlockLevel = 70, subscriberOnly = true),
    MEMBER_THRONE(Txt("榮耀王座", "Throne of Glory"), 1950, unlockLevel = 72, subscriberOnly = true),
    AURORA_FLOOR(Txt("極光地板", "Aurora Floor"), 2000, unlockLevel = 74, subscriberOnly = true),
    SAKURA_BENCH(Txt("櫻花長椅", "Sakura Bench"), 2050, unlockLevel = 76, subscriberOnly = true),
    SOLAR_LAMP(Txt("太陽燈", "Sun Lamp"), 2100, unlockLevel = 78, subscriberOnly = true),
    GOLD_VAULT(Txt("金庫", "Treasury"), 2150, unlockLevel = 80, subscriberOnly = true),
    MEMBER_CARRIAGE(Txt("榮耀馬車", "Carriage of Glory"), 2200, unlockLevel = 82, subscriberOnly = true),
    AURORA_BANNER(Txt("極光旗", "Aurora Flag"), 2250, unlockLevel = 84, subscriberOnly = true),
    SAKURA_SHRINE(Txt("櫻花神社", "Sakura Shrine"), 2300, unlockLevel = 86, subscriberOnly = true),
    ECLIPSE_GATE(Txt("日蝕之門", "Eclipse Gate"), 2350, unlockLevel = 88, subscriberOnly = true),
    GOLD_HARP(Txt("黃金豎琴", "Golden Harp"), 2400, unlockLevel = 90, subscriberOnly = true),
    MEMBER_CRYSTAL(Txt("榮耀水晶", "Crystal of Glory"), 2450, unlockLevel = 92, subscriberOnly = true),
    AURORA_STATUE(Txt("極光雕像", "Aurora Statue"), 2500, unlockLevel = 94, subscriberOnly = true),
    SAKURA_GOLD_TREE(Txt("金櫻樹", "Golden Sakura"), 2550, unlockLevel = 96, subscriberOnly = true),
    NEBULA_TREE(Txt("星雲樹", "Nebula Tree"), 2600, unlockLevel = 98, subscriberOnly = true),
    CROWN_STATUE(Txt("皇冠雕像", "Crown Statue"), 2650, unlockLevel = 100, subscriberOnly = true),
    // Winter-limited (冬季限定): sold only while Season.WINTER is open
    WINTER_SNOWBALLS(Txt("雪球堆", "Snowball Pile"), 15, unlockLevel = 1, season = Season.WINTER),
    WINTER_ICICLE_FENCE(Txt("冰柱圍籬（╲）", "Icicle Fence (╲)"), 40, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_Y(Txt("冰柱圍籬（╱）", "Icicle Fence (╱)"), 40, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_TOP(Txt("冰柱圍籬轉角（上）", "Icicle Fence Corner (Top)"), 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_BOTTOM(Txt("冰柱圍籬轉角（下）", "Icicle Fence Corner (Bottom)"), 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_LEFT(Txt("冰柱圍籬轉角（左）", "Icicle Fence Corner (Left)"), 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_ICICLE_FENCE_CORNER_RIGHT(Txt("冰柱圍籬轉角（右）", "Icicle Fence Corner (Right)"), 45, unlockLevel = 2, season = Season.WINTER),
    WINTER_MITTEN_LINE(Txt("手套曬衣繩", "Mitten Clothesline"), 60, unlockLevel = 3, season = Season.WINTER),
    WINTER_COCOA_STALL(Txt("熱可可小舖", "Hot Cocoa Shop"), 150, unlockLevel = 5, season = Season.WINTER),
    WINTER_SNOW_LANTERN(Txt("雪燈籠", "Snow Lantern"), 300, unlockLevel = 8, season = Season.WINTER),
    WINTER_HOLLY_BUSH(Txt("冬青叢", "Holly Bush"), 320, unlockLevel = 9, season = Season.WINTER),
    WINTER_SLED_RACK(Txt("雪橇架", "Sled Rack"), 520, unlockLevel = 11, season = Season.WINTER),
    WINTER_CHESTNUT_STALL(Txt("糖炒栗子攤", "Roast Chestnut Stall"), 1100, unlockLevel = 15, season = Season.WINTER),
    WINTER_PENGUIN(Txt("企鵝", "Penguin"), 1700, unlockLevel = 17, season = Season.WINTER),
    WINTER_IGLOO(Txt("冰屋", "Ice Hut"), 2300, unlockLevel = 19, season = Season.WINTER),
    WINTER_WREATH_GATE(Txt("花圈拱門", "Wreath Arch"), 3000, unlockLevel = 21, season = Season.WINTER),
    WINTER_CANDY_LAMP(Txt("拐杖糖燈柱", "Candy Cane Lamppost"), 4400, unlockLevel = 23, season = Season.WINTER),
    WINTER_SKI_LODGE(Txt("滑雪小屋", "Ski Lodge"), 3800, unlockLevel = 25, season = Season.WINTER),
    WINTER_FROST_FERN(Txt("霜蕨", "Frost Fern"), 4300, unlockLevel = 27, season = Season.WINTER),
    WINTER_ICE_FOUNTAIN(Txt("冰噴泉", "Ice Fountain"), 5000, unlockLevel = 30, season = Season.WINTER),
    WINTER_REINDEER(Txt("麋鹿", "Moose"), 5500, unlockLevel = 32, season = Season.WINTER),
    WINTER_STOCKING_BANNER(Txt("聖誕襪旗", "Stocking Flag"), 6000, unlockLevel = 34, season = Season.WINTER),
    WINTER_HOTPOT_STALL(Txt("火鍋攤", "Hot Pot Stall"), 6800, unlockLevel = 37, season = Season.WINTER),
    WINTER_CABIN_STOVE(Txt("柴火暖爐", "Wood Stove"), 11500, unlockLevel = 43, season = Season.WINTER),
    WINTER_POLAR_BEAR(Txt("北極熊", "Polar Bear"), 9300, unlockLevel = 46, season = Season.WINTER),
    WINTER_SKATE_RINK(Txt("溜冰場", "Ice Rink"), 10500, unlockLevel = 50, season = Season.WINTER),
    WINTER_BELL_TOWER(Txt("聖誕鐘樓", "Christmas Bell Tower"), 11700, unlockLevel = 54, season = Season.WINTER),
    WINTER_PLUM_TREE(Txt("冬梅樹", "Winter Plum"), 13000, unlockLevel = 58, season = Season.WINTER),
    WINTER_GIFT_PILE(Txt("禮物堆", "Gift Pile"), 14300, unlockLevel = 62, season = Season.WINTER),
    WINTER_SNOW_OWL(Txt("雪鴞", "Snowy Owl"), 16000, unlockLevel = 67, season = Season.WINTER),
    WINTER_ICE_PALACE_GATE(Txt("冰宮之門", "Ice Palace Gate"), 29800, unlockLevel = 73, season = Season.WINTER),
    WINTER_STAR_TREE(Txt("星光冬樹", "Starlit Winter Tree"), 34000, unlockLevel = 80, season = Season.WINTER),
    WINTER_ICE_PATH(Txt("冰面小徑", "Icy Path"), 170, unlockLevel = 6, season = Season.WINTER),
    WINTER_WOOL_RUG(Txt("毛毯地墊", "Blanket Mat"), 780, unlockLevel = 13, season = Season.WINTER),
    WINTER_SNOWFLAKE_TILE(Txt("雪花地磚", "Snowflake Tiles"), 7600, unlockLevel = 40, season = Season.WINTER),
    WINTER_CRYSTAL_SNOWMAN(Txt("水晶雪人", "Crystal Snowman"), 0, unlockLevel = 4, diamondCost = 30, season = Season.WINTER),
    WINTER_MUSIC_BOX(Txt("冬日音樂盒", "Winter Music Box"), 0, unlockLevel = 9, diamondCost = 40, season = Season.WINTER),
    WINTER_SANTA_SLEIGH(Txt("耶誕雪橇", "Santa's Sleigh"), 0, unlockLevel = 15, diamondCost = 55, season = Season.WINTER),
    WINTER_ICE_DRAGON(Txt("冰龍", "Ice Dragon"), 0, unlockLevel = 22, diamondCost = 70, season = Season.WINTER),
    WINTER_SNOW_FAIRY(Txt("雪精靈", "Snow Sprite"), 0, unlockLevel = 28, diamondCost = 85, season = Season.WINTER),
    WINTER_GINGER_HOUSE(Txt("薑餅屋", "Gingerbread House"), 0, unlockLevel = 34, diamondCost = 100, season = Season.WINTER),
    WINTER_AURORA_WHALE(Txt("極光鯨", "Aurora Whale"), 0, unlockLevel = 40, diamondCost = 115, season = Season.WINTER),
    WINTER_ICE_CAROUSEL(Txt("冰雪旋轉木馬", "Snowy Carousel"), 0, unlockLevel = 46, diamondCost = 130, season = Season.WINTER),
    WINTER_FROST_PHOENIX(Txt("霜鳳凰", "Frost Phoenix"), 0, unlockLevel = 52, diamondCost = 145, season = Season.WINTER),
    WINTER_TRAIN(Txt("冬季小火車", "Winter Train"), 0, unlockLevel = 58, diamondCost = 160, season = Season.WINTER),
    WINTER_CRYSTAL_TREE(Txt("冰晶聖誕樹", "Ice Crystal Christmas Tree"), 0, unlockLevel = 64, diamondCost = 175, season = Season.WINTER),
    WINTER_SNOW_LION(Txt("雪獅", "Snow Lion"), 0, unlockLevel = 70, diamondCost = 190, season = Season.WINTER),
    WINTER_ICE_LIGHTHOUSE(Txt("冰燈塔", "Ice Lighthouse"), 0, unlockLevel = 77, diamondCost = 205, season = Season.WINTER),
    WINTER_NORTH_STAR(Txt("北極星台", "Pole Star Platform"), 0, unlockLevel = 85, diamondCost = 225, season = Season.WINTER),
    WINTER_PALACE(Txt("冬宮", "Winter Palace"), 0, unlockLevel = 93, diamondCost = 245, season = Season.WINTER),
    WINTER_MEMBER_GLOBE(Txt("榮耀雪景球", "Snow Globe of Glory"), 220, unlockLevel = 1, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_CHALET(Txt("榮耀木屋", "Cabin of Glory"), 700, unlockLevel = 20, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_THRONE(Txt("冰晶王座", "Ice Throne"), 1350, unlockLevel = 45, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_CROWN(Txt("冬之皇冠", "Winter Crown"), 2600, unlockLevel = 95, subscriberOnly = true, season = Season.WINTER),
    WINTER_MEMBER_AURORA_RUG(Txt("極光雪毯", "Aurora Snow Blanket"), 1950, unlockLevel = 70, subscriberOnly = true, season = Season.WINTER),

    // 0.58.0: big buildings (2×2 tiles), funny ones, and animals that walk around once placed.
    BIG_WINDMILL(Txt("大風車", "Big Windmill"), 3000, unlockLevel = 15, size = 2),
    GIANT_TREE(Txt("巨木", "Giant Tree"), 4000, unlockLevel = 20, size = 2),
    CAROUSEL(Txt("旋轉木馬", "Carousel"), 6500, unlockLevel = 25, size = 2),
    FERRIS_WHEEL(Txt("摩天輪", "Ferris Wheel"), 9000, unlockLevel = 30, size = 2),
    GRAND_CASTLE(Txt("大城堡", "Grand Castle"), 18000, unlockLevel = 45, size = 2),
    BIG_TEMPLE(Txt("大神殿", "Grand Temple"), 26000, unlockLevel = 60, size = 2),
    GIANT_DUCK(Txt("巨型小鴨", "Giant Duck"), 120, unlockLevel = 2),
    BANANA_PEEL(Txt("香蕉皮陷阱", "Banana Peel Trap"), 60, unlockLevel = 1),
    SALTED_FISH(Txt("鹹魚翻身", "Flipping Salted Fish"), 200, unlockLevel = 4),
    TOILET_THRONE(Txt("馬桶王座", "Toilet Throne"), 300, unlockLevel = 5),
    DANCING_CACTUS(Txt("跳舞仙人掌", "Dancing Cactus"), 450, unlockLevel = 7),
    GOLDEN_POOP(Txt("黃金便便", "Golden Poop"), 500, unlockLevel = 8),
    SLEEPY_CAT_PILE(Txt("貓咪疊疊樂", "Cat Tower Stack"), 700, unlockLevel = 10),
    FLYING_PIG(Txt("會飛的豬", "Flying Pig"), 900, unlockLevel = 12),
    CHICKEN_LEG(Txt("雞腿雕像", "Drumstick Statue"), 1100, unlockLevel = 15),
    BOBA_TOWER(Txt("珍奶塔", "Bubble Tea Tower"), 1500, unlockLevel = 18),
    UFO_COW(Txt("外星人抓牛", "Alien Cow Abduction"), 2500, unlockLevel = 25),
    MOAI_SUNGLASSES(Txt("戴墨鏡石像", "Statue in Sunglasses"), 4000, unlockLevel = 32),
    DUCKLING(Txt("小鴨", "Duckling"), 150, unlockLevel = 2),
    PIGLET(Txt("小豬", "Piglet"), 250, unlockLevel = 4),
    SHIBA(Txt("柴犬", "Shiba"), 300, unlockLevel = 3),
    TURTLE(Txt("烏龜", "Turtle"), 350, unlockLevel = 5),
    CORGI(Txt("柯基", "Corgi"), 450, unlockLevel = 6),
    HEDGEHOG(Txt("刺蝟", "Hedgehog"), 500, unlockLevel = 8),
    PENGUIN(Txt("企鵝", "Penguin"), 600, unlockLevel = 9),
    CAPYBARA(Txt("水豚", "Capybara"), 800, unlockLevel = 12),
    FOX(Txt("狐狸", "Fox"), 1000, unlockLevel = 14),
    ALPACA(Txt("羊駝", "Alpaca"), 1200, unlockLevel = 16),
    PANDA(Txt("熊貓", "Panda"), 2200, unlockLevel = 22),
    DINO(Txt("小恐龍", "Baby Dino"), 5000, unlockLevel = 35),

    // Daily chest (drift items)
    SHELL(Txt("貝殼", "Seashell"), 0, purchasable = false),
    STARFISH(Txt("海星", "Starfish"), 0, purchasable = false),
    CRAB(Txt("螃蟹", "Crab"), 0, purchasable = false),
    BOTTLE(Txt("漂流瓶", "Message in a Bottle"), 0, purchasable = false),
    FLAG(Txt("小旗子", "Little Flag"), 0, purchasable = false),
    SANDCASTLE(Txt("沙堡", "Sandcastle"), 0, purchasable = false),

    // Streak milestones
    CAMPFIRE(Txt("營火", "Campfire"), 0, purchasable = false),
    LIGHTHOUSE(Txt("燈塔", "Lighthouse"), 0, purchasable = false),
    WINDMILL(Txt("風車", "Windmill"), 0, purchasable = false),

    // 友誼等級 gifts (競賽版 0.80.10, domain/Bonds.kt): Lv5 and Lv10 with a friend
    FRIEND_BENCH(Txt("友誼長椅", "Friendship Bench"), 0, purchasable = false),
    FRIEND_TREE(Txt("友誼之樹", "Friendship Tree"), 0, purchasable = false),

    // 主題通行證限定 (1.0.0, domain/PassThemes.kt): 豪華版第 15、30、50 階，各月主題各三款
    PASS_NY_LANTERNS(Txt("新春燈籠串", "New Year Lanterns"), 0, purchasable = false),
    PASS_NY_LION(Txt("醒獅", "Lion Dance"), 0, purchasable = false),
    PASS_NY_GATE(Txt("新春牌樓", "Lunar New Year Gate"), 0, purchasable = false),
    PASS_VAL_ROSES(Txt("玫瑰花叢", "Rose Bush"), 0, purchasable = false),
    PASS_VAL_SWING(Txt("愛心鞦韆", "Heart Swing"), 0, purchasable = false),
    PASS_VAL_ARCH(Txt("愛心拱門", "Heart Arch"), 0, purchasable = false),
    PASS_SPRING_KITE(Txt("春日風箏", "Spring Kite"), 0, purchasable = false),
    PASS_SPRING_BUNNY(Txt("花園小兔", "Garden Bunny"), 0, purchasable = false),
    PASS_SPRING_BLOSSOM(Txt("桃花樹", "Peach Blossom Tree"), 0, purchasable = false),
    PASS_GRAD_CAP(Txt("學士帽雕像", "Graduation Cap"), 0, purchasable = false),
    PASS_GRAD_PODIUM(Txt("畢業講台", "Graduation Podium"), 0, purchasable = false),
    PASS_GRAD_FLAME_TREE(Txt("鳳凰木", "Flame Tree"), 0, purchasable = false),
    // 1.0.0: a theme for every month (4 月童趣樂園 … 12 月冬日慶典), three each at 豪華版 tiers 15, 30, 50
    PASS_KID_BALLOONS(Txt("彩色氣球", "Party Balloons"), 0, purchasable = false),
    PASS_KID_SLIDE(Txt("溜滑梯", "Playground Slide"), 0, purchasable = false),
    PASS_KID_TEACUPS(Txt("旋轉咖啡杯", "Spinning Teacups"), 0, purchasable = false),
    PASS_MOM_CARNATION(Txt("康乃馨盆栽", "Carnation Pot"), 0, purchasable = false),
    PASS_MOM_TEA(Txt("午茶桌", "Afternoon Tea Table"), 0, purchasable = false),
    PASS_MOM_GIFT(Txt("感恩大禮盒", "Thank-You Gift Box"), 0, purchasable = false),
    PASS_SUM_WATERMELON(Txt("大西瓜", "Watermelon Slice"), 0, purchasable = false),
    PASS_SUM_SHAVED_ICE(Txt("剉冰攤", "Shaved Ice Stand"), 0, purchasable = false),
    PASS_SUM_CASTLE(Txt("沙灘城堡", "Beach Castle"), 0, purchasable = false),
    PASS_QX_MAGPIE(Txt("喜鵲", "Magpie"), 0, purchasable = false),
    PASS_QX_STAR_LANTERN(Txt("星星燈", "Star Lantern"), 0, purchasable = false),
    PASS_QX_BRIDGE(Txt("鵲橋", "Magpie Bridge"), 0, purchasable = false),
    PASS_MOON_POMELO(Txt("文旦柚", "Pomelo"), 0, purchasable = false),
    PASS_MOON_BBQ(Txt("中秋烤肉架", "Mid-Autumn Barbecue"), 0, purchasable = false),
    PASS_MOON_PAVILION(Txt("賞月亭", "Moon-Viewing Pavilion"), 0, purchasable = false),
    PASS_HW_GHOST(Txt("小幽靈", "Little Ghost"), 0, purchasable = false),
    PASS_HW_CAULDRON(Txt("魔女大鍋", "Witch's Cauldron"), 0, purchasable = false),
    PASS_HW_JACK(Txt("南瓜燈", "Jack-o'-Lantern"), 0, purchasable = false),
    PASS_AUT_LEAVES(Txt("落葉堆", "Leaf Pile"), 0, purchasable = false),
    PASS_AUT_PERSIMMON(Txt("柿餅架", "Persimmon Drying Rack"), 0, purchasable = false),
    PASS_AUT_PERSIMMON_TREE(Txt("柿子樹", "Persimmon Tree"), 0, purchasable = false),
    PASS_DEC_TANGYUAN(Txt("冬至湯圓", "Winter Solstice Tangyuan"), 0, purchasable = false),
    PASS_DEC_WISH_TREE(Txt("新年許願樹", "New Year Wish Tree"), 0, purchasable = false),
    PASS_DEC_COUNTDOWN(Txt("跨年倒數舞台", "Countdown Stage"), 0, purchasable = false),

    // 新手 14 天通行證 (1.0.0, domain/StarterPass.kt): the day-14 gift, only from there
    STARTER_BOAT(Txt("啟航小船", "Maiden Voyage Boat"), 0, purchasable = false),

    // 榮譽身份組 (1.0.0, domain/Roles.kt): given once to a 榮譽 account, only from there
    GLORY_MONUMENT(Txt("榮譽紀念碑", "Glory Monument"), 0, purchasable = false),
    GLORY_MONUMENT_BRONZE(Txt("青銅榮譽紀念碑", "Bronze Glory Monument"), 0, purchasable = false),
    GLORY_MONUMENT_SILVER(Txt("白銀榮譽紀念碑", "Silver Glory Monument"), 0, purchasable = false),
    GLORY_MONUMENT_GOLD(Txt("黃金榮譽紀念碑", "Gold Glory Monument"), 0, purchasable = false),
    GLORY_MONUMENT_DIAMOND(Txt("鑽石榮譽紀念碑", "Diamond Glory Monument"), 0, purchasable = false),

    // 副本 (1.0.0, domain/RaidCatalog.kt; generated by tools/raids/gen_raids.py)
    RAID_PIRATE(Txt("海盜船舵", "Pirate Ship's Wheel"), 0, purchasable = false),
    RAID_CRAB(Txt("沙灘大螃蟹雕像", "Giant Beach Crab Statue"), 0, purchasable = false),
    RAID_MONKEY(Txt("椰子猴王雕像", "Coconut Monkey King Statue"), 0, purchasable = false),
    RAID_SLIME(Txt("史萊姆王雕像", "Slime King Statue"), 0, purchasable = false),
    RAID_GULL(Txt("海鷗盜賊團雕像", "Seagull Bandits Statue"), 0, purchasable = false),
    RAID_URCHIN(Txt("巨型海膽雕像", "Giant Sea Urchin Statue"), 0, purchasable = false),
    RAID_OCTOPUS(Txt("迷路的大章魚雕像", "Lost Octopus Statue"), 0, purchasable = false),
    RAID_BOAR(Txt("野豬王雕像", "Boar King Statue"), 0, purchasable = false),
    RAID_KRAKEN(Txt("巨魷觸手雕像", "Kraken Statue"), 0, purchasable = false),
    RAID_SERPENT(Txt("毒沼巨蛇雕像", "Swamp Serpent Statue"), 0, purchasable = false),
    RAID_TREANT(Txt("枯木樹妖雕像", "Withered Treant Statue"), 0, purchasable = false),
    RAID_GHOST_CAPTAIN(Txt("幽靈船長雕像", "Ghost Captain Statue"), 0, purchasable = false),
    RAID_SNOW_WOLF(Txt("冰原雪狼雕像", "Snow Wolf Statue"), 0, purchasable = false),
    RAID_THUNDERBIRD(Txt("雷雲巨鳥雕像", "Thunderbird Statue"), 0, purchasable = false),
    RAID_MAGMA_SLIME(Txt("熔岩史萊姆雕像", "Magma Slime Statue"), 0, purchasable = false),
    RAID_SKELETON(Txt("骷髏海盜雕像", "Skeleton Pirate Statue"), 0, purchasable = false),
    RAID_GOLEM(Txt("石像守衛", "Golem Guardian"), 0, purchasable = false),
    RAID_CRYSTAL_GOLEM(Txt("水晶巨像雕像", "Crystal Colossus Statue"), 0, purchasable = false),
    RAID_IRON_CRAB(Txt("鋼鐵巨蟹雕像", "Iron Crab Statue"), 0, purchasable = false),
    RAID_SCORPION(Txt("沙漠巨蠍雕像", "Desert Scorpion Statue"), 0, purchasable = false),
    RAID_JUNGLE_APE(Txt("叢林巨猿雕像", "Jungle Ape Statue"), 0, purchasable = false),
    RAID_BAT_KING(Txt("暗影蝙蝠王雕像", "Shadow Bat King Statue"), 0, purchasable = false),
    RAID_SEA_DRAGON(Txt("海龍王雕像", "Sea Dragon King Statue"), 0, purchasable = false),
    RAID_FROST_GIANT(Txt("冰霜巨人雕像", "Frost Giant Statue"), 0, purchasable = false),
    RAID_THUNDER_TURTLE(Txt("雷霆巨龜雕像", "Thunder Turtle Statue"), 0, purchasable = false),
    RAID_GHOST_FOX(Txt("鬼火狐王雕像", "Wisp Fox King Statue"), 0, purchasable = false),
    RAID_ELDER_TREE(Txt("千年樹王雕像", "Thousand-Year Tree Statue"), 0, purchasable = false),
    RAID_DRAGON(Txt("火龍蛋", "Dragon Egg"), 0, purchasable = false),
    RAID_LEVIATHAN(Txt("深淵海妖雕像", "Abyssal Leviathan Statue"), 0, purchasable = false),
    RAID_PHOENIX(Txt("天空鳳凰雕像", "Sky Phoenix Statue"), 0, purchasable = false),
    RAID_STORM_TITAN(Txt("泰坦雷錘", "Titan's Thunder Hammer"), 0, purchasable = false),
    RAID_SHADOW_DRAGON(Txt("暗影龍鱗", "Shadow Dragon Scale"), 0, purchasable = false),
    RAID_NINE_TAIL_FOX(Txt("九尾狐玉珠", "Nine-Tail Jade Orb"), 0, purchasable = false),
    RAID_SNOW_QUEEN(Txt("冰雪王冠", "Snow Queen's Crown"), 0, purchasable = false),
    RAID_SKY_WHALE(Txt("雲端鯨骨", "Cloud Whale Bone"), 0, purchasable = false),
    RAID_SAND_WYRM(Txt("沙海巨蟲之牙", "Sand Wyrm Fang"), 0, purchasable = false),
    RAID_STAR_CRYSTAL(Txt("星辰晶核", "Star Crystal Core"), 0, purchasable = false),
    RAID_MOON_JELLY(Txt("月光水母雕像", "Moonlight Jellyfish Statue"), 0, purchasable = false),
    RAID_STAR_SLIME(Txt("星砂史萊姆雕像", "Stardust Slime Statue"), 0, purchasable = false),
    RAID_GOLDEN_CRAB(Txt("黃金螃蟹雕像", "Golden Crab Statue"), 0, purchasable = false),
    RAID_SAKURA_SPIRIT(Txt("櫻花樹精雕像", "Sakura Spirit Statue"), 0, purchasable = false),
    RAID_AURORA_FOX(Txt("極光雪狐雕像", "Aurora Fox Statue"), 0, purchasable = false),
    RAID_TREASURE_GOLEM(Txt("寶藏守護像雕像", "Treasure Guardian Statue"), 0, purchasable = false),
    RAID_CORAL_DRAGON(Txt("珊瑚海龍雕像", "Coral Dragon Statue"), 0, purchasable = false),
    RAID_MIDNIGHT_GHOST(Txt("午夜幽靈雕像", "Midnight Phantom Statue"), 0, purchasable = false),
    RAID_AMETHYST_GOLEM(Txt("紫晶巨像雕像", "Amethyst Colossus Statue"), 0, purchasable = false),
    RAID_STORM_EAGLE(Txt("風暴巨鷹雕像", "Storm Eagle Statue"), 0, purchasable = false),
    RAID_ICE_DRAGON(Txt("冰晶巨龍雕像", "Ice Crystal Dragon Statue"), 0, purchasable = false),
    RAID_GOLDEN_APE(Txt("黃金巨猿雕像", "Golden Ape Statue"), 0, purchasable = false),
    RAID_KING_SERPENT(Txt("海蛇之王雕像", "Serpent King Statue"), 0, purchasable = false),
    RAID_LICH(Txt("暗夜骷髏王雕像", "Night Lich Statue"), 0, purchasable = false),
    RAID_MAGMA_GOLEM(Txt("熔岩巨像雕像", "Magma Colossus Statue"), 0, purchasable = false),
    RAID_STORM_DRAGON(Txt("雷電巨龍雕像", "Thunder Dragon Statue"), 0, purchasable = false),
    RAID_WORLD_TREE(Txt("永恆樹神雕像", "Eternal World Tree Statue"), 0, purchasable = false),
    RAID_DIAMOND_GOLEM(Txt("鑽石巨像雕像", "Diamond Colossus Statue"), 0, purchasable = false),
    RAID_GOLDEN_DRAGON(Txt("黃金神龍雕像", "Golden Divine Dragon Statue"), 0, purchasable = false),
    RAID_STAR_KRAKEN(Txt("星海巨妖雕像", "Starsea Kraken Statue"), 0, purchasable = false),
    RAID_NIAN(Txt("年獸鞭炮雕像", "Nian Firecracker Statue"), 0, purchasable = false),
    RAID_HEART_THIEF(Txt("愛心怪盜面具", "Heart Thief's Mask"), 0, purchasable = false),
    RAID_POLLEN_QUEEN(Txt("蜂后花蜜罐", "Pollen Queen's Honey Jar"), 0, purchasable = false),
    RAID_TOY_KING(Txt("發條機器人", "Wind-Up Robot"), 0, purchasable = false),
    RAID_CARNATION(Txt("康乃馨花籃", "Carnation Basket"), 0, purchasable = false),
    RAID_EXAM_GOLEM(Txt("畢業紀念書塔", "Graduation Book Tower"), 0, purchasable = false),
    RAID_SHARK_KING(Txt("衝浪鯊魚板", "Shark Surfboard"), 0, purchasable = false),
    RAID_MILKY_DRAGON(Txt("星河鵲橋燈", "Starry Bridge Lantern"), 0, purchasable = false),
    RAID_MOON_RABBIT(Txt("玉兔搗藥臼", "Moon Rabbit's Mortar"), 0, purchasable = false),
    RAID_PUMPKIN_KING(Txt("南瓜魔王燈", "Pumpkin King Lantern"), 0, purchasable = false),
    RAID_SCARECROW(Txt("豐收稻草人", "Harvest Scarecrow"), 0, purchasable = false),
    RAID_BLIZZARD(Txt("雪精靈水晶球", "Blizzard Snow Globe"), 0, purchasable = false),
    // end 副本
    ;

    val label: String get() = labelText.toString()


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

enum class PlaceCheck(private val messageText: Txt) {
    OK(Txt("OK", "OK")),
    OUT_OF_BOUNDS(Txt("這裡還不是你的領土", "This isn’t your land yet")),
    OCCUPIED(Txt("這格已經有建築", "There’s already a building here")),
    OUT_OF_SEASON(Txt("季節限定建築，現在不是販售季節", "Seasonal building, not on sale this season")),
    DAMAGED_TILE(Txt("這塊地燒焦了，先修復才能建造", "This land is scorched; repair it before building")),
    NOT_ENOUGH_COINS(Txt("金幣不足", "Not enough coins")),
    NO_FREE_LAND(Txt("島上沒有空地了，先開拓或整理一下", "No free land on the island; expand or tidy up first")),
    STALL_LIMIT(Txt("攤位已經開滿了：領土越大能開越多攤位，先去開拓", "All stalls are open: more land lets you open more stalls, so expand first")),
    NOT_ON_ISLAND(Txt("島上沒有這種動物", "There’s no such animal on the island")),
    NOT_ENOUGH_DIAMONDS(Txt("鑽石不足", "Not enough diamonds")),
    PASS_SEASON(Txt("通行證限定建築：過季後才能用鑽石購買", "Pass building: buy it with diamonds once its month is over")),
    MEMBERS_ONLY(Txt("會員限定：開通月卡才能購買", "Members only: get the Island Owner pass to buy it")),
    NOT_PURCHASABLE(Txt("這個建築不能購買", "This building can’t be bought")),
    NOT_REMOVABLE(Txt("島主小屋不能移除", "The owner’s hut can’t be removed")),
    NOT_DAMAGED(Txt("這塊地沒有受損", "This land isn’t damaged")),
    LOCKED(Txt("等級不夠，還沒解鎖", "Level too low; not unlocked yet")),
    NOT_IN_COLLECTION(Txt("收藏裡沒有這個了", "None of these left in your collection")),
    NO_RAID_TICKET(Txt("副本券不夠：先買副本券再兌換", "Not enough raid tickets: buy one first")),
    ;

    val message: String get() = messageText.toString()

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
        onSale: Boolean = false,
    ): PlaceCheck = when {
        !type.purchasable -> PlaceCheck.NOT_PURCHASABLE
        // level left at Int.MAX_VALUE means "not checked": the season still applies then.
        !inSeason(type, today, if (level == Int.MAX_VALUE) 0 else level) -> PlaceCheck.OUT_OF_SEASON
        type.subscriberOnly && !subscribed -> PlaceCheck.MEMBERS_ONLY
        level < type.unlockLevel -> PlaceCheck.LOCKED
        !fits(type, x, y, land) -> PlaceCheck.OUT_OF_BOUNDS
        occupied(x, y, buildings, null, type) -> PlaceCheck.OCCUPIED
        onDamaged(type, x, y, damaged) -> PlaceCheck.DAMAGED_TILE
        coins < ShopSale.price(type.cost, onSale) -> PlaceCheck.NOT_ENOUGH_COINS
        diamonds < ShopSale.price(type.diamondCost, onSale) -> PlaceCheck.NOT_ENOUGH_DIAMONDS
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
        override fun toString() = if (diamonds > 0) tr("$coins 金幣 + $diamonds 鑽石", "$coins coins + $diamonds diamonds") else tr("$coins 金幣", "$coins coins")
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
        add(tr("金幣 +${g.coins}", "Coins +${g.coins}"))
        add(tr("開拓旗 +${g.flags}", "Flags +${g.flags}"))
        if (g.diamonds > 0) add(tr("鑽石 +${g.diamonds}", "Diamonds +${g.diamonds}"))
        add(tr("HP 上限 +${g.maxHp}", "Max HP +${g.maxHp}"))
        add(tr("土地養分上限 +${g.hungerCap}", "Soil nutrient cap +${g.hungerCap}"))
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
