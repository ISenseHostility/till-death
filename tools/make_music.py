#!/usr/bin/env python3
"""Composes and plays the organ music of the mod, and the organ's few other sounds.

Usage: python3 tools/make_music.py [name ...]        (from anywhere; needs numpy, and ffmpeg with libvorbis)

There are no recordings and no samples in here. Every pipe is a sum of sines with a bit of wind in it, and the church is
a tail of noise that dies away. The four pieces of the fight are all in D minor, at tempos that go into each other, so that
the Organist can change from one to the next in the middle of it.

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


def convolve(a, b):
    n = len(a) + len(b) - 1
    size = 1 << (n - 1).bit_length()
    return np.fft.irfft(np.fft.rfft(a, size) * np.fft.rfft(b, size), size)[:n]


def finish(dry, length, loop, wet=0.5, loud=0.17):
    sound = dry + 0.0
    echo = convolve(dry, church(3.6))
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
    spectrum *= np.clip((np.maximum(freq, 1) / 260) ** 0.62, 0.38, 3.4)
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


PIECES = {"requiem": requiem, "dirge": dirge, "toccata": toccata, "nocturne": nocturne, "vesper": vesper, "wedding": wedding}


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


DISCS = {"requiem": requiem_disc, "dirge": dirge_disc, "toccata": toccata_disc, "nocturne": nocturne_disc, "vesper": vesper_disc, "wedding": wedding_disc}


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


WET = {"nocturne": 0.7, "vesper": 0.6, "toccata": 0.42}
LOUD = {"nocturne": 0.14, "vesper": 0.14}


def music(name):
    step, voices = PIECES[name]()
    loop = name != "wedding"
    dry, length = Organ().play(voices, step, loop)
    save(f"music/{name}", finish(dry, length, loop, WET.get(name, 0.52), LOUD.get(name, 0.19)))


def disc(name):
    organ = Organ()
    played = [organ.play(voices, step, False) for step, voices in DISCS[name]()]
    whole = np.zeros(sum(length for _, length in played) + RATE * 3)
    at = 0
    for sound, length in played:
        whole[at:at + len(sound)] += sound
        at += length
    save(f"disc/{name}", finish(whole, at, False, WET.get(name, 0.52), LOUD.get(name, 0.19)))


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
        for job in jobs:
            job.get()


if __name__ == "__main__":
    main(set(sys.argv[1:]))
