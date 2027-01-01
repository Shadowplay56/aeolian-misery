"""Draws the placeholder textures. Run from the project folder: python tools/textures.py"""
import math
import os
import random
import struct
import zlib

OUT = "src/main/resources/assets/aeolian/textures"
STONE, DARK, FLINT = (138, 138, 138), (92, 92, 92), (62, 64, 72)
WOOD, FIBRE, ROPE = (124, 92, 52), (142, 160, 74), (186, 156, 96)
CLAY, FIRED, MUD = (160, 166, 179), (168, 96, 62), (134, 104, 80)
COPPER, WATER, MURKY = (206, 112, 78), (62, 124, 208), (92, 116, 84)
COAL, EMBER = (38, 36, 36), (240, 132, 32)
GRAPHITE, STEEL = (58, 61, 72), (104, 114, 132)
FLAKES = [(1, 5), (8, 4), (5, 9), (11, 10), (1, 13), (7, 15)]
IRON, RUST, GLOW = (116, 114, 118), (150, 106, 82), (255, 206, 96)


class Image:
    """16x16 pixels. Colours get a little noise and a darker rim, so shapes read well in the inventory."""

    def __init__(self, name, fill=None):
        self.name = name
        self.random = random.Random(name)
        self.pixels = {(x, y): fill for x in range(16) for y in range(16)} if fill else {}
        self.solid = bool(fill)
        self.gaps = (0, 0, 0)
        self.alpha = {}

    def dot(self, color, *points):
        for x, y in points:
            if 0 <= x < 16 and 0 <= y < 16:
                self.pixels[x, y] = color
        return self

    def rect(self, color, x0, y0, x1, y1):
        return self.dot(color, *((x, y) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)))

    def line(self, color, x0, y0, x1, y1, width=1):
        steps = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(steps + 1):
            x, y = round(x0 + (x1 - x0) * i / steps), round(y0 + (y1 - y0) * i / steps)
            self.dot(color, *((x + w, y) for w in range(width)))
        return self

    def oval(self, color, cx, cy, rx, ry):
        return self.dot(color, *((x, y) for x in range(16) for y in range(16) if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1))

    def blobs(self, color, count, size=2):
        for _ in range(count):
            self.oval(color, self.random.randrange(16), self.random.randrange(16), self.random.uniform(1, size), self.random.uniform(1, size))
        return self

    def save(self):
        rows = b""
        for y in range(16):
            rows += b"\0"
            for x in range(16):
                color = self.pixels.get((x, y))
                if color is None:
                    rows += bytes(self.gaps) + b"\0"
                    continue
                rim = not self.solid and any((x + dx, y + dy) not in self.pixels for dx, dy in ((1, 0), (0, 1)))
                shade = (0.68 if rim else 1) * self.random.uniform(0.9, 1.08)
                rows += bytes(min(255, int(c * shade)) for c in color) + bytes((self.alpha.get(color, 255),))

        write(self.name, 16, 16, rows)


def write(name, width, height, rows):
    """Rows are RGBA, each after a zero."""
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    path = f"{OUT}/{name}.png"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as file:
        file.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b""))


def stain(name):
    """Grey blotches. The game colours them, see the client setting "gore"."""
    image = Image(name)
    for x, y, r in ((6, 7, 4.2), (10, 9, 3.6), (4, 12, 1.6), (12, 4, 1.4), (13, 13, 1.2), (2, 4, 1)):
        image.oval((205, 205, 205), x, y, r, r * 0.8)
    return image


def tufts(name, color, shade):
    image = Image(name).oval(color, 5.5, 9, 4, 3.6).oval(color, 10, 8.5, 4, 3.8).oval(color, 8, 6, 3.6, 3)
    return image.oval(shade, 6, 10, 1.8, 1.2).oval(shade, 10.5, 9.5, 1.6, 1).oval(shade, 8.5, 6, 1.4, 1)


def straw(name, solid):
    image = Image(name, FIBRE if solid else None)
    for y in range(0, 16) if solid else range(5, 13):
        image.line((206, 184, 96) if y % 3 else (166, 142, 66), 0 if solid else 1, y, 15 if solid else 14, y)
    for x in (3, 12):
        image.line(ROPE, x, 0 if solid else 5, x, 15 if solid else 12)
    return image


