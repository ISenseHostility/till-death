#!/usr/bin/env python3
"""Paints every block and item of the mod, and builds the block models that are more than a cube.

Usage: python3 tools/make_textures.py            (from anywhere; needs Pillow)

Paint and geometry of whatever is more than a cube are written in the same place here, so that a box that is moved takes
its paint with it. The same seeds always give the same pictures.
"""
import json
import math
import pathlib
import random

from PIL import Image

ASSETS = pathlib.Path(__file__).resolve().parent.parent / "shared/src/main/resources/assets/tilldeath"
NONE = (0, 0, 0, 0)


def rgb(text, alpha=255):
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4)) + (alpha,)


def shade(color, by):
    """Lighter or darker. Light is a little cooler here than elsewhere, and shadows lean towards violet."""
    r, g, b, a = color
    return tuple(max(0, min(255, round(v))) for v in (r + by * 0.96, g + by * 0.94, b + by * 1.08)) + (a,)


def blend(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def ramp(*colors):
    colors = [rgb(c) for c in colors]
    return lambda t: colors[max(0, min(len(colors) - 1, int(t * len(colors))))]


class Noise:
    """Soft noise that goes on seamlessly at the edges."""

    def __init__(self, seed, size=16):
        self.random = random.Random(seed)
        self.size = size
        self.grids = {}

    def __call__(self, x, y, cells=4, cells_y=None):
        cells_y = cells_y or cells
        key = cells, cells_y
        if key not in self.grids:
            self.grids[key] = [[self.random.random() for _ in range(cells)] for _ in range(cells_y)]
        grid = self.grids[key]
        fx, fy = x / self.size * cells, y / self.size * cells_y
        ix, iy = math.floor(fx), math.floor(fy)
        tx, ty = fx - ix, fy - iy
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        at = lambda a, b: grid[b % cells_y][a % cells]
        top = at(ix, iy) * (1 - tx) + at(ix + 1, iy) * tx
        low = at(ix, iy + 1) * (1 - tx) + at(ix + 1, iy + 1) * tx
        return top * (1 - ty) + low * ty


def save(image, path):
    to = ASSETS / f"textures/{path}.png"
    to.parent.mkdir(parents=True, exist_ok=True)
    image.save(to, optimize=True)


def block(name, paint, seed=None):
    image = Image.new("RGBA", (16, 16))
    noise = Noise(seed or name)
    dice = random.Random(seed or name)
    for y in range(16):
        for x in range(16):
            image.putpixel((x, y), paint(x, y, noise, dice))
    save(image, f"block/{name}")
    return image


# ---- Stone

STONE = ramp("463e52", "4e465b", "564d64", "5f566e", "685f78")
PLUM = ramp("35263f", "3b2a46", "42304e", "493656", "503d5e")
MORTAR = rgb("2b2535")
EDGE = rgb("867c98")
DEEP = rgb("37303f")
SILVER = rgb("a9a2bd")


def stone(x, y, noise, dice, by=0):
    return shade(STONE(0.1 + 0.5 * noise(x, y, 4) + 0.28 * noise(x, y, 8) + 0.2 * dice.random()), by)


def course(x, y):
    """Which stone of the wall this is, and where in it: across and down, from its own upper left corner."""
    row = y // 8
    start = 0 if row == 0 else 8
    return row, (x - start) % 16, y % 8


def masonry(x, y, noise, dice):
    row, across, down = course(x, y)
    if down == 7 or across == 15:
        return shade(MORTAR, 8 * noise(x, y, 8))
    color = stone(x, y, noise, dice, 5 if row else -3)
    if down == 0:
        return blend(color, EDGE, 0.75 if across not in (3, 9, 10) else 0.35)
    if across == 0:
        return blend(color, EDGE, 0.4)
    if down == 6 or across == 14:
        return blend(color, DEEP, 0.6)
    return color


CRACKS = """
................
......#.........
......#.........
.......#........
.......##.......
.....##..#......
....#....#......
................
................
#.............#.
.#...........#..
..##........#...
....#......##...
....#.....#..#..
...#.........#..
................
"""


def stones():
    whole = block("mourning_bricks", masonry)
    cracked = whole.copy()
    rows = CRACKS.strip("\n").split("\n")
    for y in range(16):
        for x in range(16):
            if rows[y][x] == "#":
                cracked.putpixel((x, y), shade(MORTAR, -4))
            elif rows[y][x - 1] == "#" and rows[y][x] != "#" and course(x, y)[2] < 7:
                cracked.putpixel((x, y), blend(cracked.getpixel((x, y)), EDGE, 0.45))
    # A corner that has come off
    for x, y in ((8, 8), (9, 8), (8, 9), (14, 0), (13, 0), (14, 1)):
        cracked.putpixel((x, y), shade(MORTAR, 6))
    save(cracked, "block/cracked_mourning_bricks")

    # Four leaves in a frame, as in every church window
    leaves = """
................
.##############.
.#............#.
.#....####....#.
.#...##..##...#.
.#...#....#...#.
.#.###....###.#.
.##..........##.
.##..........##.
.#.###....###.#.
.#...#....#...#.
.#...##..##...#.
.#....####....#.
.#............#.
.##############.
................
""".strip("\n").split("\n")

    def raised(x, y):
        return leaves[y][x] == "#"

    def chiseled(x, y, noise, dice):
        color = stone(x, y, noise, dice, 3)
        rim = min(x, y, 15 - x, 15 - y)
        if rim == 0:
            return blend(color, EDGE, 0.7) if y == 0 else blend(color, EDGE, 0.35) if x == 0 else shade(MORTAR, 6)
        if raised(x, y):
            return blend(color, EDGE, 0.85 if not raised(x, y - 1) or not raised(x - 1, y) else 0.4)
        if 6 <= x <= 9 and 6 <= y <= 9:
            # The bud in the middle
            corner = x in (6, 9) and y in (6, 9)
            return blend(color, DEEP, 0.75) if corner else blend(color, EDGE, 0.75) if x + y < 15 else shade(color, 2)
        inner = raised(x - 1, y) or raised(x, y - 1)
        return blend(color, MORTAR, 0.95 if inner else 0.62)

    block("chiseled_mourning_bricks", chiseled)

    # Slender shafts bound together: how light each column of pixels is
    shafts = (-24, 10, 32, 16, -8, -30, 6, 30, 38, 14, -12, -30, 0, 26, 14, -16)

    def pillar(x, y, noise, dice):
        color = STONE(0.25 + 0.3 * noise(x, y, 8, 2) + 0.3 * dice.random())
        return shade(color, shafts[x])

    block("mourning_pillar", pillar)

    def pillar_top(x, y, noise, dice):
        color = stone(x, y, noise, dice, 2)
        rim = min(x, y, 15 - x, 15 - y)
        if rim == 0:
            return blend(color, EDGE, 0.6) if x == 0 or y == 0 else blend(color, DEEP, 0.7)
        out = math.hypot(x - 7.5, y - 7.5)
        lobes = min(math.hypot(x - a, y - b) for a in (4, 11) for b in (4, 11))
        if lobes < 2.7:
            return shade(color, 20 if lobes > 1.7 and x + y < 15 else 10)
        if out < 4.2:
            return shade(color, 22 if 3 < out and x + y < 15 else 6)
        return blend(color, MORTAR, 0.75)

    block("mourning_pillar_top", pillar_top)

    # Polished, and laid so that every four of them have a star between them
    def tiles(x, y, noise, dice):
        color = PLUM(0.1 + 0.45 * noise(x, y, 4) + 0.25 * noise(x, y, 8) + 0.12 * dice.random())
        a, b = abs(x - 7.5), abs(y - 7.5)
        out = a + b
        if out < 2:
            return shade(SILVER, -30 if x + y > 15 else -6)
        if out == 3 and min(a, b) == 0.5:
            return blend(color, SILVER, 0.4)
        if out == 8:
            return blend(color, rgb("211830"), 0.7)
        if out == 7:
            return shade(color, 18 if y < 8 else 5)
        if out > 8:
            color = shade(blend(color, rgb("5d4c77"), 0.6), 2)
            return shade(color, 14) if x == 0 or y == 0 else blend(color, rgb("211830"), 0.35) if x == 15 or y == 15 else color
        return color

    block("mourning_tiles", tiles)


# ---- Glass

LEAD = rgb("241d2e", 255)
def glass():
    red = [rgb("8a1436", 192), rgb("b01d46", 188), rgb("cf2f58", 184), rgb("ea5d7d", 178), rgb("f893a6", 172)]
    night = [rgb("4a2163", 182), rgb("5f2f7c", 178), rgb("774294", 174)]
    leaf = [rgb("1f4a3c", 188), rgb("2f6b52", 182)]
    middle = 8.3, 8.3

    def rose_at(x, y):
        """Which piece of glass is here: petals in two rings, the inner ones between the outer ones, and a bud."""
        dx, dy = x + 0.5 - middle[0], y + 0.5 - middle[1]
        far, turn = math.hypot(dx, dy), math.atan2(dy, dx) / math.tau
        outer = 6.5 + 0.75 * abs(math.sin((turn * 5 + 0.1) * math.pi))
        # The lines between petals lean, as if they lay over one another.
        ring = lambda count, start, lean: math.floor(((turn + start + far * lean) % 1) * count)
        if far < 1.35:
            return "bud", 0
        if far < 3.9 + 0.35 * math.sin(turn * math.tau * 3):
            return "inner", ring(3, 0.12, 0.05)
        if far < outer:
            return "outer", ring(5, 0.02, 0.03)
        if (x < 8) == (y < 8):
            return "night", 0 if x < 8 else 1
        return "leaf", 0 if x < 8 else 1

    def rose(x, y, noise, dice):
        if x == 0 or y == 0:
            return shade(LEAD, 12 if (x + y) % 5 == 0 else 0)
        here = rose_at(x, y)
        if here[0] != "bud" and any(rose_at(x - a, y - b) != here for a, b in ((1, 0), (0, 1)) if x - a > 0 and y - b > 0):
            return shade(LEAD, 6)
        light = (16 - x - y) / 16 + 0.5 * noise(x, y, 4) - 0.25
        if here[0] == "bud":
            return rgb("ffd59a", 210) if x + y < 16 else rgb("f0a070", 205)
        if here[0] == "night":
            return night[max(0, min(2, round(1 + light)))]
        if here[0] == "leaf":
            return leaf[1 if light > 0 else 0]
        tone = (1.6 if here[0] == "inner" else 2.2) + (here[1] % 2) * 0.7 + light * 1.7
        return red[max(0, min(4, round(tone)))]

    block("rose_glass", rose)

    panes = [rgb("7a4dbd", 172), rgb("9f78d8", 164), rgb("5f3a9e", 178), rgb("c0a0ec", 156)]

    def vesper(x, y, noise, dice):
        # Tall diamonds: a line comes down from either side, two pixels at a time.
        falls, rises = y // 2, 7 - y // 2
        if x % 8 == falls % 8 or x % 8 == rises % 8:
            return shade(LEAD, 14 if x % 8 == falls % 8 else 2)
        # Every pane is held by the four lines around it.
        right = math.floor((x - falls) / 8) + math.floor((x - rises) / 8)
        apart = math.floor((x - falls) / 8) - math.floor((x - rises) / 8)
        color = panes[(right % 4 + apart * 2 + x // 8) % 4]
        gleam = 20 if (x * 2 + y) % 16 in (6, 7) else 0
        return shade(color, 24 * noise(x, y, 4) - 12 + gleam)

    block("vesper_glass", vesper)


# ---- Models that are more than a cube

SIDES = {
    # For each side: which way its pixels run from left to right and from top to bottom, as seen from outside
    "north": lambda a, b, u, v: (b[0] - u, b[1] - v, a[2]),
    "south": lambda a, b, u, v: (a[0] + u, b[1] - v, b[2]),
    "west": lambda a, b, u, v: (a[0], b[1] - v, a[2] + u),
    "east": lambda a, b, u, v: (b[0], b[1] - v, b[2] - u),
    "up": lambda a, b, u, v: (a[0] + u, b[1], a[2] + v),
    "down": lambda a, b, u, v: (a[0] + u, a[1], b[2] - v),
}
FLUSH = {"north": (2, 0), "south": (2, 16), "west": (0, 0), "east": (0, 16), "up": (1, 16), "down": (1, 0)}


class Pixel:
    """One pixel of a side: where it is on that side, how large that is, and where it is in the block."""

    def __init__(self, side, u, v, wide, high, at, dice, noise):
        self.side, self.u, self.v, self.wide, self.high = side, u, v, wide, high
        self.x, self.y, self.z = at
        self.dice, self.noise = dice, noise

    @property
    def rim(self):
        return min(self.u, self.v, self.wide - 1 - self.u, self.high - 1 - self.v)


class Model:
    """Boxes, each with its own painter, that share one sheet of paint."""

    def __init__(self, name, size, particle, fill, folder="block"):
        self.name, self.size, self.particle, self.folder = name, size, particle, folder
        self.sheet = Image.new("RGBA", (size, size), fill)
        self.elements, self.known = [], {}
        self.noise = Noise(name)

    def _pack(self):
        """Finds every patch a place, the tall ones first, and tells the sides that wear it."""
        shelves, bottom = [], 0
        for (wide, high), pixels in sorted(self.known, key=lambda key: (-key[0][1], -key[0][0], key[1])):
            shelf = next((s for s in shelves if s[2] + wide <= self.size), None)
            if not shelf:
                shelf = [bottom, high, 0]
                shelves.append(shelf)
                bottom += high
                if bottom > self.size:
                    raise SystemExit(f"{self.name}: the sheet is full")
            left, top = shelf[2], shelf[0]
            shelf[2] += wide
            self.sheet.paste(Image.frombytes("RGBA", (wide, high), pixels), (left, top))
            scale = 16 / self.size
            for face, across, down in self.known[(wide, high), pixels]:
                face["uv"] = [left * scale, top * scale, (left + across) * scale, (top + down) * scale]

    def box(self, a, b, paint, sides="north south west east up down", tilt=None, shine=0, shaded=True):
        faces = {}
        for side in sides.split():
            deep = {"west": 0, "east": 0, "up": 1, "down": 1}.get(side, 2)
            spans = [b[i] - a[i] for i in range(3)]
            wide, high = {0: (spans[2], spans[1]), 1: (spans[0], spans[2]), 2: (spans[0], spans[1])}[deep]
            pixels = max(1, math.ceil(wide)), max(1, math.ceil(high))
            patch = Image.new("RGBA", pixels)
            # Small sides of the same size look the same, and share their paint.
            small = pixels[0] * pixels[1] < 40
            dice = random.Random(f"{paint.__name__} {pixels}")
            for v in range(pixels[1]):
                for u in range(pixels[0]):
                    at = SIDES[side](a, b, (u + 0.5) * wide / pixels[0], (v + 0.5) * high / pixels[1])
                    at = (u, v, 0) if small else at
                    patch.putpixel((u, v), paint(Pixel(side, u, v, *pixels, at, dice, self.noise)))
            face = {"uv": None, "texture": "#paint"}
            self.known.setdefault((pixels, patch.tobytes()), []).append((face, wide, high))
            axis, edge = FLUSH[side]
            if tilt is None and (a if edge == 0 else b)[axis] == edge:
                face["cullface"] = side
            faces[side] = face
        self.elements.append(element(a, b, faces, tilt, shine, shaded))

    def write(self, **more):
        self._pack()
        save(self.sheet, f"{self.folder}/{self.name}")
        write_model(self.name, {"particle": self.particle, "paint": f"tilldeath:{self.folder}/{self.name}"}, self.elements, folder=self.folder, **more)


def element(a, b, faces, tilt=None, shine=0, shaded=True):
    made = {"from": list(a), "to": list(b)}
    if tilt:
        axis, angle, origin = tilt
        made["rotation"] = {"origin": list(origin), "axis": axis, "angle": angle}
    if not shaded:
        made["shade"] = False
    if shine:
        made["light_emission"] = shine
    made["faces"] = faces
    return made


def write_model(name, textures, elements, display=None, occluded=True, folder="block"):
    model = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout"}
    if not occluded:
        model["ambientocclusion"] = False
    model |= {"textures": textures, "elements": elements}
    if display:
        model["display"] = display
    to = ASSETS / f"models/{folder}/{name}.json"
    to.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(model, indent="\t")
    to.write_text(flat(text) + "\n")


def flat(text):
    """Lists of numbers read better on one line."""
    out, inside = [], None
    for line in text.split("\n"):
        bare = line.strip()
        if inside is not None:
            inside.append(bare)
            if bare.startswith("]"):
                out[-1] += " ".join(inside).replace(" ]", "]")
                inside = None
        elif bare.endswith("["):
            out.append(line)
            inside = []
            continue
        else:
            out.append(line)
        if inside and inside[0].startswith("{"):
            # Not numbers after all
            out.append("\t" * (len(line) - len(line.lstrip("\t"))) + inside[0])
            inside = None
    return "\n".join(out)


def view(rotation, translation, scale):
    return {"rotation": rotation, "translation": translation, "scale": [scale] * 3}


def shown(gui, up, scale):
    """How a block is shown in the inventory and elsewhere that does not fit the usual frame."""
    return {
        "gui": view([30, 225, 0], [gui, up, 0], scale),
        "ground": view([0, 0, 0], [0, 3, 0], 0.25),
        "fixed": view([0, 0, 0], [0, up, 0], 0.45),
        "thirdperson_righthand": view([75, 45, 0], [0, 2.5, 0], 0.375),
        "firstperson_righthand": view([0, 45, 0], [0, 0, 0], 0.4),
        "firstperson_lefthand": view([0, 225, 0], [0, 0, 0], 0.4),
    }


WOOD = ramp("2a1820", "321d25", "3a222b", "432832", "4c2f39")
GOLD = {"d": rgb("7a5422"), "m": rgb("b98a3c"), "l": rgb("e6c272"), "w": rgb("fbe9b4")}


def grain(p, by=0):
    """Dark wood, with the grain along its longer side."""
    along = (p.x, p.y * 5 + p.z * 3) if p.wide >= p.high else (p.y, p.x * 5 + p.z * 3)
    color = WOOD(0.12 + 0.5 * p.noise(along[0] % 16, along[1] % 16, 4, 8) + 0.3 * p.dice.random())
    if p.side in ("up", "down"):
        by += 6
    return shade(color, by)


def carved(p):
    """A board with a lit edge."""
    if p.v == 0 or p.u == 0 and p.side != "up":
        return grain(p, 24)
    return grain(p, -16 if p.v == p.high - 1 or p.u == p.wide - 1 else 0)


def panel(p):
    """Pointed arches, cut into the wood."""
    if p.rim == 0 or p.high < 6:
        return carved(p)
    width = 4 if p.wide >= 12 else max(3, p.wide - 2)
    count = max(1, (p.wide - 2) // width)
    left = (p.wide - count * width) // 2
    across, down = (p.u - left) % width, p.v - 1
    if not left <= p.u < left + count * width:
        return grain(p, 0)
    middle = abs(across - (width - 1) / 2)
    if across == width - 1 and width == 4:
        return grain(p, 16)
    if down == 0 and middle >= 1 or down == 1 and middle >= 1.5:
        return grain(p, 18)
    return grain(p, -22 if down < 2 or across == 0 else -13)


def gilded(p):
    lit = p.v == 0 or p.u == 0
    low = p.v == p.high - 1 or p.u == p.wide - 1
    return GOLD["l"] if lit else GOLD["d"] if low else GOLD["m"]


def velvet(p):
    color = blend(rgb("7c1530"), rgb("9e1f3e"), p.noise(p.x % 16, p.z % 16, 4))
    if p.side == "up":
        return shade(color, 18 if p.rim == 0 else -14 if (p.u + p.v * 2) % 6 == 3 else 2)
    return shade(color, 6 if p.v == 0 else -16)


def manual(p):
    """Ivory below, ebony above, as on any old organ that has the dark keys short."""
    ivory, line = rgb("e9e0cc"), rgb("9b8d80")
    if p.side == "up":
        # Seen from the bench, the near end is at the bottom.
        key = p.u % 12
        if p.v < p.high - 2 and key in (1, 3, 6, 8, 10):
            return rgb("1b151f") if p.v else rgb("2c2433")
        if p.v < p.high - 2 and key in (4, 11):
            return line
        return shade(ivory, 8 if p.v == p.high - 1 else -8 * (p.v % 2)) if p.u % 2 == 0 or p.v < p.high - 2 else shade(ivory, -26)
    if p.side == "north" and p.v == 0:
        return shade(ivory, -30 if p.u % 2 else -12)
    return grain(p, -6)


def sheet_music(p):
    paper = rgb("efe4c8")
    if p.side not in ("north", "south"):
        return shade(paper, -30)
    if p.side == "south":
        return grain(p, -4)
    u, v = p.u, p.v
    if u in (p.wide // 2 - 1, p.wide // 2) and p.wide > 6:
        return shade(paper, -34 if u == p.wide // 2 else -14)
    if 0 < u < p.wide - 1 and v in (1, 3, 5, 7):
        return blend(paper, rgb("6b5a52"), 0.55)
    notes = {(1, 2), (3, 1), (6, 2), (8, 4), (2, 5), (7, 6), (3, 4), (1, 6), (8, 1), (6, 5)}
    if (u, v) in notes:
        return rgb("8c1a34") if (u, v) == (8, 1) else rgb("2a1c26")
    return shade(paper, 6 if v == 0 else 0)


def knob(p):
    return rgb("fff6e2") if p.side == "north" and p.u == 0 and p.v == 0 else rgb("d9ccb4") if p.side in ("north", "up") else rgb("8a7a70")


def stops(p):
    """The board that the stops are pulled out of."""
    if p.side != "north":
        return carved(p)
    if p.rim == 0:
        return grain(p, 20 if p.v == 0 else -14)
    return grain(p, -14)


def crest(p):
    """What the music leans on: wood cut into a row of points."""
    if p.side in ("north", "south"):
        middle = abs(p.u - (p.wide - 1) / 2)
        if p.v == 0 and middle > 0.6 and abs(middle - 4.5) > 0.6:
            return NONE
        if p.v == 1 and middle > 1.6 and abs(middle - 4.5) > 1.1:
            return NONE
        if p.v < 3 and abs(middle - 3) < 0.6 or p.v == 0:
            return GOLD["m"] if p.v < 2 else grain(p, 18)
        return grain(p, 20 if p.u == 0 else -12 if p.u == p.wide - 1 else 2)
    return NONE if p.v < 3 else grain(p, 4)


def organ():
    m = Model("organ", 64, "tilldeath:block/organ", rgb("3a222b"))
    # The case
    m.box((2, 0, 8), (14, 9, 16), panel, "north south up down")
    m.box((0, 0, 1), (2, 11, 16), panel)
    m.box((14, 0, 1), (16, 11, 16), panel)
    m.box((0, 11, 8), (16, 16, 16), stops)
    m.box((0, 11, 5), (1, 14, 8), carved, "north west east up")
    m.box((15, 11, 5), (16, 14, 8), carved, "north west east up")
    m.box((-0.5, 16, 8.5), (16.5, 17, 16), gilded)
    # Two rows of keys
    m.box((2, 8, 1), (14, 10, 6), manual, "north south up down")
    m.box((2, 10, 4), (14, 12, 8), manual, "north up down")
    m.box((2, 9.5, 0.5), (14, 10, 1), gilded, "north up down")
    # The stops, some of them pulled
    for i, (x, out) in enumerate(((2, 1), (4, 2), (6, 1), (9, 1), (11, 1), (13, 2))):
        m.box((x, 13, 8 - out), (x + 1, 14, 8), knob, "north west east up down")
    # Pedals
    for x in (3, 5, 7, 8, 10, 12):
        m.box((x, 0, -1 if x % 2 else 2), (x + 1, 1 if x % 2 else 2, 8), carved, "north west east up")
    # Music
    lean = ("x", -22.5, (8, 17, 11))
    m.box((2, 17, 11), (14, 26, 12), crest, "north south west east", tilt=lean)
    m.box((3, 18, 10.5), (13, 25, 11), sheet_music, "north west east up", tilt=lean)
    m.box((2, 17, 10), (14, 18, 11), gilded, tilt=lean)
    for x in (0, 14):
        m.box((x, 17, 13), (x + 2, 19, 15), carved, "north south west east up")
        m.box((x + 0.5, 19, 13.5), (x + 1.5, 21, 14.5), gilded, "north south west east up")
    # The bench
    m.box((2, 7, -12), (14, 8, -5), velvet)
    m.box((1, 5, -13), (15, 7, -4), carved)
    for x in (2, 12):
        m.box((x, 0, -12), (x + 2, 5, -10), carved, "north south west east down")
        m.box((x, 0, -7), (x + 2, 5, -5), carved, "north south west east down")
        m.box((x + 0.5, 1, -10), (x + 1.5, 2, -7), carved, "west east up down")
    m.box((4, 1, -9), (12, 2, -8), carved, "north south up down")
    m.write(display=shown(-1.85, -0.8, 0.4))


# ---- Pipes

TIN = ramp("4b4a5c", "5c5b6f", "706f85", "8886a0", "a4a2ba", "c4c3d6", "a19fb7", "7d7b92", "605e73", "4d4c5e")
VIOLET = {"d": rgb("5b2fa8"), "m": rgb("9a5cf0"), "l": rgb("cfa4ff"), "w": rgb("fbeeff")}


def metal(x, y, noise, dice, by=0):
    """A round thing, seen from the side. Lighter left of the middle, wherever one stands."""
    color = TIN(max(0, min(0.99, (x - 3) / 10)))
    # Tarnish runs down in streaks.
    stain = noise(x, y, 8, 4)
    if stain > 0.66:
        color = blend(color, rgb("5d5160"), 0.34)
    return shade(color, by + 8 * dice.random() - 4)


def trim(kind, glowing):
    return VIOLET[kind] if glowing else GOLD[kind]


def pipe_sheets(glowing):
    end = "_sounding" if glowing else ""

    def shaft(x, y, noise, dice):
        if not 3 <= x <= 12:
            return metal(3 if x < 3 else 12, y, noise, dice)
        color = metal(x, y, noise, dice)
        if y in (3, 4):
            # A band, soldered on
            t = "l" if x in (6, 7) else "d" if x in (3, 12, 11) else "m"
            return shade(trim(t, glowing), 0 if y == 3 else -26)
        if y == 5:
            return shade(color, -26)
        if glowing:
            # Something runs up the inside, and shows through.
            wave = 7.5 + 1.6 * math.sin(y / 16 * 2 * math.pi)
            near = abs(x - wave)
            if near < 0.7:
                return VIOLET["w"] if y % 4 < 2 else VIOLET["l"]
            if near < 1.9:
                return blend(color, VIOLET["m"], 0.7)
            return blend(color, VIOLET["d"], 0.36)
        return color

    def foot(x, y, noise, dice):
        """Counted from the top: the lip is between 6 and 10, the cone below 12."""
        column = max(3, min(12, x))
        color = metal(column, y, noise, dice, -8 if y > 11 else 0)
        across = abs(x - 7.5)
        if glowing:
            color = blend(color, VIOLET["d"], 0.36)
        if y in (11, 12):
            return shade(trim("l" if x in (6, 7) else "m" if 4 < x < 11 else "d", glowing), 0 if y == 11 else -30)
        if across < 3:
            arch = 5 + across * 0.9
            if arch <= y < arch + 1 or y in (6, 7, 8, 9, 10) and across > 2:
                return shade(color, 34 if y < 9 else 18)
            if y in (8, 9) and across < 2.5:
                return (VIOLET["w"] if across < 1.6 else VIOLET["l"]) if glowing else rgb("15101b")
            if y == 7 and across < 2.5:
                return VIOLET["m"] if glowing else rgb("342c40")
            if y == 10:
                return shade(color, 30)
        return color

    def crown(x, y, noise, dice):
        """A point in the middle of each side, and a band below it."""
        if y < 3:
            if x not in ((7, 8) if y < 2 else (6, 7, 8, 9)):
                return NONE
            return trim("w" if y == 0 else "l" if x < 8 else "m", glowing)
        if y == 3:
            return trim("l" if x < 9 else "m", glowing)
        if y == 4:
            return trim("w" if glowing else "d", glowing) if x in (4, 7, 8, 11) else trim("m", glowing)
        if y == 5:
            return shade(trim("d", glowing), -16)
        return metal(max(3, min(12, x)), y, noise, dice, -10 if y == 6 else 0)

    def mouth(x, y, noise, dice):
        """Looking down into it."""
        out = max(abs(x - 7.5), abs(y - 7.5), (abs(x - 7.5) + abs(y - 7.5)) * 0.72)
        if out > 4.4:
            return trim("m" if x + y < 16 else "d", glowing)
        if out > 3.4:
            return metal(6 if x + y < 16 else 11, y, noise, dice)
        if glowing:
            return VIOLET["w"] if out < 1.6 else VIOLET["l"] if out < 2.6 else VIOLET["m"]
        return rgb("0f0b14") if out < 2.6 else rgb("231c2d")

    block(f"organ_pipe{end}", shaft, "organ_pipe")
    block(f"organ_pipe_foot{end}", foot, "organ_pipe_foot")
    block(f"organ_pipe_crown{end}", crown, "organ_pipe_crown")
    block(f"organ_pipe_mouth{end}", mouth, "organ_pipe_mouth")


# Three boxes through each other pass for something round.
ROUND = ((3, 5), (4, 4), (5, 3))


def tube(texture, y0, y1, inset=0, lid=None, base=None, shine=0):
    made = []
    for a, b in ROUND:
        a, b = a + inset, b + inset
        faces = {}
        for side in ("north", "south", "west", "east"):
            run = a if side in ("north", "south") else b
            faces[side] = {"uv": [run, 16 - y1, 16 - run, 16 - y0], "texture": texture}
        box = (a, y0, b), (16 - a, y1, 16 - b)
        if lid:
            faces["up"] = {"uv": [a, b, 16 - a, 16 - b], "texture": lid}
        if base:
            faces["down"] = {"uv": [a, b, 16 - a, 16 - b], "texture": base}
            if y0 == 0:
                faces["down"]["cullface"] = "down"
        made.append(element(*box, faces, shine=shine))
    return made


def pipes():
    for glowing in (False, True):
        pipe_sheets(glowing)
        end = "_sounding" if glowing else ""
        shine = 12 if glowing else 0
        textures = {
            "particle": f"tilldeath:block/organ_pipe{end}", "shaft": f"tilldeath:block/organ_pipe{end}", "foot": f"tilldeath:block/organ_pipe_foot{end}",
            "crown": f"tilldeath:block/organ_pipe_crown{end}", "mouth": f"tilldeath:block/organ_pipe_mouth{end}",
        }
        cone = tube("#foot", 0, 2, 3, base="#mouth", shine=shine) + tube("#foot", 2, 4, 1.5, base="#foot", shine=shine) + tube("#foot", 4, 5, 0.5, base="#foot", shine=shine)
        top = tube("#crown", 9, 13, lid="#mouth", shine=shine)
        # Eight sides, each with a point. One can look through between them.
        reach = 5.25
        half = round(reach * math.tan(math.pi / 8), 3)
        front = {"uv": [8 - half, 0, 8 + half, 6], "texture": "#crown"}
        back = {"uv": [8 + half, 0, 8 - half, 6], "texture": "#crown"}
        for tilt in (None, ("y", 45, (8, 8, 8))):
            for at, one, other in ((8 - reach, "north", "south"), (8 + reach, "south", "north")):
                top.append(element((8 - half, 10, at), (8 + half, 16, at), {one: front, other: back}, tilt, shine))
            for at, one, other in ((8 - reach, "west", "east"), (8 + reach, "east", "west")):
                top.append(element((at, 10, 8 - half), (at, 16, 8 + half), {one: front, other: back}, tilt, shine))
        shapes = {
            "middle": tube("#shaft", 0, 16, shine=shine),
            "foot": cone + tube("#foot", 5, 16, base="#foot", shine=shine),
            "top": tube("#shaft", 0, 9, shine=shine) + top,
            "single": cone + tube("#foot", 5, 9, base="#foot", shine=shine) + top,
        }
        for name, elements in shapes.items():
            used = {face["texture"][1:] for e in elements for face in e["faces"].values()}
            write_model(f"organ_pipe_{name}{end}", {k: v for k, v in textures.items() if k == "particle" or k in used}, elements)


# ---- Candles and cloth

def candelabra():
    m = Model("candelabra", 32, "tilldeath:block/candelabra", rgb("241f2b"))
    dark = ramp("1f1a26", "262030", "2e2739", "383046")

    def iron(p):
        color = dark(0.2 + 0.7 * p.dice.random())
        return shade(color, 40 if p.v == 0 or p.u == 0 and p.high > 2 else 12 if p.side == "up" else 0)

    def wax(p):
        color = rgb("e8dcc6")
        if p.side == "up":
            return rgb("f7d79a")
        if p.v == 0:
            return rgb("ffe9b8")
        # Some of it has run down.
        return shade(color, (4 if p.u == 0 else -22) - p.v * 5 + (12 if (p.u + p.v) % 3 == 0 else 0))

    def flame(p):
        rows = (".o.", "oyo", "ywy", "oyo")
        return {".": NONE, "o": rgb("f08a3c"), "y": rgb("ffc65c"), "w": rgb("fff3c4")}[rows[p.v][p.u]]

    def candle(x, z, low, high):
        m.box((x - 1.5, low - 1, z - 1.5), (x + 1.5, low, z + 1.5), iron)
        m.box((x - 1, low, z - 1), (x + 1, high, z + 1), wax, "north south west east up")
        for turn in (-45, 45):
            m.box((x - 1.5, high, z), (x + 1.5, high + 4, z), flame, "north south", tilt=("y", turn, (x, high, z)), shine=15, shaded=False)

    m.box((4, 0, 4), (12, 1, 12), iron)
    m.box((6, 1, 6), (10, 2, 10), iron, "north south west east up")
    m.box((7, 2, 7), (9, 11, 9), iron, "north south west east")
    m.box((6, 5, 6), (10, 7, 10), iron)
    m.box((2, 5.5, 7.5), (14, 6.5, 8.5), iron)
    m.box((7.5, 5.5, 2), (8.5, 6.5, 14), iron)
    for x, z in ((2.5, 8), (13.5, 8), (8, 2.5), (8, 13.5)):
        m.box((x - 0.5, 6, z - 0.5), (x + 0.5, 9, z + 0.5), iron, "north south west east")
        candle(x, z, 10, 13)
    candle(8, 8, 12, 15)
    m.write(display=shown(0, -0.9, 0.72), occluded=False)


EMBROIDERY = """
................
................
.......gg.......
......g..g......
.....g.rr.g.....
....g.rppr.g....
...g.rpccpr.g...
..g.rpcrrcpr.g..
..g.rpcrrcpr.g..
...g.rpccpr.g...
....g.rppr.g....
.....g.rr.g.....
......g..g......
.......gg.......
................
................
"""


def altar():
    m = Model("mourning_altar", 64, "tilldeath:block/mourning_bricks", rgb("2a2433"))
    thread = {"g": GOLD["m"], "r": rgb("a81f42"), "p": rgb("d8506f"), "c": rgb("7c1530")}
    rows = EMBROIDERY.strip("\n").split("\n")

    def weave(p, by=0):
        color = rgb("241c2c") if (p.u + p.v) % 2 else rgb("2a2133")
        return shade(color, by + 10 * p.noise(p.u % 16, p.v % 16, 4))

    def spread(p):
        if p.side == "up":
            sign = rows[p.v][p.u]
            return weave(p, 5) if sign == "." else thread[sign]
        if p.side == "down":
            return shade(MORTAR, 0)
        return weave(p, 26 if p.v == 0 else 6)

    def hang(p):
        """Goes on from one altar to the next. Ends in lace."""
        fold = (0, 6, 10, 4, -4, -8, -4, 2, 8, 10, 4, -2, -8, -6, 0, 2)[p.u]
        across = p.u % 8
        middle = abs(across - 3.5)
        end = p.high - 1 - p.v
        if end >= 5:
            return weave(p, fold)
        lace, hot = rgb("b3264a"), rgb("e0607e")
        if end == 4:
            return hot if p.u % 2 else lace
        if end == 3:
            return lace if across in (0, 7, 2, 5) or middle < 1 else shade(rgb("7c1530"), fold)
        if end == 2:
            return hot if middle < 1 else lace if middle in (2.5, 1.5) else NONE if middle < 3.5 else lace
        if end == 1:
            return lace if middle in (0.5, 1.5) else NONE
        return hot if middle < 1 else NONE

    def body(p):
        if p.side in ("up", "down"):
            return shade(MORTAR, 4)
        color = STONE(0.2 + 0.5 * p.noise(p.u % 16, p.v % 16, 4) + 0.3 * p.dice.random())
        if p.high - p.v <= 2:
            return blend(color, EDGE, 0.7 if p.high - p.v == 2 else 0.1)
        if p.u in (0, p.wide - 1):
            return blend(color, EDGE, 0.4 if p.u == 0 else 0)
        return blend(color, MORTAR, 0.35)

    m.box((1, 2, 1), (15, 12, 15), body, "north south west east")
    m.box((0.5, 0, 0.5), (15.5, 2, 15.5), body)
    m.box((0, 12, 0), (16, 15, 16), spread)
    for side, a, b in (("north", (0, 3, 0.4), (16, 12, 0.4)), ("south", (0, 3, 15.6), (16, 12, 15.6)), ("west", (0.4, 3, 0), (0.4, 12, 16)), ("east", (15.6, 3, 0), (15.6, 12, 16))):
        other = {"north": "south", "south": "north", "west": "east", "east": "west"}[side]
        m.box(a, b, hang, f"{side} {other}")
    m.write()


# ---- Items

def draw(name, picture, colors, folder="item"):
    rows = picture.strip("\n").split("\n")
    size = len(rows)
    if any(len(row) != size for row in rows) or size not in (16, 32):
        raise SystemExit(f"{name}: {size} rows, of {sorted({len(row) for row in rows})}")
    image = Image.new("RGBA", (size, size))
    for y, row in enumerate(rows):
        for x, sign in enumerate(row):
            if sign != ".":
                image.putpixel((x, y), colors[sign])
    save(image, f"{folder}/{name}")
    return image


def outline(image, color):
    """A dark line around whatever is there."""
    wide, high = image.size
    solid = lambda x, y: 0 <= x < wide and 0 <= y < high and image.getpixel((x, y))[3] > 0
    todo = [(x, y) for y in range(high) for x in range(wide) if not solid(x, y) and any(solid(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for at in todo:
        image.putpixel(at, color)


def scythe():
    """Drawn as what it is: a long, slightly bent stick, and a blade between two arcs."""
    size = 32
    image = Image.new("RGBA", (size, size))
    ink = rgb("120d18")
    # The blade reaches from the upper right to the left, and hangs down at its end.
    outer, inner = (18.5, 20.5, 17.6), (21.8, 27.0, 20.2)
    for y in range(size):
        for x in range(size):
            back = outer[2] - math.hypot(x + 0.5 - outer[0], y + 0.5 - outer[1])
            edge = math.hypot(x + 0.5 - inner[0], y + 0.5 - inner[1]) - inner[2]
            if back < 0 or edge < 0 or x > 26 or y > 22:
                continue
            if edge < 0.95:
                color = rgb("f7f2ff")
            elif edge < 1.9:
                color = rgb("c9bfdc")
            elif back < 0.95:
                color = rgb("332a44")
            else:
                color = rgb("8a7fa3") if back > 1.9 else rgb("5a4f72")
            image.putpixel((x, y), color)
    for i in range(0, 58):
        t = i / 57
        x, y = 4 + 21.5 * t, 28.5 - 22.5 * t
        bend = 1.2 * math.sin(t * math.tau)
        x, y = x + bend * 0.7, y + bend * 0.7
        for dx, dy, color in ((0, 0, rgb("5a3644")), (1, 0, rgb("3a222b")), (0, -1, rgb("7a4d5b"))):
            px, py = int(x) + dx, int(y) + dy
            if 0 <= px < size and 0 <= py < size:
                image.putpixel((px, py), color)
    # Where the blade is fixed: a rose, and a binding
    bloom = (".pp..", "pccp.", "crrcc", ".crbb", "..bb.")
    tones = {"p": "f893a6", "c": "d42a56", "r": "7c1530", "b": "9c1a3c"}
    for v, row in enumerate(bloom):
        for u, sign in enumerate(row):
            if sign != ".":
                image.putpixel((23 + u, 4 + v), rgb(tones[sign]))
    for t in (0.0, 0.03, 0.3, 0.34, 0.6, 0.64):
        x, y = 4 + 21.5 * t, 28.5 - 22.5 * t
        bend = 1.2 * math.sin(t * math.tau)
        x, y = int(x + bend * 0.7), int(y + bend * 0.7)
        image.putpixel((x, y), GOLD["l"])
        image.putpixel((x + 1, y), GOLD["m"])
        image.putpixel((x, y - 1), GOLD["m"])
    outline(image, ink)
    save(image, "item/widows_scythe")


def parasol():
    """Open, over one's shoulder. Turned by an eighth of a circle, which is how the game holds things."""
    image = Image.new("RGBA", (16, 16))
    root = math.sqrt(0.5)
    cloth, lit, dark, lace = rgb("2d2438"), rgb("4d4060"), rgb("1a141f"), rgb("8d7ba6")
    for y in range(16):
        for x in range(16):
            # Along the stick, and to the side of it
            along = ((x + 0.5) + (15.5 - y)) * root
            aside = ((x + 0.5) - (15.5 - y)) * root
            top = 18.9 - (aside / 6.9) ** 2 * 5.6
            hem = 12.4 + 0.9 * abs(math.sin(aside / 6.9 * math.pi * 2.5))
            if abs(aside) <= 6.9 and hem <= along <= top:
                rib = abs((aside / 6.9 * 2.5) % 1 - 0.5)
                color = lit if aside < 0 else cloth
                if along < hem + 1.1:
                    color = lace if rib < 0.36 else rgb("b9a8d2")
                elif rib > 0.42:
                    color = dark
                elif along > top - 1:
                    color = rgb("6a5a82") if aside < 1 else lit
                image.putpixel((x, y), color)
    for i in range(1, 10):
        image.putpixel((i, 15 - i), rgb("a07a58") if i % 3 else rgb("6e513c"))
    for x, y, color in ((1, 14, GOLD["l"]), (0, 14, GOLD["m"]), (0, 13, GOLD["d"]), (2, 13, GOLD["d"]), (13, 2, GOLD["l"]), (14, 1, GOLD["m"]), (4, 11, rgb("d42a56")), (3, 11, rgb("9c1a3c")), (4, 12, rgb("9c1a3c")), (5, 12, rgb("d42a56"))):
        image.putpixel((x, y), color)
    save(image, "item/lace_parasol")


WIDOWS_RING = """
................
......kkkk......
.....kaRRbk.....
....kaRwRRbk....
....kRwRRrbk....
....kRRRrrbk....
.....kbrrbk.....
....sskbbkss....
...sS.kkkk.Sd...
..sS........Sd..
..sS........Sd..
..sS........Sd..
..dS........Sd..
...dS......Sd...
....ddSSSSdd....
......dddd......
"""

WEDDING_BAND = """
................
................
................
.......vv.......
.....gvVPvg.....
...ggdvPppvdgg..
..gml..vpv..mdg.
..gl........mdg.
..gl........mdg.
..gml......mldg.
..gmmlllllllmdg.
...gmmwwmmmmdg..
....gdmmmmddg...
......gggggg....
................
................
"""

INVITATION = """
................
................
.kkkkkkkkkkkkkk.
.kePPPPPPPPPPek.
.kPepppppppPePk.
.kPpeppppppepPk.
.kPppepRRpeppPk.
.kPpppRwrRpppPk.
.kPppPRrrbpppPk.
.kPpPppRbppPppk.
.kPPpppppppppPk.
.kPpppppppppppk.
.kkkkkkkkkkkkkk.
................
................
................
"""

DISC = """
................
................
................
.....kkkkkk.....
...kkbgbbbbkk...
..kbgbbbbbbbbk..
..kgbbllllbbbk..
.kbbblLkkllbbbk.
.kbbbllllllbbbk.
..kbbbllllbbgk..
..kbbbbbbbbgbk..
...kkbbbbgbkk...
.....kkkkkk.....
................
................
................
"""

DISCS = {"requiem": 0xC2476B, "dirge": 0x6B7FC2, "toccata": 0xE0A24A, "nocturne": 0x8E5BD0, "vesper": 0xD9A9E8, "wedding": 0xF4E4C8}

WIDOW_EGG = """
................
......hnhh......
.....hhhhhh.....
....thtththt....
....thhhhhht....
...hfffhhfffh...
...hfkffffkfh...
..hhfrffffrfhh..
..hhfffffffffh..
..hdffffffffdh..
..hhdffRRffdhh..
..hhhdfffffhhh..
...hhvvrrvvhh...
...hhhvvvvhhh...
....hhhhhhhh....
......hhhh......
"""

ORGANIST_EGG = """
................
......rppp......
.....rRrppp.....
....pprpppPp....
....ppppPPpp....
...ppPPPppppp...
...pfPfffPfPp...
..ppfkffffkfpp..
..ppfvffffvfpp..
..pPffffffffPp..
..ppfffmmfffpp..
..ppPffffffPpp..
...ppkkcckkpp...
...pwkwwkwkwp...
....wkwwkwkw....
......wwww......
"""


def discs():
    for name, label in DISCS.items():
        color = ((label >> 16) & 255, (label >> 8) & 255, label & 255, 255)
        sheen = blend(rgb("6a6079"), color, 0.35)
        draw(f"music_disc_{name}", DISC, {
            "k": rgb("16111c"), "b": rgb("2c2536"), "g": sheen, "l": shade(color, -14), "L": shade(color, 34),
        })


def items():
    scythe()
    parasol()
    draw("widows_ring", WIDOWS_RING, {
        "k": rgb("1b1422"), "a": rgb("ff9db2"), "R": rgb("d42a56"), "r": rgb("9c1a3c"), "b": rgb("5f0f28"), "w": rgb("ffe3ea"),
        "s": rgb("5d566e"), "S": rgb("c9c3da"), "d": rgb("3c3549"),
    })
    draw("wedding_band", WEDDING_BAND, {
        "g": rgb("6b4315"), "m": rgb("d49a36"), "l": rgb("f3c861"), "w": rgb("fff2c0"), "d": rgb("a06a22"),
        "v": rgb("4d2585"), "V": rgb("f1dcff"), "P": rgb("b583f0"), "p": rgb("8347d1"),
    })
    draw("funeral_invitation", INVITATION, {
        "k": rgb("1c1624"), "e": rgb("8d8296"), "P": rgb("f3ebdc"), "p": rgb("ddd1c0"), "s": rgb("b3a595"),
        "R": rgb("c2264f"), "r": rgb("93183a"), "w": rgb("f0718f"), "b": rgb("6a0f2a"),
    })
    discs()
    draw("widow_spawn_egg", WIDOW_EGG, {
        "h": rgb("231c2d"), "n": rgb("4a3f5c"), "t": rgb("b5aac8"), "f": rgb("e9dbe0"), "d": rgb("bfa9b6"), "k": rgb("2a0f1c"),
        "r": rgb("d42a56"), "R": rgb("a81f42"), "v": rgb("5b4d6e"),
    })
    draw("organist_spawn_egg", ORGANIST_EGG, {
        "p": rgb("6d2f5c"), "P": rgb("97497f"), "r": rgb("c2264f"), "R": rgb("f0718f"), "f": rgb("f2e0dc"), "k": rgb("241a2e"),
        "v": rgb("8e5bd0"), "m": rgb("b3385a"), "c": rgb("d9a9e8"), "w": rgb("ece4d4"),
    })


# ---- The greenhouse

IRON = ramp("1b1d24", "22252e", "2a2e39", "343945", "3f4653")
IRON_EDGE = rgb("6b7683")
IRON_DEEP = rgb("111319")


def hammered(x, y, noise, dice, by=0):
    return shade(IRON(0.14 + 0.36 * noise(x, y, 4) + 0.2 * noise(x, y, 8) + 0.14 * dice.random()), by)


def greenhouse():
    def plate(x, y, noise, dice):
        """A seam goes through the middle, so that half of it looks as whole as all of it."""
        color = hammered(x, y, noise, dice, 4)
        if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
            return shade(IRON_EDGE, 14)
        if (x, y) in ((3, 3), (14, 3), (3, 14), (14, 14)):
            return IRON_DEEP
        if y in (0, 8):
            return blend(color, IRON_EDGE, 0.3 if y else 0.5)
        if y in (7, 15):
            return blend(color, IRON_DEEP, 0.6 if y == 7 else 1)
        if x in (0, 15):
            return blend(color, IRON_DEEP, 0.9) if x else blend(color, IRON_EDGE, 0.34)
        return color

    block("wrought_iron", plate)

    bar, lit, pale, faint = rgb("23272f"), rgb("414955"), rgb("a9dccf"), rgb("7fbfb1")

    def pane(x, y, noise, dice, shines=True):
        if x in (0, 15) or y in (0, 15):
            return lit if y == 0 or x == 0 and y < 15 else bar
        side = min(x, 15 - x)
        # Two bars that come up from the sides, lean in and meet in a point
        arch = {1: (8, 9), 2: (6, 7), 3: (5,), 4: (4,), 5: (4,), 6: (3,), 7: (1, 2)}[side]
        if y in arch:
            return lit if x < 8 else bar
        if shines and (x + y == 17 and 4 <= x <= 7 or x + y == 20 and 8 <= x <= 9):
            return pale if x + y == 17 else faint
        return NONE

    block("greenhouse_glass", pane)
    # Most of them. A whole wall of light would be too much.
    block("greenhouse_glass_plain", lambda x, y, noise, dice: pane(x, y, noise, dice, False))


# ---- What the Florist grows

# Black iron, bottle green, bone, and the blue green of soul fire
SOUL = {"d": rgb("1f6f6a"), "m": rgb("4fb8a8"), "l": rgb("9fd8c4"), "w": rgb("e6fff5")}
LEAF = {"k": rgb("15231f"), "d": rgb("21392f"), "m": rgb("33584a"), "l": rgb("4f8068")}
BONE = {"d": rgb("8d8878"), "m": rgb("c3bca4"), "l": rgb("e5dec8"), "w": rgb("f8f4e6")}
# Petals of a wither rose. Black all through, but for the light on them.
PETAL = {"k": rgb("0d0a11"), "d": rgb("1b1622"), "m": rgb("2c2438"), "l": rgb("463b57"), "w": rgb("6e6087")}

GHOST_ORCHID = """
.......p........
.......W........
...pp..W..pp....
....WWpWpWW.....
.....pWCWp......
......WWW....p..
.....pWWWp..pWp.
.....W.w.W..wCw.
....Wp.g.pW..w..
...p...g...p.g..
...p...G...pg..p
...p...g...g.pp.
....p..G..gp....
.......G.g......
.....g.GG..g....
......gGggg.....
"""

BAT_FLOWER = """
..n.........n...
.nln.......nln..
.nbln.....nlbn..
.nbbln.n.nlbbn..
..nbblnlnlbbn...
..w.nbpPpbn.w...
.w.w.pykyp.w.w..
.w..w.pPp.w..w..
w...w.w.w.w...w.
w..w..wgw..w..w.
w..w...g...w..w.
.w..w..G..w..w..
....g..g..gg....
...gGg.G.gGGg...
....gGGgGGgg....
......gggg......
"""

BLEEDING_HEART = """
.....gGGGg......
...gGg...GGg....
..gG..g....gGg..
..G.hR.Rr...g.g.
.gG.RhRRr..R.rR.
.G..RRRRr..hRrr.
.G...RRr...RRr..
.gG...r.....r...
..G..wWw....w...
..gG..w.....w...
...G.....ll.....
.ll.G..lGGg.....
lGGl.GgGGg......
.gGGlGGg...lGl..
...gGGGgGlGGg...
......gGGgg.....
"""

SPIDER_LILY = """
..y...y..y...y..
...r..r..r..r...
.y..r..rr..r..y.
..r.rR.Rr.Rr.r..
...rRhrRRrhRr...
.R.rrRhrrhRrr.R.
.R..RrRhhRrR..R.
.rRRRRrRRrRRRRr.
..rr.r.gg.r.rr..
.r..r..Gg..r..r.
.r.r...Gg...r.r.
..r....Gg....r..
.......gG.......
.......gG.......
.......gG.......
.......gG.......
"""

CREEPING_SPROUT = """
................
................
................
................
................
................
................
................
................
................
.......gGg......
......gG.wm.....
..m...Gk..g..m..
.wG..mGg....gw..
..gG..gGm..kG...
.kggGggGkggGgk..
"""

CREEPING_BLOOM = """
......lww.......
....lwmmmlw.....
...lmmdllmdw....
...wmdlkkdmm....
...mmdlkcldm....
...dlmddllmd....
....ddlmmmd.....
.....gdddg......
..gg...G....gg..
.g..g.tGt..g..g.
.g.g..tg..g.g.g.
.g...t.Gt.g...g.
..gt..gG..tg.g..
t.gg.tgGt.gg..t.
..tgg.Ggggg.t...
....ggGGgg......
"""

CREEPING_WILTED = """
................
................
................
................
......GGg.......
.....G..gG......
....g....G......
...lwm...g......
..lmdml..G......
..mdkdm..g...gg.
..ldmkd..Gt.g..g
...mdd..tg..g...
.d...m..G..g.t..
.g.....tGt.g....
.tg..t.gG.gg....
d..gggGGggg..m..
"""

GREEN = {"g": LEAF["d"], "G": LEAF["m"], "l": LEAF["l"]}
THORNS = {"g": LEAF["d"], "G": LEAF["m"], "k": rgb("15121a"), "t": rgb("8d8499")}
FLOWERS = {
    "ghost_orchid": (GHOST_ORCHID, GREEN | {"p": SOUL["l"], "w": rgb("c9f0e2"), "W": rgb("f2fffa"), "C": SOUL["m"]}),
    "bat_flower": (BAT_FLOWER, GREEN | {
        "n": rgb("4b3a5e"), "l": rgb("6c5785"), "b": rgb("221a2b"), "w": rgb("857397"), "p": rgb("33233f"), "P": rgb("9a7fb0"), "y": rgb("c9a7d6"), "k": rgb("120c17"),
    }),
    "bleeding_heart": (BLEEDING_HEART, GREEN | {"h": rgb("ffc2d1"), "R": rgb("e5527c"), "r": rgb("b02a57"), "w": rgb("d9c9cf"), "W": rgb("fff4f4")}),
    "spider_lily": (SPIDER_LILY, GREEN | {"y": rgb("f4cf8e"), "r": rgb("a5162c"), "R": rgb("d8283c"), "h": rgb("ff7566")}),
    "creeping_rose_sprout": (CREEPING_SPROUT, THORNS | SOUL | {"g": LEAF["d"]}),
    "creeping_rose_bloom": (CREEPING_BLOOM, THORNS | PETAL | {"c": PETAL["k"]}),
    "creeping_rose_tame": (CREEPING_BLOOM, THORNS | PETAL | {"k": SOUL["l"], "c": SOUL["w"]}),
    "creeping_rose_wilted": (CREEPING_WILTED, {
        "g": rgb("3d342a"), "G": rgb("5b4e3e"), "k": rgb("2a231e"), "t": rgb("4a4034"), "d": rgb("3a322e"), "m": rgb("554a42"), "l": rgb("75675a"), "w": rgb("94836f"),
    }),
}


def flowers():
    for name, (picture, colors) in FLOWERS.items():
        draw(name, picture, colors, "block")


def pictured(picture, colors, left=0, top=0):
    """A painter that copies a drawing, or as much of it as there is room for."""
    rows = picture.strip("\n").split("\n")

    def drawing(p):
        sign = rows[p.v + top][p.u + left]
        return NONE if sign == "." else colors[sign]

    return drawing


def wrought(p):
    """Black iron. Its edges are worn, and catch the light."""
    color = IRON(0.2 + 0.5 * p.dice.random())
    if p.v == 0 or p.u == 0 and p.high > 2:
        return blend(color, IRON_EDGE, 0.55 if p.v == 0 else 0.3)
    if p.v == p.high - 1 and p.high > 2:
        return blend(color, IRON_DEEP, 0.6)
    return shade(color, 6 if p.side == "up" else 0)


GLAZING = """
############
#....##....#
#..##ss##..#
#.#ssmmss#.#
#.#smmsdd#.#
#.#mmsddd#.#
############
"""


def casing(p):
    """Iron around a window like those of the house"""
    if p.side in ("up", "down"):
        return wrought(p)
    sign = GLAZING.strip("\n").split("\n")[p.v][p.u]
    if sign in "#.":
        return blend(IRON(0.9), IRON_EDGE, 0.5) if sign == "#" else shade(IRON(0.1 + 0.3 * p.dice.random()), -4)
    return {"s": rgb("24494b"), "m": rgb("3a7571"), "d": rgb("1a3337")}[sign]


def soil(p):
    color = blend(rgb("2b211d"), rgb("4a3a31"), 0.9 * p.noise(p.x * 2 % 16, p.z * 2 % 16, 8))
    return shade(color, 16 if p.dice.random() > 0.86 else 0)


LEAVES = """
.dmd..dd
dmlmd.dm
mlmdk.ml
.dd.kmlm
dd..dmmd
mmd.k.dd
lmmd..k.
mmd.dmld
""".strip("\n").split("\n")


def leaves(p):
    sign = LEAVES[(p.v + (p.u // 8) * 3) % 8][(p.u + (p.v // 8) * 3) % 8]
    return NONE if sign == "." else shade(LEAF[sign], 8 - 2 * p.v if p.side != "up" else 8)


def thicket(p):
    """What is behind the leaves: more leaves, out of the light."""
    return shade(blend(LEAF["k"], LEAF["d"], p.dice.random()), -6)


def petals(p):
    """From outside. Each of them has a light rim, and lies over the next one."""
    if p.v == 0:
        return PETAL["w" if p.u == 1 else "l" if p.u < p.wide - 1 else "m"]
    if p.v == p.high - 1:
        return PETAL["k" if p.u % 3 == 0 else "d"]
    return PETAL["m" if p.u % 3 == 0 else "d"]


def opened(p):
    """From above"""
    if p.side != "up":
        return petals(p)
    if p.rim == 0:
        return PETAL["w" if p.u + p.v in (1, 2) else "l" if p.u + p.v < p.wide + p.high - 4 else "m"]
    return PETAL["d"]


def heart(p):
    return SOUL["w"] if p.side == "up" else SOUL["l"]


def inner(p):
    """It glows a little way up the innermost petals."""
    return SOUL["d"] if p.side == "up" and 1 in (p.u, p.v) else opened(p)


def calyx(p):
    return LEAF["l" if p.u == 0 else "m"]


def rose(m, x, y, z, tilt=None, size=1):
    """A wither rose in the round, five wide and four high, standing on a point."""
    at = lambda p: tuple(round(c + d * size, 3) for c, d in zip((x, y, z), p))
    box = lambda a, b, paint, **more: m.box(at(a), at(b), paint, tilt=tilt and (*tilt, (x, y, z)), **more)
    box((-1, 0, -1), (1, 1, 1), calyx, sides="north south west east down")
    box((-2.5, 1, -1.5), (2.5, 3, 1.5), opened)
    box((-1.5, 0.8, -2.5), (1.5, 2.7, 2.5), opened)
    box((-1.4, 2.5, -1.4), (1.4, 4, 1.4), inner, sides="north south west east up")
    box((-0.5, 4, -0.5), (0.5, 4.5, 0.5), heart, sides="north south west east up", shine=12, shaded=False)


ROSETTE = """
.rRr.
rWWWr
RWgWR
rWWWr
.rRr.
"""

RIBBONS = """
R.R
r.R
r.r
"""


def stood(high, *gui):
    """The same for what is nearly two blocks high"""
    sunk = 8 - high / 2
    near = [0, round(sunk * 0.3, 2), 0]
    return shown(*gui) | {
        "fixed": view([0, 0, 0], [0, round(sunk * 0.45, 2), 0], 0.45), "thirdperson_righthand": view([75, 45, 0], [0, 2.5, 0], 0.3),
        "firstperson_righthand": view([0, 45, 0], near, 0.3), "firstperson_lefthand": view([0, 225, 0], near, 0.3),
    }


def planter(m):
    for x in (1.5, 12.5):
        for z in (1.5, 12.5):
            m.box((x, 0, z), (x + 2, 8, z + 2), wrought, "north south west east down")
    m.box((2, 1, 2), (14, 8, 14), casing, "north south west east down")
    for z in (1, 13):
        m.box((1, 8, z), (15, 10, z + 2), wrought)
    for x in (1, 13):
        m.box((x, 8, 3), (x + 2, 10, 13), wrought, "west east up down")
    m.box((3, 8, 3), (13, 9, 13), soil, "up")

    def plate(p):
        if p.side == "north" and p.v == 1:
            return GOLD["ldmddm"[p.u]]
        return GOLD["l" if p.v == 0 else "m" if p.side == "north" else "d"]

    m.box((6.5, 3, 1.5), (12.5, 6, 2), plate, "north west east up down")
    ribbon = {"R": rgb("c2264f"), "r": rgb("8c1a3a"), "W": BONE["w"], "g": GOLD["m"]}
    m.box((3, 1.5, 1.2), (6, 4.5, 1.2), pictured(RIBBONS, ribbon), "north south")
    m.box((2, 4, 0.8), (7, 9, 1), pictured(ROSETTE, ribbon), "north south")


def prize_roses():
    m = Model("prize_rose", 64, "tilldeath:block/wrought_iron", rgb("20232a"))
    planter(m)
    for x, z in ((5, 5.5), (10, 5), (5.5, 10), (10, 10.3), (7.5, 7.5)):
        m.box((x, 9, z), (x + 1, 14, z + 1), calyx, "north south west east")
    m.box((4.5, 12.5, 4.5), (11.5, 19, 11.5), thicket, "north south west east up down")
    m.box((3.5, 12, 3.5), (12.5, 20, 12.5), leaves)
    for turn in (-45, 45):
        m.box((0, 11, 8), (16, 21, 8), leaves, "north south", tilt=("y", turn, (8, 8, 8)))
    m.box((6, 20, 6), (10, 23, 10), leaves)
    m.box((7.5, 20, 7.5), (8.5, 24, 8.5), calyx, "north south west east")
    rose(m, 8, 23.5, 8)
    for x, y, z, axis, way in (
            (7.5, 14.5, 2.5, "x", -1), (13.5, 15.5, 7.5, "z", -1), (8.5, 14, 13.5, "x", 1), (2.5, 15, 8.5, "z", 1),
            (12, 19.5, 4, "z", -1), (12, 18.5, 12, "x", 1), (4, 19.5, 12, "z", 1), (4, 18.5, 4, "x", -1)):
        rose(m, x, y, z, (axis, 22.5 * way))
    m.write(display=stood(28, 0, -1.6, 0.5), occluded=False)

    def stump(p):
        if p.side == "up":
            return rgb("b9c9a0")
        return LEAF["l" if p.v == 0 else "m" if p.u == 0 else "d"]

    m = Model("prize_rose_cut", 64, "tilldeath:block/wrought_iron", rgb("20232a"))
    planter(m)
    for x, z, high, axis, lean in ((5, 5.5, 3.5, "z", 22.5), (10, 5, 4.5, "x", -22.5), (5.5, 10, 4, "x", 22.5), (10, 10.5, 3, "z", -22.5), (7.5, 7.5, 5, "z", 0), (4.5, 8, 2, "z", 0), (8.5, 11.5, 2.5, "z", 0)):
        m.box((x, 8.5, z), (x + 1, 9 + high, z + 1), stump, "north south west east up", tilt=lean and (axis, lean, (x + 0.5, 9, z + 0.5)) or None)
    # One of them was left behind.
    m.box((6, 9.05, 4), (7.5, 9.3, 5.5), petals, "north south west east up")
    m.box((9.5, 9.05, 8), (10.5, 9.3, 9), petals, "north south west east up")
    m.write(display=shown(0, 1.35, 0.68), occluded=False)


# ---- The Florist's furniture

CLAY = ramp("694236", "784c3f", "88594a", "976757")
STEEL = {"d": rgb("4d565f"), "m": rgb("7f8a93"), "l": rgb("b9c4c8")}


def clay(p):
    if p.side == "up" and p.rim > 0:
        return soil(p)
    return shade(CLAY(0.3 + 0.35 * p.dice.random()), 18 if p.v == 0 else -14 if p.v == p.high - 1 and p.high > 1 else 0)


def boards(p):
    """Wood in planks of four, lying or standing."""
    across = (p.v if p.wide >= p.high else p.u) % 4
    return grain(p, -24 if across == 3 else 8 if across == 0 else 0)


def zinc(p):
    if p.side == "up" and p.rim > 0:
        return rgb("16201f")
    color = blend(STEEL["d"], STEEL["m"], 0.2 + 0.5 * (p.u == 1) + 0.15 * p.dice.random())
    return shade(color, 22 if p.v == 0 else -16 if p.v == p.high - 1 else -4)


def pot(m, x, y, z, half=1.5, high=3):
    m.box((x - half, y, z - half), (x + half, y + high - 1, z + half), clay, "north south west east down")
    m.box((x - half - 0.5, y + high - 1, z - half - 0.5), (x + half + 0.5, y + high, z + half + 0.5), clay)


def crossed(m, x, y, z, wide, high, paint):
    """Two pictures through each other, as the game shows its flowers."""
    for turn in (-45, 45):
        m.box((x - wide / 2, y, z), (x + wide / 2, y + high, z), paint, "north south", tilt=("y", turn, (x, y, z)), shaded=False)


SEEDS = """
WWW
WrW
rRr
WgW
WWW
"""

LETTER = """
wwwww
WwwwW
wWtWw
wwwww
"""


def potting_table():
    m = Model("potting_table", 64, "tilldeath:block/wrought_iron", rgb("20232a"))
    for x in (1, 13):
        for z in (1, 13):
            m.box((x, 0, z), (x + 2, 13, z + 2), wrought, "north south west east down")
    m.box((1.5, 3, 1.5), (14.5, 4, 14.5), boards)
    m.box((0, 13, 0), (16, 15, 16), boards)
    for z in (1.5, 13.5):
        m.box((3, 11, z), (13, 13, z + 1), wrought, "north south down")
    for x in (1.5, 13.5):
        m.box((x, 11, 3), (x + 1, 13, 13), wrought, "west east down")
    # Below: what is not needed today
    pot(m, 5, 4, 6, 2, 4)
    pot(m, 5, 7, 6, 2, 4)
    pot(m, 10.5, 4, 9, 2, 4)
    # A shelf at the back, on two posts
    for x in (0.5, 14.5):
        m.box((x, 15, 14.5), (x + 1, 23, 15.5), wrought, "north south west east up")
    m.box((0.2, 21, 12.5), (15.8, 22, 15.8), boards)
    pot(m, 4, 22, 14, 1, 3)
    pot(m, 7.5, 22, 14, 1, 3)
    m.box((11, 22, 13), (13, 24, 15), pictured("slsl\nmdmd", SOUL | {"s": SOUL["l"]}), "north south west east")
    m.box((11, 24, 13), (13, 24.5, 15), wrought, "north south west east up")
    m.box((11.5, 24.5, 13.5), (12.5, 25.5, 14.5), carved, "north south west east up")
    # On the table: a seedling, tools, seeds, and the mail
    pot(m, 12.5, 15, 10.5, 1.5, 4)
    crossed(m, 12.5, 18.5, 10.5, 8, 4, pictured(CREEPING_SPROUT, FLOWERS["creeping_rose_sprout"][1], 4, 10))

    def blades(p):
        if p.side != "up":
            return STEEL["d"]
        return STEEL["l" if p.u == 0 else "m"] if p.v < 4 else GOLD["l"] if p.v == 4 else SOUL["d"] if p.v > 6 else rgb("1a1c22")

    for lean in (-22.5, 22.5):
        m.box((11, 15, 1), (12, 15.4 + (lean > 0) * 0.1, 9), blades, "north south west east up", tilt=("y", lean, (11.5, 15, 5.5)))

    def steel(p):
        return STEEL["l" if p.u == 0 else "m"] if p.side == "up" else STEEL["d"]

    def handle(p):
        return SOUL["d"] if p.v == p.high - 1 and p.side == "up" else shade(SOUL["m"], -10 * p.v if p.side == "up" else -40)

    turn = ("y", -22.5, (5, 15, 5))
    m.box((4, 15, 1.8), (6, 15.5, 4.5), steel, "north south west east up", tilt=turn)
    m.box((4.5, 15, 1), (5.5, 15.5, 1.8), steel, "north west east up", tilt=turn)
    m.box((4.5, 15, 4.5), (5.5, 16, 8), handle, "north south west east up", tilt=turn)
    m.box((8, 15, 13), (11, 20, 13.5), pictured(SEEDS, {"W": BONE["l"], "r": rgb("a5162c"), "R": rgb("ff7566"), "g": LEAF["m"]}), "north south", tilt=("x", 22.5, (8, 15, 13)))
    m.box((1, 15, 8.5), (7, 16, 13.5), wrought)
    paper = pictured(LETTER, {"W": BONE["d"], "w": BONE["l"], "t": SOUL["d"]})

    def letters(p):
        return paper(p) if p.side == "up" else shade(BONE["m"], -20 if p.v % 2 else 0)

    m.box((1.5, 16, 9), (6.5, 16.5, 13), letters, "north south west east up")
    m.box((1.5, 16.5, 9), (6.5, 17, 13), letters, "north south west east up", tilt=("y", 22.5, (4, 16, 11)))
    m.write(display=stood(25, 0, -1.85, 0.49), occluded=False)


# Seven wide, for a bucket
BUNCHES = {"spider_lily": """
y.r.r.y
.r.R.r.
rRrhrRr
.rRrRr.
r.rgr.r
r.gGg.r
...G...
""", "bat_flower": """
n.....n
ln...nl
nbn.nbn
.nbPbn.
w.pyp.w
w.wGw.w
..gGg..
""", "ghost_orchid": """
..p....
.pWp...
pWCWpp.
.wWw.pW
p.gp.WC
..gG.p.
...Gg..
""", "bleeding_heart": """
..gGGg.
hR.R..G
RRRr.hR
.Rr..Rr
g.w...w
.gG.Gg.
..gGg..
""", "creeping_rose_bloom": """
.......
.......
..g.l..
.gGgG..
lGgGgG.
.gGGgl.
..gGg..
"""}

SIGN = """
WWWkkkWWW
WWgkskgWW
WGGkkkGGW
WWWWgWWWW
"""


def flower_stall():
    m = Model("flower_stall", 64, "tilldeath:block/wrought_iron", rgb("20232a"))
    # A step with buckets, and the counter behind it
    m.box((0.5, 0, 0.5), (15.5, 5, 5), boards, "north west east down")
    m.box((0, 5, 0), (16, 6, 5), wrought)
    m.box((3.5, 1, 0.2), (12.5, 5, 0.5), pictured(SIGN, GREEN | {"W": BONE["l"], "k": PETAL["m"], "s": SOUL["m"]}), "north")
    m.box((0.5, 0, 5.2), (15.5, 13, 15.5), panel, "north south west east down")
    for x in (0, 15):
        for z in (5, 15):
            m.box((x, 0, z), (x + 1, 13, z + 1), wrought, "north south west east down")
    m.box((0, 13, 4.5), (16, 14, 16), wrought)
    m.box((0, 14, 4.5), (16, 15, 16), boards, "north south west east up")
    # Not flush with the block, or the next block would take a side off them
    for x in (0.2, 14.8):
        m.box((x, 15, 5), (x + 1, 31.5, 6), wrought, "north south west east")
        m.box((x + 0.2, 26, 5.2), (x + 0.8, 31.5, 5.8), wrought, "north south west east", tilt=("x", -45, (8, 26, 5.5)))

    def bucket(x, y, z, name, high=4):
        m.box((x - 1.5, y, z - 1.5), (x + 1.5, y + 1, z + 1.5), zinc, "north south west east down")
        m.box((x - 2, y + 1, z - 2), (x + 2, y + high, z + 2), zinc)
        crossed(m, x, y + high, z, 7, 7, pictured(BUNCHES[name], FLOWERS[name][1]))

    bucket(13.2, 6, 2.5, "bat_flower")
    bucket(8, 6, 2.5, "ghost_orchid")
    bucket(2.8, 6, 2.5, "spider_lily")
    bucket(13, 15, 10, "creeping_rose_bloom", 3)
    rose(m, 13, 20.5, 8.5, ("x", -22.5))
    rose(m, 13, 19.5, 12, ("x", 22.5))
    bucket(3, 15, 10, "bleeding_heart", 3)

    # The awning: a flat part, a part that slopes, and a hem all around. Nothing of it may hide her face.
    dark, light = rgb("1d1b24"), blend(SOUL["m"], SOUL["d"], 0.2)

    def cloth(p):
        color = light if p.u // 4 % 2 else dark
        return shade(color, -40 if p.side == "down" else 9 if p.v == 0 else -7 if p.u % 4 == 3 else 4 if p.u % 4 == 1 else 0)

    def hem(p):
        across = p.u % 4
        lit = p.side in ("north", "south") and p.u // 4 % 2
        if p.v == 2:
            return NONE if across in (0, 3) else SOUL["l"] if lit else SOUL["d"]
        if p.v == 1 and across in (0, 3):
            return SOUL["l"] if lit else SOUL["d"]
        return light if lit else dark

    m.box((-2, 31.5, 0.6), (18, 32, 8.6), cloth)
    m.box((-2, 31.5, -2), (18, 32, 0.6), cloth, tilt=("x", -22.5, (8, 32, 0.6)))
    m.box((-2, 28.9, -1.7), (18, 31, -1.7), hem, "north south")
    for x in (-2, 18):
        m.box((x, 29.1, 0.6), (x, 31.5, 8.6), hem, "west east")
    m.box((-2, 29.1, 8.6), (18, 31.5, 8.6), hem, "north south")

    # And a light, for when she works late
    def lantern(p):
        if p.side in ("up", "down") or p.v in (0, 3):
            return wrought(p)
        return SOUL["w" if p.u == 1 and p.v == 2 else "l" if p.u == 1 or p.v == 2 else "m"]

    m.box((16.2, 28.5, 1.7), (16.8, 31.7, 2.3), wrought, "north south west east")
    m.box((15.5, 27.5, 1), (17.5, 28.5, 3), wrought, "north south west east up")
    m.box((15, 23.5, 0.5), (18, 27.5, 3.5), lantern, shine=14, shaded=False)
    m.write(display=stood(32, -0.9, -2.6, 0.42), occluded=False)


# ---- What she carries

COMPLAINT = """
................
...kkkkkkkkk....
..kWWWWWWWWsk...
..kWwwwwwwssWk..
..kWiiwiiisWwk..
..kswwwwwswwk...
...kWiisiiwwk...
..kWwwswwwwwsk..
..kWiiiwiiwwsk..
..krrrrrrrwwsk..
..kWwrrrrrrrk...
...kswwwwwmTk...
..kWiiwiwmTttk..
..kWwwwswtttdk..
...kkkkkkkddk...
..........kk....
"""

FLORIST_EGG = """
......kkkk......
.....knhhhk.....
.....khhhhk.....
....kTtTTtTk....
..nnnnnnnpPRnn..
..kkkkkkkrPpkk..
...wbffffffbw...
...wffffffffw...
..bwfkkffkkfwb..
..bwfeEffEefwb..
..bwfffddfffwb..
..tbfffLLfffbt..
..ttbdffffdbtt..
...Ttbggggbtt...
....TgGGGGgT....
......gggg......
"""

DEADHEADING = """
................
................
................
.....kkkkkk.....
...kkbgbbbbkk...
..kbgbbbbbTbbk..
..kgbbtLltbbbk..
.kbbbtLkkttbbbk.
.kbTbtlttttbbbk.
..kbbbtttdbbTk..
..kbbbTbbbbgbk..
...kkbbbbgbkk...
.....kkkkkk.....
................
................
................
"""

POTPOURRI = """
................
................
................
.....kkkkkk.....
...kkbgbPbbkk...
..kbgbbbbbbTbk..
..kTbbwpwwbbbk..
.kbbbwWkkwtbbbk.
.kbbbtwwwwwbbPk.
..kbbbwwtwbbgk..
..kbPbbbbbbgbk..
...kkbbTbgbkk...
.....kkkkkk.....
................
................
................
"""


def shears():
    """Two blades, two handles, a bolt. Not quite closed: she is about to use them."""
    size = 32
    image = Image.new("RGBA", (size, size))
    root = math.sqrt(0.5)
    bolt, ink = 19.5, rgb("0b0c10")
    for y in range(size):
        for x in range(size):
            # Along them, from the grips to the tips, and to the side
            along = ((x + 0.5) + (size - 0.5 - y)) * root
            aside = ((x + 0.5) - (size - 0.5 - y)) * root
            side, out = (1 if aside > 0 else -1), abs(aside)
            color = None
            if bolt <= along <= 41:
                t = (along - bolt) / 21.5
                inner = 0.5 + 2.1 * t ** 2
                outer = inner + 6.4 * (1 - t) ** 0.6 * (0.62 + 0.9 * t)
                if out < inner < 1.2:
                    color = ink
                elif inner <= out <= outer:
                    if out < inner + 1:
                        color = SOUL["w" if 0.6 < t < 0.8 else "l"]
                    elif out < inner + 1.9:
                        color = SOUL["d"]
                    elif out > outer - 1:
                        color = rgb("69747f") if side < 0 else rgb("2c313a")
                    else:
                        color = rgb("2f343d") if side < 0 else rgb("1e2128")
            elif 6.5 < along < bolt:
                t = (bolt - along) / 13
                middle = 1 + 5 * math.sin(min(1, t * 1.2) * math.pi / 2) - 0.8 * t * t
                if abs(out - middle) < 1.4:
                    lit = out < middle if side > 0 else out > middle
                    if t > 0.5:
                        # Wound with cord
                        color = SOUL["d"] if int(along) % 3 == 0 else rgb("3f7f78") if lit else rgb("16403f")
                    else:
                        color = rgb("4a525d") if lit else rgb("20232a")
            if color:
                image.putpixel((x, y), color)
    middle = bolt * root
    for dx, dy, tone in ((0, 0, "w"), (1, 0, "l"), (0, 1, "l"), (1, 1, "d"), (-1, 0, "m"), (0, -1, "m"), (2, 1, "d"), (1, 2, "d")):
        image.putpixel((int(middle) + dx, int(size - middle) + dy), GOLD[tone])
    outline(image, ink)
    save(image, "item/florists_shears")


def crown():
    """Made to be worn: a head is 12.8 wide in here and has its face to the north. The hat of a skin adds 0.8 on every side."""
    m = Model("wither_rose_crown", 64, "tilldeath:item/wither_rose_crown", rgb("20232a"), "item")

    def twig(p):
        if p.dice.random() < 0.14:
            return LEAF["l"]
        return shade(rgb("2b2a2c"), (22 if p.v == 0 else -10 if p.v == p.high - 1 else 0) + 14 * p.dice.random())

    def thorn(p):
        return rgb("8d8499") if p.v == 0 else rgb("3b3344")

    def point(p):
        return rgb("cfc8d8")

    def leaf(p):
        return LEAF["k" if p.side == "down" else "l" if p.u in (0, 1, p.wide - 2) else "m"]

    # Two twigs around the head, over and under each other
    for i, at in enumerate((-0.4, 5.2, 10.8)):
        for deep, way in ((0, 1), (0.5, -1)):
            lean = 22.5 * way * (-1) ** i
            for z in (-0.9 + deep + i * 0.05, 15.9 - deep + i * 0.05):
                m.box((at, 7.5, z), (at + 6, 8.5, z + 1), twig, tilt=("z", lean, (at + 3, 8, z + 0.5)))
            for x in (-0.9 + deep + i * 0.05, 15.9 - deep + i * 0.05):
                m.box((x, 7.5, at), (x + 1, 8.5, at + 6), twig, tilt=("x", lean, (x + 0.5, 8, at + 3)))

    # Thorns, where others have jewels
    def spike(x, z, high, tilt):
        for half, a, b, paint in ((0.5, 0, high - 1.2, thorn), (0.25, high - 1.2, high, point)):
            m.box((x - half, 8 + a, z - half), (x + half, 8 + b, z + half), paint, "north south west east up", tilt=tilt and (*tilt, (x, 8, z)))

    for at, high, lean in ((3.6, 4.6, 22.5), (5.2, 3.2, 0), (10.8, 3.6, 0), (12.4, 4.4, -22.5)):
        for z in (-0.1, 16.1):
            spike(at, z, high, lean and ("z", lean) or None)
        for x in (-0.1, 16.1):
            spike(x, at, high, lean and ("x", -lean) or None)

    def bloom(x, z, axis, lean):
        rose(m, x, 7.8, z, (axis, lean), 0.84)
        a, b = (2.9, 0.8) if axis == "x" else (0.8, 2.9)
        m.box((x - a, 8.2, z - b), (x + a, 8.5, z + b), leaf, tilt=(axis, lean, (x, 7.8, z)))

    for x in (1, 8, 15):
        bloom(x, 0, "x", -45)
        bloom(x, 16, "x", 45)
    bloom(0, 8, "z", 45)
    bloom(16, 8, "z", -45)
    m.write(display=shown(0, 0, 0) | {
        "gui": view([30, 180, 0], [0, -0.7, 0], 0.7), "ground": view([0, 0, 0], [0, 3, 0], 0.4), "fixed": view([-30, 0, 0], [0, -0.7, 0], 0.65), "head": view([10, 0, 0], [0, 3, 0], 1),
    }, occluded=False)


def belongings():
    shears()
    draw("letter_of_complaint", COMPLAINT, {
        "k": rgb("1c1624"), "W": BONE["w"], "w": BONE["l"], "s": rgb("b3a78f"), "i": rgb("6d6478"), "r": rgb("d01f3c"),
        "m": SOUL["l"], "T": SOUL["m"], "t": rgb("2f8f86"), "d": SOUL["d"],
    })
    draw("florist_spawn_egg", FLORIST_EGG, {
        "k": rgb("101114"), "h": rgb("22252b"), "n": rgb("3a4047"), "T": rgb("3cc9b6"), "t": rgb("1f8d82"), "p": rgb("45404f"), "P": rgb("6f6a7e"), "R": rgb("9c96ab"), "r": rgb("25232d"),
        "w": rgb("f4efe4"), "b": rgb("c2b8a8"), "f": rgb("a66b47"), "d": rgb("80502f"), "e": rgb("45b8ab"), "E": rgb("a8f5e8"), "L": rgb("1f8d82"), "g": rgb("0e1514"), "G": rgb("18533f"),
    })
    vinyl = {"k": rgb("16111c"), "b": rgb("2c2536"), "g": rgb("4f5f68")}
    draw("music_disc_deadheading", DEADHEADING, vinyl | {"T": SOUL["m"], "t": rgb("2b877f"), "l": SOUL["m"], "L": SOUL["l"], "d": SOUL["d"]})
    draw("music_disc_potpourri", POTPOURRI, vinyl | {"P": rgb("e9b7c0"), "p": rgb("e9b7c0"), "T": SOUL["l"], "t": SOUL["l"], "w": BONE["l"], "W": rgb("fffdf4")})


# ---- Nightshade's club

ROOT = ASSETS.parents[5]
TAR = ramp("15121c", "1b1724", "211c2c", "292336", "332c43")
TAR_EDGE, TAR_DEEP = rgb("544a6b"), rgb("0c0a11")
# One after the other, as they lie on the floor
HUES = (
    {"d": rgb("4a1f86"), "m": rgb("8f45e6"), "l": rgb("c79bff"), "w": rgb("f4e9ff")},
    {"d": rgb("86205c"), "m": rgb("f0479c"), "l": rgb("ff9fd0"), "w": rgb("fff0f8")},
    {"d": rgb("155a72"), "m": rgb("2fb9d6"), "l": rgb("96ecf7"), "w": rgb("effdff")},
    {"d": rgb("2c2f92"), "m": rgb("5560f0"), "l": rgb("aab2ff"), "w": rgb("f0f2ff")},
)
CHERRY = {"d": rgb("7a1023"), "m": rgb("ff2c4c"), "l": rgb("ff9aa4"), "w": rgb("fff6f2")}


def moving(name, frames, ticks, smooth=False):
    """Several pictures below each other, and a note that tells the game how long to look at each of them."""
    image = Image.new("RGBA", (16, 16 * len(frames)))
    for i, paint in enumerate(frames):
        noise, dice = Noise(name), random.Random(name)
        for y in range(16):
            for x in range(16):
                image.putpixel((x, 16 * i + y), paint(x, y, noise, dice))
    save(image, f"block/{name}")
    told = {"frametime": ticks} | ({"interpolate": True} if smooth else {})
    (ASSETS / f"textures/block/{name}.png.mcmeta").write_text(json.dumps({"animation": told}, indent="\t") + "\n")


def tar(x, y, noise, dice, by=0):
    return shade(TAR(0.16 + 0.4 * noise(x, y, 4) + 0.24 * dice.random()), by)


def dance_floor():
    def rim(x, y):
        return min(x, y, 15 - x, 15 - y)

    def dark(hue):
        def paint(x, y, noise, dice):
            """Switched off. There is still some color left in the glass."""
            edge = rim(x, y)
            if edge == 0:
                return shade(tar(x, y, noise, dice), 20 if x == 0 or y == 0 else -10)
            glass = blend(tar(x, y, noise, dice), hue["d"], 0.34 if edge > 1 else 0.16)
            return blend(glass, hue["l"], 0.3) if x + y in (8, 9) and 2 < x < 7 or x + y == 22 and 9 < x < 13 else glass

        return paint

    def bright(hue, strength):
        def paint(x, y, noise, dice):
            edge = rim(x, y)
            if edge == 0:
                return blend(tar(x, y, noise, dice, 16 if x == 0 or y == 0 else -6), hue["d"], 0.55)
            out = math.hypot(x - 7.5, y - 7.5) / 8.5
            light = strength * (1.15 - out)
            glass = blend(hue["m"], hue["l"], max(0, min(1, light))) if light > 0 else hue["m"]
            if edge == 1:
                return blend(glass, hue["d"], 0.5)
            return blend(glass, hue["w"], max(0, min(0.75, 1.6 * light - 0.75)))

        return paint

    for i, hue in enumerate(HUES):
        block(f"dance_floor_{i}", dark(hue), "dance_floor")
        # Twelve ticks for a beat. She does not play anything slower in here.
        moving(f"dance_floor_{i}_lit", [bright(hue, much) for much in (1, 0.72, 0.5, 0.34)], 3, True)

    boot = (
        ".....kkkk.......",
        "....kkkkkk......",
        "....kkkkkk......",
        "....kkkkkk......",
        "....kkkkkk......",
        "....kkkkk.......",
        ".....kkkk.......",
        "................",
        ".....kkkk.......",
        ".....kkkk.......",
        ".....kkkk.......",
        "................",
    )

    def danger(is_up):
        def paint(x, y, noise, dice):
            """Where the next one lands. There is a picture on it, in case somebody cannot read."""
            edge = rim(x, y)
            if edge == 0:
                return CHERRY["d"] if is_up else CHERRY["m"]
            if edge == 1:
                return CHERRY["w"] if is_up else CHERRY["m"]
            if 0 <= y - 2 < len(boot) and boot[y - 2][max(0, x - 1)] == "k":
                return CHERRY["d"] if is_up else CHERRY["w"]
            return CHERRY["l"] if is_up else CHERRY["m"]

        return paint

    moving("dance_floor_hot", [danger(True), danger(False)], 2)

    def side(x, y, noise, dice):
        if y < 2:
            return shade(tar(x, y, noise, dice), 34 if y == 0 else 10)
        if y == 2:
            return TAR_DEEP
        if (x, y) in ((2, 5), (13, 5), (2, 13), (13, 13)):
            return rgb("7d7196")
        return shade(tar(x, y, noise, dice), -14 if y == 15 or x == 15 else 12 if x == 0 or y == 3 else 0)

    block("dance_floor_side", side)
    block("dance_floor_bottom", lambda x, y, noise, dice: tar(x, y, noise, dice, -14 if rim(x, y) == 0 else 0))


def tubes():
    """Glass with gas in it. Lying around unplugged it looks like what it is."""
    for end, tones in (("", {"d": rgb("4a4258"), "m": rgb("8c829e"), "l": rgb("b7aec6"), "w": rgb("dcd6e6")}), ("_lit", {"d": rgb("a22ad0"), "m": rgb("e066ff"), "l": rgb("f6bdff"), "w": rgb("fff7ff")})):
        m = Model(f"neon_tube{end}", 32, f"tilldeath:block/neon_tube{end}", tones["m"])
        shine = 15 if end else 0

        def glass(p):
            return tones[("m", "w", "l", "d")[p.u % 4] if p.side not in ("up", "down") else "l"]

        def clamp(p):
            return rgb("6d6480") if p.v == 0 or p.u == 0 else rgb("2b2536") if p.v == p.high - 1 or p.u == p.wide - 1 else rgb("443b55")

        m.box((6.5, 0, 6.5), (9.5, 16, 9.5), glass, shine=shine, shaded=not end)
        for y in (2, 12.5):
            m.box((6, y, 6), (10, y + 1.5, 10), clamp)
        m.write(display=shown(0, 0, 0.7), occluded=False)


MOTIFS = {"moon": ("v", """
................
................
......vvvv......
....vvv..vv..c..
...vv...vv......
..vv...vv....c..
..v...vv....ccc.
..v...v......c..
..v...v.........
..v...vv........
..vv...vv....v..
...vv...vvvvvv..
....vvv...vvv...
......vvvvv.....
................
................
"""), "heart": ("p", """
................
................
...ppp....ppp...
..pp.pp..pp.pp..
.pp...pppp...pp.
.p.....pp.....p.
.p......p..c..p.
.pp....c..c..pp.
..pp..c..c..pp..
...pp...c..pp...
....pp.c..pp....
.....pp..pp.....
......pppp......
.......pp.......
................
................
"""), "bat": ("v", """
................
................
................
.v....v..v....v.
vv....vvvv....vv
v.vv.vv..vv.vv.v
v..vvv.pp.vvv..v
v..............v
v..............v
vv.vv......vv.vv
.vvvvvv..vvvvvv.
.v...v.vv.v...v.
......v..v......
.......vv.......
................
................
"""), "boot": ("p", """
................
.ppppppp........
.p.....p........
.p..c..p........
.pcccccp........
.p.....p........
.pcccccp........
.p.....ppppp....
.p.........pp...
.p...........p..
.ppppppppppppp..
.cccccccccccccc.
.c...c....c...c.
.c...c....c...c.
.ccccc....ccccc.
................
""")}
GAS = {"v": HUES[0], "p": HUES[1], "c": HUES[2]}


def signs():
    for name, (_, picture) in MOTIFS.items():
        rows = picture.strip("\n").split("\n")
        if len(rows) != 16 or any(len(row) != 16 for row in rows):
            raise SystemExit(f"neon_sign_{name}: {len(rows)} rows, of {sorted({len(row) for row in rows})}")
        for end in ("", "_lit"):
            def tube(x, y, noise, dice):
                sign = rows[y][x]
                if sign == ".":
                    return NONE
                is_low = y < 15 and rows[y + 1][x] == "." or y == 15
                if end:
                    return GAS[sign]["l" if is_low else "w"]
                return blend(GAS[sign]["d"], rgb("8c829e"), 0.62 if is_low else 0.85)

            def halo(x, y, noise, dice):
                """What lies on the wall around it"""
                near = [GAS[rows[b][a]] for a, b in ((x, y), (x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if 0 <= a < 16 and 0 <= b < 16 and rows[b][a] != "."]
                return NONE if not near else blend(near[0]["d"], near[0]["m"], 0.3) if end else rgb("1b1724")

            block(f"neon_sign_{name}{end}", tube, "neon_sign")
            block(f"neon_sign_{name}_back{end}", halo, "neon_sign")


def curtains():
    folds = (0.1, 0.45, 0.85, 0.7, 0.3, 0.05, 0.3, 0.72, 0.95, 0.6, 0.25, 0.02, 0.35, 0.8, 0.6, 0.25)
    silk = ramp("1c0620", "2c0a33", "3f1149", "571a63", "70267d", "8d389b")
    cord = (rgb("7a5422"), rgb("b98a3c"), rgb("e6c272"))

    def plush(x, y, noise, dice, by=0.0):
        return silk(max(0, min(0.99, folds[x] * 0.82 + 0.16 * noise(x, y, 4, 2) + by)))

    block("velvet_curtain", plush)

    def rail(x, y, noise, dice):
        if y < 2:
            return cord[2 if y == 0 and x % 4 == 1 else 1 if y == 0 else 0]
        if y == 2:
            return silk(0.02)
        return plush(x, y, noise, dice, 0.1 if y == 3 else 0)

    block("velvet_curtain_top", rail)

    def drawn(x, y, noise, dice):
        """All of it pulled up, and hanging from there in two bows"""
        bow = 8.2 + 2.6 * math.sin((x % 8 + 0.5) / 8 * math.pi)
        if y < 2:
            return rail(x, y, noise, dice)
        if y > bow + 1:
            return NONE
        if y > bow:
            return cord[1 if x % 2 else 2]
        swag = (y - 2 - 0.55 * (bow - 8.2) * (y / 8)) * 0.9
        return silk(max(0, min(0.99, 0.48 + 0.42 * math.sin(swag * 2.1) - 0.02 * y)))

    block("velvet_curtain_drawn", drawn)


def speakers():
    def carpet(x, y, noise, dice):
        color = shade(TAR(0.1 + 0.5 * dice.random()), 2)
        corner = min(x, 15 - x) + min(y, 15 - y)
        if corner < 3:
            return rgb("8d84a3") if corner == 1 else rgb("5a5170")
        return shade(color, 16 if x == 0 or y == 0 else -12 if x == 15 or y == 15 else 0)

    block("speaker_side", carpet)
    block("speaker_top", carpet)

    def front(is_out):
        def paint(x, y, noise, dice):
            color = carpet(x, y, noise, dice)
            for cx, cy, size in ((7.5, 10, 4.6), (7.5, 3.4, 2.2)):
                out = math.hypot(x - cx, y - cy)
                if out <= size:
                    if out > size - 1.1:
                        return HUES[1]["m"] if is_out and size > 3 else rgb("6a6080") if x + y < cx + cy else rgb("3a3249")
                    if out < size * 0.34:
                        return rgb("a59cba") if x + y < cx + cy else rgb("655b7a")
                    return shade(rgb("2b2438"), (22 if is_out else 0) + (-14 if x + y < cx + cy else 8))
            return HUES[1]["l" if is_out else "d"] if (x, y) in ((12, 2), (12, 4)) else color

        return paint

    block("speaker_front", front(False), "speaker")
    block("speaker_front_on", front(True), "speaker")


def turntable():
    m = Model("turntable", 64, "tilldeath:block/speaker_side", TAR_DEEP)

    def case(p):
        color = shade(TAR(0.15 + 0.5 * p.dice.random()), 4)
        return shade(color, 26 if p.v == 0 else 14 if p.u == 0 else -14 if p.v == p.high - 1 or p.u == p.wide - 1 else 0)

    sign = (
        "................",
        "......vvv.......",
        ".....vv.........",
        "..p..v......p...",
        ".ppp.v.....ppp..",
        "..p..vv...v.p...",
        "......vvvvv.....",
        "................",
    )

    def front(p):
        if p.side == "north" and p.high == 8 and sign[p.v][min(15, p.u + 1)] != ".":
            return GAS[sign[p.v][min(15, p.u + 1)]]["l"]
        return case(p)

    def deck(p):
        if p.side != "up":
            return rgb("877d9e") if p.v == 0 else case(p)
        return rgb("5d536f") if p.rim == 0 else rgb("38304a") if (p.u + p.v) % 2 else rgb("3d3550")

    def vinyl(p, hue):
        """Nobody has ever caught her playing the other side."""
        if p.side != "up":
            return rgb("0d0b12")
        out = math.hypot(p.u - (p.wide - 1) / 2, p.v - (p.high - 1) / 2)
        if out < 1.5:
            return hue["l" if out < 0.8 else "m"]
        return rgb("3d3550") if p.u == p.v else rgb("100d16") if int(out) % 2 else rgb("1d1827")

    def arm(p):
        return rgb("d9d3e6") if p.side == "up" else rgb("8d84a3")

    def fader(p):
        return HUES[1]["l"] if p.side == "up" else HUES[1]["d"]

    def led(p):
        return (HUES[2]["l"], HUES[2]["m"], HUES[0]["l"], HUES[1]["m"])[p.v % 4]

    m.box((0.5, 0, 1.5), (15.5, 1.5, 15.5), case, "north south west east down up")
    m.box((1, 1.5, 2), (15, 9.5, 15), front, "north south west east")
    m.box((0, 9.5, 0.5), (16, 12, 16), deck)
    for x, hue in ((3.6, HUES[1]), (12.4, HUES[2])):
        # Two boxes through each other pass for something round.
        m.box((x - 2.5, 12, 6), (x + 2.5, 12.6, 13), lambda p: vinyl(p, hue), "north south west east up")
        m.box((x - 3.5, 12, 7), (x + 3.5, 12.5, 12), lambda p: vinyl(p, hue), "north south west east up")
        m.box((x - 0.25, 12.6, 9.25), (x + 0.25, 13.2, 9.75), arm, "north south west east up")
        way = 1 if x < 8 else -1
        m.box((x + way * 2.9 - 0.5, 12, 12.8), (x + way * 2.9 + 0.5, 13.4, 13.8), arm, "north south west east up")
        m.box((x + way * 2.9 - 0.25, 12.9, 8.6), (x + way * 2.9 + 0.25, 13.3, 13.2), arm, "north south west east up", tilt=("y", -22.5 * way, (x + way * 2.9, 13, 13.2)))
    m.box((7, 12, 2), (9, 12.4, 4.5), led, "north south west east up", shine=12)
    for x, z in ((6.2, 3), (9.2, 3.6), (7.7, 6)):
        m.box((x, 12, z), (x + 0.6, 12.9, z + 1), fader, "north south west east up")
    m.box((7.7, 12, 8), (8.3, 12.2, 14), case, "north south west east up")
    m.write(display=shown(0, 0.6, 0.62), occluded=False)


# ---- What she leaves behind

def sickle():
    """Half of a scythe, if one asks her. A moon that somebody has put a handle on."""
    size = 32
    image = Image.new("RGBA", (size, size))
    outer, inner = (16.4, 13.4, 12.4), (19.6, 17.2, 10.6)
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            back = outer[2] - math.hypot(px - outer[0], py - outer[1])
            edge = math.hypot(px - inner[0], py - inner[1]) - inner[2]
            if back < 0 or edge < 0 or px - py > 14:
                continue
            if edge < 1:
                color = HUES[0]["l"]
            elif edge < 1.9:
                color = HUES[0]["m"]
            elif back < 1:
                color = rgb("2a2438")
            else:
                color = rgb("8a80a6") if back > 2.6 else rgb("5f5678") if back > 1.8 else rgb("443b58")
            image.putpixel((x, y), color)
    # From the lower left end of the blade to the lower right, wound with cord
    cord = (rgb("3a1648"), rgb("7a3296"), rgb("b45fd6"))
    for i in range(0, 46):
        t = i / 45
        x, y = 7.5 + 17 * t, 15 + 14.5 * t
        for dx, dy in ((0, 0), (1, 0), (0, 1)):
            px, py = int(x) + dx, int(y) + dy
            if 0 <= px < size and 0 <= py < size:
                tone = rgb("a69cc0") if t < 0.08 or t > 0.94 or 0.36 < t < 0.42 else cord[(int(i / 2.4) + dx - dy) % 3] if t > 0.42 else rgb("4a4060") if dx else rgb("6d6288")
                image.putpixel((px, py), tone)
    image = image.transpose(Image.FLIP_LEFT_RIGHT)
    outline(image, rgb("0d0a13"))
    save(image, "item/nightshades_sickle")


BOOTS = """
................
..kkkk..kkkkk...
.kLbbmkkLbbbmk..
.kbbbmkkbbbbmk..
.kSsbmkkSsSbmk..
.kbbbmkkbbbbmk..
.kSsbmkkSsSbmk..
.kbbbmmkbbbbmmk.
.kSsbbbkSsSbbbmk
.kbbbbbkLbbbbbmk
.kkkkkkkkkkkkkkk
.kNnNNnkNnNNNnNk
.kNNNNNkNNNNNNNk
.kdddkkkddkkdddk
.kdddk.kddk.kddk
.kkkkk.kkkk.kkkk
"""

NAPKIN = """
................
..kkkkkkkkkkkk..
.kWWWWWWWWWWwwk.
.kWiiWiWiiWWWwk.
.kWWWWWWWWWWWwk.
.kWiWiiWiiiWWwk.
.kWWWWWWWWWWWwk.
.kWWWWWWWrWrWwk.
.kWWWWWWRrRrRwk.
.kWiWWWrRRRRrsk.
.kWWiWWWrddrssk.
.kWWWWWWWrrsswk.
.kwWWWWWWWssWsk.
.ksswwwwwsswskk.
..kkkkkkkkkkkk..
................
"""

FLYER = """
...kkkkkkkkkkk..
...kbbbbbbbbbbk.
..kbbbvvvbbbbbk.
..kbbvvbbbbpbbk.
..kbbvbbbbpppbk.
.kbbbvbbbbbpbbk.
.kbbbvvbbvbbbk..
.kbbbbvvvvbbbk..
.kbbbbbbbbbbbk..
kbbccbcbccbbk...
kbbbbbbbbbbbk...
kbwwwbwwbwbbk...
kbbbbbbbbbbk....
kbbwbwwwbbbk....
.kkkkkkkkkkk....
................
"""

NIGHTSHADE_EGG = """
......kkk.......
.....kpPpk......
....kkkkkkk.....
...khPhphhhk....
..khhpPphNhhk...
..hphhphNnhhh...
.hphNhNhffhhhh..
.hhNfNfffffhhh..
.NheKKffKKehhh..
.NhKKofKKofhhh..
.NheeffffeefhH..
.NhfffmmfffhH...
.HNkkSkkSkkhH...
..kkBbSbBkkk....
...kkBkBkkk.....
.....kkkk.......
"""

BELLADONNA = """
................
................
................
.....kkkkkk.....
...kkbgbbbbkk...
..kbgbbppbbbbk..
..kgbpPppPpbbk..
.kbbppvkkvppbbk.
.kbbbpyvvypbbbk.
..kbpPpyyppPbk..
..kbbbpppPpbgk..
...kkbbppbgkk...
.....kkkkkk.....
................
................
................
"""


def souvenirs():
    sickle()
    patent = {"k": rgb("0d0b12"), "b": rgb("2b2538"), "m": rgb("1a1622"), "L": rgb("8f82b0"), "S": rgb("efeef6"), "s": rgb("7f7b90"), "N": HUES[1]["m"], "n": rgb("ffc4e2"), "d": rgb("2b2538")}
    draw("platform_boots", BOOTS, patent)
    draw("phone_number", NAPKIN, {
        "k": rgb("4a4052"), "W": rgb("fbf6f4"), "w": rgb("ddd3da"), "s": rgb("bcaebb"), "i": rgb("5a3f8c"), "r": rgb("c0407f"), "R": rgb("8f1f5e"), "d": rgb("5a1038"),
    })
    draw("club_flyer", FLYER, {"k": rgb("3a3249"), "b": rgb("15121c"), "v": HUES[0]["l"], "p": HUES[1]["l"], "c": HUES[1]["m"], "w": rgb("b7aec6")})
    draw("nightshade_spawn_egg", NIGHTSHADE_EGG, {
        "k": rgb("15111d"), "p": rgb("4b1f68"), "P": rgb("9a55c4"), "h": rgb("3a1650"), "H": rgb("250e35"), "N": rgb("e0458f"), "n": rgb("ffa4d2"), "f": rgb("edc9b9"), "e": rgb("a87a90"),
        "K": rgb("160a1a"), "o": rgb("ffb52e"), "m": rgb("4a1038"), "B": rgb("8d389b"), "b": rgb("5a1f66"), "S": rgb("efeef6"),
    })
    vinyl = {"k": rgb("16111c"), "b": rgb("2c2536")}
    draw("music_disc_belladonna", BELLADONNA, vinyl | {"g": rgb("5b4673"), "p": HUES[0]["m"], "P": HUES[0]["l"], "v": HUES[0]["d"], "y": rgb("ffd24a")})
    draw("music_disc_curfew", DISC, vinyl | {"g": rgb("7a3a63"), "l": HUES[1]["m"], "L": HUES[1]["w"]})

    # On somebody's feet. Each version of the game wants to have this somewhere else.
    def worn(left, top, wide, high, deep, first=0):
        """A box of armor, painted from the row first on"""
        for x in range(2 * (wide + deep)):
            for y in range(first, high):
                up = high - 1 - y
                front = deep <= x < deep + wide
                color = patent["k"] if up == 0 else patent["N"] if up == 1 else patent["m"] if up == 2 and not front else patent["b"]
                if up == 1 and x % 6 == 4:
                    color = patent["n"]
                if up > 2:
                    is_strap = up % 2 == 0
                    color = (patent["S"] if x == deep + 1 else patent["s"] if x == deep + 2 else patent["b"]) if is_strap else patent["L" if x in (deep, 0) and y == first else "m"]
                sheet.putpixel((left + x, top + deep + y), color)
        for x in range(wide):
            for z in range(deep):
                sheet.putpixel((left + deep + wide + x, top + z), patent["k"])

    sheet = Image.new("RGBA", (64, 32))
    worn(0, 16, 4, 12, 4, 5)
    for path in ("1.20.1/common/src/main/resources/assets/minecraft/textures/models/armor/tilldeath_platform_layer_1", "1.21.1/common/src/main/resources/assets/tilldeath/textures/models/armor/platform_layer_1", "26.x/common/src/client/resources/assets/tilldeath/textures/entity/equipment/humanoid/platform"):
        to = ROOT / (path + ".png")
        to.parent.mkdir(parents=True, exist_ok=True)
        sheet.save(to, optimize=True)
    sheet = Image.new("RGBA", (64, 64))
    for top in (25, 29):
        for x in range(12):
            sheet.putpixel((x, top + 3), patent["n" if x % 6 == 4 else "N"])
        for x in range(3):
            for z in range(3):
                sheet.putpixel((3 + x, top + z), patent["b"])
                sheet.putpixel((6 + x, top + z), patent["k"])
    to = ROOT / "26.x/common/src/client/resources/assets/tilldeath/textures/entity/equipment/humanoid_baby/platform.png"
    to.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(to, optimize=True)


if __name__ == "__main__":
    stones()
    glass()
    organ()
    pipes()
    candelabra()
    altar()
    items()
    greenhouse()
    flowers()
    prize_roses()
    potting_table()
    flower_stall()
    crown()
    belongings()
    dance_floor()
    tubes()
    signs()
    curtains()
    speakers()
    turntable()
    souvenirs()
