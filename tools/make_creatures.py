#!/usr/bin/env python3
"""Paints the Widow, the Organist, and the bats.

Reads the boxes out of Shapes.java, so the paint always fits what it is for. Paint is not laid on the flat sheet but on
the model: every texel knows where on the body it is, and which way it looks. That way folds, hair and lace go around
corners.

    python3 tools/make_creatures.py
"""
import math
import pathlib
import random
import re

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
SHAPES = ROOT / "shared/src/client/java/isensehostility/tilldeath/client/Shapes.java"
OUT = ROOT / "shared/src/main/resources/assets/tilldeath/textures/entity"
SIZE = 128


# ---- Color

def rgb(text):
    return tuple(int(text[i : i + 2], 16) for i in (0, 2, 4))


def blend(a, b, by):
    return tuple(round(x + (y - x) * by) for x, y in zip(a, b))


def ramp(colors, at):
    """From the first color at 0 to the last one at 1, in steps: this is pixel art."""
    return colors[max(0, min(len(colors) - 1, int(at * len(colors))))]


def chance(*what):
    """Always the same for the same spot."""
    return random.Random(repr(what)).random()


# ---- Reading and painting boxes

class Box:
    def __init__(self, u, v, x, y, z, wide, high, deep):
        self.u, self.v, self.wide, self.high, self.deep = int(u), int(v), int(wide), int(high), int(deep)
        self.x, self.y, self.z = x, y, z


class Spot:
    """One texel. x, y and z are measured in texels from the box's own corner, i and j on the face it is on."""

    def __init__(self, box, face, i, j, wide, high, x, y, z):
        self.box, self.face, self.i, self.j, self.wide, self.high, self.x, self.y, self.z = box, face, i, j, wide, high, x, y, z

    @property
    def side(self):
        """How far it is from the middle, to the left and to the right."""
        return self.x - (self.box.wide - 1) / 2

    @property
    def around(self):
        """How far around the box it is, starting at the front, on her right."""
        b = self.box
        return {"front": self.x, "left": b.wide + self.z, "back": 2 * b.wide + b.deep - 1 - self.x, "right": 2 * b.wide + 2 * b.deep - 1 - self.z}.get(self.face, 0)

    @property
    def is_wall(self):
        return self.face not in ("top", "bottom")


def read_shapes():
    """The boxes of each creature, by the name of their part, in the order in which they are written."""
    shapes = {}
    for name, code in re.findall(r"static LayerDefinition (\w+)\(\) \{(.*?)\n\t\}", SHAPES.read_text(), re.S):
        parts = shapes[name] = {}
        for part, boxes in re.findall(r'(?:part|panel)\(\w+, "(\w+)"[^;]*?((?:, (?:box|mirror)\([^()]*\))+)\)', code):
            parts[part] = [Box(*map(float, numbers.split(","))) for numbers in re.findall(r"(?:box|mirror)\(([^()]*)\)", boxes)]
    # Bats are numbered in a loop.
    shapes["widow"]["bat"] = [Box(*map(float, n.split(","))) for n in re.findall(r"box\(([^()]*)\)", re.search(r'"bat" \+ i.*', SHAPES.read_text()).group())]
    return shapes


def read_leaning():
    """Where the panels hang, and how they are turned: x, y, z, xRot, yRot, zRot."""
    panels = re.findall(r'panel\(\w+, "(\w+)", ([-\d., ]+), (?:box|mirror)', SHAPES.read_text())
    return {name: tuple(map(float, numbers.split(","))) for name, numbers in panels}


