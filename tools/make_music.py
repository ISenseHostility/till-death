#!/usr/bin/env python3
"""Composes and plays all the music of the mod, and the few other sounds that go with it.

Usage: python3 tools/make_music.py [name ...]        (from anywhere; needs numpy, and ffmpeg with libvorbis)

A name is that of a piece, "effects" for what else the organ does, or "florist" for the Florist's shears and roses.

There are no recordings and no samples in here. Every pipe is a sum of sines with a bit of wind in it, and the church is
a tail of noise that dies away. The four pieces of the fight are all in D minor, at tempos that go into each other, so that
the Organist can change from one to the next in the middle of it.

The Florist would not be seen dead with an organ. She has a band: a harpsichord, plucked and bowed strings, a celesta, a music
box, castanets, a spade, and her shears. It plays in a greenhouse, and in F sharp minor. What her music box knows is the same
tune in A major.

Each piece is there twice. In the world it goes round for as long as somebody plays it, so its end leads back to its
beginning. On a record it has a quiet start, a loud middle and a last chord.

A piece is a list of voices. A voice is a text: "d4:2 f4 a4:1 -:1" is a d for two steps, an f for as many, an a for one,
and a rest of one. A "|" is only there to help whoever reads it. "[d3 a3]:8" is a chord.
"""
import math
import multiprocessing
import pathlib
import re
import subprocess
import sys

import numpy as np

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "shared/src/main/resources/assets/tilldeath/sounds"
RATE = 44100
NAMES = {"c": 0, "d": 2, "e": 4, "f": 5, "g": 7, "a": 9, "b": 11}

# Which pipes speak when a key goes down, as (how many times the pitch, how loud, how bright). 8' is 1, 4' is 2, 16' is 0.5.
STOPS = {
    "flutes": [(1, 1.0, 0.18), (2, 0.35, 0.12)],
    "strings": [(1, 0.7, 0.5), (1.003, 0.6, 0.5), (2, 0.2, 0.3)],
    "principals": [(1, 1.0, 0.55), (2, 0.6, 0.5), (3, 0.22, 0.35), (4, 0.3, 0.4)],
    "full": [(1, 1.0, 0.7), (1.002, 0.6, 0.9), (2, 0.7, 0.6), (3, 0.32, 0.4), (4, 0.42, 0.5), (6, 0.16, 0.3), (8, 0.14, 0.3)],
    "pedal": [(0.5, 1.0, 0.3), (1, 0.7, 0.45)],
    "reeds": [(0.5, 0.9, 0.95), (1, 0.8, 0.9), (2, 0.25, 0.5)],
}


def pitch(name):
    found = re.fullmatch(r"([a-g])([#b]?)(\d)", name)
    if not found:
        raise ValueError(f"no such note: {name}")
    key = NAMES[found[1]] + {"#": 1, "b": -1, "": 0}[found[2]] + 12 * (int(found[3]) + 1)
    return key


def read(text):
    """A voice as a list of (keys, start, length), and how long all of it is."""
    if isinstance(text, tuple):
        return text
    out, at, long = [], 0.0, 1.0
    for word in re.findall(r"\[[^\]]*\](?::[\d.]+)?|[^\s|]+", text):
        body, _, length = word.partition(":") if not word.startswith("[") else (word[: word.index("]") + 1], "", word[word.index("]") + 2:])
        long = float(length) if length else long
        if body != "-":
            keys = [pitch(n) for n in body.strip("[]").split()]
            out.append((keys, at, long))
        at += long
    return out, at


def part(text, start, end):
    """Only some steps of a voice. One that is shorter than its piece goes round there, and so it does here."""
    notes, whole = read(text)
    rounds = [(keys, at + again * whole, long) for again in range(math.ceil(end / whole)) for keys, at, long in notes]
    return [(keys, max(at, start) - start, min(at + long, end) - max(at, start)) for keys, at, long in rounds if at < end and at + long > start], float(end - start)


def wood(hz):
    """Every case likes some pitches better than others, and always the same ones."""
    return 1 + 0.4 * math.sin(7.3 * math.log2(hz) + 1) + 0.25 * math.sin(17.9 * math.log2(hz))


class Organ:
    def __init__(self, seed=7):
        self.dice = np.random.default_rng(seed)
        self.pipes = {}

    def pipe(self, hz, bright, seconds):
        """One pipe, from the moment the wind reaches it until a little after the key is let go."""
        n = int(seconds * RATE)
        t = np.arange(n) / RATE
        top = min(24, int(15000 / hz)) if hz < 15000 else 0
        out = np.zeros(n)
        # No two pipes agree completely, and none of them holds quite still.
        off = 1 + (self.dice.random() - 0.5) * 0.0016
        sway = 1 + 0.0009 * np.sin(2 * math.pi * (4.6 + self.dice.random()) * t + self.dice.random() * 6)
        phase = 2 * math.pi * np.cumsum(hz * off * sway) / RATE
        for h in range(1, top + 1):
            loud = bright ** (h - 1) / (h ** 0.55) if h > 1 else 1.0
            if loud < 0.004:
                break
            # The high ones speak first, and that is what makes it an organ.
            speak = 1 - np.exp(-t * (55 + 22 * h))
            out += loud * speak * np.sin(h * phase + self.dice.random() * 6)
        chiff = self.dice.normal(size=n) * np.exp(-t * 48) * 0.05
        out += chiff * np.sin(2 * math.pi * hz * 2.5 * t)
        return out

    def play(self, voices, step, loop):
        """All voices, each (text, stops, loudness, how much of its length a note is held). Ends where it began if it goes round."""
        total = max(read(voice[0])[1] for voice in voices)
        length = int(total * step * RATE)
        room = np.zeros(length + RATE * 3)
        for text, stops, loud, held in voices:
            notes, whole = read(text)
            if abs(total / whole - round(total / whole)) > 1e-6:
                raise ValueError(f"a voice of {whole} steps does not fit into {total}: {str(text)[:50]}")
            for again in range(round(total / whole)):
                for keys, at, long in notes:
                    seconds = max(0.05, long * step * held)
                    start = int((at + again * whole) * step * RATE)
                    for key in keys:
                        for times, much, bright in STOPS[stops]:
                            hz = 440 * 2 ** ((key - 69) / 12) * times
                            if hz > 9000:
                                continue
                            sound = self.pipe(hz, bright, seconds + 0.09)
                            let_go = int(0.085 * RATE)
                            sound[-let_go:] *= np.cos(np.linspace(0, math.pi / 2, let_go)) ** 2
                            # Low pipes are felt more than they are heard.
                            room[start:start + len(sound)] += sound * much * loud * (220 / max(110, hz)) ** 0.22
        return room, length


