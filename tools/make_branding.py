"""Draws the Till Death banner, logo, headings and the banners of the Florist and of Nightshade, still and moving. Run from anywhere: python3 tools/make_branding.py [banner|logo|headings|garden|club] (needs Pillow and numpy).

Everything is drawn small, pixel by pixel, and only then made larger by whole numbers. One loop is LOOP steps long; the banners are drawn twice as often.
"""
import math, os, random, sys
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
OUT = os.path.join(ROOT, 'branding')
RES = os.path.join(ROOT, 'shared', 'src', 'main', 'resources')
LOOP = 80
TAU = math.pi * 2


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float64)


def ramp(text):
    return [rgb(c) for c in text.split()]


def mix(a, b, k):
    return np.round(a + (b - a) * k)


SKY = ramp('0b0716 110a20 190e2d 23133d 301a4e 41215e 562a6b 6f3475 8a417c a35384')
# Mourning brick, from the deepest shadow to the edge that the window lights
STONE = ramp('120b1b 1b1228 261a36 342546 473357 634867 8a627c')
SLATE = ramp('0f0a18 171024 211732 2d2042 3d2c54')
# The pale stone of the End, at night
LAND = ramp('2b2140 3d3056 54456b 6f5f80 8d7d93 aa9ca4')
ROSE_D, ROSE_M, ROSE, ROSE_L = ramp('6b1a3e a82855 ea4b7c ffa9c0')
VIOLET_D, VIOLET, VIOLET_L = ramp('45267a 8a57d8 cdaaff')
GOLD_D, GOLD, PALE = ramp('d97b3f ffcf7a fff3d2')
IVORY = ramp('fff8f4 fbe3e6 f0bfd0 d98fb0')
INK = rgb('0b0612')
# What belongs to the Florist: the fog of the soul sand valleys, black iron, soul fire, and soil
FOG = ramp('061013 0a1a1e 0e272a 143739 1d4c4c 2a6663 3d8580')
IRON = ramp('0d0f13 161a20 232932 39424d 5b6873')
SOUL_D, SOUL, SOUL_L, SOUL_W = ramp('1f6f6a 4fb8a8 9fd8c4 e6fff5')
SOIL = ramp('1d1512 32241d 4a362b 63493a')
RIM = rgb('c56f9f')
# As in tools/make_creatures.py: her silver, and the red that shows where her gown is open
SILVER = ramp('4a4657 7f7b90 bdb9cc efeef6')
BLOOD = ramp('2e0714 4d0719 6e0c24 8c1230 b02446')
GOWN = ramp('0c0713 150c1e 21122c 331a3f 4b2656 6d3a73 9a5a94')
SKIN_W = ramp('8f6a8e c79fb6 e6cbd6 f8eaec')
SKIN_O = ramp('9a6684 d29aa6 f0c9c6 fde8de')
HAIR_W = ramp('08050d 100a18 1c1429 33264a 57457a')
HAIR_O = ramp('2c1646 44226a 63328f 8a4bb8 b982e0')

BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) / 16.0 + 1 / 32


def bayer(w, h):
    return np.tile(BAYER, (h // 4 + 1, w // 4 + 1))[:h, :w]


def wave(f, times=1, at=0.0):
    """Goes up and down so many times a loop."""
    return math.sin(TAU * (f / LOOP * times + at))


class Canvas:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = np.zeros((h, w, 3))
        self.dither = bayer(w, h)
        self.ys, self.xs = np.mgrid[0:h, 0:w]

    def dot(self, x, y, c, k=1.0):
        x, y = int(math.floor(x + 0.5)), int(math.floor(y + 0.5))
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y, x] = c if k == 1 else mix(self.px[y, x], c, k)

    def line(self, x0, y0, x1, y1, c, k=1.0):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            self.dot(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c, k)

    def box(self, x0, y0, x1, y1, c):
        self.px[max(0, y0):max(0, y1 + 1), max(0, x0):max(0, x1 + 1)] = c

    def art(self, x, y, rows, colours):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch in colours:
                    self.dot(x + i, y + j, colours[ch])

    def light(self, amount, colour, steps=(0.16, 0.34, 0.56)):
        """Lifts the picture towards a colour, in a few flat steps with a dithered edge."""
        level = np.clip(np.floor(amount * len(steps) + self.dither), 0, len(steps)).astype(int)
        k = np.array((0,) + steps)[level][..., None]
        self.px = np.round(self.px + (colour - self.px) * k)

    def halo(self, x, y, r, colour, strength=1.0, steps=(0.14, 0.3, 0.5)):
        d = np.hypot(self.xs - x, self.ys - y)
        self.light(np.clip(1 - d / r, 0, 1) * strength, colour, steps)

    def bands(self, top, bottom, colours, soft=0.45):
        """A flat step from colour to colour, with just enough dither between them."""
        v = np.clip((self.ys - top) / (bottom - top), 0, 0.9999) * len(colours)
        i = np.floor(v)
        g = (v - i - (1 - soft)) / soft
        i = np.clip(i + (g > self.dither * 0.999), 0, len(colours) - 1).astype(int)
        rows = (self.ys >= top) & (self.ys < bottom)
        self.px[rows] = np.array(colours)[i][rows]

    def tone(self, x, y, colours, v):
        """The colour that is v of the way along, with a little dither where two of them meet."""
        x, y = int(math.floor(x + 0.5)), int(math.floor(y + 0.5))
        if 0 <= x < self.w and 0 <= y < self.h:
            v = min(0.9999, max(0, v)) * (len(colours) - 1)
            i = int(v)
            self.px[y, x] = colours[i + (v - i > 0.3 + 0.4 * self.dither[y, x])]


# ---- Letters. The name is written with a broad pen that is held at a slant, the way it was once done.

def pen(strokes, wide, high, nib=4):
    """Pulls the nib along every stroke: (x0, y0, x1, y1, ...). Its corner is where the stroke says, the rest lies up and to the right."""
    mask = np.zeros((high + 12, wide + 12), dtype=bool)
    for stroke in strokes:
        points = list(zip(stroke[::2], stroke[1::2]))
        for (x0, y0), (x1, y1) in zip(points, points[1:]):
            n = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 2))
            for i in range(n + 1):
                x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
                for k in range(nib):
                    for thick in (0, 1):
                        mask[int(round(y - k * 0.75)) + 6 + thick, int(round(x + k)) + 6] = True
    return mask[6:6 + high, 6:6 + wide]


# Wide, and then the strokes. Small letters stand between 10 and 26, tall ones reach up to 3.
LETTERS = {
    'T': (21, [(1, 8, 4, 5, 9, 8, 13, 6, 17, 4), (1, 8, 1, 11), (9, 8, 9, 24, 12, 26), (4, 12, 3, 16, 3, 21, 6, 25, 12, 26, 16, 23), (14, 9, 14, 13)]),
    'D': (20, [(1, 7, 4, 5, 10, 8, 15, 12, 15, 21, 11, 25), (4, 9, 4, 24), (1, 25, 4, 24, 9, 26, 12, 25), (9, 11, 9, 21)]),
    'i': (8, [(1, 13, 3, 12), (3, 12, 3, 24, 4, 26), (4, 26, 5, 25), (3, 6, 4, 7)]),
    'l': (8, [(1, 6, 3, 5), (3, 5, 3, 24, 4, 26), (4, 26, 5, 25)]),
    'e': (13, [(2, 14, 2, 23, 6, 26), (2, 14, 6, 11, 9, 14), (9, 14, 9, 16, 4, 20), (6, 26, 9, 23)]),
    'a': (14, [(1, 14, 5, 11, 9, 14), (9, 14, 9, 24, 10, 26, 11, 25), (9, 18, 5, 18, 1, 21, 1, 24, 4, 26, 9, 23)]),
    't': (10, [(3, 7, 3, 23, 5, 26, 8, 24), (0, 13, 7, 12)]),
    'h': (14, [(0, 6, 2, 5), (2, 5, 2, 25, 3, 26), (2, 15, 7, 11, 9, 14, 9, 22, 7, 26, 5, 29)]),
}


def written(text, gap=1, space=8):
    parts, x = [], 0
    for ch in text:
        if ch == ' ':
            x += space
            continue
        wide, strokes = LETTERS[ch]
        parts.append((x, pen(strokes, wide, 32)))
        x += wide + gap
    mask = np.zeros((32, x), dtype=bool)
    for x0, letter in parts:
        mask[:, x0:x0 + letter.shape[1]] |= letter
    cols, rows = np.nonzero(mask.any(0))[0], np.nonzero(mask.any(1))[0]
    return mask[rows[0]:rows[-1] + 1, cols[0]:cols[-1] + 1]


def grown(mask, by):
    out = mask.copy()
    for dx, dy in by:
        out |= np.roll(np.roll(mask, dy, 0), dx, 1)
    return out