class Sheet:
    def __init__(self, shape):
        self.parts = read_shapes()[shape]
        self.check(shape)
        self.image = Image.new("RGBA", (SIZE, SIZE))

    def check(self, shape):
        """No two boxes may want the same spot on the sheet, unless they share all of it."""
        taken = {}
        for part, boxes in self.parts.items():
            for b in boxes:
                own = (b.u, b.v, b.wide, b.high, b.deep)
                for x in range(b.u, b.u + 2 * (b.wide + b.deep)):
                    for y in range(b.v, b.v + b.high + b.deep):
                        if x >= SIZE or y >= SIZE or taken.setdefault((x, y), own) != own:
                            raise SystemExit(f"{shape}: a box of {part} has no room of its own at {x}, {y}")

    def paint(self, part, index, brush):
        """Asks the brush for the color of every texel of a box. None leaves a hole."""
        b = self.parts[part][index]
        w, h, d = b.wide, b.high, b.deep
        faces = {
            "top": (d, 0, w, d, lambda i, j: (i, 0, d - 1 - j)),
            "bottom": (d + w, 0, w, d, lambda i, j: (i, h - 1, d - 1 - j)),
            "right": (0, d, d, h, lambda i, j: (0, j, d - 1 - i)),
            "front": (d, d, w, h, lambda i, j: (i, j, 0)),
            "left": (d + w, d, d, h, lambda i, j: (w - 1, j, i)),
            "back": (d + w + d, d, w, h, lambda i, j: (w - 1 - i, j, d - 1)),
        }
        for face, (u, v, wide, high, place) in faces.items():
            for i in range(wide):
                for j in range(high):
                    color = brush(Spot(b, face, i, j, wide, high, *place(i, j)))
                    if color is not None:
                        self.image.putpixel((b.u + u + i, b.v + v + j), (*color, 255) if len(color) == 3 else color)

    def save(self, name):
        OUT.mkdir(parents=True, exist_ok=True)
        self.image.save(OUT / f"{name}.png", optimize=True)


def drawn(rows, colors, otherwise=None):
    """A brush for something drawn by hand, one letter for each texel."""
    return lambda s: colors.get(rows[s.j][s.i]) if s.j < len(rows) and s.i < len(rows[s.j]) else otherwise


# ---- What things are made of

class Cloth:
    """Something heavy that falls in folds."""

    def __init__(self, dark, base, light, seed, folds=3.1):
        self.colors, self.seed, self.folds = (dark, blend(dark, base, 0.5), base, blend(base, light, 0.5), light), seed, folds

    def __call__(self, s, lift=0.0):
        if not s.is_wall:
            return self.colors[1]
        fold = 0.5 + 0.32 * math.sin(s.around * 2 * math.pi / self.folds + self.seed + 0.5 * math.sin(s.around * 0.9)) + 0.16 * (chance(self.seed, s.around) - 0.5)
        return ramp(self.colors, fold + lift)


class Hair:
    def __init__(self, dark, base, light, seed):
        self.colors, self.seed = (dark, blend(dark, base, 0.55), base, blend(base, light, 0.45), light), seed

    def __call__(self, s, lift=0.0, shine=None):
        """shine is the row in which the light catches it"""
        strand = chance(self.seed, s.around if s.is_wall else s.x) * 0.5 + 0.18
        if s.is_wall and shine is not None:
            far = abs(s.j - shine - (0.6 if s.around % 3 == 0 else 0))
            strand += max(0, 0.42 - far * 0.22)
        if not s.is_wall:
            strand += 0.08
        return ramp(self.colors, strand + lift)