class Band:
    """What the Florist has instead of an organ. Every instrument is a method that gives one note."""

    # Shears that are to close on the beat have to start before it, and a bow takes its time. So everything else is LEAD samples late.
    LEAD = RATE // 10
    SCRAPE = 0.055
    EARLY = {"snip": SCRAPE, "bowed": 0.035, "pad": 0.06}

    def __init__(self, seed=13):
        self.dice = np.random.default_rng(seed)
        # Nobody has tuned the music box since it was made, but a tine that is off is always off by the same.
        self.tines = np.random.default_rng(5).normal(0, 6.5, 128)

    def ring(self, hz, seconds, parts, bend=0.0):
        """Partials that die one after another, each (how many times the pitch, how loud, how fast it dies). It may start out of tune."""
        t = np.arange(round(seconds * RATE)) / RATE
        bent = 2 * math.pi * hz * (t + bend * (1 - np.exp(-t * 30)) / 30)
        out = np.zeros(len(t))
        for times, loud, dies in parts:
            if hz * times < 14000:
                out += loud * np.exp(-t * dies) * np.sin(times * bent + self.dice.random())
        return out * np.minimum(1, t / 0.001)

    def hiss(self, seconds, low, high, dies=0.0):
        """Noise between two pitches, as loud as a sine would be."""
        n = round(seconds * RATE)
        freq = np.maximum(np.fft.rfftfreq(n, 1 / RATE), 1)
        spectrum = np.fft.rfft(self.dice.normal(size=n)) * np.exp(-0.5 * (np.log(freq / math.sqrt(low * high)) / (math.log(high / low) / 2)) ** 2)
        out = np.fft.irfft(spectrum, n)
        return out / np.sqrt(2 * (out ** 2).mean()) * np.exp(-np.arange(n) / RATE * dies)

    def let_go(self, sound, seconds):
        """Dampers, or whatever stops it."""
        n = int(seconds * RATE)
        sound[-n:] *= np.cos(np.linspace(0, math.pi / 2, n)) ** 2
        return sound

    def harpsichord(self, hz, seconds):
        """A quill lets go of one string near its end, and of a second one an octave up. Then the jack falls back."""
        out = np.zeros(round((seconds + 0.05) * RATE))
        for choir, much in ((1, 1.0), (2, 0.42)):
            parts = [(choir * h * math.sqrt(1 + 5e-5 * h * h), much * abs(math.sin(math.pi * h * 0.13)) * h ** -0.45 * math.exp(-hz * choir * h / 3800) * wood(hz * choir * h),
                      1.2 + hz / 420 + hz * choir * h / 850) for h in range(1, 50)]
            out += self.ring(hz * (1 + self.dice.normal(0, 0.0006)), seconds + 0.05, parts)
        quill = self.hiss(0.05, 1800, 7000, 260) * 0.5 + self.hiss(0.05, 140, 420, 90) * 0.3
        out[:len(quill)] += quill[:len(out)]
        return self.let_go(out, 0.045)

    def pizzicato(self, hz, seconds):
        """Low strings and a fingertip. It is over sooner the higher it is."""
        parts = [(h, abs(math.sin(math.pi * h * 0.21)) * h ** -0.7 * math.exp(-hz * h / 1500) * wood(hz * h), 3.2 + hz / 32 + 1.3 * h) for h in range(1, 26)]
        out = self.ring(hz, max(seconds, 0.25) + 0.1, parts, bend=0.012)
        finger = self.hiss(0.06, 160, 900, 70) * 0.35
        out[:len(finger)] += finger
        return self.let_go(out, 0.1)

    def bowed(self, hz, seconds):
        """Three players who agree about the note, more or less."""
        t = np.arange(round((seconds + 0.13) * RATE)) / RATE
        out = self.hiss(len(t) / RATE, 1500, 6000) * 0.035
        for _ in range(3):
            sway = 1 + 0.0045 * np.minimum(1, t / 0.4) * np.sin(2 * math.pi * (5.2 + 0.7 * self.dice.random()) * t + self.dice.random() * 6)
            phase = 2 * math.pi * np.cumsum(hz * (1 + self.dice.normal(0, 0.0017)) * sway) / RATE
            for h in range(1, min(34, int(9000 / hz))):
                out += h ** -0.9 * math.exp(-hz * h / 3200) * wood(hz * h) * np.sin(h * phase + self.dice.random() * 6)
        return self.let_go(out * (1 - np.exp(-t * 20)) * (0.75 + 0.25 * np.sin(math.pi * t / t[-1])), 0.13)

    def celesta(self, hz, _):
        out = self.ring(hz, 1.3, [(1, 1, 3.2 + hz / 900), (2, 0.05, 6), (4.02, 0.2, 14), (9.1, 0.06, 40)])
        felt = self.hiss(0.04, 500, 2000, 150) * 0.12
        out[:len(felt)] += felt
        return self.let_go(out, 0.3)

    def box(self, hz, _):
        """A tine of a comb, which does not think much of whole numbers."""
        hz *= 2 ** (self.tines[round(69 + 12 * math.log2(hz / 440))] / 1200)
        out = self.ring(hz, 2.2, [(1, 1, 2.0 + hz / 480), (1.0035, 0.25, 2.5), (2, 0.07, 6), (6.27, 0.24, 15), (17.55, 0.07, 45)])
        pin = self.hiss(0.03, 1200, 5000, 260) * 0.14 + self.hiss(0.03, 250, 800, 110) * 0.1
        out[:len(pin)] += pin
        return self.let_go(out, 0.5)

    def pad(self, hz, seconds):
        """Warm air, and nothing else."""
        t = np.arange(int((seconds + 0.9) * RATE)) / RATE
        out = sum(much * np.sin(2 * math.pi * hz * times * t + self.dice.random() * 6) for times, much in ((1, 1), (1.004, 0.8), (2, 0.3), (2.994, 0.14), (4.01, 0.05)))
        return self.let_go(out * (1 - np.exp(-t * 3.5)), 0.9)

    def shears(self, size=1.0, scrape=SCRAPE, rest=0.3):
        """Two blades slide along each other, faster and faster, until they are shut. Then the handles meet as well."""
        n = round(scrape * RATE)
        t = np.arange(n) / n
        teeth = 1 + 0.55 * np.sin(2 * math.pi * scrape * (70 * t + 130 * t ** 2) + self.dice.random() * 6)
        slide = (self.hiss(scrape, 1700, 3600) * (1 - t) + self.hiss(scrape, 3600, 9500) * t) * teeth * (0.12 + 0.5 * t ** 1.6) * np.minimum(1, t * 6)
        blades = [(times * (1 + self.dice.normal(0, 0.012)), much, dies) for times, much, dies in
                  ((1, 0.5, 70), (2.32, 0.55, 48), (3.91, 0.7, 32), (5.63, 0.8, 24), (8.17, 0.6, 21), (11.4, 0.45, 28), (15.3, 0.3, 40))]
        shut = self.ring(440 / size, rest, blades) + self.hiss(rest, 2500, 9000, 170) * 1.1
        late = int(0.017 * size * RATE)
        shut[late:] += (self.ring(300 / size, rest, [(1, 0.7, 60), (2.7, 0.5, 50), (6.1, 0.35, 35)]) + self.hiss(rest, 400, 2200, 120) * 0.4)[:-late]
        return self.let_go(np.concatenate([slide, shut]), rest / 3)

    def snip(self, hz, _):
        return self.shears(261.6 / hz)

    def castanet(self, hz, _):
        return self.ring(1180 * hz / 261.6, 0.09, [(1, 1, 75), (1.63, 0.7, 95), (2.44, 0.35, 140)]) + self.hiss(0.09, 1500, 5000, 260) * 0.5

    def spade(self, hz, _):
        """Into the ground with it."""
        return self.ring(58 * hz / 261.6, 0.3, [(1, 1, 14), (1.9, 0.3, 26)], bend=1.1) + self.hiss(0.3, 120, 700, 45) * 0.5

    def tick(self, hz, _):
        """The works, through the lid."""
        return self.ring(1900 * hz / 261.6, 0.06, [(1, 0.5, 210), (1.71, 0.35, 260), (0.31, 0.8, 120)]) + self.hiss(0.06, 1500, 6000, 400) * 0.5

    def play(self, voices, step, slow=1.0):
        """All voices, each (text, instrument, loudness, how much of its length a note is held). A loudness of two numbers goes from one to
        the other. At the end a step is as many times as long as slow says."""
        total = max(read(voice[0])[1] for voice in voices)

        def when(at):
            # The second beat of a bar comes a little early, as it does in Vienna.
            return step * (at + (slow - 1) * at ** 3 / total ** 2 / 3) - 0.011 * max(0, 1 - abs(at % 6 - 2))

        length = int(when(total) * RATE)
        room = np.zeros(length + RATE * 3)
        for text, instrument, loud, held in voices:
            notes, whole = read(text)
            if abs(total / whole - round(total / whole)) > 1e-6:
                raise ValueError(f"a voice of {whole} steps does not fit into {total}: {str(text)[:50]}")
            span = (notes[0][1], notes[-1][1] + notes[-1][2])
            early = int(self.EARLY.get(instrument, 0) * RATE)
            for again in range(round(total / whole)):
                for keys, at, long in notes:
                    seconds = max(0.05, (when(at + long) - when(at)) * held)
                    strong = np.interp(at, span, loud) if isinstance(loud, tuple) else loud
                    strong *= (1.0 if at % 6 == 0 else 0.93 if at % 2 == 0 else 0.86) * (1 + 0.06 * self.dice.normal())
                    for i, key in enumerate(keys):
                        sound = getattr(self, instrument)(440 * 2 ** ((key - 69) / 12), seconds)
                        # Every sound is made as loud as the next one, so that the numbers in the voices can be compared.
                        whiles = sound[: max(1, len(sound) // 2205) * 2205]
                        sound = sound / np.sqrt((whiles.reshape(-1, min(2205, len(whiles))) ** 2).mean(axis=1).max())
                        # Nobody is exactly on time, and a chord goes from the thumb to the little finger.
                        start = self.LEAD - early + int((when(at + again * whole) + 0.007 * i + np.clip(self.dice.normal(0, 0.003), -0.007, 0.007)) * RATE)
                        room[start:start + len(sound)] += sound * strong
        return room, length


def church(seconds, seed=3):
    """What the walls give back: a few early answers, then a long dark tail."""
    dice = np.random.default_rng(seed)
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    freq = np.fft.rfftfreq(n, 1 / RATE)
    tail = np.zeros(n)
    for low, high, dies in ((60, 250, 2.6), (250, 900, 2.9), (900, 2800, 3.9), (2800, 9000, 7.0)):
        spectrum = np.fft.rfft(dice.normal(size=n))
        spectrum *= np.exp(-0.5 * ((np.log(np.maximum(freq, 1)) - math.log(math.sqrt(low * high))) / (math.log(high / low) / 2)) ** 2)
        band = np.fft.irfft(spectrum, n)
        tail += band / np.abs(band).max() * np.exp(-t * dies)
    tail *= 1 - np.exp(-t * 60)
    for ms, much in ((13, 0.6), (23, 0.5), (37, 0.45), (53, 0.35), (71, 0.3)):
        tail[int(ms / 1000 * RATE)] += much
    return tail / np.sqrt((tail ** 2).sum())


def greenhouse(seconds, seed=9):
    """Glass on all sides: quick, bright answers, and hardly a tail."""
    band = Band(seed)
    tail = sum(band.hiss(seconds, low, high, dies) for low, high, dies in ((150, 700, 10), (700, 2800, 8), (2800, 9000, 11)))
    for ms, much in ((5, 9), (9, 8), (14, 7), (22, 6), (31, 4)):
        tail[int(ms / 1000 * RATE)] += much * 3
    return tail / np.sqrt((tail ** 2).sum())


def convolve(a, b):
    n = len(a) + len(b) - 1
    size = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(a, size) * np.fft.rfft(b, size), size)[:n]


def finish(dry, length, loop, wet=0.5, loud=0.17, walls=church, light=0.62):
    sound = dry + 0.0
    echo = convolve(dry, walls(3.6))
    sound = np.pad(sound, (0, len(echo) - len(sound))) * (1 - wet * 0.45) + echo * wet
    if loop:
        # What still sounds after the end belongs at the beginning, so that it goes round without a seam.
        out = sound[:length].copy()
        rest = sound[length:]
        while len(rest):
            part = rest[:length]
            out[: len(part)] += part
            rest = rest[length:]
    else:
        out = sound[: length + int(3.2 * RATE)].copy()
        fade = int(1.6 * RATE)
        out[-fade:] *= np.linspace(1, 0, fade) ** 1.5
    # Nothing below what a speaker can do, and no wall of sound: the loud parts are rounded off, not cut.
    spectrum = np.fft.rfft(out)
    freq = np.fft.rfftfreq(len(out), 1 / RATE)
    spectrum *= 1 / np.sqrt(1 + (45 / np.maximum(freq, 0.01)) ** 8)
    # Small speakers have to get something out of it as well, so the light stops are pulled further than the dark ones.
    spectrum *= np.clip((np.maximum(freq, 1) / 260) ** light, 0.38, 3.4)
    spectrum *= 1 / np.sqrt(1 + (freq / 11500) ** 6)
    out = np.fft.irfft(spectrum, len(out))
    out *= loud / np.sqrt((out ** 2).mean())
    out = np.tanh(out * 1.05) / 1.05
    return out * min(1, 0.92 / np.abs(out).max())


def save(name, sound, quality=3):
    path = OUT / f"{name}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    data = (np.clip(sound, -1, 1) * 32767).astype("<i2").tobytes()
    # One channel: the game only lets those come from somewhere.
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                    "-c:a", "libvorbis", "-q:a", str(quality), str(path)], input=data, check=True)
    print(f"{name}: {len(sound) / RATE:.2f} s, {path.stat().st_size // 1024} kB")


