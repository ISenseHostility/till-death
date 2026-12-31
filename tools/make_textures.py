#!/usr/bin/env python3
"""Paints every block and item of the mod, and builds the block models that are more than a cube.

Usage: python3 tools/make_textures.py            (from anywhere; needs Pillow)

Paint and geometry of the organ, its pipes, the candelabra and the altar are written in the same place here, so that a
box that is moved takes its paint with it. The same seeds always give the same pictures.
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

    def __init__(self, name, size, particle, fill):
        self.name, self.size, self.particle = name, size, particle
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
        save(self.sheet, f"block/{self.name}")
        write_model(self.name, {"particle": self.particle, "paint": f"tilldeath:block/{self.name}"}, self.elements, **more)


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


def write_model(name, textures, elements, display=None, occluded=True):
    model = {"parent": "minecraft:block/block", "render_type": "minecraft:cutout"}
    if not occluded:
        model["ambientocclusion"] = False
    model |= {"textures": textures, "elements": elements}
    if display:
        model["display"] = display
    to = ASSETS / f"models/block/{name}.json"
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


if __name__ == "__main__":
    stones()
    glass()
    organ()
    pipes()
    candelabra()
    altar()
    items()