def flower(s, wide=5, high=5):
    """Small flowers, scattered over lace in rows that are set off against each other: 2 in the middle, 1 for a petal."""
    x, y = (s.around + (s.j // high % 2) * (wide // 2 + 1)) % wide, s.j % high
    return 2 if (x, y) == (2, 2) else 1 if (x, y) in ((1, 2), (3, 2), (2, 1), (2, 3)) else 0


def paint_veil(sheet, folds, lace, light):
    """Fine cloth in deep folds, with a border of lace. It is longest in the middle, and sweeps up towards her shoulders."""
    half = sheet.parts["veil_back"][0].wide / 2

    def cloth(is_side, above):
        def brush(s):
            # A single layer is enough for something this thin.
            if s.face != "back":
                return None
            out = half + s.x + 0.5 if is_side else abs(s.side)
            row = above + s.y
            scallop = int(out) % 4
            left = round(21 - 7 * (out / 8) ** 2) - (scallop in (0, 3)) - row - 1
            if left < 0:
                return None
            if left == 0 or left == 5:
                return light
            if left < 5:
                # Lace: a row of small holes, a row of petals
                is_hole = left == 3 and scallop % 2 == 0 or left == 1 and scallop == 1
                return None if is_hole else lace if left != 2 or scallop % 2 else light
            if out > 7:
                return lace if row % 2 else light
            deep = 0.5 + 0.4 * math.cos(out * 2 * math.pi / 3.7 + 0.25 * math.sin(row * 0.4)) + 0.12 * (chance("veil", int(out)) - 0.5)
            return ramp(folds, deep - 0.012 * row + 0.06)

        return brush

    for part, above in (("veil", 0), ("drape", 8)):
        sheet.paint(part + "_back", 0, cloth(False, above))
        sheet.paint(part + "_left", 0, cloth(True, above))


# ---- The Widow

SKIN = {"base": rgb("ffe8e4"), "light": rgb("fff4f0"), "shade": rgb("f3cbc9")}


def beside(s, jewel):
    """The rest of a head: an ear, and something that hangs from it."""
    if s.face in ("left", "right") and s.z == 3 and s.y in (4, 5, 6):
        return jewel if s.y == 6 else SKIN["shade"]
    return SKIN["shade"] if s.face == "bottom" or s.y > 6 else SKIN["base"]


GOWN = Cloth(rgb("1a0d20"), rgb("371f41"), rgb("6d487d"), 1)
BLOOD = Cloth(rgb("4d0719"), rgb("8c1230"), rgb("c8304f"), 5, 2.6)
LACE = rgb("6d5273")
LACE_LIGHT = rgb("9a7ba0")
RAVEN = Hair(rgb("0e0b15"), rgb("201a2c"), rgb("5d4f7d"), 11)
ROSE = {"r": rgb("8c1230"), "R": rgb("c8304f"), "k": rgb("4d0719"), "g": rgb("2c3a2a")}
SILVER = (rgb("4a4657"), rgb("7f7b90"), rgb("bdb9cc"), rgb("efeef6"))


def widow():
    sheet = Sheet("widow")

    face = [
        "llllllll",
        "llllllll",
        "sKksskKs",
        "sWCssCWs",
        "sVcsscVs",
        "sppsspps",
        "sssMMsss",
        "dssmmssd",
    ]
    colors = {
        "s": SKIN["base"], "l": SKIN["light"], "d": SKIN["shade"], "K": rgb("2a1220"), "k": rgb("6b4152"), "W": rgb("fffafc"), "V": rgb("ecd9e2"), "C": rgb("4c0a1c"), "c": rgb("a01c3a"),
        "p": rgb("ffcfd0"), "M": rgb("9c2946"), "m": rgb("f3c0c0"),
    }
    front = drawn(face, colors)

    def head(s):
        if s.face == "front":
            return front(s)
        return beside(s, ROSE["R"])

    sheet.paint("head", 0, head)

    # The hairline comes down to a point. What else would it do.
    fringe = ["#########", "#########", "##..#..##", "#.......#", "#.......#", "#.......#", "#.......#", "##.....##", "##.....##"]

    def hair(s):
        if s.face == "bottom":
            return None
        if s.face == "front":
            return RAVEN(s, shine=2) if fringe[s.j][s.i] == "#" else None
        # Tucked behind the ear
        if s.face in ("left", "right") and s.y > 3 and s.z < min(4, s.y - 2):
            return None
        if s.face == "top" and s.x == 4 and s.z < 5:
            return RAVEN.colors[0]
        return RAVEN(s, shine=3)

    sheet.paint("head", 1, hair)
    sheet.paint("back_hair", 0, lambda s: None if s.is_wall and s.y > 13 and chance("ends", s.around) < (s.y - 13) * 0.28 else RAVEN(s, -0.05 if s.y < 2 else 0, shine=6))
    sheet.paint("right_lock", 0, lambda s: None if s.y > 8 and chance("lock", s.around) < (s.y - 8) * 0.4 else RAVEN(s, shine=4))

    # A crown of thorns, in tarnished silver, with roses in it
    spikes = [2, 1, 3, 1, 5, 5, 1, 3, 1, 2]

    def crown(s):
        if not s.is_wall:
            return None
        if s.face == "front":
            high = spikes[s.i]
        else:
            back = s.z if s.face in ("left", "right") else 10
            high = 4 if back % 5 == 2 and back < 8 else 2 if back % 5 in (1, 3) and back < 9 else 1
        up = s.box.high - 1 - s.j
        if up >= high:
            return None
        if s.face == "front" and up == 0 and s.i in (4, 5):
            return ROSE["R"] if s.i == 4 else ROSE["r"]
        if s.face == "front" and up == 1 and s.i in (4, 5):
            return ROSE["r"] if s.i == 4 else ROSE["k"]
        return SILVER[3] if up == high - 1 and high > 2 else SILVER[2] if (s.around + up) % 3 == 0 else SILVER[1] if up else SILVER[0]

    sheet.paint("crown", 0, crown)
    bloom = ["Rrk", "rRr", "krg"]
    sheet.paint("crown", 1, lambda s: ROSE[bloom[min(2, s.j)][min(2, s.i)]])

    paint_veil(sheet, (rgb("1b1222"), rgb("2d2038"), rgb("453354"), rgb("604a72")), LACE, LACE_LIGHT)

    # The gown. Lace up to the throat, then silk.
    tulle = blend(SKIN["base"], LACE, 0.55)

    def chest(s):
        if s.face == "bottom":
            return GOWN.colors[0]
        if s.face == "top" or s.y == 0 or s.y == 1 and (s.face != "front" or abs(s.side) < 3):
            return LACE if (s.around + s.x + s.y + s.z) % 2 else tulle
        return GOWN(s, -0.06)

    sheet.paint("body", 0, chest)

    def corset(s):
        if not s.is_wall:
            return GOWN.colors[0]
        is_waist = s.box.wide == 5
        if is_waist and s.y == 3:
            return ramp((ROSE["k"], ROSE["r"], ROSE["R"]), 0.4 + 0.4 * chance("belt", s.around))
        if s.face == "front" and abs(s.side) < 1:
            return ROSE["R"] if is_waist and s.y % 2 == 0 else GOWN.colors[0]
        # Darker towards the sides, which makes it look as narrow as it is
        if s.face == "front":
            return GOWN.colors[0] if abs(s.side) >= 2 else blend(GOWN.colors[4], LACE_LIGHT, 0.4) if is_waist or s.y else GOWN.colors[0]
        return GOWN.colors[3 if s.around % 2 else 0]

    sheet.paint("body", 1, corset)
    sheet.paint("body", 2, corset)
    sheet.paint("body", 3, lambda s: (ROSE["R"] if s.face == "front" and s.i == 0 else rgb("1b0f1f")) if s.j == 1 or not s.is_wall else LACE if s.around % 2 else tulle)

    silk_light = rgb("a57bbb")

    def bust(s):
        if s.face == "top":
            return LACE if (s.x + s.z) % 2 else tulle
        if s.face == "bottom":
            return GOWN.colors[0]
        if s.face == "front":
            out = abs(s.side)
            if s.y == 0:
                return LACE_LIGHT if s.x % 2 else LACE
            if out < 0.5:
                return GOWN.colors[1 if s.y < 3 else 0]
            # Light from above, and a shadow underneath
            return (silk_light if out < 3 else GOWN.colors[4], GOWN.colors[4] if out < 3 else GOWN.colors[3], GOWN.colors[1])[s.y - 1]
        return (LACE, GOWN.colors[3], GOWN.colors[2], GOWN.colors[1])[s.y]

    sheet.paint("bust", 0, bust)

    # Arms: silk puffs, long gloves one can almost see through, pale hands
    sheer = [blend(SKIN["base"], rgb("2b1830"), by) for by in (0.85, 0.72, 0.6)]

    def glove(s):
        if not s.is_wall:
            return sheer[0]
        bloom = flower(s, 4, 4)
        return rgb("2b1830") if bloom == 2 else sheer[{"front": 2, "back": 0}.get(s.face, 1)] if not bloom else sheer[0]

    sheet.paint("right_arm", 0, glove)

    def puff(s):
        if not s.is_wall:
            return GOWN.colors[3 if s.face == "top" else 0]
        return ROSE["r"] if s.y == 3 else GOWN.colors[(2, 4, 3)[s.y] - s.around % 2 * (1 if s.y else 0)]

    sheet.paint("right_arm", 1, puff)

    def hand(s):
        if s.y < 4:
            return glove(s)
        if s.face == "bottom":
            return ROSE["r"] if s.z == 0 else SKIN["shade"]
        return SKIN["light"] if s.y == 4 else SKIN["shade"] if s.face == "back" or s.i == 1 else SKIN["base"]

    sheet.paint("right_forearm", 0, hand)
    sheet.paint("right_forearm", 1, lambda s: None if not s.is_wall or s.y == 2 and s.around % 2 else (ROSE["r"], LACE, LACE_LIGHT)[s.y])

    # A tall black shaft bound in silver, and a blade that has been used
    sheet.paint("scythe", 0, lambda s: SILVER[2] if s.y in (0, 1, 31) else SILVER[1] if s.y in (12, 24) else rgb("2a1c22") if s.around % 2 else rgb("4a323a"))
    blade = [
        "...........5555#.",
        ".......55554444#.",
        "....5554443333##.",
        "..55444333222###.",
        ".5443332221111##.",
        "5443221111....#..",
        "54321..........  ",
        "5321.............",
        "521..............",
        "61...............",
    ]
    metal = {"5": SILVER[3], "4": SILVER[2], "3": rgb("9a96aa"), "2": rgb("6c677c"), "1": rgb("4a4657"), "#": rgb("2a1c22"), "6": ROSE["R"]}
    sheet.paint("scythe", 1, lambda s: metal.get(blade[s.y][s.x]) if s.is_wall else None)

    # Silk that falls from the hips to the floor, open in front over something red
    sheet.paint("skirt", 0, lambda s: LACE if s.is_wall and s.y == 0 and s.around % 2 else GOWN.colors[2 if s.face == "top" else 1])
    sheet.paint("skirt", 1, lambda s: GOWN.colors[2 if s.face == "top" and s.x % 2 else 1])
    leaning = read_leaning()

    def silk(ring, look, above):
        """above is how many rows of it there are in the rings on top of this one"""
        across, _, _, _, _, lean = leaning[ring + "_left"]
        deep = leaning[ring + "_back"][2]
        starts = across if look != "right" else deep

        def brush(s):
            # Cut to the shape of the bell. Front and back reach around the corner a little, so that there is no gap.
            far = abs(s.x - (s.box.wide - 1) / 2) if look != "right" else abs(s.z - (s.box.deep - 1) / 2)
            half = starts + math.sin(abs(lean)) * (s.y + 1)
            if far - 0.1 > half:
                return None
            if s.face not in (look, "bottom"):
                # Dark inside. The upright edges are left out, because the panel next to them covers the corner.
                inside = {"front": "back", "back": "front", "right": "left"}[look]
                return GOWN.colors[0] if s.face in (inside, "top") else None
            down = above + s.y
            last = s.y == s.box.high - 1 and ring == "hem"
            slit = 0.3 + down * 0.27
            if look == "front" and far < slit + 1 and down > 1:
                if far >= slit:
                    return LACE_LIGHT if down % 3 == 0 else LACE
                pleat = 0.42 + 0.3 * math.cos(far * 2.2) + 0.012 * down
                return LACE if last and s.i % 2 else ramp(BLOOD.colors, pleat)
            if last:
                return LACE_LIGHT if s.i % 3 == 1 else LACE
            if ring == "hem" and s.y >= 4:
                rose = {(1, 4): "R", (2, 4): "r", (1, 5): "r", (2, 5): "k", (3, 5): "g", (0, 5): "g"}.get((int(far) % 6, s.y))
                if rose:
                    return ROSE[rose]
            # Folds open up on their way down, and meet at the corners.
            fold = 0.5 + 0.33 * math.cos(4 * math.pi * far / half) + 0.1 * math.sin(down * 0.55 + far)
            return ramp(GOWN.colors, fold + (0.05 if look == "front" else -0.04))

        return brush

    for ring, above in (("skirt", 0), ("skirt2", 5), ("hem", 10)):
        for look in ("front", "back", "right"):
            sheet.paint(f"{ring}_{look}", 0, silk(ring, look, above))

    def train(s):
        far = s.z
        half = 6.6 - (0 if far < 5 else (far - 4) * 0.55)
        if abs(s.side) > half or s.face == "front":
            return None
        if s.face in ("left", "right") and far > 5:
            return None
        if s.face == "back":
            return LACE if abs(s.side) < 3.5 and s.x % 2 else None
        edge = abs(s.side) > half - 1 or far >= 8
        if edge:
            return None if far == 9 and s.x % 2 else LACE if (s.x + s.z) % 2 else LACE_LIGHT
        return ramp(GOWN.colors, 0.35 + 0.35 * chance("train", s.x) + (0.12 if s.x % 3 == 0 else 0))

    sheet.paint("train", 0, train)

    # Bats
    fur = (rgb("171019"), rgb("2a1d2e"), rgb("45304a"))

    def bat(s):
        if s.face == "front" and s.y == 1 and s.x != 1:
            return rgb("ff2f4f")
        if s.face == "front" and s.y == 2 and s.x == 1:
            return rgb("8c6a76")
        return fur[0 if s.face == "bottom" or s.y == 3 else 2 if s.face == "top" or s.y == 0 else 1]

    sheet.paint("bat", 0, bat)
    sheet.paint("bat", 1, lambda s: fur[2 if s.y else 1] if s.is_wall and s.x != 1 else None)
    wing = ["b.....b", "bb..bbb", "bmbbmmb", "bmmbmmb", ".mmbmm.", "..m.m..", "......."]
    skin = {"b": rgb("45304a"), "m": rgb("6b1a33")}
    sheet.paint("right_wing", 0, lambda s: skin.get(wing[s.y][s.x]) if s.is_wall else None)
    sheet.save("widow")

    eyes = Sheet("widow")
    eyes.paint("head", 0, lambda s: rgb("38050f") if s.face == "front" and s.i in (2, 5) and s.j == 4 else None)
    eyes.paint("bat", 0, lambda s: rgb("d01c38") if s.face == "front" and s.y == 1 and s.x != 1 else None)
    eyes.save("widow_eyes")


# ---- The Organist

VIOLET = Hair(rgb("3a1d55"), rgb("5f3488"), rgb("b98be0"), 23)
BLACK = Cloth(rgb("1a1522"), rgb("332b42"), rgb("655a7c"), 3, 2.8)
PLUM = Cloth(rgb("2e1846"), rgb("55307d"), rgb("8b5cbc"), 6)
LILAC = Cloth(rgb("60418a"), rgb("946fc0"), rgb("cbb0ea"), 8, 2.7)
IVORY = Cloth(rgb("b9a8ae"), rgb("e6dad8"), rgb("fffaf4"), 9, 2.8)
CREAM = Cloth(rgb("cbb9ba"), rgb("f1e7e2"), rgb("ffffff"), 4, 2.7)


def organist(name, dress, corset, ruffle, trim, thread, is_bride):
    """dress is what most of it is made of, ruffle what shows underneath, trim the lace along the edges."""
    sheet = Sheet("organist")

    face = [
        "llllllll",
        "llllllll",
        "llllllll",
        "sKksskKs",
        "sWIssIWs",
        "sVCssCVs",
        "pssMMssp",
        "dssmmssd",
    ]
    colors = {
        "s": SKIN["base"], "l": SKIN["light"], "d": SKIN["shade"], "K": rgb("2c1638"), "k": rgb("6c4a78"), "m": rgb("f6c4c6"), "W": rgb("ffffff"), "I": rgb("5b2a9a"), "C": rgb("b47bff"), "V": rgb("ddd2ee"), "e": rgb("a992b5"),
        "p": rgb("ffc4c8"), "M": rgb("c4587e") if not is_bride else rgb("c83a5a"),
    }
    front = drawn(face, colors)
    sheet.paint("head", 0, lambda s: front(s) if s.face == "front" else beside(s, thread))

    # Cut straight, right above the eyes
    fringe = ["#########", "#########", "#########", "###.##.##", "#.......#", "#.......#", "#.......#", "#.......#", "#.......#"]

    def hair(s):
        if s.face == "bottom" or s.face == "front" and fringe[s.j][s.i] != "#":
            return None
        # Tucked behind the ear
        if s.face in ("left", "right") and s.y > 3 and s.z < min(4, s.y - 2):
            return None
        if s.face == "front" and s.j >= 2:
            return VIOLET.colors[1 if s.i % 2 else 2] if s.j == 3 or s.i % 3 else VIOLET.colors[3]
        return VIOLET(s, shine=1 if s.face == "front" else 3)

    sheet.paint("head", 1, hair)

    def waves(first):
        def brush(s):
            if not s.is_wall:
                return VIOLET(s, -0.15)
            y = first + s.j
            # What lies on top moves from side to side on its way down.
            x = s.around + round(1.2 * math.sin(y * 0.75))
            crest = 0.5 + 0.5 * math.sin(y * 0.75 + (x % 4) * 0.8)
            return ramp(VIOLET.colors, 0.12 + 0.28 * chance("wave", x) + 0.5 * crest * (1 if x % 4 < 2 else 0.35))

        return brush

    sheet.paint("back_hair", 0, waves(0))
    curls = waves(8)
    sheet.paint("ends", 0, lambda s: None if s.is_wall and s.j > 3 and (s.around + (s.j > 5)) % 4 >= 7 - s.j else curls(s))
    sheet.paint("right_lock", 0, lambda s: None if s.is_wall and s.j > 5 and s.around % 2 == 0 else waves(2)(s))

    # A hat no head could ever fit into, and a rose to make up for it
    felt = (rgb("17131d"), rgb("2a2434"), rgb("443b55"))
    sheet.paint("hat", 0, lambda s: felt[2 if s.face != "bottom" and s.is_wall else 1 if s.face == "top" else 0])
    sheet.paint("hat", 1, lambda s: LILAC.colors[1 if s.around % 3 else 3] if s.is_wall and s.y == 3 else felt[2 if s.face == "top" or s.is_wall and s.around % 5 == 1 else 1])
    bloom = [".Rr", "RrR", "krg"]
    rose = {"r": rgb("8c4fc0"), "R": rgb("c79bff"), "k": rgb("4d2478"), "g": rgb("33453a")}
    sheet.paint("hat", 2, lambda s: rose.get(bloom[min(2, s.y)][min(2, s.x)]) if s.face != "back" else None)

    # What she wears instead on one particular day, and on every day after it
    sheer = (rgb("bdaebb"), rgb("d8ccd5"), rgb("ede4e8"), rgb("ffffff"))

    paint_veil(sheet, sheer, sheer[2], sheer[3])
    garland = ["RrgWwgRrgW", "kr.Ww.kr.w"]
    leaves = {"R": ROSE["R"], "r": ROSE["r"], "k": ROSE["k"], "g": rgb("45603f"), "W": rgb("fffaf4"), "w": rgb("dccfd0")}
    sheet.paint("veil", 0, lambda s: leaves.get(garland[s.y][s.around % 10]) if s.is_wall else None)

    # A high collar, puffed sleeves, and a corset laced by somebody who had the time
    tulle = blend(SKIN["base"], trim, 0.5)
    sheet.paint("body", 2, lambda s: (thread if s.face == "front" else rgb("17131d")) if s.j == 1 else trim if s.around % 2 else tulle)

    def chest(s):
        if s.face == "top":
            return trim if (s.x + s.z) % 2 else tulle
        if s.is_wall and s.y == 0:
            return trim if s.around % 2 else tulle
        return dress(s, -0.05)

    sheet.paint("body", 0, chest)

    under = blend(dress.colors[0], rgb("4a3048"), 0.15)

    def bust(s):
        if s.face == "top":
            return trim if (s.x + s.z) % 2 else tulle
        if s.face == "bottom":
            return under
        if s.face == "front":
            out = abs(s.side)
            if s.y == 0:
                # A brooch where the lace comes together
                return thread if out < 1 else trim
            if out < 1:
                return dress.colors[(3, 2, 0)[s.y - 1]]
            # Light from above, and a shadow underneath
            return (blend(dress.colors[4], trim, 0.45), dress.colors[4 if out < 2 else 3], under)[s.y - 1]
        return (trim, dress.colors[3], dress.colors[2], under)[s.y]

    sheet.paint("bust", 0, bust)

    def waist(s):
        if not s.is_wall:
            return dress.colors[1]
        if s.y == 0:
            return trim
        if s.y == 4:
            return ruffle.colors[2 if s.around % 2 else 3]
        if s.face == "front" and abs(s.side) < 1:
            return thread if (s.x + s.y) % 2 else corset.colors[0]
        # Boned, and drawn in tightest in the middle
        if s.face == "front":
            return corset.colors[0] if abs(s.side) == 2 else blend(corset.colors[4], trim, 0.3)
        return corset.colors[3 if s.around % 2 else 0]

    sheet.paint("body", 1, waist)

    net = [blend(SKIN["base"], BLACK.colors[1] if not is_bride else rgb("ffffff"), by) for by in (0.75, 0.6, 0.45)]
    sheet.paint("right_arm", 0, lambda s: net[{"front": 2, "back": 0}.get(s.face, 1)] if (s.around + s.y) % 3 else net[0])

    def puff(s):
        if not s.is_wall:
            return dress.colors[3 if s.face == "top" else 1]
        return thread if s.y == 3 else dress.colors[(2, 4, 3)[s.y] - s.around % 2 * (1 if s.y else 0)]

    sheet.paint("right_arm", 1, puff)

    def hand(s):
        if s.y < 4:
            return net[{"front": 2, "back": 0}.get(s.face, 1)] if (s.around + s.y) % 3 else net[0]
        if s.face == "bottom":
            return thread if s.z == 0 else SKIN["shade"]
        return SKIN["light"] if s.y == 4 else SKIN["shade"] if s.face == "back" or s.i == 1 else SKIN["base"]

    sheet.paint("right_forearm", 0, hand)
    sheet.paint("right_forearm", 1, lambda s: None if not s.is_wall else thread if s.y == 0 else trim if s.around % 2 else None)

    # The skirt
    def top(s):
        return dress(s, 0.05 if s.is_wall else -0.2) if not (s.is_wall and s.y == 3) else trim if s.around % 2 else dress.colors[1]

    sheet.paint("skirt", 0, top)
    bow = ["R....R", "rRkkRr", "R.rr.R", ".R..R."]
    silk = {"R": ruffle.colors[3], "r": ruffle.colors[2], "k": ruffle.colors[0]}
    sheet.paint("skirt", 1, lambda s: silk.get(bow[s.j][s.i]) if s.face in ("front", "back") else None)

    def flounce(cloth, number):
        def brush(s):
            if not s.is_wall:
                # On top it shows when she sits down.
                return cloth.colors[1 if s.face == "top" and s.x % 3 else 0]
            last = s.box.high - 1
            if s.y == last:
                return trim if number == 0 or s.around % 2 else None
            if number == 0 and s.y == last - 1:
                return thread if s.around % 5 == 2 else cloth.colors[2 if s.around % 2 else 1]
            return cloth(s, -0.12 if s.y == 0 else 0.08 if number == 0 else -0.05)

        return brush

    sheet.paint("skirt2", 0, flounce(dress, 0))
    sheet.paint("hem", 0, flounce(ruffle, 1))

    # Stripes, and boots to stand on pedals with
    stripe = (BLACK.colors[1], ruffle.colors[2])
    sheet.paint("right_leg", 0, lambda s: stripe[s.y % 2] if s.is_wall else stripe[0])
    leather = (rgb("120e17"), rgb("231d2c"), rgb("3d3449"), rgb("6a5d7d")) if not is_bride else (rgb("9c8d92"), rgb("d8ccca"), rgb("efe6e2"), rgb("ffffff"))

    def shin(s):
        if s.is_wall and s.y < 2:
            return stripe[s.y % 2]
        if s.y == 5 or s.face == "bottom":
            return leather[0]
        if s.is_wall and s.y == 2:
            return leather[3]
        return thread if s.face == "front" and s.i == 1 and s.y % 2 else leather[2 if s.face == "front" else 1]

    sheet.paint("right_shin", 0, shin)
    sheet.paint("right_shin", 1, lambda s: leather[0] if s.y == 1 or s.face == "bottom" else leather[3 if s.face == "top" else 2])
    sheet.save(name)


def main():
    widow()
    organist("organist", BLACK, PLUM, LILAC, rgb("cdb2ea"), rgb("c79bff"), False)
    organist("organist_wed", IVORY, BLACK, CREAM, rgb("fffaf4"), rgb("a81c3c"), True)
    Image.new("RGBA", (SIZE, SIZE)).save(OUT / "none.png", optimize=True)


if __name__ == "__main__":
    main()
