"""Draws the Till Death banner, logo and headings, still and moving. Run from anywhere: python3 tools/make_branding.py [banner|logo|headings] (needs Pillow and numpy).

Everything is drawn small, pixel by pixel, and only then made larger by whole numbers. One loop is LOOP steps long; the banner is drawn twice as often.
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


def heading(f, text, left, right):
    w, h = STRIP
    c = Canvas(w, h)
    t = f / BEATS
    c.bands(0, h, SKY[2:], 0.5)
    r = random.Random(text)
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
    mask = words(text, SMALL)
    mh, mw = mask.shape
    x0, y0 = (w - mw) // 2, 6
    full = np.zeros((h, w), dtype=bool)
    full[y0:y0 + mh, x0:x0 + mw] = mask
    c.px[grown(full, [(1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, 1), (0, 2)])] = INK
    for j in range(mh):
        c.px[y0 + j, full[y0 + j]] = IVORY[0] if j < 2 else IVORY[1] if j < 5 else IVORY[2]
    for n, (name, x) in enumerate(((left, 11), (right, w - 23))):
        rows = THINGS[name]
        y = h - 6 - len(rows) - (1 if math.sin(TAU * (t + n * 0.5)) > 0.2 else 0) + (1 if len(rows) > 11 else 0)
        solid = np.zeros((h, w), dtype=bool)
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                solid[y + j, x + i] = ch != '.'
        c.px[grown(solid, [(1, 0), (-1, 0), (0, 1), (0, -1)]) & ~solid] = INK
        c.art(x, y, rows, COLOURS)
    c.px[0, :], c.px[-1, :], c.px[:, 0], c.px[:, -1] = INK, INK, INK, INK
    for a, b in ((1, 2), (2, 1), (1, 1)):
        for y in (a, h - 1 - a):
            c.px[y, b] = c.px[y, w - 1 - b] = INK
    return c.px


HEADINGS = {
    'features': ('WHAT AWAITS YOU', 'window', 'heart'),
    'cathedral': ('THE CATHEDRAL', 'window', 'candles'),
    'widow': ('THE WIDOW', 'scythe', 'bat'),
    'songs': ('THE FOUR SONGS', 'pipes', 'note'),
    'organist': ('THE ORGANIST', 'rose', 'ring'),
    'things': ('THINGS TO FIND', 'parasol', 'scythe'),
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
        for name, (text, left, right) in HEADINGS.items():
            print(name, moving([heading(f, text, left, right) for f in range(BEATS)], 3, os.path.join(OUT, 'headings', name + '.gif'), 120, strip_shape(*STRIP)))
        print('divider', moving_clear([divider(f) for f in range(BEATS * 2)], 3, os.path.join(OUT, 'divider.gif'), 100))


if __name__ == '__main__':
    main(sys.argv[1:] or ['banner', 'logo', 'headings'])