# ---- Building blocks


def arpeggio(chords, shape, octave=0):
    """Runs through each chord in the order of the shape. A chord is four notes from low to high."""
    out = []
    for chord in chords:
        notes = chord.split()
        out.append(" ".join(notes[i] for i in shape))
    return " | ".join(out)


def lower(text):
    """The same an octave down."""
    return re.sub(r"(?<=[a-g#b])(\d)", lambda found: str(int(found[1]) - 1), text)


def chain(*sections):
    """Lists of voices, one after another, as one list."""
    lengths = [max(read(voice[0])[1] for voice in voices) for voices in sections]
    out, at = [], 0.0
    for voices, long in zip(sections, lengths):
        out += [(([(keys, at + start, held) for keys, start, held in part(text, 0, long)[0]], sum(lengths)), *rest) for text, *rest in voices]
        at += long
    return out


# ---- The pieces. One step is a sixteenth.


def requiem():
    """She mends herself while this one sounds. A chaconne: the same eight bars of bass, always falling, and more and more on top."""
    bass = "d2:16 | c#2:16 | c2:16 | b1:16 | bb1:16 | a1:16 | g1:8 g#1:8 | a1:16"
    chords = ["d3 f3 a3 d4", "c#3 e3 a3 e4", "c3 f3 a3 f4", "b2 d3 g3 f4", "bb2 d3 g3 g4", "a2 d3 f3 a4", "g2 bb2 d3 bb3", "a2 c#3 e3 a3"]
    # Half way through the seventh bar the bass goes up a little, and the chord has to go with it.
    middle = " | ".join(f"[{c}]:16" for c in chords).replace("[g2 bb2 d3 bb3]:16", "[g2 bb2 d3 bb3]:8 [g#2 b2 d3 f3]:8")
    first = ("a4:8 f4:4 g4:4 | e4:12 a4:4 | f4:8 a4:4 c5:4 | b4:12 g4:4 | g4:4 bb4:4 d5:8 | f5:6 e5:2 d5:8 | d5:4 bb4:4 b4:4 d5:4 | c#5:16")
    second = ("d5:4 a4:2 bb4:2 a4:4 d5:4 | e5:4 c#5:2 d5:2 e5:8 | f5:4 c5:2 d5:2 c5:4 f5:4 | g5:6 f5:2 d5:8 | bb5:4 a5:2 g5:2 d5:4 g5:4 | a5:6 g5:2 f5:4 d5:4 | bb4:4 d5:4 f5:4 e5:4 | e5:8 c#5:8")
    under = arpeggio(chords, [0, 1, 2, 3, 2, 1, 2, 1] * 2)
    turn = arpeggio(["g2 bb2 d3 bb3"], [0, 1, 2, 3, 2, 1, 2, 1])
    under = under.replace(turn + " " + turn, turn + " " + arpeggio(["g#2 b2 d3 f3"], [0, 1, 2, 3, 2, 1, 2, 1]))
    return 0.128, [
        (bass, "pedal", 0.62, 0.99), (middle + " " + middle, "strings", 0.2, 0.98), (first + " " + second, "principals", 0.36, 0.97),
        ("-:128 " + re.sub(r"(?<=\d)(?= )", ":1", under + " "), "flutes", 0.2, 0.9)]


