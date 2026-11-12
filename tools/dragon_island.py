"""
直島黃龍: a showcase island. A golden dragon winds across the island, arching over the
owner's hut; it chases a pearl on the east cape. Around it: a lotus lake with an arched bridge
(south), bamboo forest and tea terraces behind a moon gate (west), pagoda hill with torii and a
rock garden (north), a lantern market street (east), cherry trees round the coast.

    python3 tools/dragon_island.py docs/saves/dragon-layout.json

prints a map preview and writes the layout (land, floors, buildings, relative to the hut) that
LayoutSaveGenerator turns into a save (docs/saves/README.md).
"""
import math, json, sys
# Grid relative to the hut (dx, dy); the hut stays at (0,0).
W, H = 18, 14            # half sizes
def land(dx, dy):
    a = math.atan2(dy, dx)
    rx = 17.5 + 1.2*math.sin(3*a) + 0.8*math.cos(5*a+1)
    ry = 13.0 + 1.0*math.cos(2*a+0.5) + 0.7*math.sin(7*a)
    return (dx/rx)**2 + (dy/ry)**2 <= 1.0
LAND = {(x, y) for x in range(-W, W+1) for y in range(-H, H+1) if land(x, y)}
floor, obj = {}, {}
def F(x, y, t):
    if (x, y) in LAND: floor[(x, y)] = t
def O(x, y, t, force=False):
    if (x, y) in LAND and ((x, y) not in obj or force) and (x, y) != (0, 0): obj[(x, y)] = t

# ---- The golden dragon: a body 3 wide winding west → east, arching over the hut.
def centre(dx):  # body centre line
    return round(-6.5*math.cos(2*math.pi*dx/26))
TAIL, HEAD = -15, 12
body = []
for dx in range(TAIL, HEAD+1):
    cy = centre(dx)
    width = 0 if dx < TAIL+3 else 1          # thin tail tip
    body.append((dx, cy, width))
# connect vertical gaps so the body is continuous
cells = set()
prev = None
for dx, cy, w in body:
    ys = [cy] if prev is None else range(min(prev, cy), max(prev, cy)+1)
    for y in ys:
        for o in range(-w, w+1): cells.add((dx, y+o))
    prev = cy
