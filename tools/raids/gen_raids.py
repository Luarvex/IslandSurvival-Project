#!/usr/bin/env python3
"""Generates the 副本 (raids): the app's catalog (domain/RaidCatalog.kt), their buildings
(the RAID block in domain/Island.kt, domain/Categories.kt, ui/ExtraSprites.kt) and the server's
raid_spec() (docs/supabase/teams.sql), all from the tables below.

Run from the repo root:  python3 tools/raids/gen_raids.py
Change a boss or a tier here, run it again, and commit what it rewrites.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/main/java/com/islandsurvival/app"

# Tier: pay (one per boss, alternating where two are given), price per pay, HP minutes per member,
# hours to beat it, a counterattack every N hours for P% of max HP, rage per member (0: no rage),
# the 大招's % of max HP, and the reward (coins, diamonds).
TIERS = {
    # 1.0.6 平衡：血量（每人分鐘）約為 1.0.0 的 1.75 倍、反擊 +1%、限時縮短（★1 36 小時～★5 5 天）；獎勵以副本券（NT$90 ≈ 1000 金幣）為準，★5 約等於一張券的價值，
    # 其他依星級往下；金幣／鑽石價格跟著降（副本券不變）。專注本身照常有金幣，副本獎勵是額外的。
    "N1": dict(pay=["COINS"], price={"COINS": 200}, per=70, hours=36, ah=12, ap=6, rage=0, ult=0, coins=160, dia=2),
    "N2": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 400, "DIAMONDS": 7}, per=130, hours=48, ah=12, ap=6, rage=45, ult=10, coins=320, dia=5),
    "N3": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 650, "DIAMONDS": 12}, per=200, hours=72, ah=16, ap=6, rage=70, ult=12, coins=500, dia=8),
    "N4": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 900, "DIAMONDS": 16}, per=270, hours=96, ah=20, ap=7, rage=80, ult=12, coins=700, dia=12),
    "N5": dict(pay=["TICKET"], price={"TICKET": 1}, per=360, hours=120, ah=24, ap=7, rage=95, ult=12, coins=900, dia=20),
    "M1": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 280, "DIAMONDS": 5}, per=90, hours=36, ah=12, ap=6, rage=30, ult=8, coins=220, dia=3),
    "M2": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 520, "DIAMONDS": 9}, per=160, hours=48, ah=12, ap=6, rage=55, ult=10, coins=400, dia=6),
    "M3": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 750, "DIAMONDS": 14}, per=230, hours=72, ah=16, ap=6, rage=80, ult=12, coins=580, dia=9),
    "M4": dict(pay=["COINS", "DIAMONDS"], price={"COINS": 1000, "DIAMONDS": 18}, per=300, hours=96, ah=20, ap=7, rage=95, ult=12, coins=800, dia=14),
    "M5": dict(pay=["TICKET"], price={"TICKET": 1}, per=400, hours=120, ah=24, ap=7, rage=110, ult=14, coins=1100, dia=25),
    # 每月豪華通行證限定：當月從豪華通行證拿到；過季後會員專區用鑽石買（price）。
    "P": dict(pay=["PASS"], price={"PASS": 30}, per=210, hours=72, ah=16, ap=6, rage=70, ult=12, coins=600, dia=10),
}

# wire, tier, 中文, English, family (sprite shape), colours (main, dark, accent, eyes), building (中文, English)
BOSSES = [
    # ---- 一般 37 ----
    ("pirate", "N1", "黑帆海盜船", "Black-Sail Pirates", "ship", "TtVk", ("海盜船舵", "Pirate Ship's Wheel")),
    ("crab", "N1", "沙灘大螃蟹", "Giant Beach Crab", "crab", "RnYk", None),
    ("monkey", "N1", "椰子猴王", "Coconut Monkey King", "beast", "TtEk", None),
    ("slime", "N1", "史萊姆王", "Slime King", "slime", "gzVk", None),
    ("gull", "N1", "海鷗盜賊團", "Seagull Bandits", "bird", "lSYk", None),
    ("urchin", "N1", "巨型海膽", "Giant Sea Urchin", "crystal", "xNMk", None),
    ("octopus", "N1", "迷路的大章魚", "Lost Octopus", "squid", "rRVk", None),
    ("boar", "N1", "野豬王", "Boar King", "beast", "DdVk", None),
    ("kraken", "N2", "深海巨魷", "The Kraken", "squid", "MmVk", ("巨魷觸手雕像", "Kraken Statue")),
    ("serpent", "N2", "毒沼巨蛇", "Swamp Serpent", "snake", "zJYk", None),
    ("treant", "N2", "枯木樹妖", "Withered Treant", "tree", "TtFk", None),
    ("ghost_captain", "N2", "幽靈船長", "Ghost Captain", "ghost", "icCk", None),
    ("snow_wolf", "N2", "冰原雪狼", "Snow Wolf", "beast", "lvBk", None),
    ("thunderbird", "N2", "雷雲巨鳥", "Thunderbird", "bird", "NBYk", None),
    ("magma_slime", "N2", "熔岩史萊姆", "Magma Slime", "slime", "FUYk", None),
    ("skeleton", "N2", "骷髏海盜", "Skeleton Pirate", "ghost", "VlRk", None),
    ("golem", "N3", "古代石像", "Ancient Golem", "golem", "SszC", ("石像守衛", "Golem Guardian")),
    ("crystal_golem", "N3", "水晶巨像", "Crystal Colossus", "crystal", "CcbB", None),
    ("iron_crab", "N3", "鋼鐵巨蟹", "Iron Crab", "crab", "vsCk", None),
    ("scorpion", "N3", "沙漠巨蠍", "Desert Scorpion", "crab", "EeRk", None),
    ("jungle_ape", "N3", "叢林巨猿", "Jungle Ape", "beast", "dDgk", None),
    ("bat_king", "N3", "暗影蝙蝠王", "Shadow Bat King", "bird", "KkRY", None),
    ("sea_dragon", "N3", "海龍王", "Sea Dragon King", "snake", "BNYk", None),
    ("frost_giant", "N4", "冰霜巨人", "Frost Giant", "golem", "bBik", None),
    ("thunder_turtle", "N4", "雷霆巨龜", "Thunder Turtle", "golem", "zJYk", None),
    ("ghost_fox", "N4", "鬼火狐王", "Wisp Fox King", "beast", "OUCk", None),
    ("elder_tree", "N4", "千年樹王", "Thousand-Year Tree", "tree", "tTGk", None),
    ("dragon", "N5", "火山巨龍", "Volcano Dragon", "dragon", "RnFY", ("火龍蛋", "Dragon Egg")),
    ("leviathan", "N5", "深淵海妖", "Abyssal Leviathan", "snake", "NxCk", None),
    ("phoenix", "N5", "天空鳳凰", "Sky Phoenix", "bird", "FRYk", None),
    # 1.0.6：再 7 隻用副本券換的
    ("storm_titan", "N5", "雷霆泰坦", "Storm Titan", "golem", "NBYk", ("泰坦雷錘", "Titan's Thunder Hammer")),
    ("shadow_dragon", "N5", "暗影魔龍", "Shadow Dragon", "dragon", "xKMr", ("暗影龍鱗", "Shadow Dragon Scale")),
    ("nine_tail_fox", "N5", "九尾天狐", "Nine-Tailed Sky Fox", "beast", "VlhA", ("九尾狐玉珠", "Nine-Tail Jade Orb")),
    ("snow_queen", "N5", "冰雪女王", "Snow Queen", "ghost", "ibCN", ("冰雪王冠", "Snow Queen's Crown")),
    ("sky_whale", "N5", "雲端巨鯨", "Cloud Whale", "squid", "bBVk", ("雲端鯨骨", "Cloud Whale Bone")),
    ("sand_wyrm", "N5", "沙海巨蟲", "Sand Wyrm", "snake", "EeDk", ("沙海巨蟲之牙", "Sand Wyrm Fang")),
    ("star_crystal", "N5", "星辰晶核王", "Star Crystal King", "crystal", "NcAk", ("星辰晶核", "Star Crystal Core")),
    # ---- 會員限定 20 ----
    ("moon_jelly", "M1", "月光水母", "Moonlight Jellyfish", "squid", "mPik", None),
    ("star_slime", "M1", "星砂史萊姆", "Stardust Slime", "slime", "yYAk", None),
    ("golden_crab", "M1", "黃金螃蟹", "Golden Crab", "crab", "AaHk", None),
    ("sakura_spirit", "M1", "櫻花樹精", "Sakura Spirit", "tree", "hLTk", None),
    ("aurora_fox", "M1", "極光雪狐", "Aurora Fox", "beast", "VlQk", None),
    ("treasure_golem", "M2", "寶藏守護像", "Treasure Guardian", "golem", "AaHR", None),
    ("coral_dragon", "M2", "珊瑚海龍", "Coral Dragon", "dragon", "oOQk", None),
    ("midnight_ghost", "M2", "午夜幽靈", "Midnight Phantom", "ghost", "xMmY", None),
    ("amethyst_golem", "M2", "紫晶巨像", "Amethyst Colossus", "crystal", "MxmV", None),
    ("storm_eagle", "M2", "風暴巨鷹", "Storm Eagle", "bird", "sKYk", None),
    ("ice_dragon", "M3", "冰晶巨龍", "Ice Crystal Dragon", "dragon", "bBiN", None),
    ("golden_ape", "M3", "黃金巨猿", "Golden Ape", "beast", "AaEk", None),
    ("king_serpent", "M3", "海蛇之王", "Serpent King", "snake", "jJAk", None),
    ("lich", "M3", "暗夜骷髏王", "Night Lich", "ghost", "lsxC", None),
    ("magma_golem", "M3", "熔岩巨像", "Magma Colossus", "golem", "XdFY", None),
    ("storm_dragon", "M4", "雷電巨龍", "Thunder Dragon", "dragon", "NxYC", None),
    ("world_tree", "M4", "永恆樹神", "Eternal World Tree", "tree", "jJhk", None),
    ("diamond_golem", "M4", "鑽石巨像", "Diamond Colossus", "crystal", "icCB", None),
    ("golden_dragon", "M5", "黃金神龍", "Golden Divine Dragon", "dragon", "AaHR", None),
    ("star_kraken", "M5", "星海巨妖", "Starsea Kraken", "squid", "NxYk", None),
]

# Story lines by family ({n} is the boss's name).
STORY = {
    "ship": ("「{n}」靠岸了！全隊一起專注，把他們趕回海上。", "{n} have landed! Focus together to drive them back to sea."),
    "crab": ("「{n}」橫著走上沙灘，大鉗子夾得椰子樹搖搖晃晃。", "{n} scuttles up the beach, snapping at the palm trees."),
    "beast": ("「{n}」在森林裡咆哮，島民都不敢出門了。", "{n} roars in the woods; the islanders won't leave home."),
    "slime": ("「{n}」黏住了碼頭，越拖越大隻。", "{n} has glued itself to the pier and keeps growing."),
    "bird": ("「{n}」盤旋在島嶼上空，一直俯衝搶東西。", "{n} circles the island, swooping down to steal things."),
    "squid": ("「{n}」的觸手纏住了海岸，要撐好幾天的專注才能逼退牠。", "{n} has the shore in its grip; it takes days of focus to drive it off."),
    "snake": ("「{n}」盤據在海灣，誰靠近就甩尾巴。", "{n} coils in the bay, lashing at anyone who comes near."),
    "tree": ("「{n}」甦醒了，樹根把小路全都掀起來。", "{n} has woken, tearing up the paths with its roots."),
    "ghost": ("「{n}」在夜裡出沒，燈火一盞一盞熄滅。", "{n} haunts the night; the lights go out one by one."),
    "golem": ("「{n}」醒了，一步一步踏平田地。這是一場考驗團隊耐力的長期戰。", "{n} has woken and is flattening the fields. A long fight that tests the whole team."),
    "crystal": ("「{n}」閃著刺眼的光，把島上的東西都變成水晶。", "{n} glares so bright it turns the island to crystal."),
    "dragon": ("「{n}」醒來了！打倒牠就能帶回傳說中的寶物。", "{n} is awake! Beat it to bring home a legendary prize."),
}

# Second story page by family: what it does to the island.
THREAT = {
    "ship": ("砲彈一發一發落在沙灘上，攤位都不敢開了。", "Cannonballs keep landing on the beach; the stalls daren't open."),
    "crab": ("牠把漁網全剪破了，還一直往小屋爬過來。", "It has cut every fishing net and is crawling towards the huts."),
    "beast": ("田裡的作物被踩得亂七八糟，晚上還聽得到牠的腳步聲。", "The crops are trampled flat, and you can hear it prowling at night."),
    "slime": ("牠爬過的地方都黏答答的，誰都走不動。", "Everything it crawls over turns sticky; nobody can move."),
    "bird": ("曬的魚乾、島民的帽子，全都被叼走了。", "Drying fish, islanders' hats: it snatches everything."),
    "squid": ("船出不了港，牠的墨汁把海水都染黑了。", "No boat can leave the harbour; its ink has turned the sea black."),
    "snake": ("毒霧一陣一陣飄上岸，島民都咳個不停。", "Poison mist drifts ashore and the islanders can't stop coughing."),
    "tree": ("樹根鑽進每一棟房子底下，地面一直在震動。", "Its roots creep under every house and the ground keeps shaking."),
    "ghost": ("冷冷的笑聲在夜裡迴盪，小孩都不敢睡覺。", "Cold laughter echoes at night; the children can't sleep."),
    "golem": ("每走一步，整座島都在搖。", "Every step it takes shakes the whole island."),
    "crystal": ("被光照到的花草都變成了水晶，碰一下就碎掉。", "Every plant its light touches turns to crystal and shatters."),
    "dragon": ("天空被染成紅色，連海水都開始冒泡。", "The sky glows red and even the sea has started to boil."),
}

# What its counterattack and 大招 are called, by family.
MOVES = {
    "ship": (("砲擊", "Cannon fire"), ("砲彈齊發", "Full broadside")),
    "crab": (("鉗擊", "Pincer snap"), ("巨鉗旋風", "Claw cyclone")),
    "beast": (("撲咬", "Pounce"), ("狂暴衝撞", "Rampage")),
    "slime": (("黏液噴射", "Slime spit"), ("黏液海嘯", "Slime tsunami")),
    "bird": (("俯衝", "Dive"), ("暴風俯衝", "Storm dive")),
    "squid": (("觸手拍擊", "Tentacle slap"), ("深海漩渦", "Abyssal whirlpool")),
    "snake": (("甩尾", "Tail lash"), ("毒霧纏繞", "Toxic coil")),
    "tree": (("藤鞭", "Vine whip"), ("大地樹根", "Earthroot")),
    "ghost": (("寒氣", "Chill touch"), ("幽冥哀號", "Wail of the dead")),
    "golem": (("重拳", "Stone fist"), ("山崩重擊", "Landslide")),
    "crystal": (("晶刺", "Crystal shard"), ("晶刺爆發", "Crystal burst")),
    "dragon": (("火球", "Fireball"), ("滅世龍息", "Doomsday breath")),
}

# 12×12 shapes: 1 main, 2 dark, 3 accent, 4 eyes; S/s the stone pedestal (fixed colours).
SHAPES = {
    "ship": ["....3.......", "....3222....", "....32222...", "....322222..", "....3.......", "111111111111", ".1222222221.", "..11111111..", "....4..4....", "............", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "crab": ["............", ".1........1.", "11........11", ".1.4....4.1.", "..1.1..1.1..", "...111111...", "..13111131..", "..11111111..", ".2.2.22.2.2.", "2..2....2..2", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "beast": ["..1......1..", "..11....11..", "..111111111.", ".11411114111", ".1111331111.", "..11222211..", "...111111...", "..11111111..", "..11.11.11..", "..22.22.22..", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "slime": ["............", ".....33.....", "....1111....", "...111111...", "..11411411..", "..11111111..", ".1111221111.", ".1111111111.", "112111111211", "222222222222", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "bird": ["1..........1", "11...33...11", "111.1331.111", ".11114411111", "..11111111..", "...111111...", "....1221....", "....2222....", ".....22.....", "....3..3....", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "squid": ["....1111....", "...111111...", "..11411411..", "..11111111..", "...131131...", ".1.111111.1.", "1..1.11.1..1", "11.1.11.1.11", ".22.2..2.22.", "..2......2..", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "snake": ["......1111..", ".....1141111", "......11113.", "......11....", "...1111.....", "..11..11....", "..1....11...", "...11..111..", ".....22222..", "............", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "tree": ["...111111...", "..11311311..", ".1111111111.", ".1131111311.", "..11111111..", "....4224....", ".....22.....", "....2222....", "...22..22...", "..2......2..", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "ghost": ["....1111....", "...111111...", "..11411411..", "..11111111..", "..11122111..", "..11111111..", ".1111111111.", ".1131111311.", ".1.11..11.1.", ".2..2..2..2.", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "golem": ["...111111...", "..11411411..", "..11111111..", "...122221...", ".1111111111.", "1131111113 1".replace(" ", "1"), "11.111111.11", "22.113311.22", "...11..11...", "..222..222..", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "crystal": [".....3......", "....131.....", "...11311....", "..1113111...", ".11141411...", ".111131111..", "..11131111..", "...113111...", "....2222....", ".....22.....", "..SSSSSSSS..", ".SsSSSSSSsS."],
    "dragon": ["3.........3.", "33.1111..33.", ".311411113..", "..1111111...", ".22111111...", "...1111111..", "..131111111.", ".1111111.111", "..11..11..1.", "..22..22....", "..SSSSSSSS..", ".SsSSSSSSsS."],
}

# 每月豪華通行證的 12 隻（月份, wire, 中文, English, family, colours, building, 故事, 威脅）。
PASS_BOSSES = [
    (1, "nian", "年獸", "The Nian Beast", "beast", "RnYk", ("年獸鞭炮雕像", "Nian Firecracker Statue"),
     ("除夕夜，「年獸」從海裡爬上岸，把年貨全都翻得亂七八糟！", "On New Year's Eve the Nian Beast climbs out of the sea and wrecks the festive goods!"),
     ("春聯被撕破、紅包被叼走，只有大家一起專注發出的光芒能把牠嚇跑。", "Couplets torn, red envelopes stolen: only the light of the team's focus can scare it off.")),
    (2, "heart_thief", "愛心怪盜", "The Heart Thief", "bird", "hrYk", ("愛心怪盜面具", "Heart Thief's Mask")),
    (3, "pollen_queen", "花粉蜂后", "The Pollen Queen", "bird", "YtAk", ("蜂后花蜜罐", "Pollen Queen's Honey Jar"),
     ("春天的花園裡，「花粉蜂后」帶著蜂群佔領了每一朵花。", "In the spring garden the Pollen Queen and her swarm have taken every flower."),
     ("花粉滿天飛，大家噴嚏打不停，花園的花都快被吸乾了。", "Pollen fills the air, everyone sneezes, and the flowers are being drained dry.")),
    (4, "toy_king", "玩具機器人王", "The Toy Robot King", "golem", "OBYk", ("發條機器人", "Wind-Up Robot"),
     ("兒童節前夕，「玩具機器人王」帶著發條大軍在島上遊行。", "On the eve of Children's Day the Toy Robot King parades its wind-up army across the island."),
     ("它把溜滑梯和鞦韆都搬走了，小朋友哭成一片。", "It has carried off the slides and swings, and the children are in tears.")),
    (5, "carnation", "康乃馨花妖", "The Carnation Sprite", "tree", "rRgk", ("康乃馨花籃", "Carnation Basket")),
    (6, "exam_golem", "考卷魔像", "The Exam Golem", "golem", "lSRk", ("畢業紀念書塔", "Graduation Book Tower"),
     ("畢業季到了，「考卷魔像」用一疊疊考卷堆成身體，擋住了畢業典禮。", "Graduation season: the Exam Golem, made of piles of tests, blocks the ceremony."),
     ("牠每走一步就掉下一張考卷，全島都在加考！", "Every step it takes drops another test; the whole island is sitting an exam!")),
    (7, "shark_king", "巨浪鯊魚王", "The Wave Shark King", "snake", "BNlk", ("衝浪鯊魚板", "Shark Surfboard"),
     ("夏日海灘上，「巨浪鯊魚王」掀起大浪，沒人敢下水。", "On the summer beach the Wave Shark King whips up huge waves; nobody dares to swim."),
     ("沙堡被沖垮、西瓜被吞掉，暑假都快泡湯了。", "Sandcastles washed away, watermelons swallowed: summer is ruined.")),
    (8, "milky_dragon", "銀河鵲橋龍", "The Milky Way Dragon", "dragon", "NxQi", ("星河鵲橋燈", "Starry Bridge Lantern"),
     ("七夕夜，「銀河鵲橋龍」盤在天上，把鵲橋咬斷了！", "On Qixi night the Milky Way Dragon coils across the sky and bites the magpie bridge in two!"),
     ("牛郎織女見不到面，滿天的星星都黯淡下來。", "The Cowherd and the Weaver can't meet, and every star has dimmed.")),
    (9, "moon_rabbit", "月宮巨兔", "The Giant Moon Rabbit", "beast", "liYk", ("玉兔搗藥臼", "Moon Rabbit's Mortar")),
    (10, "pumpkin_king", "南瓜魔王", "The Pumpkin King", "slime", "EeKY", ("南瓜魔王燈", "Pumpkin King Lantern"),
     ("萬聖夜，「南瓜魔王」帶著小鬼們挨家挨戶搗蛋。", "On Halloween night the Pumpkin King leads its imps from door to door making mischief."),
     ("不給糖就搗蛋：島上的糖果都被搶光了！", "Trick or treat: every sweet on the island has been grabbed!")),
    (11, "scarecrow", "稻草巨人", "The Straw Giant", "golem", "YTRk", ("豐收稻草人", "Harvest Scarecrow"),
     ("秋收時節，田裡的稻草人變成了「稻草巨人」，守著稻穀不讓人收。", "At harvest the field's scarecrow turns into the Straw Giant and won't let anyone reap."),
     ("烏鴉跟著牠在田裡亂飛，再不收成稻子就要爛掉了。", "Crows swirl around it; if the rice isn't brought in soon it will rot.")),
    (12, "blizzard", "暴風雪精靈", "The Blizzard Spirit", "ghost", "lbik", ("雪精靈水晶球", "Blizzard Snow Globe"),
     ("年底的慶典前，「暴風雪精靈」把整座島凍成冰塊。", "Just before the year-end festival the Blizzard Spirit freezes the whole island solid."),
     ("許願樹被雪埋住，倒數的燈也點不亮了。", "The wishing tree is buried in snow and the countdown lights won't come on.")),
]

assert len(BOSSES) == 57
assert len(PASS_BOSSES) == 12 and [p[0] for p in PASS_BOSSES] == list(range(1, 13))
assert sum(1 for b in BOSSES if b[1].startswith("M")) == 20
for k, rows in SHAPES.items():
    assert len(rows) == 12, k
    for r in rows:
        assert len(r) == 12, (k, r)

# The four first raids keep their hand-drawn sprites (in ExtraSprites under these names).
HAND_DRAWN = {"pirate", "kraken", "golem", "dragon"}


def bosses():
    out = []
    count = {}
    for wire, tier, zh, en, fam, colors, building in BOSSES:
        t = TIERS[tier]
        i = count.get(tier, 0)
        count[tier] = i + 1
        pay = t["pay"][i % len(t["pay"])]
        b_zh, b_en = building or (f"{zh}雕像", f"{en} Statue")
        out.append(dict(
            wire=wire, tier=tier, zh=zh, en=en, fam=fam, colors=colors, pay=pay, price=t["price"][pay],
            per=t["per"], hours=t["hours"], ah=t["ah"], ap=t["ap"], rage=t["rage"], ult=t["ult"],
            coins=t["coins"], dia=t["dia"], member=tier.startswith("M"), limited=pay == "TICKET",
            building="RAID_" + wire.upper(), b_zh=b_zh, b_en=b_en, month=0, story=None, threat=None,
        ))
    t = TIERS["P"]
    for entry in PASS_BOSSES:
        month, wire, zh, en, fam, colors, (b_zh, b_en) = entry[:7]
        out.append(dict(
            wire=wire, tier="P5", zh=zh, en=en, fam=fam, colors=colors, pay="PASS", price=t["price"]["PASS"],
            per=t["per"], hours=t["hours"], ah=t["ah"], ap=t["ap"], rage=t["rage"], ult=t["ult"],
            coins=t["coins"], dia=t["dia"], member=False, limited=False,
            building="RAID_" + wire.upper(), b_zh=b_zh, b_en=b_en, month=month,
            story=entry[7] if len(entry) > 7 else None, threat=entry[8] if len(entry) > 8 else None,
        ))
    return out


def sprite(b):
    main, dark, accent, eye = b["colors"]
    rows = [r.replace("1", main).replace("2", dark).replace("3", accent).replace("4", eye) for r in SHAPES[b["fam"]]]
    return rows


def kt(s):
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def write_catalog(bs):
    lines = [
        "package com.islandsurvival.app.domain",
        "",
        "// Generated by tools/raids/gen_raids.py: change the tables there and run it again.",
        "",
        "/**",
        " * 1.0.0: the 副本: 37 for everyone (1.0.6 added 7 more 副本券 ones), 20 only members can open (anyone in the team fights them),",
        " * and 12 from the 豪華通行證, one a month (sold in the members' shop once their month is over).",
        " */",
        "object RaidCatalog {",
        "    val ALL: List<RaidKind> = listOf(",
    ]
    for b in bs:
        zh_story, en_story = b["story"] or STORY[b["fam"]]
        tz, te = b["threat"] or THREAT[b["fam"]]
        (az, ae), (uz, ue) = MOVES[b["fam"]]
        lines.append(
            f'        RaidKind("{b["wire"]}", Txt("{kt(b["zh"])}", "{kt(b["en"])}"), '
            f'Txt("{kt(zh_story.format(n=b["zh"]))}", "{kt(en_story.format(n=b["en"]))}"), '
            f'Txt("{kt(tz)}", "{kt(te)}"), Txt("{az}", "{ae}"), Txt("{uz}", "{ue}"), '
            f'tier = {b["tier"][1]}, member = {"true" if b["member"] else "false"}, perMember = {b["per"]}, hours = {b["hours"]}, '
            f'pay = RaidPay.{b["pay"]}, price = {b["price"]}, attackHours = {b["ah"]}, attackPercent = {b["ap"]}, '
            f'ragePerMember = {b["rage"]}, ultPercent = {b["ult"]}, '
            f'reward = RaidReward({b["coins"]}, {b["dia"]}, BuildingType.{b["building"]})'
            + (f', month = {b["month"]}' if b["month"] else '') + '),'
        )
    lines += ["    )", "}", ""]
    (SRC / "domain/RaidCatalog.kt").write_text("\n".join(lines))


def replace_block(path, start, end, body):
    s = path.read_text()
    i = s.index(start)
    j = s.index(end, i)
    path.write_text(s[:i] + start + "\n" + body + s[j:])


def write_buildings(bs):
    body = "".join(f'    {b["building"]}(Txt("{kt(b["b_zh"])}", "{kt(b["b_en"])}"), 0, purchasable = false),\n' for b in bs)
    replace_block(SRC / "domain/Island.kt", "    // 副本 (1.0.0, domain/RaidCatalog.kt; generated by tools/raids/gen_raids.py)", "    // end 副本", body)
    body = "".join(f"        BuildingType.{b['building']} to BuildingCategory.COLLECTIBLE,\n" for b in bs)
    replace_block(SRC / "domain/Categories.kt", "        // 副本 (generated by tools/raids/gen_raids.py)", "        // end 副本", body)
    out = []
    for b in bs:
        if b["wire"] in HAND_DRAWN:
            continue
        rows = sprite(b)
        q = [", ".join(f'"{r}"' for r in rows[i:i + 4]) for i in range(0, 12, 4)]
        out.append(f"        BuildingType.{b['building']} to listOf(\n" + "".join(f"            {x},\n" for x in q) + "        ),\n")
    replace_block(SRC / "ui/ExtraSprites.kt", "        // 副本 (generated by tools/raids/gen_raids.py)", "        // end 副本", "".join(out))


def write_sql(bs):
    rows = ",\n".join(
        f"      ('{b['wire']}', {b['per']}, {b['hours']}, '{b['pay'].lower()}', {b['ah']}, {b['rage']}, {'true' if b['member'] else 'false'})"
        for b in bs
    )
    for f in ("teams.sql", "raid_balance.sql"):  # raid_balance.sql: the 1.0.6 update for a live database
        replace_block(ROOT / "docs/supabase" / f, "    -- raids (generated by tools/raids/gen_raids.py)", "    -- end raids", rows + "\n")


def write_admin(bs):
    """The admin site's raid names (luarvex-admin next to this repo, or $ADMIN)."""
    import json, os
    admin = Path(os.environ.get("ADMIN", ROOT.parent / "luarvex-admin"))
    js = admin / "islandsurvival/js/raids.js"
    if not js.parent.exists():
        print(f"(no admin repo at {admin}: raids.js not written)")
        return
    kinds = {b["wire"]: {"name": b["zh"], "tier": int(b["tier"][1]), "member": b["member"], "limited": b["limited"], "month": b["month"]} for b in bs}
    js.write_text(
        "// 孤島求生的 69 種副本（App repo 的 tools/raids/gen_raids.py 產生，不要手改）。\n"
        "export const RAID_KINDS = " + json.dumps(kinds, ensure_ascii=False, indent=2) + ";\n",
        encoding="utf-8",
    )


def main():
    bs = bosses()
    write_catalog(bs)
    write_buildings(bs)
    write_sql(bs)
    write_admin(bs)
    print(f"{len(bs)} raids written")


if __name__ == "__main__":
    sys.exit(main())