def dirge():
    """It weighs on whoever hears it. Two chords that tread on the spot, a bell, and a tune that cannot get off the ground."""
    tread = "[d1 d2]:6 [d1 d2]:2 [d1 d2]:8 | [d1 d2]:6 [d1 d2]:2 [d1 d2]:8 | [bb1 bb2]:6 [bb1 bb2]:2 [bb1 bb2]:8 | [a1 a2]:6 [a1 a2]:2 [a1 a2]:8 "
    tread = tread.replace("d1 d2", "d2 d3").replace("bb1 bb2", "bb1 bb2")
    chords = "[f3 a3 d4]:16 [f3 a3 d4]:8 [e3 g3 d4]:8 [f3 bb3 d4]:16 [e3 a3 c#4]:16 | [g3 bb3 d4]:16 [f3 a3 d4]:16 [eb3 g3 bb3]:16 [e3 a3 c#4]:16 "
    low = tread + "[g1 g2]:6 [g1 g2]:2 [g1 g2]:8 | [d2 d3]:6 [d2 d3]:2 [d2 d3]:8 | [eb2 eb3]:6 [eb2 eb3]:2 [eb2 eb3]:8 | [a1 a2]:6 [a1 a2]:2 [a1 a2]:8 "
    tune = "d4:12 e4:4 | f4:8 e4:4 d4:4 | f4:12 g4:4 | e4:16 | bb4:12 a4:4 | a4:6 g4:2 f4:8 | g4:8 eb4:4 g4:4 | e4:8 c#4:8 "
    bell = "-:12 [a5 d6]:4 | -:16 | -:12 [bb5 d6]:4 | -:12 [a5 c#6]:4 | -:12 [g5 d6]:4 | -:16 | -:12 [g5 eb6]:4 | -:16"
    return 0.158, [(low, "reeds", 0.26, 0.72), (chords, "strings", 0.26, 0.99), (tune, "principals", 0.42, 0.98), (bell, "flutes", 0.2, 0.95)]


def toccata():
    """She does not let up, and neither does this. Both hands never stop, and the pedal has all the time in the world."""
    a = ["d4 f4 a4 d5", "d4 g4 bb4 d5", "c#4 g4 a4 e5", "d4 f4 a4 f5", "f4 a4 c5 f5", "e4 g4 c5 g5", "d4 g4 bb4 g5", "c#4 e4 a4 a5"]
    b = ["bb3 d4 g4 bb4", "a3 d4 f4 a4", "g#3 d4 f4 b4", "a3 c#4 e4 a4", "bb3 d4 f4 d5", "g3 bb3 eb4 g4", "a3 d4 f4 a4", "a3 c#4 g4 a4"]
    up = [3, 2, 1, 2, 3, 2, 1, 0, 3, 2, 1, 2, 3, 1, 2, 0]
    over = [0, 2, 1, 3, 2, 3, 1, 2, 0, 2, 1, 3, 2, 1, 2, 3]
    run = arpeggio(a, up) + " | " + arpeggio(b, over)
    stabs = " ".join(f"[{' '.join(c.split()[:3])}]:2 -:4 [{' '.join(c.split()[:3])}]:2 -:4 [{' '.join(c.split()[:3])}]:2 -:2" for c in a + b)
    pedal = ("d2:12 c2:2 d2:2 | g2:16 | a2:12 g2:2 e2:2 | d2:16 | f2:12 e2:2 f2:2 | c2:16 | bb1:12 g1:2 bb1:2 | a1:16 |"
             " g1:12 a1:2 bb1:2 | d2:16 | g#1:12 b1:2 d2:2 | a1:16 | bb1:12 c2:2 d2:2 | eb2:16 | a1:16 | a1:8 b1:4 c#2:4")
    crown = "-:128 | d5:8 g5:8 | f5:12 e5:4 | f5:8 g#5:8 | a5:16 | bb5:8 a5:4 g5:4 | g5:12 eb5:4 | f5:4 e5:4 d5:4 f5:4 | e5:8 c#5:8"
    return 0.1075, [(re.sub(r"([a-g][#b]?\d)", r"\1:1", run), "full", 0.3, 0.86), (stabs, "principals", 0.11, 0.8), (pedal, "reeds", 0.42, 0.97), (crown, "principals", 0.34, 0.97)]


def nocturne():
    """The candles go out. Three beats to a bar, high and far away, over notes that ought not to be there."""
    chords = ["d3 a3 f4 a4", "bb2 a3 d4 f4", "g2 bb3 e4 g4", "a2 g3 c#4 e4", "d3 a3 f4 c5", "ab2 c4 eb4 ab4", "g2 bb3 d4 a4", "a2 g3 c#4 g4"]
    waltz = " | ".join("{0}:4 [{1} {2}]:4 [{1} {2}]:4".format(*c.split()) for c in chords)
    tune = "a5:8 g#5:2 a5:2 | f5:8 e5:4 | d5:4 e5:4 g5:4 | e5:8 c#5:4 | f5:8 a5:2 c6:2 | c6:6 bb5:2 ab5:4 | a5:4 g5:4 d5:4 | e5:4 g5:4 bb5:4 "
    again = "a5:4 d6:4 c#6:4 | d6:8 a5:4 | bb5:6 a5:2 g5:4 | g5:4 e5:4 c#5:4 | a5:2 g#5:2 a5:2 c6:2 f5:4 | eb5:8 ab5:4 | g5:4 bb5:4 a5:4 | c#5:12"
    drone = "d2:24 g1:12 a1:12 d2:12 ab1:12 g1:12 a1:12"
    whisper = "[f4 a4]:12 [f4 bb4]:12 [e4 bb4]:12 [e4 g4]:12 [f4 c5]:12 [eb4 ab4]:12 [d4 g4]:12 [c#4 g4]:12"
    return 0.142, [(waltz + " | " + waltz, "flutes", 0.36, 0.7), (tune + "| " + again, "flutes", 0.34, 0.97), (drone, "pedal", 0.4, 0.99), (whisper, "strings", 0.1, 0.99)]


def vesper():
    """What she plays when nobody makes her. In F, with the windows open."""
    chords = ["f3 a3 c4 f4", "e3 g3 c4 e4", "d3 f3 a3 d4", "c3 f3 a3 c4", "bb2 f3 bb3 d4", "a2 f3 a3 c4", "g2 f3 bb3 d4", "c3 e3 bb3 c4",
              "f3 a3 c4 f4", "a2 g3 c#4 e4", "d3 f3 a3 f4", "bb2 f3 bb3 d4", "c3 f3 a3 c4", "bb2 g3 bb3 e4", "c3 g3 bb3 e4", "f2 f3 a3 c4"]
    middle = " | ".join("[{1} {2}]:8 [{1} {2} {3}]:8".format(*c.split()) for c in chords)
    bass = "f2:16 e2:16 d2:16 c2:16 bb1:16 a1:16 g1:16 c2:16 f2:16 a1:16 d2:16 bb1:16 c2:16 bb1:16 c2:16 f1:16".replace("f1:16", "f2:16")
    tune = ("c5:6 a4:2 f4:4 a4:4 | c5:4 bb4:2 a4:2 g4:8 | f4:4 a4:4 d5:6 c5:2 | c5:4 a4:4 f4:8 | d5:6 c5:2 bb4:4 f4:4 | c5:6 bb4:2 a4:8 | bb4:4 a4:4 g4:4 f4:4 | g4:16 |"
            " c5:6 a4:2 f4:4 c5:4 | e5:6 d5:2 c#5:8 | d5:4 e5:4 f5:6 e5:2 | d5:4 c5:4 bb4:8 | a4:4 c5:4 f5:6 e5:2 | d5:4 bb4:4 g4:4 bb4:4 | a4:2 g4:6 e4:8 | f4:16")
    return 0.152, [(middle, "strings", 0.2, 0.97), (bass, "pedal", 0.36, 0.98), (tune, "flutes", 0.46, 0.97), (lower(tune), "strings", 0.08, 0.97)]