for (x, y) in cells: F(x, y, "GOLD_FLOOR")
# spine of dragon lamps, fins of dragon banners
for i, (dx, cy, w) in enumerate(body):
    if dx >= TAIL+3 and dx < HEAD-2 and (dx - TAIL) % 3 == 0: O(dx, cy, "DRAGON_LAMP")
    if w and dx < HEAD-2 and (dx - TAIL) % 6 == 1:
        side = -2 if ((dx - TAIL)//6) % 2 == 0 else 2
        O(dx, cy+side, "DRAGON_BANNER")
O(TAIL, centre(TAIL), "DRAGON_TREE")     # tail tuft
# head: the dragon king faces the pearl; two dragon-blood trees as horns
hx, hy = HEAD+1, centre(HEAD)
for x in range(hx, hx+2):
    for y in range(hy-1, hy+2): F(x, y, "GOLD_FLOOR")
O(hx, hy, "DRAGON_KING", True)
O(hx-1, hy-2, "DRAGON_TREE"); O(hx-1, hy+2, "DRAGON_TREE")
# the pearl it chases (龍戲珠), on a little round plaza
px, py = hx+3, hy-3
for x in range(px-1, px+2):
    for y in range(py-1, py+2): F(x, y, "MARBLE_FLOOR")
O(px, py, "DRAGON_PEARL"); O(px-1, py-1, "WISH_LAMP"); O(px+1, py+1, "WISH_LAMP")

# ---- Hut square under the dragon's arch: bluestone, jade dragons guarding, golden fountain.
for x in range(-2, 3):
    for y in range(-2, 3): F(x, y, "BLUESTONE_FLOOR")
O(-2, -2, "JADE_DRAGON"); O(2, -2, "JADE_DRAGON"); O(-2, 2, "STONE_LANTERN"); O(2, 2, "STONE_LANTERN")
O(0, -2, "GOLD_FOUNTAIN")

# ---- Main road: from the square south to the lake, through the dragon gate.
for y in range(3, 7): F(0, y, "BLUESTONE_FLOOR")
O(0, 3, "DRAGON_GATE")
for y in (4, 6): O(-1, y, "PAPER_LANTERN"); O(1, y, "PAPER_LANTERN")

# ---- Lotus lake (south-centre) with an arched bridge and a willow shore.
lake = {(x, y) for (x, y) in LAND if ((x)/6.5)**2 + ((y-10)/3.2)**2 <= 1 and y >= 7}
for (x, y) in lake: F(x, y, "BOARDWALK") if x == 0 else None
for (x, y) in sorted(lake):
    if x == 0: O(x, y, "CANAL_BRIDGE")
    elif (x, y) in {(-3, 10), (4, 9)}: O(x, y, "DRAGON_SPRING")
    elif (x*2 + y*3) % 5 == 0: O(x, y, "LOTUS_POND")
    else: O(x, y, "POND")
for (x, y) in LAND:
    if (x, y) in lake: continue
    near = any((x+a, y+b) in lake for a in (-1, 0, 1) for b in (-1, 0, 1))
    if near and (x*3 + y) % 4 == 0: O(x, y, "WILLOW")
O(-7, 8, "TURTLE", True); O(7, 10, "DUCKLING", True); O(6, 7, "DUCKLING", True)

# ---- West: bamboo forest and tea terraces behind a moon gate, pandas in the bamboo.
for (x, y) in LAND:
    if x <= -8 and y >= -1 and (x, y) not in cells and (x, y) not in obj:
        r = (x*5 + y*3) % 7
        if y >= 6:      # tea terraces in rows
            if y % 2 == 0: O(x, y, "TEA_GARDEN")
            else: F(x, y, "PEBBLE_FLOOR")
        elif r in (0, 2, 4): O(x, y, "BAMBOO")
F(-7, 3, "PEBBLE_FLOOR"); O(-7, 3, "MOON_GATE")
for x in range(-6, -2): F(x, 3, "PEBBLE_FLOOR")
for y in range(3, 3+1): pass
O(-11, 3, "TEA_HOUSE", True); O(-12, 6, "TEA_HOUSE_STALL", True); O(-10, 2, "STONE_BASIN", True)
O(-13, 1, "PANDA", True); O(-10, 0, "PANDA", True)

# ---- North: pagoda hill — a torii path climbing to the five-storey pagoda in a rock garden.
for (x, y) in LAND:
    if -5 <= x <= 5 and y <= -10: F(x, y, "ZEN_GARDEN")
for y in range(-12, -7): F(0, y, "PEBBLE_FLOOR")
for y in (-8, -10): O(0, y, "TORII")
O(0, -12, "FIVE_STORY"); O(-3, -11, "PAGODA"); O(3, -11, "DRAGON_TOWER")
O(-2, -12, "BONSAI"); O(2, -12, "BONSAI"); O(-4, -10, "MOSS_STONE"); O(4, -10, "MOSS_STONE")
O(-1, -9, "STONE_LANTERN"); O(1, -9, "STONE_LANTERN")
for (x, y) in LAND:
    if (5 < abs(x) <= 9) and y <= -8 and (x + y) % 3 == 0: O(x, y, "CHERRY")

# ---- East: lantern market street north of the head, stalls and koi streamers.
for x in range(4, 12): F(x, -2, "BLUESTONE_FLOOR")
for x in range(4, 12):
    if x % 2 == 0: O(x, -3, "FESTIVAL_LANTERN" if x % 4 == 0 else "PAPER_LANTERN")
stalls = ["BOBA_STALL", "TEA_HOUSE_STALL", "GOLDEN_FEAST_STALL", "BOBA_STALL"]
for i, x in enumerate((5, 7, 9, 11)): O(x, -1, stalls[i], True)
O(12, -2, "NEW_YEAR_DRUM"); O(3, -2, "KOI_BANNER"); O(12, -4, "KOI_BANNER")
O(8, -5, "GOLD_PAVILION"); O(10, -6, "GOLDEN_APPLE"); O(6, -6, "GOLDEN_APPLE")
O(14, -1, "FOX", True)

# ---- Dragon temple on the east cape behind the head, phoenix nest opposite on the west cape.
O(15, 2, "DRAGON_TEMPLE"); O(14, 4, "DRAGON_NEST"); O(16, 4, "STONE_LANTERN")
O(-16, -3, "PHOENIX"); O(-15, -5, "AZURE_DRAGON")

# ---- Shoreline: cherry trees and stone lanterns dotted round the coast, the rest natural.
for (x, y) in LAND:
    edge = any((x+a, y+b) not in LAND for a, b in ((1,0),(-1,0),(0,1),(0,-1)))
    if edge and (x, y) not in obj and (x, y) not in floor and (x*11 + y*7) % 5 == 0:
        O(x, y, "CHERRY" if (x + y) % 2 else "SPRING_BLOSSOM")

# ---- Preview
sym = {"GOLD_FLOOR": "=", "BLUESTONE_FLOOR": ":", "MARBLE_FLOOR": "o", "BOARDWALK": "#", "PEBBLE_FLOOR": ".",
       "ZEN_GARDEN": "~"}
osym = {}
def ch(t):
    if t not in osym: osym[t] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"[len(osym)]
    return osym[t]
rows = []
for y in range(-H, H+1):
    r = ""
    for x in range(-W, W+1):
        if (x, y) == (0, 0): r += "@"
        elif (x, y) in obj: r += ch(obj[(x, y)])
        elif (x, y) in floor: r += sym.get(floor[(x, y)], "?")
        elif (x, y) in LAND: r += ","
        else: r += " "
    rows.append(r)
print("\n".join(rows))
print({v: k for k, v in osym.items()})
from collections import Counter
print(len(LAND), "tiles;", len(floor), "floors;", len(obj), "objects")
print(Counter(obj.values()).most_common())
json.dump({
    "name": "直島黃龍",
    "land": sorted([list(t) for t in LAND]),
    "floors": [[x, y, t] for (x, y), t in sorted(floor.items())],
    "objects": [[x, y, t] for (x, y), t in sorted(obj.items())],
}, open(sys.argv[1] if len(sys.argv) > 1 else "docs/saves/dragon-layout.json", "w"))