def pot(name, color):
    return Image(name).oval(color, 7.5, 9.5, 5.6, 5).rect(color, 4, 3, 11, 5).rect(DARK, 5, 3, 10, 3)


def bucket(name, color, content=None):
    image = Image(name)
    for y in range(5, 14):
        image.rect(color, 3 + (y - 5) // 4, y, 12 - (y - 5) // 4, y)
    return image.rect(content or DARK, 4, 5, 11, 6).line(ROPE, 3, 4, 7, 1).line(ROPE, 12, 4, 8, 1)


def crucible(name, color, content=None):
    """A tall pot with a thick rim, narrower at the foot."""
    image = Image(name)
    for y in range(3, 15):
        image.rect(color, 3 + (y - 3) // 4, y, 12 - (y - 3) // 4, y)
    return image.rect(color, 2, 2, 13, 4).rect(content or (34, 32, 34), 4, 2, 11, 3)


def wind_furnace(name, *fire):
    """The opening, to be laid over bricks: an iron frame, and a fire from the outside to the inside."""
    image = Image(name).rect(IRON, 3, 4, 12, 15).rect((24, 22, 24), 4, 5, 11, 15)
    for i, color in enumerate(fire):
        image.rect(color, 4 + i, 8 + i, 11 - i, 15)
    return image.line((150, 148, 152), 3, 4, 12, 4)


def flakes(name):
    """Silvery and slanted, because graphite lies beside coal and has to stand out from it."""
    image = Image(name)
    for x, y in FLAKES:
        image.line((70, 74, 92), x, y, x + 3, y - 3, 2).line((176, 184, 206), x + 1, y - 1, x + 3, y - 3)
    return image


def hot_steel(name, color, light):
    return Image("item/hot_steel_" + name).line(color, 2, 11, 9, 7, 5).line(color, 2, 12, 9, 8, 5).line(light, 3, 10, 9, 7, 4)


def guidebook(cover, page, clasp, drift):
    """A closed book seen from the front, tied with a cord. Something has drifted against its foot."""
    image = Image("item/guidebook").rect(cover, 2, 1, 12, 14).rect(page, 13, 2, 13, 13).rect(page, 4, 14, 13, 14)
    image.rect(tuple(c * 7 // 10 for c in cover), 2, 1, 3, 14)
    # Two gusts of wind.
    image.line(page, 5, 5, 9, 5).dot(page, (10, 4), (9, 3)).line(page, 6, 7, 10, 7).dot(page, (11, 8), (10, 9))
    image.rect(clasp, 2, 11, 13, 11).dot(clasp, (11, 12), (11, 13), (9, 12))
    return image.dot(drift, (1, 15), (2, 15), (3, 15), (4, 15), (5, 15), (6, 15), (7, 15), (1, 14), (2, 14), (3, 14), (4, 14), (2, 13), (3, 13))


def open_book(burnt):
    """The screen of the guidebook, 320 x 230, and to its right the arrows, plain and pointed at. Its numbers are those of GuideScreen."""
    dice = random.Random("guide")
    if burnt:
        cover, seam, paper, line = (46, 38, 36), (92, 40, 34), (176, 168, 156), (120, 44, 36)
    else:
        cover, seam, paper, line = (44, 72, 84), (186, 156, 96), (221, 225, 216), (74, 116, 130)
    ink = (38, 34, 34) if burnt else (34, 50, 58)
    pixels = {}

    def wave(seed, scale):
        """A smooth line between 0 and 1."""
        knots = random.Random(seed)
        heights = [knots.random() for _ in range(400)]
        return lambda at: heights[int(at / scale)] + (heights[int(at / scale) + 1] - heights[int(at / scale)]) * (1 - math.cos(math.pi * (at / scale % 1))) / 2

    def put(x, y, color, low=0.96, high=1.03):
        shade = dice.uniform(low, high)
        pixels[x, y] = tuple(min(255, int(c * shade)) for c in color)

    for x in range(2, 318):
        for y in range(8, 228):
            corner = min(x - 2, 317 - x) + min(y - 8, 227 - y)
            if corner > 1:
                put(x, y, cover, 0.9, 1.08)
            if (x in (4, 315) or y in (10, 225)) and corner > 6 and (x + y) % 4 < 2:
                put(x, y, seam)
    fringe = [wave(f"burnt{i}", 9) for i in range(6)]
    for left, right in ((8, 126), (129, 311)):
        for x in range(left, right + 1):
            for y in range(14, 222):
                # Towards the fold the paper bends away from the light.
                fold = (right - x if left == 8 else x - left) / 12
                shade = min(1, 0.78 + 0.22 * fold) if fold < 1 else 1
                put(x, y, tuple(c * shade for c in paper), 0.975, 1.02)
                if y > 219 or (x < 10 if left == 8 else x > 309):
                    put(x, y, tuple(c * 0.82 for c in paper))
                if burnt:
                    edge = min((x - 8) - 5 * fringe[0](y) ** 2, (311 - x) - 7 * fringe[1](y) ** 2, (y - 14) - 5 * fringe[2](x) ** 2, (221 - y) - 6 * fringe[3](x) ** 2)
                    if edge < 0:
                        put(x, y, (30, 25, 24), 0.8, 1.2)
                    elif edge < 1.2:
                        put(x, y, (196, 92, 40) if dice.random() < 0.12 else (62, 44, 36))
                    elif edge < 5:
                        put(x, y, tuple(c * (0.55 + 0.09 * edge) for c in paper))
    for x in range(138, 302):
        # A gust of wind below the title.
        for y in (32 + round(math.sin(x / 11) * (1 - (x - 138) / 164)),):
            if x < 250 or x % 7 < (302 - x) / 8:
                put(x, y, line)
    if not burnt:
        snow, lee, sand = wave("snow", 17), wave("lee", 26), wave("sand", 13)
        for x in range(3, 317):
            depth = 2 + int(5 * snow(x)) - (max(0, 4 - x) + max(0, x - 314))
            for y in range(9 - depth, 10 + int(3 * lee(x))):
                put(x, y, (240, 246, 250) if y < 9 else (206, 222, 232), 0.98, 1.02)
        for x in range(0, 120):
            top = 229 - int(20 * (1 - x / 120) ** 2.2 + 3 * sand(x))
            for y in range(top, 230):
                put(x, y, (214, 184, 116) if (y - top + x // 5) % 4 else (190, 158, 94))
    for state, color in enumerate((ink, line)):
        for side in (0, 1):
            for x in range(16):
                for y in range(9):
                    reach = x if side == 0 else 15 - x
                    if abs(y - 4) <= reach and reach < 5 or (y == 4 and reach < 14) or (reach in (14, 15) and y == 3):
                        put(324 + side * 20 + x, 4 + state * 14 + y, color)
    # The frame of a picture, a place for an ingredient, the arrow to the result and its place.
    for x in range(152):
        for y in range(88):
            rim = min(x, 151 - x, y, 87 - y)
            if x + y and rim < 4:
                put(324 + x, 40 + y, tuple(c * (0.7 if rim == 0 else 1.13) for c in paper))
            if min(x, 151 - x) + min(y, 87 - y) < 11 and rim < 4:
                put(324 + x, 40 + y, tuple(c * (0.7 if rim == 0 else 1) for c in seam))
    for size, at, border in ((18, 364, 0.72), (22, 400, 0)):
        for x in range(size):
            for y in range(size):
                rim = min(x, size - 1 - x, y, size - 1 - y) == 0
                put(at + x, 4 + y, line if rim and not border else tuple(c * (border if rim else 0.88) for c in paper))
    for y in range(6):
        for x in range(y, 11 - y):
            put(386 + x, 4 + y, line)
    rows = b""
    for y in range(256):
        rows += b"\0" + b"".join(bytes(pixels[x, y]) + b"\xff" if (x, y) in pixels else bytes(4) for x in range(512))
    write("gui/guide", 512, 256, rows)


def mould(name, color):
    image = Image(name).rect(color, 2, 3, 13, 12)
    return image.line(DARK, 4, 7, 7, 5).line(DARK, 8, 5, 11, 7).line(DARK, 4, 8, 7, 6).line(DARK, 8, 6, 11, 8)


def furnace_top(name, content=None):
    image = Image(name, MUD).blobs(STONE, 9)
    return image.oval(COAL, 7.5, 7.5, 5, 5).oval(content or COAL, 7.5, 7.5, 3.6, 3.6)


def burnt_log(name, bark, glow):
    """Bark with upright furrows, and glowing cracks while it burns."""
    image = Image(name, bark)
    for x in range(0, 16, 3):
        image.line(tuple(int(c * 0.6) for c in bark), x, 0, x + image.random.randrange(2), 15)
    for _ in range(5 if glow else 0):
        x, y = image.random.randrange(16), image.random.randrange(12)
        image.line(EMBER, x, y, x + image.random.randrange(-1, 2), y + image.random.randrange(2, 5))
    return image


def burnt_end(name, bark, wood, glow):
    image = Image(name, bark).rect(wood, 1, 1, 14, 14)
    for inset in (3, 5, 7):
        image.rect(tuple(int(c * 0.7) for c in wood), inset, inset, 15 - inset, 15 - inset).rect(wood, inset + 1, inset + 1, 14 - inset, 14 - inset)
    return image.blobs(EMBER, 3, 1.4) if glow else image


def branches(name, bark):
    """Forked twigs that run on across the edges. With fast graphics the gaps show their colour."""
    image = Image(name)
    image.gaps = tuple(int(c * 0.55) for c in bark)
    dark = tuple(int(c * 0.75) for c in bark)

    # One forked twig for each quarter, so they spread evenly.
    for i, (x, y) in enumerate(((2, 7), (10, 6), (5, 15), (13, 14))):
        lean = (0.55, -0.45, -0.6, 0.5)[i] + image.random.uniform(-0.15, 0.15)
        for step in range(9):
            image.dot(bark, (round(x) % 16, round(y) % 16))
            if step in (2, 5):
                side = 1 if (step == 2) == (lean < 0) else -1
                image.dot(dark, *(((round(x) + side * k) % 16, (round(y) - k // 2) % 16) for k in range(1, 5)))
            x, y = x + lean, y - 0.9
    return image


def fallen_leaves(name):
    """Leaves of all autumn colours lying across each other, each with a lit side, a vein and a shadow."""
    image = Image(name, (92, 58, 30))
    colors = ((176, 112, 48), (150, 88, 38), (198, 138, 52), (168, 74, 38), (128, 84, 44), (206, 160, 70))
    for i in range(34):
        x, y, color = image.random.randrange(16), image.random.randrange(16), colors[i % len(colors)]
        wide = image.random.random() < 0.5
        cells = [(a, b) for a in range(-2, 3) for b in range(-1, 2) if abs(a) + 2 * abs(b) <= 3]
        for a, b in cells:
            dx, dy = (a, b) if wide else (b, a)
            light = 0.75 if a == 0 and b == 0 else 1.15 if dy < 0 or dx < 0 else 0.9
            image.dot(tuple(min(255, int(c * light)) for c in color), ((x + dx) % 16, (y + dy) % 16))
        image.dot((70, 42, 22), ((x + 1) % 16, (y + 2) % 16))
    return image


def strips(name, meat, dark):
    """Three pieces side by side with a grain."""
    image = Image(name)
    for i, (x, top, bottom) in enumerate(((2, 3, 12), (6, 2, 13), (11, 4, 12))):
        image.rect(meat, x, top, x + 2, bottom).line(dark, x + 1, top + 1 + i, x + 1, bottom - 1)
    return image


def fish(name, body, dark):
    image = Image(name).oval(body, 8.5, 7.5, 5.5, 3).line(body, 1, 4, 4, 7, 2).line(body, 1, 11, 4, 8, 2)
    return image.dot(COAL, (12, 7)).line(dark, 5, 6, 5, 9).line(dark, 7, 6, 7, 9).line(dark, 9, 6, 9, 9)


def thin_ice(name, alpha, cracked):
    """Clear ice lets the dark water through. Cracks are white and run from the middle to all edges."""
    clear, streak, crack = (150, 184, 226), (178, 206, 240), (236, 244, 255)
    image = Image(name, clear).line(streak, 2, 5, 6, 1).line(streak, 9, 14, 14, 9).line(streak, 3, 12, 5, 10)
    image.alpha = {clear: alpha, streak: alpha + 40, crack: 235}
    if cracked:
        for x, y in ((0, 3), (6, 0), (15, 2), (15, 9), (11, 15), (3, 15), (0, 10)):
            bend = ((x + 7) // 2 + image.random.randrange(-1, 2), (y + 7) // 2 + image.random.randrange(-1, 2))
            image.line(crack, 7, 7, *bend).line(crack, *bend, x, y)
    return image


IMAGES = [
    Image("item/loose_rock").oval(STONE, 7.5, 9, 5.5, 4).oval((160, 160, 160), 6, 8, 2.5, 1.5),
    Image("item/flint_blade").line(FLINT, 5, 12, 10, 3, 3).line((104, 106, 116), 5, 11, 10, 3),
    Image("item/flint_knife").line(WOOD, 3, 13, 7, 9, 2).line(FLINT, 7, 8, 12, 2, 3).line((104, 106, 116), 7, 8, 12, 2),
    Image("item/plant_fibre").line(FIBRE, 4, 14, 3, 3).line(FIBRE, 6, 14, 7, 2).line(FIBRE, 8, 14, 11, 3).line(FIBRE, 10, 14, 13, 6),
    Image("item/rope").oval(ROPE, 7.5, 7.5, 6, 5).oval(None, 7.5, 7.5, 3.4, 2.6).line(ROPE, 10, 11, 13, 14, 2),
    Image("item/flint_axe").line(WOOD, 3, 14, 11, 4, 2).oval(FLINT, 10.5, 4, 4, 3).rect(ROPE, 8, 6, 10, 7),
    Image("item/fire_drill").line(WOOD, 8, 1, 8, 12, 2).line(WOOD, 2, 14, 13, 13, 2).line(ROPE, 3, 5, 13, 7).dot(EMBER, (8, 13), (9, 13)),
    pot("item/unfired_clay_pot", CLAY), pot("item/clay_pot", FIRED),
    bucket("item/unfired_clay_bucket", CLAY), bucket("item/clay_bucket", FIRED),
    bucket("item/clay_water_bucket", FIRED, MURKY), bucket("item/clay_clean_water_bucket", FIRED, WATER),
    mould("item/unfired_pickaxe_mould", CLAY), mould("item/pickaxe_mould", FIRED),
    Image("item/rubble").oval(STONE, 5, 10, 3.6, 3).oval(DARK, 11, 11, 3, 2.6).oval((118, 118, 118), 8, 6, 3, 2.6),
    Image("item/copper_pickaxe_head").line(COPPER, 2, 9, 7, 5, 2).line(COPPER, 8, 5, 13, 9, 2).line(COPPER, 3, 8, 7, 4, 2).line(COPPER, 8, 4, 12, 8, 2),
    Image("block/clay_pot", FIRED).rect((150, 84, 54), 0, 4, 15, 4).rect((150, 84, 54), 0, 11, 15, 11),
    Image("block/clay_pot_clean_water", WATER), Image("block/clay_pot_dirty_water", MURKY).blobs((78, 98, 62), 6),
    Image("block/primitive_furnace_side", MUD).blobs(STONE, 14),
    Image("block/primitive_furnace_front", MUD).blobs(STONE, 12).rect(COAL, 4, 7, 11, 14),
    Image("block/primitive_furnace_front_lit", MUD).blobs(STONE, 12).rect(COAL, 4, 7, 11, 14).rect(EMBER, 5, 10, 10, 14).rect((255, 214, 92), 6, 12, 9, 14),
    furnace_top("block/primitive_furnace_top_empty"),
    furnace_top("block/primitive_furnace_top_solid", COPPER).dot(COAL, (6, 6), (9, 8), (7, 9), (8, 6)),
    furnace_top("block/primitive_furnace_top_molten", (255, 160, 60)),
    burnt_log("block/smouldering_log", (74, 58, 44), True), burnt_end("block/smouldering_log_end", (74, 58, 44), (112, 88, 60), True),
    burnt_log("block/charcoal_log", (48, 45, 44), False), burnt_end("block/charcoal_log_end", COAL, (62, 58, 56), False),
    branches("block/bare_branches_oak", (118, 96, 64)), branches("block/bare_branches_birch", (206, 204, 194)), branches("block/bare_branches_dark_oak", (78, 58, 38)),
    branches("block/bare_branches_pale_oak", (158, 150, 146)), branches("block/bare_branches_cherry", (92, 58, 66)), fallen_leaves("block/leaf_pile"),
    strips("item/dried_meat", (142, 66, 48), (98, 42, 34)), strips("item/smoked_meat", (104, 54, 36), (62, 32, 26)),
    fish("item/dried_fish", (196, 172, 132), (150, 124, 90)), fish("item/smoked_fish", (150, 98, 52), (104, 64, 34)),
    Image("item/dried_fruit").oval((150, 52, 44), 5, 6, 3, 2.4).oval((186, 122, 48), 10.5, 7, 3, 2.4).oval((112, 44, 62), 7, 11, 3.2, 2.4),
    Image("item/spoiled_food").oval((112, 116, 62), 7.5, 9, 5.5, 4).oval((84, 92, 50), 6, 8, 2, 1.6).oval((148, 158, 96), 10, 10, 1.6, 1.4).line((132, 146, 84), 5, 1, 4, 3).line((132, 146, 84), 9, 1, 10, 3),
    thin_ice("block/thin_ice_1", 110, False), thin_ice("block/thin_ice_1_cracked", 110, True), thin_ice("block/thin_ice_2", 165, False), thin_ice("block/thin_ice_2_cracked", 165, True),
    Image("item/iron_crumb").oval(RUST, 5, 10, 2, 1.6).oval(IRON, 10, 11, 2.2, 1.8).oval(RUST, 9, 6, 1.8, 1.5),
    Image("item/iron_lump").oval(IRON, 7.5, 9, 5, 4.4).oval(RUST, 6, 8, 1.6, 1.4).oval(RUST, 10, 11, 1.6, 1.2).oval((146, 144, 148), 9, 7, 1.4, 1),
    Image("item/glowing_iron_clump").oval(EMBER, 7.5, 9, 5, 4.4).oval(GLOW, 7, 8.5, 3, 2.4).dot(COAL, (4, 11), (11, 11), (10, 6)),
    Image("item/wrought_iron_ingot").line(IRON, 2, 11, 9, 7, 5).line(IRON, 2, 12, 9, 8, 5).line((150, 148, 152), 3, 10, 9, 7, 4).line(RUST, 5, 11, 7, 10),
    Image("item/rubble_hammer").line(WOOD, 3, 14, 9, 7, 2).rect(DARK, 6, 2, 13, 7).rect(STONE, 7, 3, 12, 5).rect(ROPE, 8, 7, 10, 8),
    Image("item/cleaver").line(WOOD, 2, 14, 5, 11, 2).line(IRON, 6, 10, 11, 5, 4).line(IRON, 5, 8, 10, 3, 4).line((176, 174, 178), 5, 8, 10, 3),
    Image("block/glowing_iron", EMBER).blobs(GLOW, 9, 3).blobs((176, 62, 28), 6),
    Image("block/wrought_iron", IRON).blobs((92, 90, 94), 8),
    Image("block/bellows", (132, 84, 50)).rect((94, 58, 34), 0, 2, 15, 3).rect((94, 58, 34), 0, 7, 15, 8).rect((94, 58, 34), 0, 12, 15, 13),
    Image("item/raw_hide").rect((166, 118, 84), 4, 3, 11, 12).rect((166, 118, 84), 2, 2, 4, 4).rect((166, 118, 84), 11, 2, 13, 4).rect((166, 118, 84), 2, 11, 4, 13).rect((166, 118, 84), 11, 11, 13, 13).oval((206, 150, 128), 7.5, 7.5, 2.6, 3),
    Image("item/waterskin").oval((132, 84, 50), 7.5, 10, 5, 4.6).rect((132, 84, 50), 6, 3, 9, 6).rect(ROPE, 6, 4, 9, 4).oval((160, 106, 66), 6, 9, 1.6, 1.8).line(ROPE, 10, 4, 13, 8),
    tufts("item/dirty_wool", (158, 144, 118), (112, 92, 66)), tufts("item/combed_wool", (236, 232, 222), (212, 206, 194)),
    Image("item/flint_comb").rect(WOOD, 3, 9, 12, 12).dot(FLINT, *((x, y) for x in (3, 5, 8, 10, 12) for y in range(3, 9))),
    Image("item/hand_spindle").line(WOOD, 7, 1, 7, 14, 2).oval(STONE, 7.5, 11, 4, 1.8).oval((236, 232, 222), 7.5, 6, 2.6, 3),
    Image("item/yarn").oval((226, 218, 202), 7.5, 8, 5.4, 5).line((190, 180, 160), 4, 6, 11, 10).line((190, 180, 160), 4, 9, 9, 12).line((190, 180, 160), 6, 4, 12, 8).line((226, 218, 202), 11, 13, 14, 14),
    Image("item/bedding").rect((226, 218, 202), 1, 6, 14, 12).rect((206, 184, 96), 1, 11, 14, 12).rect((246, 242, 234), 1, 5, 5, 8).line((190, 180, 160), 6, 9, 14, 9),
    Image("item/rope_hook").line(ROPE, 8, 1, 8, 7, 2).line(WOOD, 8, 7, 8, 12, 2).line(WOOD, 4, 13, 9, 13, 1).line(WOOD, 4, 10, 4, 13, 2),
    Image("item/iron_hook").line(ROPE, 8, 1, 8, 7, 2).line(IRON, 8, 7, 8, 12, 2).line(IRON, 4, 13, 9, 13, 1).line(IRON, 4, 10, 4, 13, 2),
    straw("item/straw_mat", False), straw("block/straw_mat", True), stain("block/stain"),
    Image("block/rope", ROPE).line((140, 114, 66), 0, 3, 15, 5).line((140, 114, 66), 0, 9, 15, 11),
    Image("block/hide_rug", (142, 98, 66)).blobs((226, 214, 196), 5, 4).blobs((110, 72, 46), 4, 3),
    Image("block/scorched_ground", (46, 41, 38)).blobs((33, 30, 28), 9, 2.4).blobs((58, 53, 49), 5, 1.4),
    Image("block/scorched_ground_side", MUD).blobs((112, 84, 60), 9).rect((48, 42, 38), 0, 0, 15, 2).dot((48, 42, 38), (2, 3), (3, 3), (7, 3), (10, 3), (11, 3), (11, 4), (14, 3)),
    flakes("block/graphite"),
    Image("item/graphite").oval(GRAPHITE, 7.5, 8.5, 5.4, 4.6).oval((104, 108, 122), 6, 7, 2, 1.2).line((104, 108, 122), 8, 10, 11, 9).line((38, 40, 48), 5, 11, 9, 12),
    wind_furnace("block/wind_furnace_front"), wind_furnace("block/wind_furnace_front_lit_0", (92, 26, 16), (146, 40, 20)),
    wind_furnace("block/wind_furnace_front_lit_1", (190, 70, 18), (236, 124, 28), (252, 168, 52)), wind_furnace("block/wind_furnace_front_lit_2", (250, 176, 70), (255, 226, 150), (255, 250, 232)),
    crucible("item/unfired_crucible", (128, 132, 142)), crucible("item/crucible", (92, 74, 70)),
    crucible("item/filled_crucible", (92, 74, 70), COAL).dot((206, 204, 204), (5, 2), (8, 2), (9, 3), (6, 3), (10, 1), (7, 1)).dot(COAL, (6, 1), (8, 1), (9, 1)),
    Image("item/raw_steel").oval(STEEL, 7.5, 9, 5, 4.4).oval((58, 64, 76), 5.5, 10, 1.6, 1.4).oval((58, 64, 76), 10.5, 8, 1.4, 1.2).oval((146, 156, 172), 8, 6.5, 1.8, 1),
    Image("item/glowing_steel").oval((250, 150, 40), 7.5, 9, 5, 4.4).oval((255, 236, 170), 7, 8.5, 3.2, 2.6).dot((206, 92, 28), (4, 11), (11, 11), (10, 6), (5, 12)),
    hot_steel("yellow", (255, 206, 84), (255, 246, 196)), hot_steel("cherry", (206, 40, 30), (244, 88, 60)), hot_steel("dull", (92, 48, 46), (122, 66, 62)),
    Image("item/steel_ingot").line(STEEL, 2, 11, 9, 7, 5).line(STEEL, 2, 12, 9, 8, 5).line((168, 180, 198), 3, 10, 9, 7, 4).line((206, 216, 230), 3, 10, 9, 6),
    Image("item/bandage").rect((214, 206, 176), 3, 5, 12, 11).line((168, 158, 124), 3, 7, 12, 7).line((168, 158, 124), 3, 9, 12, 9).line((214, 206, 176), 12, 11, 14, 13, 2),
    Image("item/herb_dressing").rect((214, 206, 176), 3, 5, 12, 11).line((168, 158, 124), 3, 8, 12, 8).oval(FIBRE, 7.5, 8, 3, 2.4).dot((236, 206, 66), (6, 7), (9, 8), (7, 9)),
    Image("item/splint").line(WOOD, 4, 2, 4, 14, 2).line(WOOD, 10, 2, 10, 14, 2).rect(ROPE, 3, 5, 12, 6).rect(ROPE, 3, 10, 12, 11),
    Image("block/burnt_torch").rect((84, 64, 42), 7, 8, 8, 15).rect(COAL, 7, 6, 8, 8),
    Image("block/used_up_soil", (158, 142, 120)).blobs((136, 120, 98), 9).line((104, 90, 72), 1, 3, 6, 5).line((104, 90, 72), 6, 5, 5, 11).line((104, 90, 72), 6, 5, 13, 3).line((104, 90, 72), 5, 11, 12, 13),
    guidebook((112, 38, 32), (200, 190, 174), (52, 44, 42), (58, 50, 48)),
    Image("mob_effect/bleeding").oval((156, 16, 16), 7.5, 10, 4, 4).line((156, 16, 16), 7, 2, 7, 8, 2).dot((226, 120, 120), (6, 9), (6, 10)),
    Image("mob_effect/broken_leg").line((226, 220, 202), 4, 1, 6, 6, 3).line((226, 220, 202), 9, 9, 8, 14, 3).line((156, 16, 16), 4, 9, 7, 7).line((156, 16, 16), 10, 6, 12, 7),
    Image("mob_effect/splinted_leg").line((226, 220, 202), 7, 1, 7, 14, 3).line(WOOD, 4, 2, 4, 13).line(WOOD, 12, 2, 12, 13).rect(ROPE, 4, 5, 12, 5).rect(ROPE, 4, 10, 12, 10),
    Image("mob_effect/fever").line((206, 206, 210), 7, 1, 7, 11, 2).oval((196, 40, 32), 7.5, 12, 2.6, 2.4).line((196, 40, 32), 7, 4, 7, 11, 2),
    Image("mob_effect/scurvy").oval((196, 96, 96), 7.5, 7.5, 6, 4).rect((240, 236, 214), 4, 6, 5, 8).rect((240, 236, 214), 7, 6, 8, 8).rect((240, 236, 214), 10, 6, 11, 8).dot((156, 16, 16), (6, 9), (9, 9), (9, 10)),
    Image("mob_effect/stomach_illness").oval((122, 143, 60), 7.5, 7.5, 6, 6).dot(COAL, (5, 6), (10, 6)).line(COAL, 5, 11, 7, 10).line(COAL, 8, 10, 10, 11),
]

for image in IMAGES:
    image.pixels = {at: color for at, color in image.pixels.items() if color}
    image.save()
open_book(burnt=True)
print(len(IMAGES) + 1, "textures")