def wedding():
    """D minor finds out that it can be D major. Not Mendelssohn, not Wagner: they were asked, and are dead as well."""
    fanfare = "[d4 f#4 a4]:3 [d4 f#4 a4]:1 [d4 f#4 a4]:4 [f#4 a4 d5]:3 [f#4 a4 d5]:1 [f#4 a4 d5]:4 | [g4 b4 d5]:4 [a4 c#5 e5]:4 [f#4 a4 d5 f#5]:8 "
    march = ("f#5:6 e5:2 d5:4 a4:4 | b4:4 d5:4 a4:8 | g4:4 b4:4 e5:6 d5:2 | c#5:8 a4:8 | f#5:6 g5:2 a5:4 f#5:4 | b5:6 a5:2 g5:4 e5:4 | f#5:4 d5:4 e5:4 c#5:4 | d5:16 |"
             " f5:6 e5:2 d5:4 a4:4 | bb4:4 d5:4 a4:8 | b4:4 d5:4 g5:6 f#5:2 | e5:8 c#5:8 | f#5:6 g5:2 a5:4 d6:4 | b5:4 g5:4 f#5:4 e5:4 | d5:8 c#5:8 | d5:16 ")
    chords = ["[f#3 a3 d4]:16", "[g3 b3 d4]:8 [f#3 a3 d4]:8", "[g3 b3 e4]:16", "[e3 a3 c#4]:16", "[f#3 a3 d4]:8 [f#3 a3 c#4]:8", "[g3 b3 e4]:16", "[f#3 a3 d4]:8 [e3 a3 c#4]:8", "[f#3 a3 d4]:16",
              "[f3 a3 d4]:16", "[f3 bb3 d4]:8 [f3 a3 d4]:8", "[g3 b3 d4]:16", "[e3 a3 c#4]:16", "[f#3 a3 d4]:16", "[g3 b3 e4]:16", "[f#3 a3 d4]:8 [e3 a3 c#4]:8", "[f#3 a3 d4]:16"]
    bass = ("d2:16 | g2:8 d2:8 | e2:16 | a1:16 | d2:8 c#2:8 | b1:8 e2:8 | a1:16 | d2:16 | d2:16 | bb1:8 d2:8 | g1:16 | a1:16 | d2:8 f#2:8 | g2:8 e2:8 | a1:16 | d2:16 ")
    end = "[d4 f#4 a4 d5]:3 [d4 f#4 a4 d5]:1 [d4 f#4 a4 d5 f#5]:12"
    return 0.118, [
        ("-:32 " + march + "-:16", "full", 0.32, 0.95), (fanfare + "-:256 " + end, "reeds", 0.2, 0.86), ("-:32 " + " ".join(chords) + " -:16", "principals", 0.16, 0.96),
        ("d2:16 g1:4 a1:4 d2:8 " + bass + "d2:16", "reeds", 0.3, 0.97)]


# ---- The Florist's. Three beats to a bar as well, but one step is an eighth here.


THEME = ("f#5:1 a5 g#5 e#5 f#5 c#5 | d5:1 -:5 | d5:1 f#5 e5 c#5 d5 a4 | b4:1 -:5 | b4:1 d5 g5:3 f#5:1 | e#5 g#5 d6:3 b5:1 | a5 c#6 b5 g#5 a5 f#5 | g#5:1 -:5 |"
         " f#5:1 a5 g#5 e#5 f#5 c#6 | d6:1 -:5 | d5:1 f#5 e5 c#5 d5 a4 | a#4:1 -:5 | a#4:1 d5 e#5 g#5 a#5 d6 | c#6 b5 g#5 e#5 d5 b4 | c#5 f#5 a5 g#5 g#4 e#5 | f#5:1 -:5 ")
# She says something, and the shears say snip, snip. These are the bars in which they do.
SNIPS = "-:8 c4:2 e4:2 " * 2 + "-:20 c4:2 e4:2 "


def theme(tune, deceived=False):
    """Sixteen bars of harpsichord over plucked strings. It can end where it should, or a third too low."""
    bass = ("f#2:4 e2:2 | d2:6 | d2:4 a1:2 | b1:6 | g2:4 d2:2 | c#2:4 e#2:2 | f#2:4 d2:2 | c#2:6 | f#2:4 e2:2 | d2:6 | d2:4 c2:2 | a#1:6 | a#1:4 b1:2 | c#2:4 d2:2 | c#2:4 c#2:2 | f#2:6 ")
    chords = ["a3 c#4", "a3 d4 f#4", "a3 d4", "b3 d4 f#4", "b3 d4 g4", "b3 e#4 g#4", "a3 c#4 f#4", "b3 e#4 g#4",
              "a3 c#4", "a3 d4 f#4", "a3 d4 f#4", "a#3 d4 e#4", "g#3 d4 e#4", "g#3 b3 e#4", "a3 c#4 f#4", "a3 c#4 f#4"]
    # Where the tune stops, they stop as well.
    after = " | ".join(f"[{c}]:1 -:5" if i in (1, 3, 7, 9, 11, 15) else f"-:2 [{c}]:2 [{c}]:2" for i, c in enumerate(chords))
    after = after.replace("[a3 c#4 f#4]:2 |", "[a3 d4 f#4]:2 |", 1).replace("[a3 c#4 f#4]:2 |", "[b3 e#4 g#4]:2 |")
    if deceived:
        bass, after = bass[: bass.rindex("f#2")] + "d2:6 ", after[: after.rindex("[")] + "[a3 d4 f#4]:1 -:5"
    return [(tune, "harpsichord", 0.45, 0.95), (bass, "pizzicato", 0.75, 1), (after, "pizzicato", 0.3, 0.6), (SNIPS, "snip", 0.3, 1)]