def title(c, mid, y, shine):
    """The name. Once a loop the light of the window runs over it."""
    mask = written('Till Death')
    h, w = mask.shape
    x = int(mid - w // 2)
    full = np.zeros((c.h, c.w), dtype=bool)
    full[y:y + h, x:x + w] = mask
    c.px[grown(full, [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (1, -1), (-1, -1), (0, 2), (1, 2), (-1, 2)])] = INK
    c.px[np.roll(full, 1, 0) & ~full] = ROSE_D
    for j in range(h):
        k = j / h
        for i in np.nonzero(full[y + j])[0]:
            base = IVORY[min(3, int(k * 3.4 + c.dither[y + j, i] * 0.5))]
            if not full[y + j - 1, i]:
                base = IVORY[0]
            near = abs(i - x - j * 0.6 - shine)
            c.px[y + j, i] = rgb('ffffff') if near < 2 else mix(base, PALE, 0.75) if near < 5 else base
    return x, x + w


# ---- Sky and far away

def stars(c, f, n, bottom, seed, keep=lambda x, y: True):
    r = random.Random(seed)
    for _ in range(n):
        x, y = r.randrange(c.w), int(r.random() ** 1.3 * bottom)
        phase, speed, size = r.random(), r.choice([1, 1, 2, 3]), r.random()
        if not keep(x, y):
            continue
        v = 0.5 + 0.5 * wave(f, speed, phase)
        tone = rgb('e6d6ff') if size > 0.4 else rgb('ffc2dc')
        c.dot(x, y, tone, 0.8 if v > 0.55 else 0.5 if v > 0.2 else 0.25)
        if size > 0.92 and v > 0.7:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                c.dot(x + dx, y + dy, tone, 0.3)


def haze(c, f, y, seed, tone, strength=0.7):
    """Long veils of light that drift, each exactly once around."""
    t = f / LOOP
    amount = np.zeros((c.h, c.w))
    r = random.Random(seed)
    for n in range(4):
        a, b, at = r.uniform(5, 10), r.choice([1, 2]), r.random()
        mid = y + r.uniform(-9, 9) + a * 0.5 * np.sin(TAU * (c.xs / c.w * b + at)) + 1.5 * math.sin(TAU * (t + at))
        amount = np.maximum(amount, np.clip(1 - np.abs(c.ys - mid) / a, 0, 1) * (0.55 + 0.45 * np.sin(TAU * (c.xs / c.w * r.choice([1, 2]) + at * 3 + t))))
    c.light(amount * strength, tone, (0.12, 0.24, 0.36))


def island(c, x, y, half, tone, lit, plants=()):
    """A piece of the End that hangs in the air."""
    r = random.Random(int(x * 7 + y))
    for i in range(-half, half + 1):
        k = 1 - (abs(i) / (half + 0.5)) ** 1.6
        deep = int(1 + k * half * 0.42 + r.random() * 1.6)
        for j in range(deep):
            c.dot(x + i, y + j, lit if j == 0 else tone)
    for at, high in plants:
        px = x + at
        c.line(px, y - 1, px, y - high, tone)
        for side, up in ((-1, 0.45), (1, 0.62)):
            reach = 2 if high > 6 else 1
            c.line(px, y - high * up, px + side * reach, y - high * up, tone)
            c.line(px + side * reach, y - high * up, px + side * reach, y - high * (up + 0.35), tone)
            c.dot(px + side * reach, y - high * (up + 0.35) - 1, rgb('b48ad0'))
        c.dot(px, y - high - 1, rgb('b48ad0'))


# ---- The cathedral

def lancet(c, x, y0, y1, half, tones):
    """A window with a point. The first of the tones is its light, the second what runs through it."""
    for y in range(y0, y1 + 1):
        wide = min(half, (y - y0) // 1)
        for i in range(-wide, wide + 1):
            c.dot(x + i, y, tones[1] if half > 0 and (i == 0 or (y - y0) % 5 == 4) else tones[0])


def window(c, x, y, r, f):
    """The rose. It breathes, and its petals take turns."""
    breath = 0.5 + 0.5 * wave(f)
    turn = f / LOOP * 8
    for j in range(-r - 1, r + 2):
        for i in range(-r - 1, r + 2):
            d = math.hypot(i, j)
            if d > r + 0.9:
                continue
            a = (math.atan2(j, i) / TAU * 8) % 8
            k = max(0, 1 - min((a - turn) % 8, (turn - a) % 8) / 1.6)
            glow = 0.35 + 0.35 * breath + 0.45 * k
            if d > r - 0.4:
                tone = STONE[6] if i + j > 0 else STONE[5]
            elif d < 1.3:
                tone = PALE if d < 0.6 else mix(ROSE, ROSE_L, breath)
            elif abs(((a + 0.5) % 1) - 0.5) * d * TAU / 8 < 0.45 or abs(d - r * 0.55) < 0.42:
                tone = STONE[1]
            elif d < r * 0.55:
                tone = mix(VIOLET, VIOLET_L, min(1, glow))
            else:
                tone = mix(mix(ROSE_M, ROSE, min(1, glow * 1.6)), ROSE_L, max(0, glow - 0.45) * 1.3)
            c.dot(x + i, y + j, tone)


def cathedral(c, mid, base, f):
    """Two towers and a nave, seen from the front."""
    breath = 0.5 + 0.5 * wave(f)

    def brick(x, y, side):
        course = (y % 3 == 0) or (x + (y // 3 % 2) * 3) % 6 == 0
        v = 2 + side
        return mix(STONE[max(0, min(5, v - (1 if course else 0)))], STONE[5], 0.16)

    # The roof behind, and the buttresses
    for side in (-1, 1):
        for n, (at, top) in enumerate(((31, 30), (35, 22))):
            for y in range(base - top, base + 1):
                for i in range(3):
                    c.dot(mid + side * (at + i), y, STONE[1 + (i == 0)])
            c.dot(mid + side * (at + 1), base - top - 1, STONE[2])
            c.dot(mid + side * (at + 1), base - top - 2, STONE[1])
        for i in range(4):
            c.dot(mid + side * (30 + i), base - 34 + i, STONE[2])
    # The nave with its gable
    for y in range(base - 52, base + 1):
        wide = min(13, (y - base + 52) * 0.62)
        for i in range(-13, 14):
            if abs(i) <= wide:
                c.dot(mid + i, y, brick(mid + i, y, 1))
            if abs(i) <= wide and abs(i) > wide - 1.1 and wide < 13:
                c.dot(mid + i, y, STONE[5] if (y % 2) else STONE[4])
    c.line(mid, base - 57, mid, base - 52, STONE[5])
    c.dot(mid - 1, base - 55, STONE[5])
    c.dot(mid + 1, base - 55, STONE[5])
    # The towers
    for side in (-1, 1):
        tx = mid + side * 21
        for y in range(base - 46, base + 1):
            for i in range(-8, 9):
                near = -side * i
                tone = brick(tx + i, y, 1 if near > 3 else 0 if near > -4 else -1)
                if abs(i) == 8 or abs(i) == 4 and y > base - 44:
                    tone = STONE[4] if near > 0 else STONE[1]
                if (base - y) in (15, 16, 32, 46):
                    tone = STONE[4] if near > -5 else STONE[2]
                c.dot(tx + i, y, tone)
        # A spire on each, with little hooks up its edges
        for y in range(base - 71, base - 46):
            k = (y - (base - 71)) / 25
            wide = 0.4 + 6.6 * k
            for i in range(-8, 9):
                if abs(i) <= wide:
                    near = -side * i
                    c.dot(tx + i, y, SLATE[4] if near > wide * 0.45 else SLATE[3] if near > -wide * 0.2 else SLATE[1])
            if (y - base) % 5 == 0 and k > 0.1:
                c.dot(tx - wide - 1, y, STONE[4])
                c.dot(tx + wide + 1, y, STONE[4])
        c.line(tx, base - 75, tx, base - 71, STONE[5])
        c.dot(tx - 1, base - 74, STONE[5])
        c.dot(tx + 1, base - 74, STONE[5])
        for i in (-8, 8):
            for y in range(4):
                c.dot(tx + i, base - 47 - y, STONE[4 - (y > 2)])
            c.dot(tx + i, base - 51, STONE[5])
        lit = mix(VIOLET_D, VIOLET, 0.35 + 0.5 * breath)
        # The bells hang behind open arches.
        for i in (-3, 3):
            lancet(c, tx + i, base - 43, base - 35, 1, (INK, INK))
        lancet(c, tx, base - 29, base - 20, 1, (lit, STONE[1]))
        lancet(c, tx, base - 11, base - 3, 1, (mix(lit, VIOLET_L, 0.15), STONE[1]))
    # The light on it all, then the rose itself
    c.halo(mid, base - 32, 46, ROSE, 0.55 + 0.35 * breath, (0.08, 0.17, 0.28))
    window(c, mid, base - 32, 9, f)
    # The door, which nobody has ever closed
    for y in range(base - 17, base + 1):
        k = y - base + 17
        wide = min(6, 0.3 + k * 1.05)
        for i in range(-8, 9):
            if abs(i) <= wide:
                warm = 1 - abs(i) / 8 - (0.25 if y < base - 11 else 0)
                c.dot(mid + i, y, GOLD_D if warm > 0.72 else mix(GOLD_D, ROSE_D, 0.45) if warm > 0.45 else ROSE_D)
            elif abs(i) <= wide + 1.2:
                c.dot(mid + i, y, STONE[6])
            elif abs(i) <= wide + 2.2:
                c.dot(mid + i, y, STONE[2])
    c.halo(mid, base - 3, 17, GOLD, 0.65 + 0.12 * wave(f, 5), (0.12, 0.26, 0.42))
    for side in (-1, 1):
        for n in range(3):
            c.dot(mid + side * (2 + n), base - 9 + n, GOLD if (f + n) % 9 > 1 else GOLD_D, 0.5)


def flame(c, x, y, f, at=0, small=False):
    n = (f // 3 + at) % 4
    c.dot(x, y, GOLD_D)
    c.dot(x, y - 1, GOLD if n else PALE)
    if not small:
        c.dot(x, y - 2, PALE if n % 2 else GOLD)
        c.dot(x + (n == 1) - (n == 3), y - 3, GOLD if n != 2 else GOLD_D)


def candles(c, x, base, f, at=0):
    """A stand with three arms."""
    metal = rgb('a07a92')
    c.line(x, base - 11, x, base, metal)
    c.line(x - 2, base, x + 2, base, metal)
    c.line(x - 3, base - 9, x + 3, base - 9, metal)
    c.dot(x, base - 6, STONE[6])
    for i, up in ((-3, 10), (0, 12), (3, 10)):
        c.dot(x + i, base - up, IVORY[2])
        c.dot(x + i, base - up - 1, IVORY[1])
        flame(c, x + i, base - up - 2, f, at + i, True)
    c.halo(x, base - 13, 13 + ((f // 3 + at) % 4 == 1), GOLD, 0.75, (0.1, 0.22, 0.36))


def bat(c, x, y, f, big=True, tone=None):
    """Beats its wings eight times a loop, or as often as it needs to come out even."""
    dark, edge = rgb('130a1c') if tone is None else tone, rgb('4b2f63')
    beat = (f // 2) % 5
    lift = (3, 1, -2, -1, 1)[beat]
    span = 7 if big else 4
    for i in range(1, span + 1):
        k = i / span
        up = lift * k + (1 - abs(k - 0.45) * 2) * 1.2
        for side in (-1, 1):
            c.dot(x + side * i, y - up, dark)
            if i < span and i % 3:
                c.dot(x + side * i, y - up + 1, dark)
    c.dot(x, y, dark)
    c.dot(x, y + 1, dark)
    c.dot(x - 1, y - 1, dark)
    c.dot(x + 1, y - 1, dark)
    if big:
        c.dot(x - 1, y, ROSE)
        c.dot(x + 1, y, ROSE)
        c.dot(x, y + 2, edge)


def petals(c, f, n, seed, top=0, bottom=None, k=0.95):
    """They fall a whole number of times a loop, so nobody sees where it begins."""
    r = random.Random(seed)
    bottom = c.h if bottom is None else bottom
    for _ in range(n):
        x, at, times, sway, phase = r.randrange(c.w), r.random(), r.choice([1, 1, 2]), r.uniform(3, 8), r.random()
        fall = (at + f / LOOP * times) % 1
        y = top - 4 + fall * (bottom - top + 8)
        px = (x + sway * math.sin(TAU * (fall * 2 + phase)) + fall * 14) % c.w
        lit, dim = (ROSE, ROSE_M) if r.random() < 0.7 else (ROSE_L, ROSE)
        turn = int((fall * 8 + phase * 4) % 4)
        shape = (((0, 0, 1), (1, 0, 0), (1, 1, 1)), ((0, 0, 0), (1, 0, 1)), ((0, 0, 0), (0, 1, 1), (1, 1, 0)), ((0, 0, 1), (0, 1, 0)))[turn]
        for i, j, shade in shape:
            c.dot(px + i, y + j, dim if shade else lit, k)


NOTES = (['.##', '.#.', '.#.', '##.', '##.'], ['.####', '.#..#', '.#..#', '##.##', '##.##'], ['.##', '.#.', '##.', '##.'])


def notes(c, f, x, y, n, seed):
    """What comes out of the pipes."""
    r = random.Random(seed)
    for i in range(n):
        at, side = i / n, r.uniform(-9, 9)
        rise = (at + f / LOOP * 2) % 1
        px, py = x + side + 5 * math.sin(TAU * (rise + at)), y - rise * 34
        tone = VIOLET_L if i % 2 else ROSE_L
        k = min(1, rise * 6, (1 - rise) * 3)
        for j, row in enumerate(NOTES[i % 3]):
            for m, ch in enumerate(row):
                if ch == '#':
                    c.dot(px + m, py + j, tone, round(k * 4) / 4 * 0.95)


# ---- The two of them

def along(keys, y):
    """Left and right of a shape in one row, from a few rows that are given."""
    for (y0, l0, r0), (y1, l1, r1) in zip(keys, keys[1:]):
        if y0 <= y <= y1:
            k = (y - y0) / max(1, y1 - y0)
            k = k * k * (3 - 2 * k) * 0.5 + k * 0.5
            return l0 + (l1 - l0) * k, r0 + (r1 - r0) * k
    return None


def shape(c, x, y, keys, colours, light, bend=lambda j: 0.0, edge=True, rim=None):
    """Fills a shape row by row. light(u, j) says how bright it is, u running from -1 on the left to 1 on the right."""
    for j in range(int(keys[0][0]), int(keys[-1][0]) + 1):
        span = along(keys, j)
        if span is None:
            continue
        b = bend(j)
        lo, hi = int(math.floor(span[0] + b + 0.5)), int(math.floor(span[1] + b + 0.5))
        for i in range(lo, hi + 1):
            u = 0 if hi == lo else (i - lo) / (hi - lo) * 2 - 1
            c.tone(x + i, y + j, colours, light(u, j))
        if rim is not None:
            side, tone = rim
            c.dot(x + (hi if side > 0 else lo), y + j, tone)
            if j % 3:
                c.dot(x + (hi - 1 if side > 0 else lo + 1), y + j, tone, 0.35)
        if edge:
            c.dot(x + lo - 1, y + j, INK)
            c.dot(x + hi + 1, y + j, INK)


def limb(c, points, colours, facing):
    """Sleeves: (x, y, half as wide). Lit on the side it faces."""
    cover = {}
    for (x0, y0, w0), (x1, y1, w1) in zip(points, points[1:]):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1)) * 3
        for i in range(n + 1):
            k = i / n
            cx, cy, w = x0 + (x1 - x0) * k, y0 + (y1 - y0) * k, w0 + (w1 - w0) * k
            for a in range(-4, 5):
                for b in range(-4, 5):
                    if math.hypot(a, b) <= w:
                        p = (int(math.floor(cx + 0.5)) + a, int(math.floor(cy + 0.5)) + b)
                        cover[p] = max(cover.get(p, -9), facing * a / max(w, 1) - 0.25 * b / max(w, 1))
    for px, py in cover:
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (px + a, py + b) not in cover:
                c.dot(px + a, py + b, INK)
    for (px, py), v in cover.items():
        c.tone(px, py, colours, 0.42 + 0.42 * v)


WIDOW_FACE = [
    '..2333332..',
    '.233333333.',
    '22333333333',
    '2bbb333bbb3',
    '23333333333',
    '3vvv333vvv3',
    'LLLL333LLLL',
    '2wiI332wiI3',
    '22ee332eee3',
    '22333323333',
    '.223332333.',
    '.22223333m.',
    '.122RRR332.',
    '..122r233..',
    '...122232..',
    '....1122...',
]


def widow(c, x, y, f, scythe=True):
    """Lit from the right. y is the top of her head."""
    sway, breath = wave(f), wave(f, 2)
    drift = lambda j: sway * max(0, j - 14) / 26

    # The veil, behind everything. Lace: one can see through it.
    keys = [(-2, -5, 5), (4, -10, 10), (16, -12, 12), (34, -15, 14), (62, -20, 19)]
    for j in range(-2, 63):
        lo, hi = along(keys, j)
        b = 1.6 * sway * max(0, j - 6) / 50
        for i in range(int(round(lo + b)), int(round(hi + b)) + 1):
            rim = min(i - lo - b, hi + b - i)
            hem = 62 - j - (1.5 + 1.5 * math.cos(i * 1.05))
            if hem < 0:
                continue
            if rim < 1.2 or hem < 1.4:
                c.dot(x + i, y + j, GOWN[5], 0.8)
            elif (i + j) % 4 == 0 and (i - j) % 4 == 0:
                c.dot(x + i, y + j, GOWN[4], 0.85)
            else:
                c.dot(x + i, y + j, GOWN[1], 0.62)
    # Hair down her back
    shape(c, x, y, [(3, -8, 8), (14, -9, 9), (30, -9, 9), (42, -8, 8), (47, -5, 5)], HAIR_W, lambda u, j: 0.2 + 0.25 * max(0, u) + 0.25 * (math.sin(u * 9 + j * 0.05) > 0.55), drift)

    if scythe:
        pole(c, x - 17, y - 6, 88, f)

    # The gown: a bell with folds in it
    def fold(u, j):
        k = (j - 41) / 41
        deep = math.sin(u * (4.2 + 2.2 * k) * 1.55 + 0.7 + sway * 0.35 * k)
        return 0.34 + 0.2 * u + 0.26 * deep * min(1, k * 2.4 + 0.25) - 0.08 * k
    shape(c, x, y, [(39, -5, 5), (44, -8, 8), (52, -10.5, 10.5), (64, -14, 14), (74, -18, 19), (82, -23, 25)], GOWN, fold, lambda j: 0.8 * sway * max(0, j - 50) / 32, rim=(1, RIM))
    # An overskirt that opens in front, with a border of lace
    for j in range(45, 83):
        k = (j - 45) / 37
        wide = 1.2 + 9.5 * k ** 1.25
        for i in range(int(-wide), int(wide) + 1):
            c.tone(x + i + 0.56 * sway * k, y + j, BLOOD, 0.42 + 0.3 * math.sin(i * 1.15 + 0.6 + sway * 0.3) * min(1, k * 3) + 0.12 * i / wide - 0.1 * k)
        for side in (-1, 1):
            e = side * (1.2 + 9.5 * k ** 1.25) + 0.8 * sway * k * 0.7
            c.dot(x + e, y + j, GOWN[6] if side > 0 else GOWN[5])
            if j % 2 == 0:
                c.dot(x + e - side, y + j, GOWN[5] if side > 0 else GOWN[4])
    for i in range(-23, 27):
        c.dot(x + i + 0.8 * sway, y + 82 - (abs(i) % 4 == 1), GOWN[5] if i % 2 else GOWN[3])
    for i in range(-20, 24, 6):
        for a, b, tone in ((0, 0, ROSE_M), (1, 0, ROSE_D), (0, -1, ROSE), (1, -1, ROSE_M)):
            c.dot(x + i + a + 0.8 * sway, y + 80 + b, tone)

    # Bodice. A natural figure in a dress that is closed up to the throat with lace.
    shape(c, x, y, [(19, -2, 2), (23, -3, 3)], SKIN_W, lambda u, j: 0.42 + 0.3 * u, edge=False)
    bust = lambda u, j: 0.36 + 0.18 * u + (0.44 * math.exp(-((abs(u) - 0.43) / 0.27) ** 2 - ((j - 29.5) / 2.6) ** 2)) - (0.26 if j in (33, 34) and abs(u) < 0.8 else 0) - (0.12 if abs(u) < 0.1 and 27 < j < 33 else 0)
    shape(c, x, y, [(23, -5, 5), (25, -7, 7), (29, -7.4, 7.4), (32, -7.2, 7.2), (35, -5.4, 5.4), (39, -4.4, 4.4), (42, -5.6, 5.6)], GOWN, bust, rim=(1, GOWN[6]))
    for j in range(23, 28):
        wide = 4.4 - (j - 23) * 0.35 + (0.8 if j > 24 else 0)
        for i in range(-5, 6):
            if abs(i) <= wide - (1 if j == 27 and i % 5 == 0 else 0):
                c.dot(x + i, y + j, SKIN_W[1 + (i > 0)] if (i + j) % 2 else GOWN[3])
    for i in range(-6, 7):
        c.dot(x + i, y + 28 - (abs(abs(i) - 3) < 2), GOWN[6] if i % 2 else GOWN[4])
    for i in range(-3, 4):
        c.dot(x + i, y + 22, GOWN[1])
        c.dot(x + i, y + 21, GOWN[1] if i % 2 else GOWN[4])
    c.dot(x, y + 23, ROSE)
    c.dot(x, y + 24, ROSE_D)
    for j in range(34, 41, 2):
        c.dot(x - 1, y + j, GOWN[5])
        c.dot(x + 1, y + j, GOWN[5])
        c.dot(x, y + j + 1, GOWN[4])
    c.line(x - 5, y + 41, x + 5, y + 41, ROSE_D)
    c.dot(x, y + 41, ROSE)

    # Arms: one holds the scythe, the other rests on her hip.
    hand = (x - 17, y + 34)
    limb(c, [(x - 7, y + 26, 2.4), (x - 10, y + 33, 2.1), (x - 12, y + 38, 1.9), (hand[0] + 2, hand[1] + 1, 1.5)], GOWN, 1)
    limb(c, [(x + 7, y + 26, 2.4), (x + 11, y + 33, 2.1), (x + 13, y + 37, 1.9), (x + 9, y + 42, 1.5)], GOWN, 1)
    for i, j in ((9, 41), (10, 42), (11, 40), (9, 43)):
        c.dot(x + i, y + j, GOWN[6] if (i + j) % 2 else GOWN[4])
    for i, j, t in ((7, 43, 3), (6, 44, 3), (7, 44, 2), (6, 45, 2), (8, 43, 3), (5, 45, 1)):
        c.dot(x + i, y + j, SKIN_W[t])
    for i, j, t in ((2, 1, 5), (3, 2, 6), (3, 0, 4)):
        c.dot(hand[0] + i, hand[1] + j, GOWN[t])
    if scythe:
        for i, j, t in ((-1, -1, 2), (0, -1, 3), (1, -1, 3), (-1, 0, 2), (0, 0, 3), (1, 0, 3), (-1, 1, 1), (0, 1, 2), (1, 1, 2)):
            c.dot(hand[0] + i, hand[1] + j, SKIN_W[t])

    # Her head
    shape(c, x, y, [(0, -5, 5), (3, -8, 8), (12, -8, 8), (18, -7, 7)], HAIR_W, lambda u, j: 0.25 + 0.2 * u, edge=False)
    blink = f % LOOP in (30, 31, 32)
    tones = {str(i): SKIN_W[i] for i in range(4)} | {'b': mix(HAIR_W[3], SKIN_W[1], 0.35), 'L': INK, 'v': mix(SKIN_W[2], VIOLET_D, 0.3), 'e': SKIN_W[1], 'w': rgb('fffafa'), 'i': rgb('ff6a8e'), 'I': rgb('8e1638'), 'R': rgb('8e1638'), 'Q': rgb('5c0c26'), 'r': rgb('d23a5e'), 's': rgb('a82848'), 'm': HAIR_W[2]}
    if blink:
        tones |= {'w': INK, 'i': INK, 'I': INK, 'L': tones['v'], 'e': SKIN_W[2]}
    c.art(x - 5, y + 3, WIDOW_FACE, tones)
    # Hair that falls past her face, parted in the middle
    for j in range(1, 44):
        for side in (-1, 1):
            inner = 0.5 + min(5.2, max(0, j - 2) ** 0.8 * 1.02) if j < 10 else 5.6 + 0.4 * math.sin(j * 0.2) if j < 22 else 5.6 + (j - 22) * 0.04
            outer = min(8.2, 3 + j * 1.1) if j < 22 else 8.6 - max(0, j - 34) * 0.26
            for i in range(int(math.ceil(inner)), int(outer) + 1):
                strand = (i * 2 + side + j // 9) % 5 == 0
                b = drift(j) * 0.8
                c.dot(x + side * i + b, y + j, HAIR_W[4] if strand and side > 0 and 5 < j < 34 else HAIR_W[3] if strand else HAIR_W[2 if side > 0 else 1])
    # The crown: silver, with pearls, and a rose at the side
    for i in range(-7, 8):
        c.dot(x + i, y + 2 - (abs(i) < 5) - (abs(i) < 2), SILVER[2] if i > 1 else SILVER[1])
        c.dot(x + i, y + 3 - (abs(i) < 5) - (abs(i) < 2), INK)
    for i, high in ((-6, 3), (-3, 5), (0, 7), (3, 5), (6, 3)):
        top = 1 - (abs(i) < 5) - (abs(i) < 2)
        for j in range(high):
            c.dot(x + i, y + top - j, SILVER[2 if i > 0 else 1])
        c.dot(x + i, y + top - high, SILVER[3])
        if i:
            for a in (-1, 1):
                c.dot(x + i + a, y + top, SILVER[1])
    c.dot(x, y - 1, ROSE)
    c.dot(x, y - 2, ROSE_L)
    for j, row in enumerate(('.rl.', 'mrrl', 'dmrm', '.dm.')):
        for i, ch in enumerate(row):
            if ch != '.':
                c.dot(x + 6 + i, y + 1 + j, {'l': ROSE_L, 'r': ROSE, 'm': ROSE_M, 'd': ROSE_D}[ch])
    if f % LOOP in (56, 57, 58, 59):
        for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            c.dot(x + a, y - 7 + b, PALE)


def pole(c, x, top, high, f):
    """The scythe. Every now and then its edge catches the light."""
    for j in range(high + 1):
        c.dot(x, top + j, rgb('4a323a') if j % 11 else SILVER[1])
        c.dot(x + 1, top + j, rgb('80596a') if j % 11 else SILVER[3])
        c.dot(x - 1, top + j, INK)
        c.dot(x + 2, top + j, INK)
    shine = (f / LOOP * 2 % 1) * 60 - 16
    for i in range(0, 27):
        k = i / 26
        upper = top + 1 - 3.2 * math.sin(k * math.pi * 0.62) + 15 * k ** 2.3
        lower = upper + 6.4 * (1 - k) ** 0.75
        for y in range(int(round(upper)), int(round(lower)) + 1):
            edge = y >= int(round(lower)) - 0
            back = y == int(round(upper))
            tone = SILVER[3] if edge else SILVER[0] if back else rgb('8a84a0') if (y - upper) < 2.6 else SILVER[2]
            if abs(i - shine) < 2 and not back:
                tone = rgb('ffffff')
            c.dot(x - 1 - i, y, tone)
        c.dot(x - 1 - i, round(upper) - 1, INK)
        c.dot(x - 1 - i, round(lower) + 1, INK)
    for j in range(-1, 5):
        c.dot(x, top + j, SILVER[1])
        c.dot(x + 1, top + j, SILVER[2])
    c.dot(x, top + 2, ROSE)
    c.dot(x + 1, top + 2, ROSE_L)


ORGANIST_FACE = [
    '..3333322..',
    '.333333332.',
    '33333333332',
    '33333333332',
    '33333333332',
    'L333333332L',
    '3LLL333LLL2',
    '3HiI333HiI2',
    '3iiI333iiI2',
    'p3ww333ww3p',
    '.pp33233pp.',
    '.331333132.',
    '.333RRR322.',
    '..333r322..',
    '...33222...',
    '....211....',
]


def organist(c, x, y, f):
    """Lit from the left. y is the top of her head."""
    sway = wave(f, 1, 0.3)
    drift = lambda j: sway * max(0, j - 16) / 22
    # Long waves down her back
    shape(c, x, y, [(3, -8, 8), (12, -10, 10), (24, -11, 11), (36, -11, 11), (46, -9, 9), (51, -5, 5)], HAIR_O,
          lambda u, j: 0.30 - 0.16 * u + 0.2 * math.sin(u * 7 + 0.35 * math.sin(j * 0.45) * 3), lambda j: drift(j) + 0.8 * math.sin(j * 0.42))
    # Legs in striped stockings, and boots
    for side in (-1, 1):
        for j in range(56, 77):
            half = 2.4 if j < 63 else 2.0 if j < 69 else 2.4
            for i in range(-3, 4):
                if abs(i) > half:
                    continue
                px, py = x + side * 4 + i, y + j
                if j < 69:
                    dark = (j // 2) % 2 == 0
                    tone = (GOWN[2] if i > 0 else GOWN[3]) if dark else (HAIR_O[2] if i > 0 else HAIR_O[3])
                else:
                    tone = GOWN[4] if i < -1 else GOWN[1] if i > 0 else GOWN[2]
                    if i == 0 and j % 2 == 0 and j < 75:
                        tone = STONE[6]
                c.dot(px, py, tone)
            c.dot(x + side * 4 - int(half) - 1, y + j, INK)
            c.dot(x + side * 4 + int(half) + 1, y + j, INK)
        for i in range(-3, 4):
            c.dot(x + side * 4 + i + side * 0.6, y + 76, GOWN[3] if i < 0 else GOWN[1])
            c.dot(x + side * 4 + i + side * 0.6, y + 77, INK)
    # Three layers of skirt, each with a frill
    swing = 0.7 * sway
    for top, bottom, w0, w1 in ((50, 60, 11, 16.5), (45, 54, 8, 13.5), (39, 47, 5, 10)):
        shape(c, x, y, [(top, -w0, w0), (bottom, -w1, w1)], GOWN, lambda u, j, top=top, bottom=bottom: 0.34 - 0.2 * u + 0.2 * math.sin(u * 9 + top) * (j - top) / (bottom - top), lambda j: swing * (j - 39) / 20, rim=(-1, RIM))
        for i in range(-int(w1) - 1, int(w1) + 2):
            b = swing * (bottom - 39) / 20
            c.dot(x + i + b, y + bottom + (i % 3 == 1), HAIR_O[4] if i < 0 and i % 3 != 1 else HAIR_O[3] if i % 3 != 1 else HAIR_O[2])
            c.dot(x + i + b, y + bottom + 1 + (i % 3 == 1), INK)
    # Bodice with a laced front
    shape(c, x, y, [(19, -2, 2), (23, -3, 3)], SKIN_O, lambda u, j: 0.5 - 0.3 * u, edge=False)
    bust = lambda u, j: 0.38 - 0.18 * u + (0.44 * math.exp(-((abs(u) - 0.43) / 0.27) ** 2 - ((j - 29.5) / 2.4) ** 2)) - (0.26 if j in (33, 34) and abs(u) < 0.8 else 0) - (0.12 if abs(u) < 0.1 and 27 < j < 33 else 0)
    shape(c, x, y, [(23, -5, 5), (25, -6.6, 6.6), (29, -7, 7), (32, -6.8, 6.8), (35, -5, 5), (38, -4.2, 4.2), (40, -5, 5)], GOWN, bust, rim=(-1, GOWN[6]))
    # A white collar with a brooch
    for j, wide in ((23, 4), (24, 5), (25, 5), (26, 3)):
        for i in range(-wide, wide + 1):
            if j < 25 or abs(i) > (1 if j == 25 else 1.5):
                c.dot(x + i, y + j, IVORY[1] if i < 1 else IVORY[2])
    c.dot(x, y + 25, VIOLET_L)
    c.dot(x, y + 26, VIOLET)
    c.dot(x - 1, y + 25, GOLD_D)
    c.dot(x + 1, y + 25, GOLD_D)
    for i in range(-2, 3):
        c.dot(x + i, y + 21, GOWN[1])
    for j in range(31, 39, 2):
        c.dot(x - 1, y + j, HAIR_O[4])
        c.dot(x + 1, y + j, HAIR_O[3])
        c.dot(x, y + j + 1, HAIR_O[3])
    c.line(x - 5, y + 39, x + 5, y + 39, HAIR_O[2])
    # One hand holds a rose that somebody has given her. The other is on the keys.
    beat = 0.8 * wave(f, 2)
    hx, hy = x - 13, y + 32 + beat
    limb(c, [(x - 6, y + 27, 2.2), (x - 9, y + 34, 1.8), (x - 11, y + 37, 1.7), (hx + 1, hy + 3, 1.4)], GOWN, -1)
    limb(c, [(x + 6, y + 27, 2.2), (x + 11, y + 34, 1.8), (x + 14, y + 38, 1.6), (x + 19, y + 39, 1.3)], GOWN, -1)
    for side in (-1, 1):
        limb(c, [(x + side * 6.4, y + 26, 2.9), (x + side * 7.4, y + 28, 2.7)], GOWN[1:], -1)
    for j in range(8):
        c.dot(hx - 1 - j * 0.2, hy + 1 - j, rgb('4c7a50') if j % 3 else rgb('2f5238'))
    c.dot(hx + 1, hy - 4, rgb('5f9460'))
    for j, row in enumerate(('.rl.', 'rmlr', 'mrrm', '.dm.')):
        for i, ch in enumerate(row):
            if ch != '.':
                c.dot(hx - 4 + i, hy - 10 + j, {'l': ROSE_L, 'r': ROSE, 'm': ROSE_M, 'd': ROSE_D}[ch])
    for i, j, t in ((-1, 0, 3), (0, 0, 3), (1, 0, 2), (-1, 1, 3), (0, 1, 3), (1, 1, 2), (0, 2, 2)):
        c.dot(hx + i, hy + j, SKIN_O[t])
    for i, j in ((-1, 3), (1, 3), (2, 4), (0, 4)):
        c.dot(hx + i, hy + j, IVORY[1])
    press = 1 if f % 10 < 5 else 0
    for i, j, t in ((21, 39, 3), (22, 39, 3), (23, 39 + press, 2), (22, 40, 2), (24, 40 + press, 2), (21, 40, 1)):
        c.dot(x + i, y + j, SKIN_O[t])
    for i, j in ((19, 38), (20, 39), (19, 40), (20, 41)):
        c.dot(x + i, y + j, IVORY[1])

    # Her head
    shape(c, x, y, [(0, -5, 5), (3, -8, 8), (12, -8, 8), (18, -7, 7)], HAIR_O, lambda u, j: 0.42 - 0.22 * u, edge=False)
    blink = f % LOOP in (12, 13, 14, 62, 63)
    tones = {str(i): SKIN_O[i] for i in range(4)} | {'L': INK, 'w': rgb('fff4f0'), 'H': rgb('ffffff'), 'i': rgb('9a63ea'), 'I': rgb('3d1f7a'), 'R': rgb('7a2453'), 'Q': rgb('4c1236'), 'r': rgb('c25a8c'), 's': rgb('a84a7c'), 'p': rgb('f0aeb4')}
    if blink:
        tones |= {'H': SKIN_O[3], 'w': SKIN_O[3], 'i': INK, 'I': INK, 'L': SKIN_O[2]}
    c.art(x - 5, y + 3, ORGANIST_FACE, tones)
    # A straight fringe, and waves down either side
    for i in range(-7, 8):
        low = 8 if abs(i) < 6 else 13
        for j in range(1 if abs(i) < 6 else 3, low + (i % 3 == 0)):
            v = 0.62 - i * 0.035 - (0.25 if (i + 9) % 4 == 0 else 0) + (0.2 if j in (3, 4) and i < 4 else 0) - 0.02 * j
            c.tone(x + i, y + j, HAIR_O, v)
    for j in range(9, 48):
        for side in (-1, 1):
            b = drift(j) + 1.1 * math.sin(j * 0.42 + side) * min(1, (j - 9) / 8)
            inner = 6 if j < 20 else 6 + 0.4 * math.sin(j * 0.4)
            outer = 9 + min(1.5, (j - 9) * 0.1) - max(0, j - 38) * 0.32
            for i in range(int(math.ceil(inner)), int(outer) + 1):
                v = 0.55 - side * 0.12 - 0.13 * (i - 6) * side - (0.2 if (i + j // 6) % 3 == 0 else 0)
                c.tone(x + side * i + b, y + j, HAIR_O, v)
            c.dot(x + side * (int(outer) + 1) + b, y + j, INK)
    # A very small hat
    for j in range(8):
        lean = -j * 0.35
        wide = 4 if j == 7 else 2
        for i in range(-wide, wide + 1):
            tone = HAIR_O[3] if j in (5, 6) else GOWN[4] if i < 0 else GOWN[1]
            c.dot(x + 5 + i - lean, y - 6 + j + (i > 1 and j == 7) * 0, tone)
        c.dot(x + 5 - wide - 1 - lean, y - 6 + j, INK)
        c.dot(x + 5 + wide + 1 - lean, y - 6 + j, INK)
    for i in range(-2, 3):
        c.dot(x + 5 + i, y - 7, INK)
    for i, j, t in ((0, 0, HAIR_O[4]), (1, 0, HAIR_O[3]), (0, -1, IVORY[1]), (1, 1, HAIR_O[1]), (-1, 0, VIOLET_L), (0, 1, HAIR_O[3]), (2, 1, rgb('3f6a48'))):
        c.dot(x + 3 + i, y - 0 + j, t)


# ---- What she plays

def pipes(c, x0, count, base, f, tall):
    """One of them sounds at a time, and one can see which."""
    now = int(f / LOOP * count) % count
    order = [(n * 3 + 1) % count for n in range(count)]
    lights = []
    for n in range(count):
        x = x0 + n * 7
        top = base - tall[n % len(tall)]
        on = order[now] == n
        k = (f / LOOP * count) % 1
        glow = min(1, k * 6, (1 - k) * 4) if on else 0
        for y in range(top, base + 1):
            for i in range(6):
                metal = ramp('3a2c4c 7a6a86 d4c3cf 9d8a9f 6a5872 362845')[i]
                if y == top or y == top + 1:
                    metal = mix(metal, INK, 0.45 if y == top else 0.2)
                if y == base - 9 or y == base - 10:
                    metal = INK if 0 < i < 5 else metal
                if y > base - 6 and (i == 0 or i == 5):
                    continue
                c.dot(x + i, y, mix(metal, (ROSE_L if i in (2, 3) else ROSE), 0.85 * glow) if glow else metal)
            c.dot(x - 1, y, INK, 0.7)
        if glow:
            lights.append((x + 2.5, top, glow))
    for x, top, glow in lights:
        c.halo(x, (top + base) / 2, 22, ROSE, 0.9 * glow, (0.12, 0.26, 0.42))
        c.halo(x, top - 2, 10, ROSE_L, glow, (0.2, 0.45, 0.75))


def console(c, x, base, f):
    """Two rows of keys and a lot of dark wood."""
    wood = ramp('1a0e1c 2c1829 43243a 5f364c 83506a')
    for y in range(base - 33, base + 1):
        for i in range(0, 40):
            if y < base - 27 and i < 5:
                continue
            panel = (i % 13 in (2, 11) or y in (base - 3, base - 18)) and y > base - 19
            c.dot(x + i, y, wood[4] if y == base - 33 or (i == 0 and y > base - 24) else wood[1] if panel else wood[2] if (i + y // 7) % 5 else wood[3])
    for row, y in enumerate((base - 23, base - 27)):
        for i in range(-3 + row * 2, 40):
            key = i % 2 == 0
            down = (i * 7 + f // 5) % 17 == 0
            c.dot(x + i, y, IVORY[2] if down else IVORY[0] if key else IVORY[1])
            c.dot(x + i, y + 1, IVORY[3])
            c.dot(x + i, y + 2, wood[0])
            if i % 5 in (1, 3):
                c.dot(x + i, y - 1, INK)
    flame(c, x + 9, base - 36, f, 1)
    c.dot(x + 9, base - 35, IVORY[1])
    c.dot(x + 9, base - 34, IVORY[2])
    # The page she has long known by heart
    for j in range(7):
        for i in range(10):
            c.dot(x + 17 + i, base - 40 + j, IVORY[3] if j in (2, 4) and i not in (0, 5, 9) else INK if (i * 3 + j) % 11 == 0 and j in (1, 3, 5) else IVORY[1] if i != 5 else IVORY[2])


# ---- The banner

def ground(x):
    return 99 + round(1.4 * math.sin(x / 19.0 + 2) + 0.9 * math.sin(x / 7.0) + 2.2 * (abs(x - 128) / 128) ** 2 * 2)


def banner(f):
    c = Canvas(256, 120)
    n = int(f)
    c.bands(0, 112, SKY, 0.6)
    haze(c, f, 60, 5, rgb('a24fb4'), 0.9)
    haze(c, f, 30, 9, rgb('5b3aa0'), 0.7)
    stars(c, f, 170, 84, 3)
    island(c, 20, 86, 13, SKY[4], LAND[3], ((-5, 9), (4, 6)))
    island(c, 84, 74, 8, SKY[4], LAND[2], ((-2, 6),))
    island(c, 173, 80, 9, SKY[4], LAND[2], ((3, 7), (-4, 5)))
    c.halo(128, 66, 62, rgb('c25aa8'), 0.75, (0.12, 0.26, 0.4))
    c.halo(128, 70, 40, rgb('ff9cc4'), 0.5, (0.1, 0.2, 0.3))
    # The hill it stands on
    for x in range(c.w):
        g = ground(x)
        for y in range(g, c.h):
            up = y - g
            far = abs(x - 128) / 128
            v = 0.86 - up * 0.035 - far * 0.42 + 0.1 * math.sin(x * 0.9 + y * 2.1) - (0.14 if (x * 13 + y * 29) % 23 < 3 else 0)
            c.tone(x, y, LAND, v + (0.12 if up == 0 else 0))
    # A path of tiles, up to the door
    for y in range(97, c.h):
        k = (y - 97) / 22
        half = 6 + 22 * k ** 1.15
        for x in range(int(128 - half), int(128 + half) + 1):
            u = (x - 128) / half
            tile = (int(math.floor(u * 3 + 30)) + int(2.6 * math.log(1 + (y - 96) * 1.4) * 1.5)) % 2
            c.dot(x, y, mix(STONE[4 if tile else 2], ROSE_M, max(0, 0.34 - 0.3 * k)))
            if abs(x - 128) > half - 1:
                c.dot(x, y, STONE[5])
    cathedral(c, 128, 98, n)
    for x, base, at in ((103, 107, 0), (153, 107, 2), (91, 115, 1), (165, 115, 3)):
        candles(c, x, base, n, at)
    for at, x, y, wide, high, big in ((0.0, 92, 44, 10, 6, True), (0.45, 170, 50, 12, 7, True), (0.2, 128, 38, 38, 4, False), (0.7, 128, 42, 46, 7, False), (0.55, 74, 62, 8, 5, False)):
        bat(c, x + wide * math.cos(TAU * (f / LOOP + at)), y + high * math.sin(TAU * (f / LOOP * 2 + at)), n + int(at * 10), big)
    petals(c, f, 16, 4, 30)

    # The organ, half in the picture
    pipes(c, 214, 6, 92, f, (42, 52, 62, 66, 60, 52))
    console(c, 216, 116, n)
    notes(c, f, 226, 44, 5, 2)
    c.halo(52, 118, 34, ROSE_D, 0.5, (0.1, 0.2, 0.3))
    widow(c, 50, 33, n)
    organist(c, 192, 39, n)
    petals(c, f, 9, 12, 10)
    title(c, 128, 5, -30 + 260 * min(1, max(0, (f / LOOP - 0.12) * 2.6)))
    return c.px


# ---- The logo: the two of them, in the frame of the window

def logo(f, size=80):
    c = Canvas(size, size)
    t = f / LOOP
    mid = (size - 1) / 2
    d, a = np.hypot(c.xs - mid, c.ys - mid), np.arctan2(c.ys - mid, c.xs - mid)
    # The glass behind them. Its light goes around once a loop.
    glass = ramp('2a1440 45206a 6b3398 9a4fc4 c884ea')
    rose = ramp('4a1236 7a1c4a b03064 e0527e ff94ae')
    part = (a / TAU * 12) % 12
    sector = np.floor(part).astype(int) % 12
    for n in range(12):
        near = max(0, math.cos(TAU * (n / 12 - t)))
        here = (sector == n) & (d < 31)
        v = np.clip(0.34 + 0.5 * near + 0.3 * (1 - d / 31), 0, 0.999) * 4
        i = np.floor(v)
        i = np.clip(i + (v - i > 0.3 + 0.4 * c.dither), 0, 4).astype(int)
        c.px[here] = np.array(rose if n % 2 else glass)[i][here]
    lead = (d < 31) & ((np.abs(((part + 0.5) % 1) - 0.5) * d * TAU / 12 < 0.62) | (np.abs(d - 21) < 0.6))
    c.px[lead] = STONE[0]
    c.halo(mid, 26, 26, ROSE_L, 0.55 + 0.15 * wave(f), (0.08, 0.18, 0.3))
    widow(c, 27, 21, f, False)
    organist(c, 54, 24, f)
    # Towards the frame they are lost in the dark.
    c.light(np.clip((c.ys - 52) / 34, 0, 1) * 0.8, GOWN[1], (0.2, 0.42, 0.62))
    petals(c, f, 7, 6, 8)
    # The frame, hewn from the same brick as the church
    lit = -(c.xs - mid) - (c.ys - mid)
    ring = (d > 30.6) & (d <= 39.6)
    stone = np.array(ramp('2a1c3a 43305a 63497c 8b6c9e'))
    tone = np.clip(np.floor((lit / 58 + 0.5) * 3.4 + (c.dither - 0.5) * 0.8), 0, 3).astype(int)
    c.px[ring] = stone[tone][ring]
    c.px[ring & (np.abs(((a / TAU * 24 + 0.5) % 1) - 0.5) * d * TAU / 24 < 0.5)] = STONE[1]
    c.px[(d > 30.6) & (d <= 31.8)] = STONE[1]
    c.px[(d > 38.6) & (d <= 39.6)] = INK
    c.px[(d > 29.4) & (d <= 30.6)] = INK
    gleam = ring & (d > 36.8) & (d <= 38.6) & (np.cos(a - TAU * t) > 0.93)
    c.px[gleam] = rgb('e6cdf0')
    for n in range(8):
        b = TAU * (n + 0.5) / 8
        bx, by = mid + math.cos(b) * 35.2, mid + math.sin(b) * 35.2
        glow = max(0, math.cos(b - TAU * t)) ** 3
        near = np.hypot(c.xs - bx, c.ys - by)
        c.px[near < 4.4] = INK
        c.px[near < 3.5] = mix(ROSE_M if n % 2 else VIOLET_D, ROSE if n % 2 else VIOLET, glow)
        c.px[(near < 3.5) & (c.xs + c.ys < bx + by - 0.4)] = mix(ROSE if n % 2 else VIOLET, ROSE_L if n % 2 else VIOLET_L, glow)
        c.dot(bx - 1, by - 1, PALE if glow > 0.6 else ROSE_L if n % 2 else VIOLET_L)
    return c.px


def seal(size=80):
    ys, xs = np.mgrid[0:size, 0:size]
    return (np.hypot(xs - (size - 1) / 2, ys - (size - 1) / 2) <= 39.6).astype(np.uint8) * 255


# ---- Headings: a strip of the same night, with something from the mod at either end

SMALL = {
    'A': ['..###..', '..###..', '.##.##.', '.##.##.', '.##.##.', '##...##', '#######', '##...##', '##...##'],
    'B': ['######.', '##...##', '##...##', '##...##', '######.', '##...##', '##...##', '##...##', '######.'],
    'C': ['.#####.', '##...##', '##.....', '##.....', '##.....', '##.....', '##.....', '##...##', '.#####.'],
    'D': ['#####..', '##..##.', '##...##', '##...##', '##...##', '##...##', '##...##', '##..##.', '#####..'],
    'E': ['######', '##....', '##....', '##....', '#####.', '##....', '##....', '##....', '######'],
    'F': ['######', '##....', '##....', '##....', '#####.', '##....', '##....', '##....', '##....'],
    'G': ['.#####.', '##...##', '##.....', '##.....', '##.####', '##...##', '##...##', '##...##', '.#####.'],
    'H': ['##...##', '##...##', '##...##', '##...##', '#######', '##...##', '##...##', '##...##', '##...##'],
    'I': ['####', '.##.', '.##.', '.##.', '.##.', '.##.', '.##.', '.##.', '####'],
    'L': ['##....', '##....', '##....', '##....', '##....', '##....', '##....', '##....', '######'],
    'M': ['##....##', '###..###', '########', '##.##.##', '##.##.##', '##....##', '##....##', '##....##', '##....##'],
    'N': ['##...##', '###..##', '###..##', '####.##', '##.#.##', '##.####', '##..###', '##..###', '##...##'],
    'O': ['.#####.', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '.#####.'],
    'P': ['######.', '##...##', '##...##', '##...##', '######.', '##.....', '##.....', '##.....', '##.....'],
    'Q': ['.#####.', '##...##', '##...##', '##...##', '##...##', '##...##', '##.#.##', '##..##.', '.###.##'],
    'R': ['######.', '##...##', '##...##', '##...##', '######.', '##.##..', '##..##.', '##...##', '##...##'],
    'S': ['.#####.', '##...##', '##.....', '###....', '.#####.', '....###', '.....##', '##...##', '.#####.'],
    'T': ['########', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...', '...##...'],
    'U': ['##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '##...##', '.#####.'],
    'V': ['##...##', '##...##', '##...##', '##...##', '.##.##.', '.##.##.', '.##.##.', '..###..', '..###..'],
    'W': ['##....##', '##....##', '##....##', '##....##', '##.##.##', '##.##.##', '########', '###..###', '##....##'],
    'Y': ['##...##', '##...##', '.##.##.', '.##.##.', '..###..', '..###..', '..###..', '..###..', '..###..'],
}

COLOURS = {
    'k': INK, 'p': GOWN[4], 'P': GOWN[6], 'd': ROSE_D, 'm': ROSE_M, 'r': ROSE, 'l': ROSE_L, 'v': VIOLET_D, 'V': VIOLET, 'W': VIOLET_L,
    'g': rgb('a8562f'), 'G': GOLD_D, 'y': GOLD, 'Y': PALE, 's': STONE[4], 'S': STONE[6], 'w': IVORY[0], 'i': IVORY[2], 'I': IVORY[3],
    'e': rgb('3f6a48'), 'E': rgb('6fa36c'), 'b': rgb('6e4a63'), 'h': rgb('5b3f7a'), 'H': rgb('8460a6'), 'B': rgb('a97b8c'), 'n': rgb('8f7ca6'), 'N': rgb('d8c6e2'),
    't': SOUL, 'T': SOUL_L, 'x': IRON[2], 'X': IRON[4], 'u': rgb('463b57'),
    'a': rgb('352e46'), 'A': rgb('514767'), 'L': rgb('8f82b0'), 'q': rgb('ff4fa3'), 'Q': rgb('ffb3da'), 'c': rgb('46c8d8'), 'C': rgb('effdff'),
}
THINGS = {
    'ring': ['.....rl.....', '....rllm....', '....mrrd....', '....kddk....', '...yYYyyG...', '..yY...kyG..', '.yy.....kGg.', '.yy......Gg.', '.yG......Gg.', '..GG....Gg..', '...GGGGgg...', '....gggg....'],
    'scythe': ['..knnnnNknN.', '.knNNNNNknN.', 'knNwwwwkknN.', 'kNwkkkk.kbB.', 'kwk.....kbB.', 'kk......kbB.', '........knN.', '........kbB.', '........kbB.', '........kbB.', '........kbB.', '........knN.'],
    'rose': ['...rrll.....', '..rmlrrl....', '.mrrmmrr....', '.mrmddmr....', '.dmrmmrm....', '..ddmmd.....', '....eE......', '..EEe.......', '..eEE.EE....', '....EEEe....', '....eE......', '....e.......'],
    'pipes': ['.....NNn....', '.....kkk....', '.....NNn....', '.NNn.NNn.rlm', '.kkk.NNn.kkk', '.NNn.NNn.rlm', '.NNn.NNn.rlm', '.NNn.NNn.rlm', '.kkk.kkk.kkk', '.NNn.NNn.rlm', 'PPPPPPPPPPPP', 'pppppppppppp'],
    'note': ['....VVVVVV..', '....WWWWWW..', '....V....V..', '....V....V..', '....V....V..', '....V....V..', '....V....V..', '..VVV..VVV..', '.VWVV.VWVV..', '.VVVv.VVVv..', '..vv...vv...'],
    'candles': ['.....y......', '.....Y......', '.y...G...y..', '.Y...w...Y..', '.G...w...G..', '.w...i...w..', '.i...i...i..', '.SSSSSSSSS..', '....sSs.....', '.....S......', '.....S......', '...sSSSs....'],
    'letter': ['kkkkkkkkkkkk', 'kiwwwwwwwwik', 'kwiwwwwwwiwk', 'kwwiwwwwiwwk', 'kwwwirriwwwk', 'kwwwrllrwwwk', 'kwwirrmriwwk', 'kwiwwmmwwiwk', 'kiwwwwwwwwik', 'kIIIIIIIIIIk', 'kkkkkkkkkkkk'],
    'parasol': ['......P.....', '....pPPp....', '..ppPpPpPp..', '.pPpPppPpPp.', 'pPppPppPppPp', 'p.pp.pp.pp.p', '.....bB.....', '.....bB.....', '.....bB.....', '.....bB.....', '...B.bB.....', '...BBb......'],
    'heart': ['..rr...rr...', '.rllr.rrrr..', 'rlwrrrrrrrm.', 'rlrrrrrrrrm.', 'rrrrrrrrrrm.', '.rrrrrrrrm..', '..rrrrrrm...', '...rrrrm....', '....rrm.....', '.....m......'],
    'window': ['...SSSSSS...', '..SrrkkrrS..', '.SrrlkklrrS.', 'SrrlkVVklrrS', 'SrlkVWWVklrS', 'SkkVWYYWVkkS', 'SkkVWYYWVkkS', 'SrlkVWWVklrS', 'SrrlkVVklrrS', '.SrrlkklrrS.', '..SrrkkrrS..', '...SSSSSS...'],
    'book': ['kkkkkkkkkk..', 'kpPPPPPPpwk.', 'kpPyyyyPpwk.', 'kpPyrryPpwk.', 'kpPrllrPpwk.', 'kpPyrryPpwk.', 'kpPyyyyPpwk.', 'kpPPPPPPpwk.', 'kppppppppwk.', 'kiiiiiiiiik.', 'kkkkkkkkkkk.'],
    'brick': ['SSSSSSSSSSSS', 'SsssskSssssk', 'SsssskSssssk', 'kkkkkkkkkkkk', 'SsskSssssksS', 'SsskSssssksS', 'kkkkkkkkkkkk', 'SsssskSssssk', 'SsssskSssssk', 'kkkkkkkkkkkk', 'SsskSssssksS', 'kkkkkkkkkkkk'],
    'dome': ['.....t......', '.....T......', '...xxxxx....', '..xtXtXtx...', '.xtTXTXTtx..', '.xTtXtXtTx..', 'xXXXXXXXXXx.', 'xtTxtTtxTtx.', 'xTtxTrTxtTx.', 'xtTxr.rxTtx.', 'xxxxxxxxxxx.'],
    'shears': ['.t.......t..', '.Tt.....tT..', '.tTt...tTt..', '..tTt.tTt...', '...tTtTt....', '....xGx.....', '....xxx.....', '...xX.Xx....', '..xX...Xx...', '.xX.....Xx..', '.xX.....Xx..', '..xx...xx...'],
    'wither': ['...xxXX.....', '..xXuuXX....', '.xXutTuXx...', '.xXuTtuXx...', '..xXuuXx....', '...xxxx.E...', '....eE.EE...', '.EE.eEEe....', '.eEEe.......', '..ee.E......', '....eE......', '....e.......'],
    'orchid': ['.....W......', '..W..w..W...', '...wwTww....', '..WwTyTwW...', '....wTw.....', '...W.e.W....', '.....E......', '..EE.e......', '.EeeEe.EE...', '....eeEee...', '.....e......'],
    'stall': ['ttxxttxxttx.', 'TTXXTTXXTTX.', 'TTXXTTXXTTX.', '.t.x.t.x.t..', '.x..r.w...x.', '.x.rlrwW..x.', '.xbbBbbBbbx.', '.bBbbBbbBbb.', '.bbBwwwwbBb.', '.bBbwttwbbb.', '.bbBwwwwBbb.'],
    'record': ['....aaaa....', '..aaLLAaaa..', '.aALLaaaaaa.', '.aLLaaaaaaa.', 'aALaaQQaaaaa', 'aAaaQQqqaaaa', 'aaaaQqqqaaAa', 'aaaaaqqaaLAa', '.aaaaaaaLLa.', '.aaaaaaLLAa.', '..aaaALLaa..', '....aaaa....'],
    'moon': ['....VVVV....', '..VVWWV..c..', '.VWWV...cCc.', '.VWV.....c..', 'VWWV........', 'VWV.........', 'VWWV.......V', '.VWV......VV', '.VWWVV..VVW.', '..VVWWWWWV..', '....VVVVV...'],
    'sickle': ['..WWLAA.....', '.....WLLAA..', '.......WLLA.', '........WLLA', '.........WLA', '.........WLA', '........WLLA', '...SW..WLLA.', '..qNSWWLLA..', '.hHqLLLAA...', 'hHh.AAA.....', 'Hh..........'],
    'boot': ['....ppppp...', '...aLAaaaa..', '...AAwNAAA..', '...aLAaaaa..', '...AAwNAAA..', '..aaLAaaaa..', '.aaaAwNAAA..', 'aLLAaaaaaa..', 'aAaaaaaaaa..', 'qQQqqqqqqqq.', 'aaaaaaaaaaa.', 'aaaa...aaaa.'],
    'phone': ['.wwwwwwwwww.', '.whhwhwhhwi.', '.wwwwwwwwwi.', '.whwhhwhhwi.', '.wwwwwwwwwi.', '.wwwwwrwrwi.', '.whwwrmrmri.', '.wwhwmddddi.', '.wwwwwrrrwi.', '.iwwwwwwwii.', '..iiiiiiii..'],
    'bat': ['............', '.h........h.', 'hhh..hh..hhh', 'hhhh.hh.hhhh', 'hhHhhhhhhHhh', 'hhhhrhhrhhhh', 'h.hhhHHhhh.h', '....hhhh....', '.....hh.....'],
}
BEATS = 24
STRIP = (208, 26)


def words(text, font, gap=2, space=7):
    """The letters of a text as one mask."""
    parts, x, high = [], 0, len(next(iter(font.values())))
    for ch in text:
        if ch == ' ':
            x += space - gap
            continue
        parts.append((x, font[ch]))
        x += len(font[ch][0]) + gap
    mask = np.zeros((high, x - gap), dtype=bool)
    for x0, rows in parts:
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                mask[j, x0 + i] |= ch == '#'
    return mask


def strip_shape(w, h):
    shape = np.full((h, w), 255, dtype=np.uint8)
    for j, cut in enumerate((3, 2, 1)):
        shape[[j, h - 1 - j], :cut] = 0
        shape[[j, h - 1 - j], w - cut:] = 0
    return shape


def framed(c):
    """A thin line around a picture, with its corners cut as in strip_shape."""
    w, h = c.w, c.h
    c.px[0, :], c.px[-1, :], c.px[:, 0], c.px[:, -1] = INK, INK, INK, INK
    for a, b in ((1, 2), (2, 1), (1, 1)):
        for y in (a, h - 1 - a):
            c.px[y, b] = c.px[y, w - 1 - b] = INK
    return c.px


def under_glass(c, t, r):
    """What is behind the words wherever the Florist is meant: fog, houses of glass, and souls on their way up."""
    w, h = c.px.shape[1], c.px.shape[0]
    c.bands(0, h, FOG[1:], 0.5)
    x = -6
    while x < w + 6:
        half, high = r.randrange(5, 11), r.randrange(3, 7)
        is_dome = r.random() < 0.55
        for i in range(-half, half + 1):
            up = high + int((math.sqrt(max(0, half * half - i * i)) if is_dome else half - abs(i)) * 0.75)
            for y in range(h - 4 - up, h - 3):
                bar = y == h - 4 - up or abs(i) == half or i % 4 == 0 or (h - 4 - y) == high
                on = (x + i * 3 + y * 5) % 11 == 0
                c.dot(x + half + i, y, IRON[1] if bar else SOUL_D if on and math.sin(TAU * (t + i / 7)) > -0.3 else FOG[4])
        x += half * 2 + r.randrange(1, 6)
    for y in range(h - 4, h):
        for x in range(w):
            c.px[y, x] = SOIL[3] if y == h - 4 else SOIL[1 + (x * 7 + y * 3) % 5 % 2]
    for n in range(12):
        x0, at, tall = r.random() * w, r.random(), r.randrange(12, 20)
        up = (at + t) % 1
        c.dot(x0 + 1.5 * math.sin(TAU * (up * 2 + at)), h - 4 - up * tall, SOUL_L if up < 0.5 else SOUL, 0.95 * (1 - up * 0.6))


def heading(f, text, left, right, world='night'):
    w, h = STRIP
    c = Canvas(w, h)
    t = f / BEATS
    behind, tones = WORLDS[world]
    behind(c, t, random.Random(text))
    mask = words(text, SMALL)
    mh, mw = mask.shape
    x0, y0 = (w - mw) // 2, 6
    full = np.zeros((h, w), dtype=bool)
    full[y0:y0 + mh, x0:x0 + mw] = mask
    c.px[grown(full, [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (0, 2)])] = INK
    for j in range(mh):
        c.px[y0 + j, full[y0 + j]] = tones[0] if j < 2 else tones[1] if j < 5 else tones[2]
    for n, (name, x) in enumerate(((left, 11), (right, w - 23))):
        rows = THINGS[name]
        y = h - 6 - len(rows) - (1 if math.sin(TAU * (t + n * 0.5)) > 0.2 else 0) + (1 if len(rows) > 11 else 0)
        solid = np.zeros((h, w), dtype=bool)
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                solid[y + j, x + i] = ch != '.'
        c.px[grown(solid, [(1, 0), (-1, 0), (0, 1), (0, -1)]) & ~solid] = INK
        c.art(x, y, rows, COLOURS)
    return framed(c)


def under_the_stars(c, t, r):
    w, h = c.px.shape[1], c.px.shape[0]
    c.bands(0, h, SKY[2:], 0.5)
    for _ in range(26):
        x, y, p = r.randrange(w), r.randrange(h - 11), r.random()
        c.dot(x, y, rgb('f0dcf4'), 0.65 if math.sin(TAU * (t + p)) > 0.3 else 0.3)
    # Roofs and spires, in an order of their own on every strip
    x = -4
    while x < w + 6:
        wide, high = r.randrange(5, 13), r.randrange(3, 8)
        spire = r.random() < 0.45
        for i in range(wide):
            up = high + (max(0, 7 - abs(i - wide // 2) * 3) if spire else max(0, 3 - abs(i - wide // 2)))
            for y in range(h - 4 - up, h - 3):
                c.dot(x + i, y, STONE[2])
        if r.random() < 0.6:
            on = math.sin(TAU * (t + r.random())) > -0.6
            c.dot(x + wide // 2, h - 3 - high // 2 - 2, (GOLD if on else GOLD_D) if r.random() < 0.6 else (ROSE if on else ROSE_M))
        x += wide + r.randrange(0, 5)
    for y in range(h - 4, h):
        for x in range(w):
            joint = (y - h) % 3 == 0 or (x + (y // 3 % 2) * 4) % 8 == 0
            c.px[y, x] = STONE[5] if y == h - 4 else STONE[2] if joint else STONE[3]
    # Petals on the wind
    for n in range(8):
        at, times = r.random(), r.choice([1, 1, 2])
        x, y = (r.random() + t * times) % 1 * (w + 6) - 3, h - 6 - r.random() * 13 + 1.6 * math.sin(TAU * (t * times + at))
        c.dot(x, y, ROSE, 0.95)
        c.dot(x + 1, y + (int(t * 8 + at * 4) % 2), ROSE_M, 0.95)


def under_the_neon(c, t, r):
    """What is behind the words wherever Nightshade is meant: more speakers than wall, and a floor that keeps four beats to a turn."""
    w, h = c.px.shape[1], c.px.shape[0]
    now, k = int(t * 4), t * 4 % 1
    course, far = c.ys // 4, c.xs + c.ys // 4 % 2 * 4
    fill(c, c.ys < h - 6, CRYPT, 0.3 + 0.1 * np.sin(course * 3.1 + far // 8 * 2.3) + 0.012 * c.ys - 0.22 * ((c.ys % 4 == 3) | (far % 8 == 7)), None)
    c.light(np.clip(1 - np.abs(c.xs - w / 2) / 100, 0, 1) * np.clip(1 - np.abs(c.ys - 11) / 13, 0, 1) * 1.3, VELVET[5], (0.2, 0.4, 0.56))
    for x in range(r.randrange(2, 9), w, 30):
        long, y = r.choice((9, 13, 16, 20)), r.randrange(2, 4)
        c.light(np.clip(1 - np.hypot(np.maximum(0, np.abs(c.xs - x - long / 2) - long / 2), c.ys - y) / 6, 0, 1), GAS, (0.12, 0.28))
        tube(c, x, y, x + long, y)
    for side in (-1, 1):
        for col in range(4):
            for n in range(r.randrange(1, 3) + (col in (1, 2))):
                loud = (now + n + col) % 2 == 0 and k < 0.5
                c.art(w // 2 + side * (56 + col * 6) - 3, h - 12 - n * 6, ('LkkkkL', 'kaAAak', 'kAooAk', 'kAooAk', 'kaAAak', 'LkkkkL'), {'k': TAR[0], 'a': TAR[2], 'L': TAR[4], 'A': PINK[3] if loud else TAR[4], 'o': TAR[5] if loud else TAR[3]})
    for y in range(h - 6, h):
        row, size = (y - h + 5) // 2, 9 + (y - h + 5) * 0.8
        for x in range(w):
            at = (x - w / 2) / size + 20.5
            tones = FLOORS[(int(at) + 2 * row + now) % 4]
            c.px[y, x] = TAR[3] if y == h - 6 else tones[0] if at % 1 * size < 1 else tones[3 if k < 0.5 else 2] if (int(at) * 3 + row + now) % 5 else tones[4 if k < 0.5 else 3]


# Each of them has a world of her own: what is behind the words, and the letters from top to bottom
WORLDS = {
    'night': (under_the_stars, IVORY),
    'glass': (under_glass, (SOUL_W, rgb('c9efe0'), SOUL_L)),
    'neon': (under_the_neon, ramp('fff0f8 ffc4e2 ff8cc4')),
}
HEADINGS = {
    'features': ('WHAT AWAITS YOU', 'window', 'heart'),
    'cathedral': ('THE CATHEDRAL', 'window', 'candles'),
    'widow': ('THE WIDOW', 'scythe', 'bat'),
    'songs': ('THE FOUR SONGS', 'pipes', 'note'),
    'organist': ('THE ORGANIST', 'rose', 'ring'),
    'things': ('THINGS TO FIND', 'parasol', 'scythe'),
    'greenhouse': ('THE GREENHOUSE', 'dome', 'orchid', 'glass'),
    'florist': ('THE WITHER FLORIST', 'wither', 'shears', 'glass'),
    'shop': ('THE FLOWER SHOP', 'stall', 'wither', 'glass'),
    'club': ('THE CLUB', 'record', 'moon', 'neon'),
    'nightshade': ('NIGHTSHADE', 'sickle', 'boot', 'neon'),
    'rival': ('YOUR RIVAL', 'phone', 'sickle', 'neon'),
    'versions': ('VERSIONS', 'candles', 'candles'),
    'install': ('GETTING STARTED', 'letter', 'book'),
    'visit': ('YOUR FIRST VISIT', 'letter', 'window'),
    'recipes': ('RECIPES', 'parasol', 'letter'),
    'commands': ('COMMANDS', 'book', 'bat'),
    'questions': ('QUESTIONS', 'bat', 'rose'),
    'building': ('BUILDING', 'brick', 'pipes'),
}


def divider(f, w=208, h=13):
    """A thorny branch with roses on it, and a bat that has somewhere to be. Clear above and below."""
    c = Canvas(w, h)
    c.px[:] = -1
    t = f / BEATS / 2
    for x in range(w):
        y = 9 + 1.2 * math.sin(x / 9.0) + 0.6 * math.sin(x / 4.1)
        edge = min(x, w - 1 - x)
        if edge < 36 and (x * 7) % 13 > edge * 13 / 36:
            continue
        c.dot(x, y, rgb('7a5a86'))
        if edge > 40:
            c.dot(x, y + 1, rgb('4b3358'))
        if x % 9 == 4 and edge > 20:
            c.dot(x, y - 1, rgb('a785b0'))
        if x % 11 == 6 and edge > 30:
            c.dot(x + 1, y + 2, rgb('5f9460'))
            c.dot(x + 2, y + 2, rgb('3f6a48'))
    for n, x in enumerate((56, 80, 104, 128, 152)):
        y = int(round(9 + 1.2 * math.sin(x / 9.0) + 0.6 * math.sin(x / 4.1)))
        lit = math.cos(TAU * (t - n / 5)) > 0.55
        big = x == 104
        rows = ['.rlr.', 'rmlrr', 'mrdrm', '.dmd.'] if big else ['.rl.', 'mrmr', '.dm.']
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '.':
                    tone = {'r': ROSE, 'l': ROSE_L, 'm': ROSE_M, 'd': ROSE_D}[ch]
                    c.dot(x - 2 + i, y - 2 + j, mix(tone, ROSE_L, 0.5) if lit else tone)
    bat(c, 10 + (w - 20) * t, 4 + 1.4 * math.sin(TAU * 3 * t), f * 2, False, rgb('9a78b8'))
    return c.px


# ---- The garden of the Florist, for her part of the page

HIGH = 78
# The light the plants get, the felt and leather she wears, and the rest as in tools/make_creatures.py
LAMP = ramp('1a1024 33163f 5a2464 8f3c8c c765b4 f2a3d8 ffe0f4')
NIGHT = ramp('080c0c 0f1716 1a2624 2a3b37 46605a 6d8a82')
BOTTLE = ramp('08201a 0f3a2d 18533f 2a7459 45a583')
BRONZE = ramp('3f2016 5f3422 7a4830 9c6140 b97d55 d9a67c')
BONE = ramp('5f5a58 8f867c b4aba0 d6cfc4 eee9e0 ffffff')
SHADE = ramp('221f26 36323a 56505a 7d757a')
KID = ramp('0b0b0f 16161c 24242c 383844 565866 8a8c9d')
HIDE = ramp('1d110c 332016 4a2f20 68452e 8a6340 b08a5c')
STEEL = ramp('15171b 292c33 424751 676e7a a2abb4 dfe7ea')
TEAL = ramp('0c3a36 15605a 1f8d82 3cc9b6 8ff0e2 e2fff8')
BRASS = ramp('7a5422 b98a3c e6c272 fff0c0')
LEAF = ramp('0d1f1a 16382c 236048 3b8a66 62b88c')
DUSK = ramp('0d0914 1a1324 2b2039 43335a 66517f 9580ad')
NETHER = ramp('0d0a0c 181012 241719 332021')


def ring(mask):
    """All that touches a shape from outside."""
    out = np.zeros_like(mask)
    out[1:] |= mask[:-1]
    out[:-1] |= mask[1:]
    out[:, 1:] |= mask[:, :-1]
    out[:, :-1] |= mask[:, 1:]
    return out & ~mask


def round_about(points, closed=True, n=7):
    """A soft line through all of the points."""
    out, m = [], len(points)
    for i in range(m if closed else m - 1):
        p = [points[(i + k) % m] if closed else points[min(m - 1, max(0, i + k))] for k in (-1, 0, 1, 2)]
        for s in range(n):
            t = s / n
            out.append(tuple(0.5 * (2 * p[1][a] + (p[2][a] - p[0][a]) * t + (2 * p[0][a] - 5 * p[1][a] + 4 * p[2][a] - p[3][a]) * t * t + (3 * p[1][a] - p[0][a] - 3 * p[2][a] + p[3][a]) * t ** 3) for a in range(len(p[1]))))
    return out if closed else out + [points[-1]]


def around(c, points, by=1):
    """The part of the picture in which something happens."""
    xs, ys = [p[0] for p in points], [p[1] for p in points]
    return slice(max(0, int(min(ys) - by)), max(0, int(max(ys) + by + 2))), slice(max(0, int(min(xs) - by)), max(0, int(max(xs) + by + 2)))


def inside(c, points, soft=True):
    """Everything that lies within a line, as a mask."""
    if soft:
        points = round_about(points)
    mask, here = np.zeros((c.h, c.w), dtype=bool), around(c, points)
    xs, ys, part = c.xs[here], c.ys[here], mask[here]
    for (x0, y0), (x1, y1) in zip(points, points[1:] + points[:1]):
        if y0 != y1:
            part ^= ((y0 > ys) != (y1 > ys)) & (xs < (x1 - x0) * (ys - y0) / (y1 - y0) + x0)
    return mask


def stroke(c, points):
    """A line that is thick here and thin there: (x, y, half as wide). Gives the mask, how far across (-1 to 1) and how far along (0 to 1)."""
    best, across, far = np.full((c.h, c.w), 9.0), np.zeros((c.h, c.w)), np.zeros((c.h, c.w))
    here = around(c, points, max(p[2] for p in points) + 1)
    xs, ys = c.xs[here], c.ys[here]
    for n, ((x0, y0, w0), (x1, y1, w1)) in enumerate(zip(points, points[1:])):
        dx, dy = x1 - x0, y1 - y0
        long = math.hypot(dx, dy) or 1
        k = np.clip(((xs - x0) * dx + (ys - y0) * dy) / long ** 2, 0, 1)
        half = np.maximum(0.3, w0 + (w1 - w0) * k)
        d = np.hypot(xs - x0 - dx * k, ys - y0 - dy * k) / half
        near = d < best[here]
        best[here] = np.where(near, d, best[here])
        across[here] = np.where(near, np.clip(((xs - x0) * dy - (ys - y0) * dx) / long / half, -1, 1), across[here])
        far[here] = np.where(near, (n + k) / (len(points) - 1), far[here])
    return best <= 1, across, far


def fill(c, mask, colours, v, edge=INK):
    """Colours a mask. v is how bright, one number or one for every pixel."""
    if edge is not None:
        c.px[ring(mask)] = edge
    v = np.clip(np.broadcast_to(v, mask.shape), 0, 0.9999) * (len(colours) - 1)
    i = np.floor(v).astype(int)
    i += v - i > 0.3 + 0.4 * c.dither
    c.px[mask] = np.array(colours)[i][mask]


def rims(c, mask, right, left, k=0.8):
    """Light along the edges of a shape, on the side where it comes from."""
    r, l = mask.copy(), mask.copy()
    r[:, :-1] &= ~mask[:, 1:]
    l[:, 1:] &= ~mask[:, :-1]
    r[:, -1], l[:, 0] = False, False
    if right is not None:
        c.px[r] = np.round(c.px[r] + (right - c.px[r]) * k)
    if left is not None:
        c.px[l] = np.round(c.px[l] + (left - c.px[l]) * k * 0.8)


def soul_fire(c, x, y, f, high, at=0.0):
    """Three tongues that take turns. They come out even at the end of a loop."""
    tongues = [(i, high * k * (1 + 0.16 * wave(f, 5, at + n * 0.37) + 0.12 * wave(f, 9, at + n * 0.61)), w, wave(f, 4, at + n * 0.29)) for n, (i, k, w) in enumerate(((-2.4, 0.55, 2.2), (0.2, 1.0, 2.6), (2.8, 0.66, 2.0)))]
    for i in range(-5, 6):
        for j in range(int(high * 1.5)):
            heat = max(tall * (1 - (abs(i - mid - lean * 1.1 * (j / tall) ** 2) / (wide * (1.12 - 0.4 * (j < 1)))) ** 1.25) - j for mid, tall, wide, lean in tongues)
            if heat > 0:
                c.dot(x + i, y - j, SOUL_W if heat > high * 0.66 else TEAL[4] if heat > high * 0.42 else TEAL[3] if heat > high * 0.2 else TEAL[2])
    for n in (0, 0.5):
        spark = (f / LOOP * 3 + at + n) % 1
        c.dot(x + 2.5 * math.sin(TAU * (spark + at + n)), y - high * 0.8 - spark * 9, TEAL[4] if spark < 0.4 else TEAL[3], round((1 - spark) * 4) / 4)


def lantern(c, x, y, f, at=0.0):
    """A soul lantern, three wide. y is where it stands."""
    lit = 0.5 + 0.5 * wave(f, 2, at)
    c.art(x - 2, y - 5, ('..k..', '.kkk.', 'kTWTk', 'kTWTk', 'kkkkk'), {'k': IRON[0], 'T': mix(TEAL[3], TEAL[4], lit), 'W': SOUL_W})
    c.dot(x, y - 5, IRON[3])


def under_rock(c, f):
    """Far off: the fog, and what holds up the roof of the Nether."""
    c.bands(0, 66, FOG[1:7], 0.6)
    haze(c, f, 46, 5, FOG[6], 0.9)
    # Pillars of basalt, each paler the further away it is
    for x, half, tone in ((40, 2, 3), (9, 4, 2), (101, 2, 3), (184, 2, 3), (203, 4, 2), (249, 5, 2)):
        for y in range(0, 66):
            flare = max(0, 11 - y) * 0.45 + max(0, y - 50) * 0.3
            for i in range(-int(half + flare), int(half + flare) + 1):
                lit = i < -half * 0.3
                c.dot(x + i, y, FOG[tone - 1] if (y + i * 7) % 19 < 3 and i % 2 or i == int(half + flare) else mix(FOG[tone], FOG[tone + 1], 0.8 if lit else 0.1))
    # Dunes that one never reaches
    for x in range(c.w):
        for n, (top, tone) in enumerate(((57, 0.72), (60, 0.5))):
            for y in range(int(top + 1.6 * math.sin(x / 15.0 + n * 2) + math.sin(x / 5.3 + n)), 68):
                c.dot(x, y, mix(SOIL[3], FOG[4], tone))


def rocks_above(c):
    """The ceiling hangs low here."""
    r = random.Random(21)
    for depth, colours, low in ((0, (FOG[2], FOG[1], FOG[3]), 9), (1, (NETHER[2], NETHER[1], NETHER[3]), 4)):
        at = 0
        while at < c.w:
            wide, tall = r.randrange(2, 7), low * (0.5 + r.random() * 0.9)
            if r.random() < 0.16:
                wide, tall = 2, tall + r.randrange(3, 8)
            tall -= 1.5 * math.cos(at / c.w * TAU) * (depth == 0)
            for x in range(at, min(c.w, at + wide)):
                for y in range(int(tall) + 1):
                    c.dot(x, y, colours[2] if y == int(tall) and depth else colours[1] if (x * 7 + y * 5) % 11 < 3 or x == at else colours[0])
            at += wide


def ribs(c):
    """Somebody very large lies here, and the best rose of all stands where the heart was."""
    for foot, high, far in ((236, 32, 0.6), (244, 42, 0.5), (252, 52, 0.4)):
        bone = [(foot - 11 * (k / 12) ** 2.6 + 2.5 * math.sin(k / 12 * math.pi), 69 - high * math.sin(k / 12 * 1.45), 1.9 - 0.125 * k) for k in range(13)]
        mask, across, along = stroke(c, bone)
        fill(c, mask, [mix(BONE[i], FOG[3], far) for i in range(4)], 0.45 - 0.35 * across + 0.2 * along, mix(FOG[2], FOG[3], far))


MID, FLOOR = 143, 62
DOME, SPRING, TOP = 25, 36, 13


def half_dome(y):
    return DOME if y >= SPRING else DOME * math.sqrt(max(0, 1 - ((SPRING - y) / (SPRING - TOP + 0.6)) ** 2))


PLANTS = [
    ['....#....', '.#..+..#.', '#+.#.#.+#', '..+#.#+..', '.##.#.##.', '#..+#+..#', '..#.#.#..', '.#..#..#.', '....#....', '....#....'],
    ['...+++...', '..#+##o..', '.#o####+.', '.####o##.', '.##o####.', '..#####..', '...###...', '....#....', '....#....', '..#####..', '...###...'],
    ['.++...++.', '#..#.#..#', '#...#...#', '..++#++..', '.#..#..#.', '#...#...#', '....#....', '....#....', '...###...'],
    ['.o.......', 'ooo...o..', '.o...ooo.', '..#...o..', '..#..#..o', '...#.#.oo', '.#.#.#.#.', '.##.##.#.', '..#.###..', '...###...'],
    ['...o.o...', '..oo..o..', '..o...#..', '.oo..#...', '.o...#.o.', '....#.oo.', '.++.#..o.', '#..###.#.', '...####..', '...###...'],
    ['..++.+...', '.###+#o+.', '#+o#####.', '########+', '##o###o##', '.#######.', '..#####..'],
]


def grown_plant(c, x, y, kind, f, bloom):
    """Something that somebody waters. y is what it stands on."""
    rows = PLANTS[kind]
    for j, row in enumerate(rows):
        b = round(0.75 * wave(f, 1, x * 0.13)) if j < len(rows) * 0.45 else 0
        for i, ch in enumerate(row):
            if ch != '.':
                c.dot(x - 4 + i + b, y - len(rows) + 1 + j, {'#': LEAF[0], '+': LEAF[2], 'o': bloom}[ch])


def glasshouse(c, f):
    """Black iron and glass: a dome, and a wing on either side that goes on for longer than one would think."""
    breath = 0.5 + 0.5 * wave(f)
    r = random.Random(17)
    long, eave, high = 76, 44, 36
    c.halo(MID, 44, 62, LAMP[3], 0.5 + 0.1 * breath, (0.1, 0.2, 0.32))
    c.halo(MID, 30, 38, LAMP[4], 0.5 + 0.12 * breath, (0.1, 0.2, 0.3))

    # First the light, and what grows in it
    dome = np.zeros((c.h, c.w), dtype=bool)
    for y in range(TOP, FLOOR + 1):
        dome[y] = np.abs(c.xs[y] - MID) <= half_dome(y)
    roof = (c.ys >= high) & (c.ys < eave) & (np.abs(c.xs - MID) <= long - 7 + (c.ys - high) * 0.9)
    wall = (c.ys >= eave) & (c.ys <= FLOOR) & (np.abs(c.xs - MID) <= long)
    glow = np.zeros((c.h, c.w))
    bays = [side * (31 + n * 10) for side in (-1, 1) for n in range(5)]
    for n, i in enumerate(bays):
        near = np.hypot((c.xs - MID - i) * 0.8, (c.ys - 48) * 0.42)
        glow = np.maximum(glow, np.clip(1.02 - near / 10, 0, 1) * (0.9 + 0.1 * wave(f, 1, n * 0.37)))
    for i in (-21, -12, 12, 21):
        glow = np.maximum(glow, np.clip(0.95 - np.hypot(c.xs - MID - i, (c.ys - 43) * 0.5) / 11, 0, 1))
    fill(c, roof | wall, LAMP[:6], 0.24 + 0.56 * glow, None)
    heart = np.hypot((c.xs - MID) * 0.95, (c.ys - 24) * 0.9)
    fill(c, dome & (c.ys < SPRING), LAMP[:6], 0.2 + 0.72 * np.clip(1.12 - heart / 22, 0, 1) * (0.92 + 0.08 * breath), None)
    fill(c, dome & (c.ys >= SPRING), LAMP[:6], 0.22 + 0.58 * glow, None)
    blooms = (ROSE_L, LAMP[6], ROSE, PALE, TEAL[4])
    for n, i in enumerate(bays):
        grown_plant(c, MID + i, FLOOR - 2, (4, 1, 3, 0, 5, 3, 1, 5, 4, 2)[n], f, blooms[(n * 3 + 1) % 5])
    for n, i in enumerate((-21, -12, 12, 21)):
        grown_plant(c, MID + i, FLOOR - 2, (2, 0, 2, 1)[n], f, blooms[n])
    # Vines, with berries that glow a little
    for i, top, far in ((-19, 25, 8), (-12, 18, 13), (-5, 15, 7), (6, 15, 10), (13, 19, 14), (20, 27, 7), (36, 38, 6), (-46, 38, 5), (56, 38, 6), (-65, 38, 4)):
        for j in range(far):
            b = 1.1 * wave(f, 1, i * 0.13) * j / far
            c.dot(MID + i + b, top + j, LEAF[1])
            c.dot(MID + i + b + (1 if j // 2 % 2 else -1), top + j, LEAF[2] if j % 3 else LEAF[1])
            if (j * 3 + i) % 7 == 2:
                c.dot(MID + i + b + (-1 if j // 2 % 2 else 1), top + j, GOLD if wave(f, 2, i * 0.17 + j * 0.1) > -0.2 else GOLD_D)

    for i in bays:
        c.line(MID + i - 1, 47, MID + i + 1, 47, LAMP[6])
    # Then the iron. The wings:
    iron, lit, edge = IRON[0], IRON[2], IRON[3]
    for side in (-1, 1):
        for y in range(high, eave):
            w = long - 7 + (y - high) * 0.9
            for n in range(6):
                c.dot(MID + side * (26 + n * (8.6 + (y - high) * 0.16)), y, iron)
            c.dot(MID + side * (w - 1), y, iron)
            c.dot(MID + side * w, y, edge if side < 0 else lit)
        for i in range(DOME, long + 1):
            x, bay = MID + side * i, (i - 26) % 10
            near = min(bay, 10 - bay)
            if i <= long - 7:
                c.dot(x, high, iron)
                c.dot(x, high - 1, edge)
                if i % 3 == 0:
                    c.dot(x, high - 2, lit)
            if i <= long - 4:
                c.dot(x, high + 4, iron, 0.75)
            c.dot(x, eave - 1, edge if bay else IRON[4])
            c.dot(x, eave, iron)
            for y in range(eave + 1, FLOOR + 1):
                if bay == 0 or y < eave + (1, 6, 4, 3, 2, 2)[near] or y == 50:
                    c.dot(x, y, iron)
                if bay == 0 and y % 2:
                    c.dot(x, y, lit)
            if bay == 0:
                c.dot(x, eave - 2, edge)
                c.dot(x, eave - 3, iron)
        for y in range(eave - 6, FLOOR + 1):
            c.dot(MID + side * (long + 1), y, IRON[4] if y == eave - 6 else edge if side < 0 else lit)
            if y >= eave:
                c.dot(MID + side * long, y, iron)
    # The dome:
    for y in range(TOP, FLOOR + 1):
        w = half_dome(y)
        for side in (-1, 1):
            for a in (0, 0.326, 0.694, 1.1):
                if y < SPRING or a in (0.326, 0.694):
                    c.dot(MID + side * w * math.sin(a), y, iron)
            c.dot(MID + side * w, y, iron)
            c.dot(MID + side * (w - 1), y, iron)
            if y < SPRING:
                c.dot(MID + side * (w + 1), y, IRON[4] if side < 0 else edge)
            elif y % 2:
                c.dot(MID + side * w, y, edge)
        if y in (20, 28):
            c.line(MID - w, y, MID + w, y, iron)
    for i in range(-DOME - 1, DOME + 2):
        x = MID + i
        for j, tone in enumerate((IRON[4] if i % 3 else IRON[3], iron, lit if i % 2 else iron, iron)):
            c.dot(x, SPRING - 1 + j, tone)
        bay = abs(i) if abs(i) < 8 else abs(i) - 8 if abs(i) < 16 else abs(i) - 16
        near = min(bay, 8 - bay) if abs(i) >= 8 else 8 - bay
        for y in range(SPRING + 3, FLOOR + 1):
            if y < SPRING + (3, 7, 5, 4, 3, 3, 3, 3, 3)[near] or y == 47 or i == 0 and y < 47:
                c.dot(x, y, iron)
    # Glass: it gives back a little of everything.
    for y in range(17, 33):
        w = half_dome(y)
        for i, k in ((-0.8, 0.4), (-0.72, 0.28), (0.86, 0.2)):
            if y % 9:
                c.dot(MID + i * w, y, TEAL[4], k)
    for n in range(12):
        i, y, at = r.choice(bays) + r.randrange(-3, 3), r.randrange(46, 51), r.random()
        if wave(f, 1, at) > 0.2:
            c.dot(MID + i, y, rgb('ffe8fa'), 0.5)
            c.dot(MID + i + 1, y - 1, rgb('ffe8fa'), 0.5)
    # The lamp in the middle is itself a flower.
    c.line(MID, TOP, MID, 21, iron)
    c.art(MID - 4, 21, ('..rrlrr..', 'mrrlllrrm', 'mr.lWl.rm', '...WWW...'), {'r': ROSE, 'm': ROSE_M, 'l': ROSE_L, 'W': rgb('ffffff')})
    c.halo(MID, 24, 10, LAMP[6], 0.55 + 0.15 * breath, (0.12, 0.28, 0.45))
    # A little lantern of glass on the top, and a light in it that shows the way
    for y, w, tone in ((12, 4, iron), (11, 3, IRON[3]), (10, 2, iron), (5, 2, iron), (4, 1, iron), (3, 0, IRON[3]), (2, 0, IRON[4])):
        c.line(MID - w, y, MID + w, y, tone)
    c.halo(MID, 7, 13 + 1.5 * breath, TEAL[4], 0.8, (0.14, 0.3, 0.5))
    for y in range(6, 10):
        c.line(MID - 1, y, MID + 1, y, SOUL_W if y in (7, 8) else TEAL[4])
        c.dot(MID - 2, y, iron)
        c.dot(MID + 2, y, iron)
    # What it stands on, and the way in
    for i in range(-long - 1, long + 2):
        c.dot(MID + i, FLOOR - 1, IRON[3] if i % 5 else IRON[1])
        c.dot(MID + i, FLOOR, IRON[1] if (i + 2) % 5 else iron)
        if abs(i) <= DOME + 1:
            c.dot(MID + i, FLOOR + 1, IRON[2] if i % 5 else iron)
    for y in range(FLOOR - 14, FLOOR + 1):
        w = min(5, 0.3 + (y - FLOOR + 14) * 1.05)
        for i in range(-7, 8):
            if abs(i) <= w:
                c.dot(MID + i, y, LAMP[5] if abs(i) < 3 and y > FLOOR - 9 else LAMP[4] if abs(i) < 5 and y > FLOOR - 11 else LAMP[3])
            elif abs(i) <= w + 1.2:
                c.dot(MID + i, y, IRON[4] if i < 0 else IRON[3])
            elif abs(i) <= w + 2.2:
                c.dot(MID + i, y, iron)


def soil_line(x):
    return FLOOR + round(1.2 * math.sin(x / 17.0 + 1) + 0.8 * math.sin(x / 6.3) + 3.0 * (abs(x - MID) / 128) ** 2 - 1)


def soul_sand(c):
    """What lies on the ground here has faces, if one looks for too long."""
    sand = ramp('18110f 2a1b16 402c21 5a4130 775841 967455')
    for x in range(c.w):
        g = soil_line(x)
        far = abs(x - MID) / 128
        for y in range(g, c.h):
            up = y - g
            wind = math.sin((y - 0.5 * g) * 1.75 + 1.7 * math.sin(x * 0.085 + y * 0.12) + 0.8 * math.sin(x * 0.21))
            v = 0.62 - up * 0.026 - far * 0.22 + 0.13 * wind + (0.2 if up == 0 else 0)
            c.tone(x, y, sand, v)
            if up < 2:
                c.dot(x, y, FOG[4], 0.35 - 0.15 * up)
    # Two eyes and a mouth, every now and then
    for x, y in ((92, 72), (118, 75), (181, 73), (206, 70), (30, 74), (236, 69)):
        for i, j in ((0, 0), (1, 0), (4, 0), (5, 0), (2, 2), (3, 2), (2, 3), (3, 3)):
            c.dot(x + i, y + j, sand[0], 0.6)
    # The path
    for y in range(FLOOR + 1, c.h):
        k = (y - FLOOR) / 16
        half = 6 + 17 * k ** 1.1
        for x in range(int(MID - half), int(MID + half) + 1):
            u = (x - MID) / half
            tile = (int(math.floor(u * 3 + 30)) + int(3.6 * math.log(1 + (y - FLOOR) * 1.5))) % 2
            c.dot(x, y, mix(IRON[2 if tile else 1], LAMP[4], max(0, 0.4 - 0.34 * k)))
            if abs(x - MID) > half - 1:
                c.dot(x, y, IRON[3])


def prize(c, x, base, f):
    """The best that has ever grown here. Everybody else came second."""
    breath = 0.5 + 0.5 * wave(f, 2)
    sway = 0.9 * wave(f, 1, 0.15)
    top = base - 50
    c.halo(x, top + 2, 26 + 2 * breath, TEAL[3], 0.75 + 0.15 * breath, (0.12, 0.25, 0.4))
    bend = lambda y: sway * ((base - 14 - y) / 36) ** 1.5 if y < base - 14 else 0
    # Stems
    for points in ([(x - 1, base - 12, 1.6), (x + 1.5, base - 24, 1.4), (x - 0.5 + bend(top + 12), top + 12, 1.2), (x + bend(top + 4), top + 4, 1)], [(x + 1, base - 20, 1.1), (x + 7, base - 27, 1), (x + 9 + bend(base - 33) * 1.4, base - 33, 0.9)], [(x, base - 16, 1.1), (x - 7, base - 23, 1), (x - 10 + bend(base - 28) * 1.4, base - 28, 0.9)]):
        mask, across, far = stroke(c, points)
        fill(c, mask, LEAF, 0.45 - 0.3 * across)
    for i, j in ((-3, 30), (4, 26), (-2, 21), (3, 34)):
        c.dot(x + i * 0.9, base - j, LEAF[3])
    # Leaves
    for i, j, a, long in ((-2, 20, 2.75, 10), (3, 23, 0.25, 9), (-1, 29, 2.5, 9), (2, 31, 0.75, 8), (-4, 15, 3.0, 9), (4, 15, 0.1, 9)):
        a += 0.07 * wave(f, 1, i * 0.1 + j * 0.03)
        x0, y0 = x + i * 0.6 + bend(base - j), base - j
        dx, dy = math.cos(a), -math.sin(a)
        leaf = inside(c, [(x0, y0), (x0 + dx * long * 0.4 - dy * 2.6, y0 + dy * long * 0.4 + dx * 2.6), (x0 + dx * long, y0 + dy * long + 1), (x0 + dx * long * 0.45 + dy * 2.6, y0 + dy * long * 0.45 - dx * 2.6)])
        side = (c.xs - x0) * dy - (c.ys - y0) * dx
        fill(c, leaf, LEAF, 0.4 + 0.2 * (side > 0.4) - 0.24 * (np.abs(side) < 0.5) + 0.05 * (c.xs - x0) * dx / long)
    dark_rose(c, x + 10 + bend(base - 35) * 1.5, base - 35, False, breath)
    dark_rose(c, x - 11 + bend(base - 30) * 1.5, base - 30, False, 1 - breath)
    # The bloom itself, half open. Every petal is curled over at its edge.
    bx, by = x + bend(top), top
    for k in (-9, -4, 4, 9):
        sepal, across, far = stroke(c, [(bx, by + 8, 1.5), (bx + k, by + 12.5 - abs(k) * 0.35, 0.6)])
        fill(c, sepal, LEAF, 0.6)

    def petal(points, v, lip, away, glow=0.0):
        """lip is the line along which it is curled over, and away is the side on which it catches the light."""
        mask = inside(c, [(bx + a, by + b) for a, b in points])
        fill(c, mask, DUSK, v + 0.016 * away * (c.xs - bx) - 0.022 * (c.ys - by), INK)
        over, across, far = stroke(c, [(bx + a, by + b, 0.8) for a, b in round_about(lip, False, 5)])
        over &= mask | ring(mask)
        fill(c, over, DUSK, 0.82, None)
        if glow:
            c.px[over] = np.round(c.px[over] + (TEAL[4] - c.px[over]) * glow)

    petal([(-1, 1), (-9, 1), (-12, -5), (-9, -9), (-4, -10), (0, -8)], 0.2, [(-11.5, -5), (-8.8, -8.8), (-4, -10)], -1)
    petal([(1, 1), (9, 1), (12.5, -6), (9, -10), (4, -10.5), (0, -8)], 0.24, [(12, -6), (8.8, -9.8), (4, -10.5)], 1)
    petal([(-6.5, -7), (-3, -11), (3, -11.5), (6.5, -7), (7, 1), (3, 6), (-3, 6), (-7, 1)], 0.14, [(-6, -7.5), (-3, -10.8), (0, -11.5), (3, -11.2), (6, -7.5)], 1, 0.35 + 0.2 * breath)
    # Its heart
    cup = ((c.xs - bx) / 4.9) ** 2 + ((c.ys - by + 6) / 3.3) ** 2
    fill(c, cup <= 1, TEAL, 0.92 - 0.5 * cup + 0.14 * breath, INK)
    for a, b in ((-3, -6), (-2, -5), (-1, -4), (0, -4), (1, -4), (2, -5), (3, -6), (2, -7), (1, -8), (0, -8), (-1, -7)):
        c.dot(bx + a, by + b, TEAL[1])
    for a, b in ((0, -6), (1, -6), (0, -5), (1, -5)):
        c.dot(bx + a, by + b, SOUL_W)
    petal([(-12.5, -2), (-7, -4), (-3, -2), (1.5, 4), (0, 9), (-5, 9), (-10, 5)], 0.3, [(-12.5, -1.6), (-7, -3.8), (-3.2, -1.8), (-0.5, 1), (1.2, 4)], -1, 0.2)
    petal([(13, -3), (7, -4.5), (3, -2), (-1, 4), (1, 9), (6, 8.5), (10.5, 4)], 0.34, [(13, -2.6), (7, -4.3), (3.2, -1.8), (0.8, 1), (-0.8, 4)], 1, 0.2)
    petal([(-5.5, 6), (0, 3.6), (5.5, 5.4), (4.5, 9.5), (0, 11), (-4.5, 9.5)], 0.42, [(-5.5, 6), (-2.5, 4.4), (1, 3.8), (5.5, 5.4)], 1)
    c.halo(bx, by - 7, 6.5 + breath, TEAL[4], 0.6 + 0.3 * breath, (0.16, 0.3, 0.45))
    # The planter: iron, with panes of teal glass
    for j in range(15):
        wide = 13 if j < 3 else 11 - (j - 3) * 0.16
        for i in range(-int(wide), int(wide) + 1):
            pane = 4 < j < 12 and 2 < abs(i) < wide - 1.5
            tone = IRON[4] if j == 0 else IRON[3] if j == 1 else IRON[1] if j == 2 else IRON[3] if i == -int(wide) else IRON[1] if i == int(wide) or j == 14 else TEAL[2 if (i - j) % 7 < 2 else 1 if j < 9 else 0] if pane else IRON[2]
            c.dot(x + i, base - 14 + j, tone)
        c.dot(x - int(wide) - 1, base - 14 + j, INK)
        c.dot(x + int(wide) + 1, base - 14 + j, INK)
    for i in range(-12, 13):
        c.dot(x + i, base - 15, SOIL[2 + (i * 5) % 3 // 2] if abs(i) < 11 else INK)
    for side in (-1, 1):
        for i in range(3):
            c.dot(x + side * (7 + i), base + 1, IRON[2])
            c.dot(x + side * (7 + i), base + 2, INK)
    # First prize
    rx, ry = x - 1, base - 7
    for side in (-1, 1):
        for j in range(8):
            for i in (0, 1, 2):
                if not (j == 7 and i == 1):
                    c.dot(rx + side * (1 + j * 0.35) + i * side, ry + 2 + j, BLOOD[3 + (i < 2)] if i else BLOOD[2])
    for a in range(-5, 6):
        for b in range(-5, 6):
            d, turn = math.hypot(a, b), math.atan2(b, a) / TAU * 10
            if d <= 4.9 - 0.5 * (turn % 1 < 0.28):
                c.dot(rx + a, ry + b, BRASS[3] if d < 1 else BRASS[2] if d < 2.1 else BRASS[1] if d < 2.9 else ROSE if turn % 1 > 0.5 and a + b < 2 else BLOOD[4] if turn % 1 > 0.28 else BLOOD[2])


def wither_rose(c, x, base, high, f, lean=0.0, at=0.0, big=True):
    """They nod to everybody who passes."""
    nod = lean * 4 + 1.3 * wave(f, 1, at) + 0.5 * wave(f, 2, at * 2)
    line = [(x + nod * (k / 6) ** 1.8, base - high * k / 6, 0.75) for k in range(7)]
    for k, side, far in ((1, -1, 5), (2, 1, 6), (3, -1, 4)) if high > 14 else ((1, 1, 5), (2, -1, 4)):
        px, py, _ = line[k]
        leaf = inside(c, [(px, py), (px + side * far * 0.5, py - 3.4), (px + side * (far + 1), py - 2.6 + 0.5 * wave(f, 1, at + k * 0.2)), (px + side * far * 0.5, py + 0.4)])
        fill(c, leaf, LEAF, 0.5 - 0.12 * side - 0.06 * (c.ys - py))
    mask, across, far = stroke(c, line)
    fill(c, mask, LEAF, 0.55)
    for k in (2, 4):
        c.dot(line[k][0] + 1, line[k][1] - 1, LEAF[3])
    dark_rose(c, line[-1][0] + 0.5, line[-1][1] - 2, big, 0.5 + 0.5 * wave(f, 2, at))


def souls(c, f, n, seed):
    """Up they go. What falls instead is only ash."""
    r = random.Random(seed)
    for _ in range(n):
        x, at, sway, phase, times = r.random() * c.w, r.random(), r.uniform(1.5, 4), r.random(), r.choice([1, 1, 2])
        up = (at + f / LOOP * times) % 1
        y, px = 70 - up * 66, x + sway * math.sin(TAU * (up * 2 + phase))
        k = min(1, up * 6, (1 - up) * 2.2)
        for j, (tone, strong) in enumerate(((SOUL_W, 1), (SOUL_L, 0.8), (SOUL, 0.5), (SOUL_D, 0.4))):
            b = 0.7 * math.sin(TAU * (up * 6 + phase) - j)
            c.dot(px + b * (j > 1), y + j, tone, round(k * strong * 4) / 4)
        c.dot(px + 1, y, SOUL_L, round(k * 3) / 4)
        c.dot(px + 1, y + 1, SOUL_L, round(k * 2) / 4)
    for _ in range(n * 3):
        x, at, phase = r.random() * c.w, r.random(), r.random()
        fall = (at + f / LOOP) % 1
        c.dot((x + 3 * math.sin(TAU * (fall * 2 + phase)) + fall * 20) % c.w, fall * (c.h + 4) - 2, rgb('8fa39f') if phase > 0.4 else rgb('55686a'), 0.7)


# 17 wide. The lids are heavy, one brow is up, and the mouth has heard it all before.
FLORIST_FACE = [
    '.111112222211111.',
    '11112222222222111',
    '11122223332222221',
    '11222223332222322',
    '11222223333222322',
    '112222233332bbb22',
    '1bbbb2233332222b2',
    '1222bb2333bb22222',
    'EEEEEE12331EEEEEE',
    'eeeeee12331eeeeee',
    'KKKKKK12331KKKKKK',
    '2KWIIK12331KWIIK2',
    '22gIHg22333gIHg23',
    '12222221331222333',
    '.112222010122233.',
    '.112222222222233.',
    '..1122tTtTt2233..',
    '..112kkkkkkk233..',
    '...1122TLT2233...',
    '....122111233....',
    '.....1222333.....',
    '......12333......',
]

FLORIST_HAND = [
    '...kkkkk..',
    '..k444332.',
    '.k54433322',
    '.kkkkk3222',
    'k544433222',
    '.kkkkk3221',
    'k54433221k',
    '.kkkkk21k.',
    '.k43321k..',
    '..kkkkk...',
]


def florist(c, x, y, f):
    """From the hat to the hips. The houses light her from the right, the fires from the left. y is the top of the picture she stands in."""
    t = f % LOOP
    sway, breath = wave(f), 1 if 24 <= t < 62 else 0
    low = y + 3
    up = low - breath
    at = lambda *points: [(x + p[0], up + p[1]) + tuple(p[2:]) for p in points]
    down = lambda *points: [(x + p[0], low + p[1]) + tuple(p[2:]) for p in points]
    u = c.xs - x
    j = c.ys - up
    # The eyes go first, and the head after them.
    looks = 16 <= t < 46
    turned = 1 if 19 <= t < 49 else 0
    pink, green = RIM, TEAL[2]

    # Hair down her back
    mask = inside(c, at((-8, 10), (-12.5, 20), (-13, 34), (-11, 46), (11, 46), (13, 34), (12.5, 20), (8, 10)))
    fill(c, mask, SHADE, 0.5 + 0.2 * np.sin(u * 1.9) + 0.02 * u)

    # The gown, from the waist down
    hip = inside(c, down((-7, 56), (-10, 62), (-14, 70), (-18, 84), (20, 84), (15, 70), (11, 62), (7, 56)))
    fill(c, hip, NIGHT, 0.3 + 0.2 * np.sin(u * 0.62 + 0.8 + (c.ys - 60) * 0.02 * np.sign(u)) + 0.008 * u)
    fill(c, hip & (np.abs(np.abs(u) - 12 - (c.ys - low - 66) * 0.3) < 1.3), BOTTLE, 0.5, None)
    rims(c, hip, pink, green)
    # The bodice
    body = inside(c, at((-4, 34), (-10, 37), (-12, 41), (-11, 46), (-9, 50), (-7, 55), (-7.5, 58), (7.5, 58), (7, 55), (9, 50), (11, 46), (12, 41), (10, 37), (4, 34)))
    fill(c, body, NIGHT, 0.3 + 0.012 * u + 0.3 * np.exp(-((np.abs(u) - 5) / 3.4) ** 2 - ((j - 44.5) / 2.8) ** 2) - 0.2 * np.exp(-((j - 49) / 1.3) ** 2))
    fill(c, body & (j < 41.5 + np.abs(u) * 0.12), BOTTLE, 0.46 + 0.016 * u - 0.22 * (np.floor(np.abs(u)) % 3 == 2), None)
    fill(c, body & (j > 48), NIGHT, 0.26 + 0.25 * (np.floor(np.abs(u) + 0.5) % 3 == 1) + 0.012 * u, None)
    rims(c, body, pink, green)
    for i in range(-10, 11):
        c.dot(x + i, up + 42 + abs(i) * 0.12, TEAL[2] if i % 2 else TEAL[1])
        if abs(i) < 9:
            c.dot(x + i, up + 49 - (abs(i) < 3), TEAL[1] if i % 2 else BOTTLE[2])
    for jj in range(50, 58):
        for i in (-1, 1) if jj % 3 == 0 else (-2, 2) if jj % 3 == 1 else (0,):
            c.dot(x + i, up + jj, TEAL[3] if i >= 0 else TEAL[2])
    for n in range(3):
        c.dot(x, up + 43 + n * 2, TEAL[3])
    # Leather, and in its pocket what one needs
    apron = inside(c, down((-5, 58), (-9, 62), (-11, 69), (-11, 84), (12, 84), (12, 69), (10, 62), (5, 58)))
    fill(c, apron, HIDE, 0.52 + 0.012 * u - 0.1 * np.sin(u * 0.8) - 0.006 * (c.ys - low - 60))
    rims(c, apron, HIDE[5], HIDE[4], 0.6)
    for i in range(-7, 9):
        c.dot(x + i, low + 58, HIDE[1])
        c.dot(x + i, low + 59, HIDE[4] if i % 4 else HIDE[2])
    for i in range(-7, 7):
        c.dot(x + i, low + 68, HIDE[5] if i % 2 else HIDE[2])
        c.dot(x + i, low + 69, HIDE[1])
    for jj in range(69, 79):
        c.dot(x - 8, low + jj, HIDE[1] if jj % 2 else HIDE[4])
        c.dot(x + 7, low + jj, HIDE[1] if jj % 2 else HIDE[4])
    for i, top, tone in ((-5, 63, rgb('9a4a38')), (-4, 62, rgb('c0654c')), (-1, 65, STEEL[3]), (0, 64, STEEL[4]), (1, 65, STEEL[2])):
        c.line(x + i, low + top, x + i, low + 67, tone)
    for i, jj, tone in ((0, 58, 2), (1, 58, 1), (0, 59, 1), (1, 59, 0)):
        c.dot(x + i, low + jj, BRASS[tone])

    # Her neck, in a collar that leaves nothing to be seen
    fill(c, inside(c, at((-3.5, 28), (-3.6, 38), (3.6, 38), (3.5, 28)), False), BRONZE, 0.26 + 0.03 * u)
    fill(c, inside(c, at((-4.5, 34), (-5.5, 39), (5.5, 39), (4.5, 34)), False), NIGHT, 0.34 + 0.05 * u)
    for i in range(-4, 5):
        c.dot(x + i, up + 34 - (abs(i) == 4), TEAL[3] if i % 2 else TEAL[2])
    for i, jj, tone in ((0, 37, TEAL[4]), (0, 38, TEAL[3]), (-1, 37, BRASS[1]), (1, 37, BRASS[2]), (-1, 38, BRASS[0]), (1, 38, BRASS[1]), (0, 36, BRASS[2]), (0, 39, BRASS[0])):
        c.dot(x + i, up + jj, tone)

    # Arms: a hand's breadth of her between the sleeve and the glove
    def arm(skin, points, facing):
        mask, across, far = stroke(c, skin)
        fill(c, mask, BRONZE, 0.62 - 0.26 * across * facing)
        mask, across, far = stroke(c, points)
        (x0, y0, _), (x1, y1, _) = points[:2]
        edge = ((c.xs - x0) * (x1 - x0) + (c.ys - y0) * (y1 - y0)) / math.hypot(x1 - x0, y1 - y0)
        mask &= (edge > -1) | (far * (len(points) - 1) > 0.5)
        fill(c, mask, KID, 0.36 - 0.34 * across * facing + 0.14 * (np.abs(across * facing + 0.55) < 0.22))
        rims(c, mask, pink, green)
        start = mask & (far * (len(points) - 1) < 0.5)
        c.px[start & (edge <= 0.2)] = TEAL[3]
        c.px[start & (edge > 0.2) & (edge <= 1.3)] = TEAL[1]

    arm(at((17.5, 47, 3.1), (23.5, 57, 2.8)), down((23.4, 56.6, 3), (26, 61.5, 2.9), (21, 64, 2.5), (14, 65.5, 2.1)), 1)
    c.art(x + 8, low + 61, FLORIST_HAND, {str(i): KID[i] for i in range(6)} | {'k': INK})

    shears(c, x - 36, low + 36, f, False)
    arm(at((-17, 47, 3.1), (-21.5, 56.5, 2.8)), down((-21.2, 56.2, 3), (-22.8, 61, 2.9), (-28.5, 58, 2.5), (-33, 53, 2.1)), -1)

    # Sleeves, slashed, with the green showing through
    for side in (-1, 1):
        puff = inside(c, [(x + side * a, up + b) for a, b in ((6, 38), (11, 35), (17.5, 35), (22.5, 39.5), (23.5, 46), (19, 51), (13, 49.5), (9, 44))])
        cx, cy = x + side * 15.5, up + 43
        bow = (c.xs - cx + side * 0.25 * (c.ys - cy)) / np.sqrt(np.maximum(0.12, 1 - ((c.ys - cy) / 10.5) ** 2))
        v = 0.46 + 0.026 * (c.xs - cx) - 0.03 * (c.ys - cy)
        fill(c, puff, NIGHT, v)
        fill(c, puff & (np.floor(bow / 2.4 + 20.5) % 2 == 1), BOTTLE, v + 0.16, None)
        rims(c, puff, pink, green)
        for i in range(-4, 5):
            px, py = x + side * (17 + i), up + 50.5 - 0.35 * i - 0.05 * i * i
            c.dot(px, py, TEAL[3] if i % 2 else TEAL[2])
            c.dot(px, py + 1, TEAL[1])

    # Her head, which follows a little later when she breathes
    head = up - 2 + (breath if t in (24, 25) else -1 if t in (62, 63) else 0)
    shut = 2 if 66 <= t <= 69 else 1 if 64 <= t <= 71 else 0
    hx = x - turned
    fill(c, inside(c, [(hx + a, head + b) for a, b in ((-9, 10), (-10.5, 18), (-10, 28), (10, 28), (10.5, 18), (9, 10))]), SHADE, 0.3 + 0.03 * u)
    tones = {'0': BRONZE[1], '1': BRONZE[2], '2': BRONZE[3], '3': BRONZE[4], '4': BRONZE[5], 'b': rgb('2b1712'), 'E': TEAL[0], 'e': TEAL[1], 'K': INK, 'W': rgb('f4fffb'), 'I': TEAL[4], 'H': rgb('ffffff'), 'g': TEAL[1], 't': TEAL[2], 'T': TEAL[3], 'L': TEAL[4], 'k': TEAL[0]}
    if shut:
        tones |= {'K': TEAL[1], 'W': INK, 'I': INK, 'H': TEAL[1] if shut == 2 else TEAL[4]}
        if shut == 2:
            tones |= {'W': TEAL[2], 'I': TEAL[2], 'g': INK, 'H': INK}
    c.art(hx - 8, head + 13, [row.replace('WII', 'IIW').replace('IH', 'HI') for row in FLORIST_FACE] if looks else FLORIST_FACE, tones)
    for jj in range(20, 30):
        c.dot(hx + 8 - (jj > 27), head + jj, pink, 0.35)

    # What falls down in front of her shoulders has been dipped in teal a while ago.
    for side, end in ((-1, 54), (1, 41)):
        b = sway * 0.9
        mask = inside(c, [(x + side * p + (b if q > 40 else -turned * max(0, 1 - q / 44)), head + q) for p, q in ((4, 12), (8.2, 17), (8.8, 24), (8.4, 31), (7.6, 39), (7.2, end - 7), (7.6, end), (9.6, end - 4), (11.6, 42 if side < 0 else 36), (12.9, 34), (13, 26), (12.2, 19), (10.5, 14)) if side < 0 or q != 39])
        v = 0.66 + 0.16 * np.sin((c.xs - x) * 2.1 + 0.9 * np.sin(c.ys * 0.16) * side) + 0.06 * side - 0.25 * (c.ys - head < 18)
        fill(c, mask, BONE, v)
        if side < 0:
            deep = c.ys - head - end + 15 + 1.6 * np.sin(u * 2.3)
            fill(c, mask & (deep > 0), [mix(a, b, 0.55) for a, b in zip(BONE, TEAL)], v, None)
            fill(c, mask & (deep > 3.5), TEAL[:5], v * 0.55 + 0.2, None)
        rims(c, mask, rgb('f0c4dc') if side > 0 else None, TEAL[4] if side < 0 else None, 0.5)
    plait(c, [(x + 10.5, head + 33), (x + 11.5, head + 40), (x + 10.5 + sway * 0.3, head + 48), (x + 8.5 + sway * 0.6, head + 54)], sway)
    hat(c, hx + 1, head + 11, f, -0.13 - 0.03 * turned)
    shears(c, x - 36, low + 36, f, True)


def plait(c, points, sway):
    """Each strand goes over the one before, from one side to the other."""
    line = round_about(points, False, 12)
    steps = 10
    for n in range(steps):
        x, y = line[int(n / (steps - 1) * (len(line) - 1))]
        side = 1 if n % 2 else -1
        half = 3.3 - 0.06 * n
        a, b = c.xs - x - side * 1.3, c.ys - y
        # An almond, that leans towards the middle
        along, across = a * 0.8 + b * 0.6 * side, -a * 0.6 * side + b * 0.8
        strand = (along / half) ** 2 + (across / 2.0) ** 2 <= 1
        v = 0.74 - 0.13 * across + 0.05 * a
        tones = BONE if n < steps - 4 else [mix(a, b, 0.5) for a, b in zip(BONE, TEAL)] if n == steps - 4 else TEAL[1:5] + [TEAL[4]]
        fill(c, strand, tones, v, SHADE[1] if n < steps - 3 else TEAL[0])
    x, y = points[-1]
    tuft = inside(c, [(x - 1.6, y + 2), (x - 3 + sway * 0.5, y + 7), (x - 0.5 + sway * 0.8, y + 11), (x + 2.4 + sway * 0.5, y + 7), (x + 1.6, y + 2)])
    fill(c, tuft, TEAL[:5], 0.62 + 0.25 * np.sin(c.xs * 2.2))
    for j, tone in ((2, INK), (3, BRASS[2]), (4, BRASS[0])):
        c.line(x - 2, y + j, x + 2, y + j, tone)


def hat(c, x, y, f, lean):
    """Wide, flat, and never quite straight."""
    s, d = math.sin(lean), math.cos(lean)
    a, b = (c.xs - x) * d + (c.ys - y) * s, -(c.xs - x) * s + (c.ys - y) * d
    brim = (a / 25) ** 2 + (b / 4.9) ** 2 <= 1
    fill(c, brim, KID, 0.3 + 0.006 * a - 0.1 * ((a / 18) ** 2 + (b / 3.2) ** 2 < 1))
    low = brim & ~np.roll(brim, -1, 0)
    c.px[low] = KID[3]
    c.px[low & (a > 6)] = mix(KID[4], RIM, 0.55)
    c.px[low & (a < -17)] = mix(KID[4], TEAL[2], 0.5)
    top = brim & ~np.roll(brim, 1, 0)
    c.px[top] = KID[4]
    base = 2.6 * np.sqrt(np.maximum(0, 1 - ((a - 1) / 12.5) ** 2))
    crown = (np.abs(a - 1) <= 11.6 + b * 0.06) & (b <= base) & (b >= -8 - 1.8 * np.sqrt(np.maximum(0, 1 - ((a - 1) / 12) ** 2)))
    fill(c, crown, KID, 0.3 + 0.022 * a)
    lid = crown & (b < -8 + 1.5 * np.sqrt(np.maximum(0, 1 - ((a - 1) / 12) ** 2)))
    fill(c, lid, KID, 0.5 + 0.012 * a, None)
    c.px[crown & ~np.roll(crown, 1, 0)] = KID[4]
    band = crown & (b > base - 4.4)
    fill(c, band, TEAL, 0.34 + 0.022 * a, None)
    edge = crown & ~np.roll(crown, -1, 1)
    c.px[edge] = np.round(c.px[edge] + (RIM - c.px[edge]) * 0.7)
    # A bow, and roses that were in bloom once
    for n, (i, far) in enumerate(((2, 19), (-1, 14))):
        line = [(x + 15 + i + k * (0.34 if n == 0 else 0.2) + (1.5 * math.sin(k * 0.3 - TAU * f / LOOP + n) * max(0, k - 6) / far), y - 4 + k, 1.25) for k in range(far)]
        mask, across, _ = stroke(c, line)
        fill(c, mask, TEAL, 0.44 - 0.2 * across)
    bow = ('.kk.......kk.', 'k33kk...kk44k', 'k3233kkk3334k', 'k32112432123k', 'k2223k3k3223k', 'k22kk.k.kk22k', '.kk.......kk.')
    c.art(x + 9, y - 9, bow, {str(i): TEAL[i] for i in range(5)} | {'k': INK})
    for i, j, big in ((-4, -1, False), (-18, 3, False), (-11, 0, True)):
        dark_rose(c, x + i, y + j, big)


ROSES = {
    True: ['...2332...', '..344332..', '.34t23431.', '243T1t2431', '2421TT1332', '1342t12431', '.23312332.', '..123321..', '...1221...'],
    False: ['..232..', '.34t32.', '242T231', '2312t31', '.13321.', '..121..'],
}


def dark_rose(c, x, y, big, lit=0.0):
    """Purple, nearly black, with something teal in the middle that has not quite gone out."""
    rows = ROSES[big]
    w, h = len(rows[0]), len(rows)
    x0, y0 = int(round(x - w / 2)), int(round(y - h / 2))
    for side, (i, j) in ((-1, (-1, h - 3)), (1, (w - 1, h - 4))):
        for a, b, t in ((0, 0, 2), (side, 0, 3), (side * 2, -1, 3), (side, 1, 1), (side * 2, 0, 2)):
            c.dot(x0 + i + a, y0 + j + b, LEAF[t])
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.':
                for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    if not (0 <= j + b < h and 0 <= i + a < w and rows[j + b][i + a] != '.'):
                        c.dot(x0 + i + a, y0 + j + b, INK)
    tones = {str(i): DUSK[i] for i in range(6)} | {'t': mix(TEAL[2], TEAL[4], lit), 'T': mix(TEAL[3], TEAL[5], lit)}
    c.art(x0, y0, rows, tones)


def opening(f):
    """How far the shears are open. Once a loop she tries whether they still cut."""
    t = f % LOOP
    ease = lambda k: k * k * (3 - 2 * k)
    if t < 14:
        return 0.16
    if t < 30:
        return 0.16 + 0.36 * ease((t - 14) / 16)
    if t < 36:
        return 0.52
    if t < 41:
        return 0.52 * (1 - ease((t - 36) / 5))
    if t < 48:
        return 0.0
    if t < 60:
        return 0.16 * ease((t - 48) / 12)
    return 0.16


def shears(c, x, y, f, hand):
    """x and y are where the bolt is. One half lies in her hand, the other moves."""
    wide = opening(f)
    cord = ramp('1a4a48 1f6f6a 4fa898')
    if not hand:
        for side, lean in ((-1, -0.13 - wide), (1, -0.13 + wide * 0.12)):
            s, d = math.sin(lean), math.cos(lean)
            # along: towards the tip. out: away from the edge that cuts.
            along = (c.xs - x) * s - (c.ys - y) * d
            out = ((c.xs - x) * d + (c.ys - y) * s) * side
            k = np.clip(along / 36, 0, 1)
            broad = 2.2 + 5.2 * np.sin(np.minimum(1, k * 1.02) * math.pi * 0.96) ** 0.8 * (1 - 0.35 * k)
            blade = (along >= -1) & (along <= 36) & (out >= -1.2 + 0.6 * k) & (out <= np.minimum(broad, (36 - along) * 0.62 + 0.4))
            v = np.where(out > broad * 0.62, 0.2, np.where(out > broad * 0.3, 0.4, 0.6)) + 0.2 * (side > 0) * (out < broad * 0.62)
            fill(c, blade, STEEL, v + 0.14 * ((np.floor(along) % 8 == 3) & (out > broad * 0.3)))
            c.px[blade & (out > np.minimum(broad, (36 - along) * 0.62 + 0.4) - 1)] = STEEL[3] if side > 0 else mix(STEEL[3], TEAL[2], 0.5)
            edge = blade & (out < 0.6 + 0.4 * k)
            c.px[edge] = TEAL[3]
            gleam = edge & (np.abs(along - ((f / LOOP * 2) % 1 * 70 - 16)) < 2.5)
            c.px[gleam] = TEAL[5]
            # The handle goes on below, to the other side
            back = -along
            bow = -out - (0.8 + 2.6 * np.sin(np.clip(back / 24, 0, 1) * math.pi))
            grip = (back >= 0) & (back <= 24) & (np.abs(bow) <= 1.7)
            fill(c, grip, cord, 0.3 + 0.35 * (np.floor(back + bow * 0.6) % 3 == 0) - 0.15 * bow * side)
            c.px[grip & (back > 21.5)] = BRASS[1]
            c.px[grip & (back < 4)] = STEEL[2]
        bolt = np.hypot(c.xs - x, c.ys - y)
        fill(c, bolt <= 2.5, BRASS, 0.55 - 0.16 * (c.xs - x) * 0.5 - 0.2 * (c.ys - y) * 0.5)
        c.dot(x, y, BRASS[0])
        if 41 <= f % LOOP <= 44:
            for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, 2), (0, -2)):
                if abs(a) + abs(b) < 1 + (f % LOOP in (42, 43)) * 2:
                    c.dot(x - 4.6 + a, y - 35 + b, TEAL[5])
        return
    # Four fingers around it
    hx, hy = x + 2, y + 14
    fist = inside(c, [(hx - 3.5, hy - 3.5), (hx + 2, hy - 4.5), (hx + 4.5, hy - 1), (hx + 3.5, hy + 4), (hx - 2, hy + 4.5), (hx - 4, hy + 1)])
    fill(c, fist, KID, 0.5 - 0.06 * (c.xs - hx))
    for n in range(3):
        c.line(hx - 4, hy - 1.6 + n * 2, hx + 0.6, hy - 2.2 + n * 2, KID[1])
        c.dot(hx - 3, hy - 2.6 + n * 2, KID[5])
    thumb, across, far = stroke(c, [(hx + 3, hy + 0.5, 1.3), (hx - 0.5, hy - 4, 1.1)])
    fill(c, thumb, KID, 0.62)


def greenhouse(f):
    """Her banner: what she has built, she herself, and what she is proud of."""
    c = Canvas(256, HIGH)
    n = int(f)
    under_rock(c, f)
    ribs(c)
    rocks_above(c)
    glasshouse(c, n)
    soul_sand(c)
    for x, y, high, at in ((110, 68, 9, 0.1), (199, 67, 9, 0.4), (241, 71, 10, 0.7), (4, 72, 10, 0.25)):
        c.halo(x, y - 3, high * 1.7, TEAL[3], 0.7 + 0.1 * wave(f, 6, at), (0.1, 0.22, 0.36))
        soul_fire(c, x, y, f, high, at)
    for x, y, high in ((MID - 15, 67, 3), (MID + 15, 67, 3), (MID - 26, 76, 6), (MID + 26, 76, 6)):
        c.halo(x, y - high - 2, 7, TEAL[3], 0.8, (0.14, 0.3, 0.5))
        for j in range(high):
            c.line(x - 1 - (j < 1), y - j, x + 1 + (j < 1), y - j, IRON[1] if j % 2 else IRON[2])
        lantern(c, x, y - high, f, x * 0.1)
    souls(c, f, 11, 3)
    prize(c, 222, 74, n)
    c.halo(56, 30, 44, FOG[6], 0.7, (0.14, 0.3, 0.46))
    florist(c, 62, 1, n)
    for x, high, lean, at, big in ((24, 10, -0.3, 0.5, False), (14, 18, 0.2, 0.0, True), (98, 18, 0.1, 0.4, True), (189, 11, 0.4, 0.75, False), (180, 17, -0.3, 0.6, True), (256, 13, -0.2, 0.2, False), (249, 20, -0.1, 0.85, True)):
        wither_rose(c, x, 79, high, f, lean, at, big)
    return framed(c)


# ---- The club, for the part of Nightshade

# Patent leather, brocade, hair and skin as in tools/make_creatures.py, and the four colours of the floor as in tools/make_textures.py
PATENT = ramp('0b090f 15111c 221d2d 352e46 514767 8f82b0 d6cdf0')
BROCADE = ramp('1e0a26 35103f 511a5c 6c2578 9038a0 b455bd e09ae6')
BERRY = ramp('16081f 241033 38174f 4b1f68 6c3492 9450bd c489e6')
SALLOW = ramp('6a4258 a0707c cf9f95 edc9b9 fadfd2 fff3ea')
NEON = ramp('8f1f5e ff4fa3 ffb3da fff0f8')
TAR = ramp('0c0a11 15121c 211c2c 332c43 544a6b 8d84a3')
CRYPT = ramp('0c0912 15101d 1f182b 2b223b 3a2f4e 4d4064 65557c')
VELVET = ramp('14041a 1f0726 320d3c 4a1456 631c70 80308c')
MOON_STEEL = ramp('0f0d16 1c1926 383349 5f5878 9a92b8 e2dcf5')
LILAC, PINK, CYAN, BLUE = FLOORS = [ramp(tones) for tones in ('2a0f52 4a1f86 7434c0 a050ee c79bff f4e9ff', '4c1036 86205c c23480 ff4fa3 ff9fd0 fff0f8', '0c3a4c 155a72 2590aa 46c8d8 96ecf7 effdff', '191a58 2c2f92 434bc4 5f6cf0 aab2ff f0f2ff')]
GAS = rgb('e066ff')

SIGNS = {
    'moon': ['....VVVV...', '..VVV..V.C.', '.VV...V.CCC', '.V...VV..C.', 'VV...V.....', 'V....V.....', 'VV...VV....', '.V....VV..V', '.VV....VVVV', '..VVV...VV.', '....VVVVV..'],
    'heart': ['..PPP...PPP..', '.PP.PP.PP.PP.', 'PP...PPP...PP', 'P.....P.....P', 'P........C..P', 'PP..C...C..PP', '.PP..C.C..PP.', '..PP..C..PP..', '...PP...PP...', '....PP.PP....', '.....PPP.....', '......P......'],
    'bat': ['V....V..V....V', 'VV...VVVV...VV', 'V.VVVV..VVVV.V', 'V...V.PP.V...V', 'V............V', 'VV.VV....VV.VV', '.VVVVV..VVVVV.', '.V...VVVV...V.', '......VV......'],
    'boot': ['PPPPPP......', 'P....P......', 'PCCCCP......', 'P....P......', 'PCCCCP......', 'P....PPPP...', 'P.......PP..', 'P.........P.', 'PPPPPPPPPPPP', 'CCCCCCCCCCCC', 'C...C..C...C', 'CCCCC..CCCCC'],
}
# Where all lines of the hall meet, and how wide and high its far end is
FAR, WIDE, ABOVE, BELOW = (146, 30), 50, 26, 21


def beat(f):
    """Which of the eight it is, and how much of it has passed."""
    k = f / LOOP * 8
    return int(k) % 8, k % 1


def neon(c, x, y, name, glow):
    """A sign. The gas is white inside, and what is around it shines on the wall."""
    rows = SIGNS[name]
    hues = {'V': LILAC, 'P': PINK, 'C': CYAN}
    w, h = len(rows[0]), len(rows)
    c.halo(x + w / 2, y + h / 2, 15, hues[rows[0].strip('.')[0]][3], 0.45 + 0.45 * glow, (0.1, 0.22, 0.36))
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != '.':
                    c.dot(x + i + a, y + j + b, hues[ch][1])
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch != '.':
                c.dot(x + i, y + j, hues[ch][5 if glow > 0.7 else 4 if glow > 0.25 else 3])


def tube(c, x0, y0, x1, y1):
    """A straight one, held by clamps."""
    n = int(max(abs(x1 - x0), abs(y1 - y0)))
    flat = abs(x1 - x0) > abs(y1 - y0)
    for i in range(n + 1):
        x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
        for side, tone in ((0, rgb('fff7ff')), (1, GAS)):
            c.dot(x + (not flat) * side, y + flat * side, TAR[4] if i % 7 == 3 else tone)


def speaker(c, x, y, size, pump):
    """One box with one cone in it. On the beat it comes towards whoever stands there."""
    mid, r = (size - 1) / 2, size * 0.39
    for j in range(size):
        for i in range(size):
            edge = min(i, j, size - 1 - i, size - 1 - j)
            corner = min(i, size - 1 - i) + min(j, size - 1 - j)
            d = math.hypot(i - mid, j - mid)
            tone = TAR[5] if corner == 1 else TAR[0] if edge == 0 else TAR[3 if j == 1 else 1 + (i * 5 + j * 3) % 7 // 5]
            if d <= r + pump * 0.45:
                if d > r + pump * 0.45 - 1.15:
                    tone = PINK[3] if pump > 0.5 else PINK[2] if pump > 0 else TAR[4]
                elif d < r * (0.3 + 0.2 * pump):
                    tone = TAR[5 if i + j < 2 * mid else 4]
                else:
                    tone = TAR[3 if i + j > 2 * mid or pump > 0.5 else 2]
            c.dot(x + i, y + j, tone)


def hall(c, f):
    """Below the crypt: brick, velvet, and a floor that knows the beat."""
    now, k = beat(f)
    dx, dy = c.xs - FAR[0], c.ys - FAR[1]
    sides, up, down = np.abs(dx) / WIDE, -dy / ABOVE, dy / BELOW
    near = np.maximum(np.maximum(sides, 1), np.maximum(up, down))
    # Brick, on all three sides. Further down the hall it is darker.
    deep = 84 / near
    wall = np.where(sides >= near, deep, dx + 200)
    course = dy / near + 60
    row = np.floor(course / 4.2)
    joint = (course % 4.2 < 1.1 / near) | ((wall + row % 2 * 5) % 10 < 1.1 / near)
    v = 0.5 + 0.12 * np.sin(row * 2.4 + np.floor((wall + row % 2 * 5) / 10) * 3.7) - 0.16 * np.abs(near - 1.5) - 0.1 * (sides < near)
    fill(c, np.ones_like(joint), CRYPT, v - 0.3 * joint, None)
    # Iron under the roof
    fill(c, up >= near, TAR[:4], 0.2 + 0.4 * (np.abs((dx / near) % 17 - 8) < 2), None)
    # The floor of the hall, and the one in the middle of it
    ground = down >= near
    fill(c, ground, CRYPT, 0.34 + 0.12 * ((np.floor(dx / near / 6) + np.floor(deep / 6)) % 2) - 0.1 * (near - 1), None)
    size = 7.8
    across, along = dx / near / size + 5.5, deep / size
    i, j = np.floor(across).astype(int), np.floor(along).astype(int)
    dance = ground & (across >= 0) & (across < 11)
    gap = np.minimum(across % 1, 1 - across % 1) * size * near < 0.75
    gap |= (np.floor(along) != np.floor(84 / np.maximum(near - 1 / BELOW, 0.5) / size))
    hue = (i + 2 * j + now * 3) % 4
    glow = 0.5 - 0.24 * min(1, k * 1.4) + 0.24 * ((i * 7 + j * 3 + now * 3) % 5 == 0)
    heart = np.hypot(across % 1 - 0.5, along % 1 - 0.5)
    v = glow + 0.3 * (1 - 1.5 * heart) - 0.16 * np.abs(dx) / 96
    for n in range(4):
        fill(c, dance & (hue == n), FLOORS[n], v, None)
        fill(c, dance & gap & (hue == n), FLOORS[n], 0.06, None)
    for side, high in ((-1, 14), (1, 14), (1, 2)):
        c.light(np.clip(1 - np.abs(dy + high * near) / 11, 0, 1) * (dx * side > 51) * 0.6, GAS, (0.1, 0.2))
        tube(c, FAR[0] + side * 52, FAR[1] - high * 1.04, FAR[0] + side * 110, FAR[1] - high * 2.2)


def stage(c, f):
    """Where the music comes from: velvet, more speakers than anybody needs, and two turntables that she has left alone for now."""
    now, k = beat(f)
    mid = FAR[0]
    pump = max(0, 1 - k * 2.2)
    # The curtain moves a little, as if somebody stood behind it.
    fold = (c.xs - mid) * 0.95 + 0.5 * np.sin(c.ys * 0.1 + TAU * f / LOOP)
    cloth = (np.abs(c.xs - mid) <= 37) & (c.ys >= 6) & (c.ys < 46)
    fill(c, cloth, VELVET, 0.42 + 0.3 * np.sin(fold) + 0.14 * np.sin(fold * 0.5 + 1) - 0.006 * (c.ys - 6), None)
    for x in range(mid - 38, mid + 39):
        c.dot(x, 4, INK)
        c.dot(x, 5, BRASS[1 + (x % 4 == 1)])
        c.dot(x, 6, VELVET[0])
    for side in (-1, 1):
        # A pillar at either end, with a tube up its side
        for j in range(3, 51):
            for i in range(9):
                block = j < 8 or j > 44
                c.dot(mid + side * (44 + i), j, INK if i in (0, 8) else CRYPT[(5 if (i + j) % 4 else 3) if block else (3, 5, 4, 2, 5, 3, 2)[i - 1]])
    for name, i, top in (('moon', -28, 12), ('heart', -6, 11), ('bat', 16, 13)):
        neon(c, mid + i, top, name, max(0.3, 1 - 0.7 * k) if now % 2 or name == 'heart' else 0.3)
    for side in (-1, 1):
        x = mid + side * 20
        c.halo(x, 28, 13, GAS, 0.6, (0.1, 0.22, 0.36))
        tube(c, x - 9, 27, x + 9, 27)
        c.halo(mid + side * 48, 26, 15, GAS, 0.5, (0.1, 0.22, 0.36))
        tube(c, mid + side * 48, 11, mid + side * 48, 41)
    # The boards, and the iron they stand on
    for x in range(mid - 53, mid + 54):
        for y in range(44, 53):
            plate = (x - mid) % 9 == 4
            c.dot(x, y, (HIDE[3 if (x * 3 + y) % 7 else 2] if y < 46 else IRON[3] if y == 46 else INK if plate or y == 52 else IRON[3] if y == 48 and (x - mid) % 9 in (2, 6) else IRON[1 + (y < 50)]))
    # The boxes she stands behind when she works
    for x in range(mid - 13, mid + 14):
        for y in range(36, 44):
            c.dot(x, y, INK if x in (mid - 13, mid + 13) else TAR[4] if y == 36 else TAR[1 + ((x - mid) % 9 == 4)])
    for i in (-9, 0, 9):
        c.art(mid + i - 1, 38, ('.VV', 'VV.', 'VV.', '.VV'), {'V': LILAC[3 if k < 0.5 else 2]})
        c.line(mid + i - 2, 35, mid + i + 2, 35, TAR[0])
        c.dot(mid + i, 35, (PINK if i else CYAN)[3])
    for side in (-1, 1):
        for col, high in ((0, 3), (1, 2)):
            for n in range(high):
                x = mid + side * (38 - col * 10) - 5
                speaker(c, x, 35 - n * 10, 10, pump if (n + col) % 2 == 0 or now % 2 else 0)


def decks(c, x, y, f, slide):
    """What she would rather be doing. x and y are the middle of the record, and slide is how far somebody has pushed it."""
    now, k = beat(f)
    board = inside(c, [(x - 19, y - 6), (x + 17, y - 6), (x + 21, y + 6), (x - 23, y + 6)], False)
    fill(c, board, TAR, 0.64 - 0.012 * (c.ys - y) + 0.1 * (c.ys < y - 4.5))
    front = (np.abs(c.xs - x + 1) <= 22) & (c.ys > y + 6)
    fill(c, front, TAR, 0.24 + 0.5 * (c.ys == y + 7))
    # The same sign as on every box in the club
    c.art(x - 11, y + 8, ('.P.......VV.......P.', 'PPP.....VV.......PPP', '.P......VV........P.', '........VVV.V.......', '.........VVV........'), {'P': PINK[4], 'V': LILAC[4]})
    for n in range(4):
        for j in range(1 + int((1 - k) * (2.5 + 2 * math.sin(now * 2.4 + n * 1.9)))):
            for side in (-1, 1):
                c.dot(x - 1 + side * (20 - n * 2), y + 12 - j, (CYAN, CYAN, LILAC, PINK, PINK)[j][3])
    # Once around in two beats
    a = TAU * f / LOOP * 4 + slide
    i, j = (c.xs - x), (c.ys - y) * 2.7
    d = np.hypot(i, j)
    turn = np.cos(2 * (np.arctan2(j, i) - a))
    vinyl = d <= 14.5
    fill(c, vinyl, TAR, 0.1 + 0.1 * (np.floor(d / 1.6) % 2) + 0.42 * (turn > 0.84))
    fill(c, d <= 5, NEON, np.where(np.cos(np.arctan2(j, i) - a) > 0, 0.66, 0.34), None)
    c.dot(x, y, INK)
    # The arm of it
    c.line(x + 16, y - 5, x + 15, y + 1, SILVER[3])
    c.line(x + 15, y + 1, x + 10, y + 3, SILVER[2])
    c.dot(x + 9, y + 3, NEON[1])
    c.dot(x + 16, y - 5, SILVER[1])
    c.dot(x + 17, y - 5, SILVER[2])


def scythe(c, pole, f):
    """Black, and sharp enough to split a beat. It comes apart in the middle, but nobody has to know that yet."""
    (x0, y0), (x, y) = pole
    mask, across, far = stroke(c, [(x0, y0, 1.3), (x, y, 1.3)])
    cord = ramp('2f1140 5d2878 9a4fbf')
    fill(c, mask, MOON_STEEL, 0.5 - 0.34 * across)
    fill(c, mask & (far < 0.52), cord, 0.3 - 0.3 * across + 0.5 * (np.floor(far * 27 + across * 0.4) % 2), None)
    c.px[mask & (np.abs(far - 0.53) < 0.014)] = MOON_STEEL[5]
    c.px[mask & (np.abs(far - 0.56) < 0.014)] = NEON[1]
    edge = round_about([(x + a, y + b) for a, b in ((-25, 27), (-20.5, 17), (-15, 10.5), (-8, 7), (0, 6.5), (5, 5.5))], False, 9)
    back = round_about([(x + a, y + b) for a, b in ((4, -1), (1, -4.6), (-7, -5.6), (-15, -2.4), (-21, 5), (-24.6, 14), (-25, 27))], False, 9)
    blade = inside(c, edge + back, False)
    away = np.min([np.hypot(c.xs - a, c.ys - b) for a, b in edge], 0)
    c.light(np.clip(1 - away / 9, 0, 1) * (0.7 + 0.1 * wave(f, 2)), LILAC[3], (0.14, 0.3, 0.46))
    fill(c, blade, MOON_STEEL, 0.7 - 0.05 * away + 0.16 * (np.abs(away - 5) < 0.6))
    rims(c, blade, None, MOON_STEEL[4], 0.8)
    fill(c, blade & (away < 2.3), LILAC, 0.62 + 0.3 * (away < 1.2), None)
    # It catches the light twice a loop.
    at = int(f / LOOP * 2 % 1 * 3 * len(edge))
    if at < len(edge):
        c.px[blade & (away < 4) & (np.hypot(c.xs - edge[at][0], c.ys - edge[at][1]) < 3)] = rgb('ffffff')
    # What holds it
    collar, across, far = stroke(c, [(x + 2, y + 6.5, 2.2), (x - 0.6, y - 2, 2.2)])
    fill(c, collar, MOON_STEEL, 0.62 - 0.3 * across)
    fill(c, collar & (np.abs(far - 0.45) < 0.12), NEON, 0.35, None)


# 17 wide. The liner has seen better hours, one brow is up, and one corner of the mouth is already winning.
NIGHTSHADE_FACE = [
    '.233333444443332.',
    '23333344444444332',
    '23333444444444433',
    '23333444444444433',
    '233334444444bbb33',
    '23bb344443bb444b3',
    '2333bbb4443444433',
    '23EEEE344443EEEE3',
    'KEKKKKE444EKKKKEK',
    '3KKKKKK444KKKKKK3',
    '2KWGHWK343KWGHWK3',
    '23EAAWE345EWAAE43',
    '223EEE33453EEE443',
    '22333333455433443',
    '.2333333355334443',
    '.223333312134443.',
    '.2233333333333K3.',
    '..2233LMMLMMKK3..',
    '..222KKKKKKK333..',
    '...223MmllM333...',
    '....223MMM333....',
    '.....22333332....',
    '......222222.....',
]

# Her eyes: open, half shut, shut, and looking at the record. From the wing of the liner down to what has run.
NIGHTSHADE_EYES = [
    NIGHTSHADE_FACE[8:12],
    ['KEKKKKE444EKKKKEK', '3KKKKKK444KKKKKK3', '2KKKKKK343KKKKKK3', '23EAAWE345EWAAE43'],
    ['3eEEEEe444eEEEEe3', '3eeEEee444eeEEee3', '2KeeeeK343KeeeeK3', '23KKKKe345eKKKK43'],
    ['KEKKKKE444EKKKKEK', '3KKKKKK444KKKKKK3', '2KWWGHK343KWWGHK3', '23EWAAE345EEWAAE3'],
]

# The first holds on, the second keeps a record from turning too early.
NIGHTSHADE_HANDS = [
    '...kkkkk..',
    '.kk4443k..',
    'kSG2444kk.',
    'kGGkkkk43k',
    'kGGg4443kk',
    'kSGgkkkkk.',
    'kGGg4443k.',
    'kGggkkkkk.',
    '.kgg4433k.',
    '..kkkkkk..',
], [
    '..kkkk.......',
    '.kGGGGkkkk...',
    'kGGSGGg444kk.',
    'kGGGGGg3444Nk',
    '.kGGSG34kkkk.',
    '..kgGg3444Nk.',
    '...kk34kkkk..',
    '..k444k344Nk.',
    '..kNkk.kkkk..',
    '...k.........',
]


def nightshade(c, x, y, f):
    """From the knot in her hair to the chain on her belt. The hall lights her from the right, in pink. y is the top of the picture she stands in."""
    t = f % LOOP
    now, k = beat(t)
    sway, breath = wave(f), 1 if t % 40 in range(12, 32) else 0
    low = y + 3
    up = low - breath
    at = lambda *points: [(x + p[0], up + p[1]) + tuple(p[2:]) for p in points]
    down = lambda *points: [(x + p[0], low + p[1]) + tuple(p[2:]) for p in points]
    u, j = c.xs - x, c.ys - up
    pink, violet = mix(NEON[1], NEON[2], 0.3), LILAC[3]
    # Her head keeps the time.
    head = up + (1 if k < 0.35 else 0)

    # The ponytail: straight up, and then a long way down
    swing = lambda q: (2.2 * sway + 0.9 * wave(f, 8, -q * 0.012)) * max(0, q - 8) / 40
    tail = round_about([(x + p + swing(q), head + q, w) for p, q, w in ((2, 8, 2.2), (5, 3, 3.4), (12, 1.5, 4.6), (19.5, 6, 5.6), (24, 15, 6.2), (26, 26, 6), (26, 37, 5), (24.5, 46, 3.4), (22.5, 54, 0.8))], False, 5)
    mask, over, far = stroke(c, tail)
    strands = 0.46 + 0.2 * np.sin(over * 7 + far * 9) + 0.14 * np.sin(over * 15 + 1) - 0.16 * over * (far > 0.3) + 0.1 * (far < 0.35)
    fill(c, mask, BERRY, strands)
    fill(c, mask & (np.abs(over + 0.28 - 0.25 * np.sin(far * 8)) < 0.17) & (far > 0.16), NEON[:3], 0.3 + 0.5 * np.sin(far * 16) ** 2, None)
    rims(c, mask, pink, violet, 0.6)

    # The coat, as far as it is behind her
    tails = inside(c, down((-9, 56), (-13, 64), (-18, 72), (-21, 84), (21, 84), (18, 72), (13, 64), (9, 56)))
    fill(c, tails, PATENT, 0.22 + 0.22 * np.sin(u * 0.85 + 0.6) + 0.006 * u)
    # Tartan, and a belt with a chain that is not attached to anything
    hips = inside(c, down((-7, 57), (-10, 65), (-11, 84), (11, 84), (10, 65), (7, 57)))
    plaid = ramp('1b0f26 2a1838 46285c 7d2c66 cf4a90')
    lines = (np.floor(u + 40) % 5 == 0).astype(int) + (np.floor(c.ys - low) % 5 == 1)
    fill(c, hips, plaid, 0.3 + 0.26 * lines + 0.004 * u, None)

    # Neck and shoulders
    fill(c, inside(c, at((-3.6, 28), (-3.8, 36), (-10, 40), (-10, 47), (10, 47), (10, 40), (3.8, 36), (3.6, 28)), False), SALLOW, 0.62 + 0.012 * u - 0.5 * np.exp(-((j - 37) / 1.9) ** 2) * (np.abs(u) < 4.5), None)
    for side in (-1, 1):
        c.line(x + side * 2, up + 41, x + side * 7, up + 39, SALLOW[2])
    # The corset
    body = inside(c, at((-2, 44), (-6, 42), (-10.5, 43), (-11.4, 46.5), (-10, 50), (-7.4, 56), (-7.4, 60), (0, 63), (7.4, 60), (7.4, 56), (10, 50), (11.4, 46.5), (10.5, 43), (6, 42), (2, 44)))
    fill(c, body, BROCADE, 0.4 + 0.016 * u + 0.34 * np.exp(-((np.abs(u) - 5) / 3.4) ** 2 - ((j - 45) / 2.6) ** 2) - 0.24 * np.exp(-((j - 49.6) / 1.3) ** 2) + 0.14 * (j > 51) * (np.floor(np.abs(u) + 0.5) % 3 == 0))
    for i in range(-10, 11):
        c.dot(x + i, up + 43 + round(0.05 * (abs(i) - 6) ** 2 * (abs(i) < 6) - 0.4), BROCADE[6] if i % 2 else PATENT[0])
    for q in range(45, 61):
        for i in (-1, 0, 1):
            c.dot(x + i, up + q, PATENT[0])
        c.dot(x + (0, 1, 0, -1)[q % 4], up + q, SILVER[3])
        if q % 2:
            c.dot(x + (-1 if q % 4 == 1 else 1), up + q, SILVER[2])

    # The front of the coat, open. Patent leather: what it does not swallow it throws back.
    def leather(mask, v):
        fill(c, mask, PATENT, v)
        rims(c, mask, pink, violet, 0.7)

    for side in (-1, 1):
        panel = inside(c, [(x + side * a, up + b) for a, b in ((4.5, 36), (10, 38), (17, 41), (17.5, 47), (13.5, 53), (10, 58), (13, 64), (18, 72), (20, 84), (12, 84), (10, 72), (7.8, 63), (7, 57.5), (9.4, 51.5), (11, 46.5), (9, 42), (6, 39.5))], False)
        bend = np.abs(u) - np.interp(c.ys - up, (36, 46, 58, 72, 84), (8, 13.5, 8.6, 13.5, 16))
        leather(panel, 0.38 + 0.38 * np.exp(-((bend + 0.4) / 0.9) ** 2) + 0.12 * (bend < -2) + 0.03 * side)
    belt = inside(c, down((-7.6, 59.4), (-8.4, 62.6), (8.4, 62.6), (7.6, 59.4)), False)
    fill(c, belt, PATENT, 0.2)
    for i in range(-7, 8, 2):
        c.dot(x + i, low + 61, SILVER[2])
    for a, b, tone in ((-1, 60, 3), (0, 60, 3), (1, 60, 2), (-1, 61, 3), (1, 61, 2), (-1, 62, 2), (0, 62, 2), (1, 62, 1)):
        c.dot(x + a, low + b, SILVER[tone])
    for i in range(13):
        c.dot(x - 8 + i, low + 63 + 4.6 * math.sin(i / 12 * math.pi) + 0.3 * sway, SILVER[3 if i % 2 else 1])

    def sleeve(points, facing):
        mask, across, far = stroke(c, points)
        leather(mask, 0.42 - 0.24 * across * facing + 0.44 * (np.abs(across * facing + 0.42) < 0.2))

    # One hand keeps hold of the scythe, the other is on the record. Every fourth beat it cannot help itself.
    slide = math.sin(TAU * 2 * k) if now % 4 == 3 else 0
    decks(c, x + 46, low + 60, f, slide)
    sleeve(at((-17, 43.5, 4.6), (-22.5, 51, 4)) + down((-25, 57, 3.7), (-23, 60.5, 3.5), (-17, 61.5, 3.1)), -1)
    sleeve(at((17, 43.5, 4.6), (22.5, 51, 4)) + down((26, 54.5, 3.7)), 1)
    # Cuffs, turned back
    for (x0, y0), (x1, y1) in (down((-23.5, 57.6), (-17, 61)), down((24, 53), (31, 56.4))):
        long = math.hypot(x1 - x0, y1 - y0)
        dx, dy = (x1 - x0) / long, (y1 - y0) / long
        leather(inside(c, [(x0 + dy * 5.2, y0 - dx * 5.2), (x1 + dy * 3.8, y1 - dx * 3.8), (x1 - dy * 3.8, y1 + dx * 3.8), (x0 - dy * 5.2, y0 + dx * 5.2)], False), 0.54 - 0.05 * ((c.xs - x0) * dx + (c.ys - y0) * dy))
        c.line(x0 + dy * 4.6, y0 - dx * 4.6, x0 - dy * 4.6, y0 + dx * 4.6, PATENT[5])
    # Over her shoulder, where other people wear a bag
    scythe(c, [(x - 5, low + 82), (x - 30, low + 3)], f)
    # Three studs on either side, as is the law
    for side in (-1, 1):
        for n in range(3):
            c.dot(x + side * (14 + n * 2.6), up + 40 + n * 1.3, SILVER[3])
            c.dot(x + side * (14 + n * 2.6), up + 41 + n * 1.3, SILVER[1])
    # A collar that stands up, lined with plum
    for side in (-1, 1):
        flap = inside(c, [(x + side * a, up + b) for a, b in ((4, 41), (5.4, 35), (11.5, 29.5), (14, 33), (13, 39), (8, 43))], False)
        fill(c, flap, BROCADE[:4], 0.5 - 0.06 * (np.abs(u) - 8))
        rims(c, flap, PATENT[5], PATENT[5], 0.9)

    # Her head. Shaved on one side, for the summer. That was nine winters ago.
    skull = inside(c, [(x + a, head + b) for a, b in ((-9.5, 20), (-10.5, 13), (-8, 7), (0, 4.5), (7, 6), (11, 11), (11.8, 18), (9.6, 26), (-7, 28))])
    fill(c, skull, [mix(SALLOW[2], BERRY[1], k) for k in (0.78, 0.62, 0.4)], 0.2 + 0.5 * ((c.xs + c.ys * 2) % 4 == 0) + 0.02 * (c.ys - head - 14))
    tones = {str(i): SALLOW[i] for i in range(6)} | {'b': BERRY[1], 'K': rgb('160a1a'), 'E': rgb('8d5b7c'), 'e': rgb('b08291'), 'W': rgb('fff6f2'), 'A': rgb('ffb52e'), 'G': rgb('c8701a'), 'H': rgb('fff0b0'), 'L': rgb('7a1f55'), 'M': rgb('5c1444'), 'm': rgb('8f2f66'), 'l': rgb('c76a9a')}
    look = 1 if t in (14, 17, 42, 45) else 2 if t in (15, 16, 43, 44) else 3 if 22 <= t < 42 else 0
    wink = 1 if t in (61, 67) else 2 if 61 < t < 67 else look
    c.art(x - 9, head + 14, NIGHTSHADE_FACE, tones)
    c.art(x - 9, head + 22, [a[:8] + b[8:] for a, b in zip(NIGHTSHADE_EYES[look], NIGHTSHADE_EYES[wink])], tones)
    for q in range(28, 34):
        c.dot(x + 6 - (q > 30), head + q, pink, 0.35)
    c.art(x + 8, head + 20, ('.kkk.', 'k443k', 'k424S', 'k32Sk', '.k3k.', '.kSk.', '..S..'), {'k': INK, 'S': SILVER[3], '4': SALLOW[3], '3': SALLOW[2], '2': SALLOW[1]})

    # All the rest is combed back, except for what has never listened.
    def hair(points, v):
        mask = inside(c, [(x + a, head + b) for a, b in points])
        fill(c, mask, BERRY, v)
        rims(c, mask, BERRY[5], BERRY[5], 0.5)
        return mask

    turn = np.arctan2(c.ys - head - 5, c.xs - x - 3)
    hair(((-10.5, 22), (-11.5, 13), (-9, 6.5), (-3, 3.4), (3, 3), (8, 5), (11, 9.5), (8.5, 12.5), (3, 13), (-5, 17), (-8, 24)), 0.44 + 0.24 * np.sin(turn * 13) + 0.1 * np.sin(turn * 29))
    sweep = np.hypot((c.xs - x - 12) * 0.8, c.ys - head - 30)
    bangs = hair(((6, 8.5), (8.5, 12), (5, 14.5), (0, 16), (-5, 18.2), (-8, 22), (-9, 28), (-8.4, 36), (-9.2, 43), (-11.6, 48), (-13.4, 41), (-13.2, 32), (-12.6, 22), (-10.5, 13), (-3, 8.5)), 0.5 + 0.24 * np.sin(sweep * 1.9) - 0.006 * (c.ys - head - 14))
    fill(c, bangs & (np.abs(sweep - 20.6) < 1.1), NEON[:3], 0.5 + 0.3 * np.sin(c.ys * 0.5), None)
    knot, across, far = stroke(c, [(x + 0.4, head + 7, 2), (x + 5.6, head + 4.6, 2)])
    fill(c, knot, PATENT, 0.55 - 0.3 * across)
    fill(c, knot & (np.abs(across) < 0.4), SILVER, 0.4 + 0.5 * (np.floor(c.xs) % 2 == 0), None)

    # Gloves, for a better grip. Without fingers: how else would anybody see the nail polish?
    tones = {str(i): SALLOW[i] for i in range(6)} | {'k': INK, 'g': PATENT[2], 'G': PATENT[4], 'S': SILVER[3], 'N': NEON[0]}
    c.art(x - 17, low + 56, NIGHTSHADE_HANDS[0], tones)
    c.art(x + 31 + round(1.4 * slide), low + 52, NIGHTSHADE_HANDS[1], tones)


def platforms(c, x, base, f):
    """Everybody asks about them. They are not for sale."""
    now, k = beat(f)
    hop = base - (1 if k < 0.2 else 0)

    def boot(x, v):
        """Seen from the side. x is the ankle."""
        at = lambda *points: [(x + a, hop + b) for a, b in points]
        i, j = c.xs - x, c.ys - hop
        leather = inside(c, at((-6.4, -38), (6.4, -38), (6.6, -31), (5.6, -23), (6.4, -15), (7.4, -9), (-15, -9), (-16, -13), (-13.6, -16.6), (-9, -18), (-6, -20.4), (-5, -25), (-6.2, -32)), False)
        shine = np.exp(-((i + 3.4) / 1.1) ** 2) * (j < -17) + 1.2 * np.exp(-((i + 11) / 2.4) ** 2 - ((j + 14.6) / 1.2) ** 2)
        fill(c, leather, PATENT, v + 0.55 * shine + 0.16 * np.exp(-((i - 3) / 1) ** 2) * (j < -12) - 0.012 * i)
        rims(c, leather, NEON[1], LILAC[3], 0.7)
        opening = (i / 6.6) ** 2 + ((j + 38) / 1.9) ** 2 <= 1
        fill(c, opening, BROCADE[:5], 0.5 + 0.06 * i)
        # Two buckles would have been enough.
        for n, (y, left, right, b) in enumerate(((-34, -6, 6, -1), (-30, -6, 6, -1), (-26, -5, 5, 0), (-22, -5, 5, 0), (-17, -9, 6, -2))):
            c.line(x + left, hop + y, x + right, hop + y, PATENT[4])
            c.line(x + left, hop + y + 1, x + right, hop + y + 1, PATENT[0])
            lit = (now + n) % 5 == 0
            c.art(x + b, hop + y - 1, ('SSs', 'SkD', 'sDD'), {'S': SILVER[3], 's': SILVER[3 if lit else 2], 'D': SILVER[2 if lit else 1], 'k': INK})
        # The soles, and the light in them
        sole = inside(c, at((-17, -8.6), (8, -8.6), (8.4, 0.4), (1.4, 0.4), (-1, -3), (-4.6, -3), (-6.4, 0.4), (-15, 0.4), (-17.4, -4)), False)
        fill(c, sole, PATENT, 0.3 + 0.25 * (j < -7) - 0.16 * (j > -3) + 0.14 * (np.floor(i) % 3 == 0) * (j > -3))
        for a in range(-17, 9):
            c.dot(x + a, hop - 6, NEON[2 if k < 0.5 else 1])
            c.dot(x + a, hop - 5, NEON[1 if k < 0.5 else 0])

    c.halo(x, hop - 20, 32, NEON[1], 0.6 + 0.2 * (k < 0.35), (0.1, 0.2, 0.32))
    boot(x + 13, 0.24)
    boot(x - 2, 0.34)


def club(f):
    """Her banner: what she keeps under the ground, she herself, and what she is known for."""
    c = Canvas(256, HIGH)
    n = int(f)
    k = beat(n)[1]
    hall(c, n)
    stage(c, n)
    # Two lights that have been looking for somebody all night
    for side, hue in ((-1, CYAN[4]), (1, PINK[4])):
        a = math.pi / 2 + side * (0.35 + 0.4 * wave(f, 2, 0.1 * side))
        off = np.abs(np.arctan2(c.ys + 6, c.xs - FAR[0] - side * 34) - a)
        for wide in (0.13, 0.08):
            c.px[off < wide] = mix(c.px[off < wide], hue, 0.13)
    c.halo(54, 34, 46, LILAC[2], 0.8, (0.12, 0.26, 0.4))
    neon(c, 7, 46, 'boot', 0.6 if k < 0.6 else 0.3)
    nightshade(c, 58, 1, n)
    for x in (211, 229):
        speaker(c, x, 60, 18, max(0, 1 - k * 2.2))
    platforms(c, 228, 59, n)
    return framed(c)


# ---- Making files of it

def scaled(px, by):
    return np.repeat(np.repeat(px, by, 0), by, 1).astype(np.uint8)


def still(px, by, path, alpha=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img = Image.fromarray(scaled(px, by), 'RGB') if alpha is None else Image.fromarray(np.dstack([scaled(px, by), scaled(alpha[..., None], by)[..., 0]]), 'RGBA')
    colours = img.getcolors(256)
    if alpha is None and colours:
        flat = Image.new('P', img.size)
        flat.putpalette(sum((list(c) for _, c in colours), []))
        img = img.quantize(palette=flat, dither=Image.Dither.NONE)
    img.save(path, optimize=True)
    return os.path.getsize(path)


def palette(stack, most=255):
    """Every colour that is used, or, if there are too many, few that come close to all of them. The rarest are merged first."""
    codes = stack[..., 0].astype(np.uint32) << 16 | stack[..., 1].astype(np.uint32) << 8 | stack[..., 2]
    colours, index = np.unique(codes, return_inverse=True)
    index = index.reshape(codes.shape)
    table = np.stack([colours >> 16 & 255, colours >> 8 & 255, colours & 255], 1).astype(float)
    if len(table) <= most:
        return table.astype(int), index
    count = np.bincount(index.ravel()).astype(float)
    weight = np.array([3.0, 4.0, 2.0])
    # Take the colour that is missed the most, again and again. Rare but bright ones survive this way.
    chosen = [int(np.argmax(count))]
    far = ((table - table[chosen[0]]) ** 2 * weight).sum(1)
    while len(chosen) < most:
        chosen.append(int(np.argmax(far * count ** 0.35)))
        far = np.minimum(far, ((table - table[chosen[-1]]) ** 2 * weight).sum(1))
    kept = table[chosen]
    to = np.array([np.argmin(((kept - c) ** 2 * weight).sum(1)) for c in table])
    return kept.astype(int), to[index]


def moving(frames, by, path, ms, alpha=None):
    """One palette for all pictures, and in each only what has changed since the last."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    table, index = palette(np.stack(frames).astype(np.uint8))
    clear = len(table)
    colours = [int(v) for v in table.ravel()] + [0, 0, 0]
    images, before = [], None
    for picture in index:
        shown = picture.copy()
        if before is not None:
            shown[picture == before] = clear
        if alpha is not None:
            shown[alpha == 0] = clear
        before = picture
        img = Image.fromarray(np.repeat(np.repeat(shown.astype(np.uint8), by, 0), by, 1), 'P')
        img.putpalette(colours)
        img.info['transparency'] = clear
        images.append(img)
    images[0].save(path, save_all=True, append_images=images[1:], duration=ms, loop=0, transparency=clear, disposal=1, optimize=False)
    return os.path.getsize(path), len(table)


def moving_clear(frames, by, path, ms):
    """For pictures with holes that move: every one whole, and wiped before the next."""
    colours = sorted({tuple(int(v) for v in px) for p in frames for px in p.reshape(-1, 3) if px[0] >= 0})
    look = {c: i for i, c in enumerate(colours)}
    images = []
    for p in frames:
        index = np.array([[look.get(tuple(int(v) for v in px), len(colours)) for px in row] for row in p], dtype=np.uint8)
        img = Image.fromarray(np.repeat(np.repeat(index, by, 0), by, 1), 'P')
        img.putpalette([v for c in colours for v in c] + [0, 0, 0])
        images.append(img)
    images[0].save(path, save_all=True, append_images=images[1:], duration=ms, loop=0, transparency=len(colours), disposal=2, optimize=False)
    return os.path.getsize(path), len(colours)


def main(what):
    if 'banner' in what:
        frames = [banner(f / 2) for f in range(LOOP * 2)]
        print('banner.gif', moving(frames, 4, os.path.join(OUT, 'banner.gif'), 50))
        print('banner.png', still(frames[50], 4, os.path.join(OUT, 'banner.png')))
        # For the mod lists of Forge and NeoForge
        for name in ('tilldeath_banner.png', 'tilldeath_logo.png'):
            print(name, still(frames[50][:104, 4:252], 2, os.path.join(RES, name)))
    if 'logo' in what:
        frames, shape = [logo(f) for f in range(LOOP)], seal()
        print('logo.gif', moving(frames, 6, os.path.join(OUT, 'logo.gif'), 100, shape))
        print('logo.png', still(frames[70], 6, os.path.join(OUT, 'logo.png'), shape))
        for path in (os.path.join(RES, 'tilldeath_icon.png'), os.path.join(RES, 'assets', 'tilldeath', 'icon.png')):
            print(os.path.basename(path), still(frames[70], 2, path, shape))
    if 'headings' in what:
        for name, strip in HEADINGS.items():
            print(name, moving([heading(f, *strip) for f in range(BEATS)], 3, os.path.join(OUT, 'headings', name + '.gif'), 120, strip_shape(*STRIP)))
        print('divider', moving_clear([divider(f) for f in range(BEATS * 2)], 3, os.path.join(OUT, 'divider.gif'), 100))
    if 'garden' in what:
        frames, frame = [greenhouse(f / 2) for f in range(LOOP * 2)], strip_shape(256, HIGH)
        print('greenhouse.gif', moving(frames, 4, os.path.join(OUT, 'greenhouse.gif'), 50, frame))
        print('greenhouse.png', still(frames[10], 4, os.path.join(OUT, 'greenhouse.png'), frame))
    if 'club' in what:
        frames, frame = [club(f / 2) for f in range(LOOP * 2)], strip_shape(256, HIGH)
        print('club.gif', moving(frames, 4, os.path.join(OUT, 'club.gif'), 50, frame))
        print('club.png', still(frames[100], 4, os.path.join(OUT, 'club.png'), frame))


if __name__ == '__main__':
    main(sys.argv[1:] or ['banner', 'logo', 'headings', 'garden', 'club'])