def deadheading():
    """Her profession. A waltz with one remark in it, and she makes it again and again."""
    first = theme(THEME) + [("-:2 c4:1 c4 c4 c4 | c4:6 | -:2 c4:1 c4 c4 c4 | c4:6 | -:2 c4:2 c4:2 | -:2 c4:2 c4:2 | -:2 c4:1 c4 c4 c4 | c4:6 ", "castanet", 0.15, 1), ("c4:12", "spade", 0.6, 1)]
    # The celesta has the next line ready before she gets to it.
    prompt = ("-:7 f#6:1 e6 c#6 d6 a5 | -:7 d6:1 c#6 a#5 b5 f#5 | -:19 e#6:1 d6 b5 c#6 g#5 | -:7 f#6:1 e6 c#6 d6 a5 | -:7 d6:1 b#5 a5 a#5 e#5 | -:19 ")
    under = ("c#4:6 | d4:6 | f#4:6 | f#4:6 | g4:6 | g#4:6 | a4:4 f#4:2 | e#4:6 | c#4:6 | d4:6 | d4:4 c4:2 | d4:6 | d4:6 | e#4:4 g#4:2 | a4:4 g#4:2 | f#4:6 ")
    clatter = "c4:2 c4:1 c4 c4 c4 | c4:6 | c4:2 c4:1 c4 c4 c4 | c4:2 c4:2 c4:1 c4 | c4:2 c4:2 c4:2 | c4:2 c4:2 c4:2 | c4:2 c4:1 c4 c4 c4 | c4:6 "
    light = "-:2 a4:2 a4:2 | -:6 | -:2 a4:2 a4:2 | -:6 | -:2 a4:2 a4:2 | -:2 a4:2 a4:2 | -:2 a4:2 a4:2 | -:6 "
    busy = [(under, "bowed", 0.16, 1), (clatter, "castanet", 0.17, 1), ("c4:6", "spade", 0.7, 1), (light, "snip", 0.1, 1)]
    second = theme(THEME, True) + busy + [(lower(THEME), "harpsichord", 0.24, 0.9), (prompt + "f#6:1 e6 c#6 d6 a5", "celesta", 0.2, 1)]
    # The same remark, drawn out until it is almost tender, over a bass that would rather go down.
    chords = ["d3 a3 d4 f#4", "c#3 a3 c#4 e4", "c3 a3 d4 f#4", "b2 g3 d4 g4", "e3 b3 e4 g4", "d#3 a3 b3 f#4", "d3 b3 e4 g4", "c3 g3 e4 g4",
              "f#3 a3 c#4 f#4", "e3 a3 c#4 e4", "e3 g3 c4 e4", "eb3 g3 c4 eb4", "d3 g3 b3 d4", "d3 f3 a#3 d4", "c#3 g#3 b3 e#4", "c#3 g#3 b3 e#4"]
    song = ("d5:2 f#5:4 | e5:2 c#5:4 | d5:2 a4:4 | b4:6 | e5:2 g5:4 | f#5:2 d#5:4 | e5:2 b4:4 | c5:6 | f#5:2 a5:4 | a5:2 c#6:4 | c6:2 e6:4 | eb6:4 c6:2 | d6:4 b5:2 | a#5:2 d6:4 | c#6:6 | c#6:1 -:5")
    inner = "a4:6 a4:6 f#4:6 g4:6 b4:6 a4:6 g4:6 g4:6 c#5:6 e5:6 g5:6 g5:6 g5:6 e#5:6 e#5:6 e#5:1 -:5"
    down = "d3:6 c#3:6 c3:6 b2:6 e3:6 d#3:6 d3:6 c3:6 f#3:6 e3:6 e3:6 eb3:6 d3:6 d3:6 c#3:6 c#3:1 -:5"
    run = arpeggio(chords[:15], [0, 1, 2, 3, 2, 1]).replace("d3", "d3:1", 1) + " | [c#3 g#3 b3 e#4]:1 -:5"
    middle = [(song, "bowed", (0.3, 0.62), 1), (inner, "bowed", (0.12, 0.24), 1), (down, "bowed", (0.13, 0.26), 1),
              (run, "harpsichord", (0.13, 0.2), 0.9), (lower(down), "pizzicato", (0.45, 0.75), 1),
              ("-:48 c4:6 c4:6 c4:6 c4:6 c4:6 c4:6 c4:6 c4:6", "spade", (0.3, 0.7), 1), ("-:72 c4:2 c4 c4 c4 c4 c4 c4:1 c4 c4 c4 c4 c4 c4:6", "castanet", (0.07, 0.18), 1),
              ("-:92 c4:2 e4:2", "snip", 0.34, 1)]
    # Three, three, two, two, two. The shears keep time, and nobody asks where she learnt that.
    stamp = ("[c#4 e#4 g#4]:3 [d4 f#4 a4] | [c#4 e#4 g#4]:2 [b3 d4 f#4] [c#4 e#4 g#4] | [c#4 e#4 g#4]:3 [d4 f#4 a4] | [e4 g#4 b4]:2 [f#4 a4 c#5] [g4 b4 d5] |"
             " [g4 b4 d5]:3 [f#4 a4 c#5] | [e4 g#4 b4]:2 [d4 f#4 a4] [c#4 e#4 g#4] |")
    flight = " c#4:1 e#4 g#4 b4 d5 e#5 | g#5:0.5 a5 b5 c#6 d6 c#6 b5 a5 g#5 f#5 e#5 g#5"
    heel = ("[c#2 c#3]:3 [d2 d3] | [c#2 c#3]:2 [b1 b2] [c#2 c#3] | [c#2 c#3]:3 [d2 d3] | [e2 e3]:2 [f#2 f#3] [g2 g3] |"
            " [g2 g3]:3 [f#2 f#3] | [e2 e3]:2 [d2 d3] [c#2 c#3] | [c#2 c#3]:6 | [c#2 c#3]:4 e#2:2")
    bells = "-:1 g#6 e#6 -:1 a6 f#6 | -:1 g#6 -:1 f#6 -:1 g#6 | -:1 g#6 e#6 -:1 a6 f#6 | -:1 b6 -:1 c#7 -:1 d7 | -:1 d7 b6 -:1 c#7 a6 | -:1 b6 -:1 a6 -:1 g#6 | -:12"
    beat = "c4:3 c4:3 | e4:2 c4:2 e4:2 | " * 3
    dance = [(stamp + flight, "harpsichord", 0.4, 0.8), (heel, "pizzicato", 0.55, 1), (bells, "celesta", 0.17, 1), (beat + "-:12", "snip", 0.3, 1), (beat + "c4:6 | c4:2 c4 c4", "spade", 0.65, 1),
             ("c4:1 " * 36 + "c4:0.5 " * 24, "castanet", 0.14, 1), ("-:24 c#3:12 [c#3 g#3]:12", "bowed", (0.06, 0.28), 1)]
    # Now that she is warm, she puts more notes into the same bars.
    sharp = THEME.replace("b4:1 d5 g5:3 f#5:1 | e#5 g#5 d6:3 b5:1", "g4:0.5 b4 d5 g5 b5 g5 d6 b5 g5 d5 g5 f#5 | e#5 g#5 b5 d6 c#6 b5 g#5 b5 d6 b5 g#5 b5").replace("b5 | a5 c#6", "b5 | a5:1 c#6")
    last = theme(sharp) + busy + [(lower(THEME), "harpsichord", 0.3, 0.9), (prompt + "a6:1 g#6 e#6 f#6 c#6", "celesta", 0.2, 1)]
    return 0.152, chain(first, second, middle, dance, last)


def potpourri():
    """Her music box. It is the same remark, but this time she means it kindly, as far as anybody can tell."""
    tune = ("a5:1 c#6 b5 g#5 a5 e5 | f#5:6 | f#5:1 a5 g#5 e5 f#5 c#5 | d5:6 | d5:1 f5 bb5:3 a5:1 | g#5 b5 d6:3 b5:1 | c#6 e6 d6 b5 c#6 a5 | b5:6 |"
            " a5:1 c#6 b5 g#5 a5 e6 | f#6:6 | f#5:1 a5 g#5 e5 f#5 c#5 | c5:6 | c5:1 f5 a5:3 c6:1 | b5 g#5 e5:3 d5:1 | c#5 e5 a5 b5 c#6 g#5 | a5:6 |"
            " d6:2 f#6:4 | e6:2 c#6:4 | d6:2 a5:4 | b5:6 | e6:2 g6:4 | f#6:2 d#6:4 | e6:2 b5:4 | c6:3 b5:3 |"
            " a5:1 c#6 b5 g#5 a5 e6 | f6:6 | f5:1 a5 g5 e5 f5 c5 | d5:6 | d5:1 f5 bb5:3 d6:1 | b5 g#5 e5 g#5 b5 d6 | e5 a5 c#6 b5 b4 g#5 | a5:6 ")
    chords = ["a3 c#4 e4", "d4 f#4 a4", "f#3 a3 c#4", "b3 d4 f#4", "bb3 d4 f4", "g#3 d4 e4", "a3 c#4 e4", "e3 b3 d4",
              "a3 c#4 e4", "f#3 a3 d4", "f#3 a3 c#4", "f3 a3 c4", "f3 a3 c4", "e3 b3 d4", "e3 a3 c#4", "a3 c#4 e4"]
    later = ["a3 c#4 e4", "f3 a3 d4", "f3 a3 c4", "bb3 d4 f4", "bb3 d4 f4", "g#3 d4 e4", "e3 a3 c#4", "a3 c#4 e4"]
    waltz = ["{0}:2 [{1} {2}]:2 [{1} {2}]:2".format(*c.split()) for c in chords + later]
    for bar in (14, 22):
        waltz[bar] = "e3:2 [a3 c#4]:2 [g#3 d4]:2"
    rocking = arpeggio(["f#3 a3 d4 f#4", "e3 a3 c#4 e4", "f#3 a3 c4 d4", "g3 b3 d4 g4", "g3 b3 e4 g4", "f#3 b3 d#4 a4", "g3 b3 d4 g4"], [0, 1, 2, 3, 2, 1])
    rocking = rocking.replace("f#3", "f#3:1", 1) + " | a3 c4 e4 g#3 b3 d4"
    far = ("-:18 | -:3 f#6:1 d6 b5 | -:18 | -:2 e6:1 g#6 b6:2 | -:18 | -:3 a5:1 c6 f6 | -:18 | -:2 e6:1 c#6 a6:2 |"
           " -:18 | -:2 d6:1 b5 g6:2 | -:24 | -:18 | -:3 bb5:1 f6 d6 | -:18 | -:1 c#7:1 b6 g#6 a6 e6 ")
    air = ("[a3 e4]:6 [a3 d4] [f#3 c#4] [f#3 b3] [f3 bb3] [e3 b3] [a3 e4] [e3 b3] [a3 e4] [a3 d4] [f#3 c#4] [f3 c4] [f3 c4] [e3 b3] [e3 b3] [a3 e4]"
           " [d3 a3] [c#3 a3] [c3 a3] [b2 g3] [e3 b3] [d#3 b3] [d3 b3] [c3 a3]:3 [b2 g#3] [a3 e4]:6 [f3 d4] [f3 c4] [f3 bb3] [f3 bb3] [e3 b3] [e3 b3] [a3 e4]")
    teeth = " | ".join(waltz[:16] + [rocking] + waltz[16:])
    return 0.32, [(tune, "box", 0.5, 1), (teeth, "box", 0.23, 1), (far, "box", 0.1, 1), (air, "pad", 0.075, 1), ("c4:2 a3:2 a3:2", "tick", 0.05, 1)]


PIECES = {"requiem": requiem, "dirge": dirge, "toccata": toccata, "nocturne": nocturne, "vesper": vesper, "wedding": wedding, "deadheading": deadheading, "potpourri": potpourri}
FLORIST = ("deadheading", "potpourri")


# ---- The same on a record: a list of sections, one after another, each a step and its voices


def on(voice, stops=None, loud=1.0, held=None):
    """The same voice on other stops."""
    return voice[0], stops or voice[1], voice[2] * loud, held or voice[3]


def cut(voices, start, end):
    return [(part(text, start, end), *rest) for text, *rest in voices]


def requiem_disc():
    """First the bass is alone with her, then it is heard as it is played, and then once more with everything drawn."""
    step, (bass, middle, tune, under) = requiem()
    # There is nothing under the tune at first, so what runs below it later on goes ahead.
    alone = [on(bass, loud=0.75), on(middle, loud=0.9), (part(under[0], 128, 256), "flutes", 0.26, 0.92)]
    loud = [on(bass, loud=1.1), on(middle, "principals", 0.7), on(tune, "full", 0.95), (lower(tune[0]), "strings", 0.12, 0.97), on(under, loud=1.3)]
    end = [("d2:28", "pedal", 0.62, 1), ("[f#3 a3 d4]:28", "strings", 0.24, 1), ("d5:4 a4:4 f#4:20", "principals", 0.34, 0.98)]
    return [(step, cut(alone, 0, 128)), (step, [bass, middle, tune, under]), (step, cut(loud, 128, 256)), (step * 1.15, end)]


def dirge_disc():
    """The steps come first, from far away. The last chord has nothing in the middle that could make it kind."""
    step, (low, chords, tune, bell) = dirge()
    far = [on(low, "pedal", 1.3), on(chords, "flutes", 0.8), on(bell, loud=1.1)]
    near = [on(low, loud=1.15), on(chords, "principals", 0.7), on(tune, "full", 0.85), (lower(tune[0]), "reeds", 0.1, 0.95), on(bell, loud=1.5)]
    end = [("[d2 d3]:6 [d2 d3]:2 [d2 d3]:16", "reeds", 0.27, 0.97), ("[d3 a3 d4]:24", "strings", 0.3, 1), ("-:8 [a5 d6]:16", "flutes", 0.2, 0.98)]
    return [(step, far), (step, [low, chords, tune, bell]), (step, near), (step * 1.12, end)]


def toccata_disc():
    """One hand, then both, then both and the feet. It ends because she runs out of keys."""
    step, (run, stabs, pedal, crown) = toccata()
    hand = [on(run, "principals", 0.75), on(pedal, "pedal", 0.55)]
    rush = "d3:1 f3 a3 d4 | f4 a4 d5 f5 | a5 f5 d5 a4 | d5 f5 a5 d6 | [d4 f4 a4 d5]:4 -:2 [d4 f4 a4 d5]:2 [d4 f#4 a4 d5]:24"
    end = [(rush, "full", 0.34, 0.95), ("d2:16 d2:4 -:2 d2:2 [d2 d3]:24", "reeds", 0.42, 0.97), ("-:24 [f#4 a4 d5 f#5]:24", "principals", 0.2, 1)]
    again = [on(run), on(stabs, loud=1.3), on(pedal, loud=1.05), on(crown, "full", 0.9)]
    return [(step, cut(hand, 0, 128)), (step, [run, stabs, pedal, crown]), (step, cut(again, 128, 256)), (step * 1.06, end)]


def nocturne_disc():
    """The waltz begins before anybody dances to it, and goes on a little after they have stopped."""
    step, (waltz, tune, drone, whisper) = nocturne()
    empty = [on(waltz, loud=0.9), on(drone, loud=0.7)]
    second = [on(waltz), on(tune, "strings", 0.6), on(tune, loud=0.6), on(drone, loud=1.1), on(whisper, loud=1.4)]
    end = [("d3:4 [a3 f4]:4 [a3 f4]:4 d3:4 [a3 f4]:4 [a3 f4]:4 [d3 a3 f4]:16", "flutes", 0.36, 0.85), ("d2:40", "pedal", 0.4, 1), ("-:12 a5:8 d6:4 a5:16", "flutes", 0.24, 0.97)]
    return [(step, cut(empty, 0, 96)), (step, [waltz, tune, drone, whisper]), (step, cut(second, 96, 192)), (step * 1.1, end)]


def vesper_disc():
    """Once with the windows open, and once with somebody listening."""
    step, (middle, bass, tune, under) = vesper()
    second = [on(middle, loud=1.15), on(bass, loud=1.1), on(tune, "principals", 0.72), (lower(tune[0]), "strings", 0.14, 0.97)]
    end = [("f2:28", "pedal", 0.36, 1), ("[a3 c4 f4]:28", "strings", 0.22, 1), ("c5:4 a4:4 f4:20", "flutes", 0.42, 0.98)]
    return [(step, [middle, bass, tune, under]), (step, second), (step * 1.2, end)]


def wedding_disc():
    """They come in quietly, and go out with everything the organ has."""
    step, (march, fanfare, chords, bass) = wedding()
    whole = [march, fanfare, chords, bass]
    quiet = [on(march, "flutes", 1.35), on(chords, "strings", 1.1), on(bass, "pedal", 1.1)]
    return [(step, cut(whole, 0, 32)), (step, cut(quiet, 32, 288)), (step, cut(whole, 32, 288)), (step * 1.25, cut(whole, 288, 304))]


def deadheading_disc():
    """The shears are there before she is. It is over when there is nothing left to cut off."""
    step, voices = deadheading()
    alone = cut(theme(THEME)[1:3], 0, 48) + [(SNIPS, "snip", 0.3, 1), ("-:24 -:2 c4:2 c4 -:2 c4:2 c4 -:2 c4:1 c4 c4 c4 c4:6", "castanet", 0.15, 1),
             ("-:38 c#5:0.5 d5 e#5 f#5 g#5 a5 b5 c#6 d6 c#6 b5 a5 g#5 e#5 d5 b4 c#5:2", "harpsichord", (0.25, 0.42), 0.95)]
    end = [("f#5:1 a5 g#5 e#5 f#5 c#5 | d5:1 -:5 | d5:1 f5 e5 c#5 d5 a4 | a#4:1 -:5 | a#4:0.5 d5 e#5 g#5 a#5 d6 e#6 d6 a#5 g#5 e#5 d5 |"
            " c#5 e#5 g#5 b5 c#6 d6 c#6 b5 g#5 e#5 d5 b4 | c#5:1 f#5 a5 g#5 g#4 e#5 | [f#4 a4 c#5 f#5]:1 -:11", "harpsichord", 0.45, 0.95),
           ("f#4:1 a4 g#4 e#4 f#4 c#4 | d4:1 -:5 | d4:1 f4 e4 c#4 d4 a3 | a#3:1 -:5 | -:12 | c#4:1 f#4 a4 g#4 g#3 e#4 | f#3:1 -:11", "harpsichord", 0.3, 0.9),
           ("f#2:4 e2:2 | [d2 d3]:6 | d2:4 c2:2 | [a#1 a#2]:6 | [a#1 a#2]:4 b1:2 | [c#2 c#3]:4 d2:2 | c#2:4 c#2:2 | [f#1 f#2]:6 | [f#1 f#2]:4 -:2", "pizzicato", 0.75, 1),
           ("[f#3 c#4]:6 | [f#3 d4] | [a3 d4] | [a#3 e#4] | [g#3 d4 e#4] | [g#3 b3 e#4] | [a3 f#4]:3 [g#3 e#4] | [f#3 a3]:1 -:11", "bowed", (0.14, 0.34), 1),
           ("-:8 c4:2 e4:2 | -:8 c4:2 e4:2 | -:20 c4:2 e4:2 | -:4 g3:2", "snip", 0.34, 1), ("c4:6 " * 8 + "-:6", "spade", 0.7, 1),
           ("-:2 c4:1 c4 c4 c4 | c4:6 | -:2 c4:1 c4 c4 c4 | c4:6 | c4:0.5 " + "c4 " * 35 + "| c4:12", "castanet", (0.12, 0.2), 1)]
    return [(step, alone), (step, voices), (step, end, 1.12)]


def potpourri_disc():
    """Somebody has to wind it up first, and does not wind it far enough."""
    step, voices = potpourri()
    tune, waltz, far, air, tick = voices
    key = [("-:3 " + "c3:1 d3 c3 e3 d3 f3 -:5 " * 3, "tick", 0.12, 1)]
    slower = [tune, waltz, air, tick]
    down = chain(cut(slower, 144, 156), cut(slower, 168, 186))
    last = [("-:5 a3:0.25 e4 c#5 e5 a5:4", "box", 0.32, 1), ("-:4 g3:1 -:5", "tick", 0.08, 1)]
    return [(0.075, key), (step * 1.25, cut(voices, 0, 48), 0.8), (step, cut(voices, 48, 192)), (step, down, 2.6), (step, last)]


DISCS = {"requiem": requiem_disc, "dirge": dirge_disc, "toccata": toccata_disc, "nocturne": nocturne_disc, "vesper": vesper_disc, "wedding": wedding_disc,
         "deadheading": deadheading_disc, "potpourri": potpourri_disc}


# ---- The other sounds


def choke():
    """A pipe that is hit while it sounds: the pitch sags, and the wind goes out of it."""
    n = int(1.3 * RATE)
    t = np.arange(n) / RATE
    dice = np.random.default_rng(11)
    out = np.zeros(n)
    for hz, much in ((146.8, 1), (155.6, 0.8), (220, 0.7), (311.1, 0.5)):
        phase = 2 * math.pi * np.cumsum(hz * (1 - 0.35 * np.minimum(1, t / 0.9) ** 1.4)) / RATE
        for h in range(1, 9):
            out += much * 0.62 ** (h - 1) * np.sin(h * phase) * np.exp(-t * (2.2 + h * 0.4))
    wind = np.fft.rfft(dice.normal(size=n))
    freq = np.fft.rfftfreq(n, 1 / RATE)
    wind = np.fft.irfft(wind * np.exp(-((freq - 1500) / 1300) ** 2), n)
    out += wind / np.abs(wind).max() * 2.4 * np.exp(-t * 3.2) * (1 - np.exp(-t * 30))
    clang = sum(np.sin(2 * math.pi * f * t) * np.exp(-t * d) for f, d in ((1240, 9), (1873, 12), (2611, 15), (3380, 20)))
    return out + clang * 0.9


def chord(keys, stops, seconds):
    organ = Organ(5)
    n = int((seconds + 0.1) * RATE)
    out = np.zeros(n)
    for name in keys.split():
        for times, much, bright in STOPS[stops]:
            sound = organ.pipe(440 * 2 ** ((pitch(name) - 69) / 12) * times, bright, seconds + 0.09)
            fade = int(0.09 * RATE)
            sound[-fade:] *= np.linspace(1, 0, fade)
            out[: len(sound)] += sound * much
    return out


def shut(seed):
    """Her shears, which are as long as she is, and close by."""
    return Band(seed).shears(size=1.9 + 0.12 * seed, scrape=0.18 + 0.02 * seed, rest=0.26)


def bloom(seed, key):
    """Leaves, more and more of them, and then it is open. The three of them make the chord that her waltz is in."""
    band = Band(20 + seed)
    seconds = 0.2 + 0.03 * seed
    out = np.zeros(int((seconds + 0.3) * RATE))
    for _ in range(46):
        # Each leaf is a crumb of noise, and the later ones are smaller and higher.
        at = seconds * band.dice.random() ** 0.6
        leaf = band.hiss(0.03, 900 + 1700 * at / seconds, 3000 + 5000 * at / seconds, 130 + 200 * at / seconds)
        out[int(at * RATE):][:len(leaf)] += leaf * (0.05 + 0.2 * at / seconds) * band.dice.random()
    hz = 440 * 2 ** ((pitch(key) - 69) / 12)
    pluck = band.ring(hz, 0.3, [(1, 1, 11), (2, 0.5, 17), (3, 0.3, 24), (4, 0.1, 32), (5.4, 0.12, 40)], bend=-0.16)
    out[-len(pluck):] += band.let_go(pluck, 0.1) * 0.4
    return out


def florist(_):
    sounds = {f"snip_{i}": (shut(i), 0.7) for i in (1, 2, 3)} | {f"bloom_{i}": (bloom(i, key), 0.3) for i, key in enumerate(("f#3", "a3", "c#4"), 1)}
    for name, (sound, peak) in sounds.items():
        n = len(sound) + RATE // 10
        sound = finish(sound, len(sound), False, 0.25, 0.02, *ROOM)[:n] * np.minimum(1, np.arange(n, 0, -1) / (RATE // 10)) ** 2
        save(f"florist/{name}", sound * peak / np.abs(sound).max())


WET = {"nocturne": 0.7, "vesper": 0.6, "toccata": 0.42, "deadheading": 0.3, "potpourri": 0.4}
LOUD = {"nocturne": 0.14, "vesper": 0.14, "deadheading": 0.16, "potpourri": 0.12}
ROOM = (greenhouse, 0.1)


def music(name):
    step, voices = PIECES[name]()
    loop = name != "wedding"
    dry, length = Band().play(voices, step) if name in FLORIST else Organ().play(voices, step, loop)
    save(f"music/{name}", finish(dry, length, loop, WET.get(name, 0.52), LOUD.get(name, 0.19), *(ROOM if name in FLORIST else ())))


def disc(name):
    organ = Organ()
    played = [Band(at).play(voices, step, *slow) if name in FLORIST else organ.play(voices, step, False) for at, (step, voices, *slow) in enumerate(DISCS[name]())]
    whole = np.zeros(sum(length for _, length in played) + RATE * 3)
    at = 0
    for sound, length in played:
        whole[at:at + len(sound)] += sound
        at += length
    save(f"disc/{name}", finish(whole, at, False, WET.get(name, 0.52), LOUD.get(name, 0.19), *(ROOM if name in FLORIST else ())), 2 if name in FLORIST else 3)


def effects(_):
    sounds = {"choke": choke(), "wake": chord("d2 ab2 d3 f3 b3 ab4", "full", 1.7)}
    sounds |= {f"key_{i}": chord(keys, "flutes", 0.5) for i, keys in enumerate(("d4 a4", "f4 c5", "a4 e5", "d5 f5"), 1)}
    for name, sound in sounds.items():
        save(f"organ/{name}", finish(np.pad(sound, (0, RATE // 2)), len(sound), False, wet=0.45, loud=0.16)[: int((len(sound) / RATE + 2.2) * RATE)], 2)


def main(which):
    # The longest ones first, and as many at once as there are processors.
    with multiprocessing.Pool() as pool:
        jobs = [pool.apply_async(make, (name,)) for make in (disc, music) for name in PIECES if not which or name in which]
        if not which or "effects" in which:
            jobs.append(pool.apply_async(effects, (None,)))
        if not which or "florist" in which:
            jobs.append(pool.apply_async(florist, (None,)))
        for job in jobs:
            job.get()


if __name__ == "__main__":
    main(set(sys.argv[1:]))
