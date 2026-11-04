#!/usr/bin/env python3
"""Synthesises every sound effect in app/src/main/res/raw from scratch.

No samples or third-party recordings are used: each sound is built from sine, triangle and
square oscillators plus filtered noise, so the output is original and free to use.

    python3 tools/generate_sfx.py          # needs numpy and ffmpeg (libvorbis)

Writes 44.1 kHz mono Ogg Vorbis files named sfx_*.ogg.
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

RATE = 44_100
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")
rng = np.random.default_rng(7)  # fixed seed: regenerating gives the same files


def t(seconds):
    return np.arange(int(RATE * seconds)) / RATE


def note(name):
    """'C5' → Hz (A4 = 440)."""
    names = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}
    semis = names[name[0]] + (1 if "#" in name else 0) + 12 * (int(name[-1]) - 4)
    return 440.0 * 2 ** (semis / 12)


def env(n, attack=0.005, decay=8.0):
    """Fast attack, exponential decay."""
    x = np.arange(n) / RATE
    a = np.clip(x / attack, 0, 1)
    return a * np.exp(-decay * x)


def bell(freq, dur, decay=6.0, bright=1.0):
    x = t(dur)
    partials = [(1, 1.0), (2, 0.5 * bright), (3, 0.25 * bright), (4.2, 0.12 * bright)]
    s = sum(a * np.sin(2 * np.pi * freq * m * x) * np.exp(-decay * m ** 0.5 * x) for m, a in partials)
    return s * env(len(x), 0.003, 0)


def tri(freq, dur, decay=10.0):
    x = t(dur)
    return (2 / np.pi) * np.arcsin(np.sin(2 * np.pi * freq * x)) * env(len(x), 0.004, decay)


def square(freq, dur, decay=12.0, duty_soft=0.6):
    x = t(dur)
    s = np.tanh(4 * duty_soft * np.sin(2 * np.pi * freq * x))  # soft square: less harsh
    return s * env(len(x), 0.002, decay)


def noise(dur, decay=10.0, lowpass=0.2):
    n = rng.standard_normal(int(RATE * dur))
    out = np.zeros_like(n)
    acc = 0.0
    for i, v in enumerate(n):  # one-pole low-pass
        acc += lowpass * (v - acc)
        out[i] = acc
    return out * env(len(n), 0.002, decay)


def seq(*parts):
    """[(start_seconds, signal), ...] mixed together."""
    end = max(int(s * RATE) + len(sig) for s, sig in parts)
    mix = np.zeros(end)
    for s, sig in parts:
        i = int(s * RATE)
        mix[i:i + len(sig)] += sig
    return mix


def sweep(f0, f1, dur, decay=6.0):
    x = t(dur)
    f = np.geomspace(f0, f1, len(x))
    return np.sin(2 * np.pi * np.cumsum(f) / RATE) * env(len(x), 0.004, decay)


SOUNDS = {
    # UI: a soft tick when switching tabs.
    "sfx_tap": lambda: tri(1400, 0.05, 70) * 0.5,
    # Focus started: two calm rising bells.
    "sfx_focus_start": lambda: seq((0, bell(note("C5"), 0.6, 5)), (0.12, bell(note("G5"), 0.8, 4))),
    # Focus completed: a bright major arpeggio.
    "sfx_focus_complete": lambda: seq(
        (0.00, bell(note("C5"), 0.6, 5)),
        (0.09, bell(note("E5"), 0.6, 5)),
        (0.18, bell(note("G5"), 0.6, 5)),
        (0.27, bell(note("C6"), 1.2, 3)),
        (0.27, bell(note("E6"), 1.2, 3.5) * 0.4),
    ),
    # Gave up: a short, soft descending phrase (not harsh, it is not a punishment sound).
    "sfx_abandon": lambda: seq(
        (0.00, tri(note("G4"), 0.3, 6)),
        (0.16, tri(note("E4"), 0.3, 6)),
        (0.32, tri(note("C4"), 0.6, 4)),
    ) * 0.8,
    # Coins earned or reward claimed.
    "sfx_coin": lambda: seq((0, square(note("B5"), 0.08, 25) * 0.5), (0.07, square(note("E6"), 0.35, 9) * 0.5)),
    # A building placed on the island: a woody "thock".
    "sfx_place": lambda: seq((0, sweep(320, 110, 0.18, 22)), (0, noise(0.06, 60, 0.35) * 0.6)),
    # New land claimed: a soft whoosh and a ding.
    "sfx_expand": lambda: seq((0, noise(0.35, 7, 0.06) * 1.6), (0.18, bell(note("A5"), 0.7, 5))),
    # Daily chest opened: an ascending sparkle.
    "sfx_chest": lambda: seq(*[(i * 0.045, bell(note(n), 0.5, 7, 0.6) * 0.7)
                                for i, n in enumerate(["C6", "D6", "E6", "G6", "A6", "C7"])]),
    # Level up: a little fanfare.
    "sfx_level_up": lambda: seq(
        (0.00, square(note("G4"), 0.14, 10) * 0.35),
        (0.12, square(note("C5"), 0.14, 10) * 0.35),
        (0.24, square(note("E5"), 0.14, 10) * 0.35),
        (0.36, bell(note("G5"), 1.2, 2.5)),
        (0.36, bell(note("C6"), 1.2, 2.5) * 0.6),
        (0.36, bell(note("E6"), 1.2, 3) * 0.3),
    ),
    # Purchase done: a register-like double chime.
    "sfx_purchase": lambda: seq(
        (0, noise(0.04, 80, 0.5) * 0.4),
        (0.03, bell(note("E6"), 0.5, 6)),
        (0.13, bell(note("A6"), 0.9, 4)),
    ),
    # Item used (potion, food, buff): a soft rising shimmer.
    "sfx_item": lambda: seq((0, sweep(500, 1400, 0.35, 5) * 0.6), (0.2, bell(note("E6"), 0.5, 7) * 0.5)),
    # Not allowed / not enough coins: a muted double buzz.
    "sfx_error": lambda: seq((0, square(150, 0.09, 18) * 0.45), (0.12, square(140, 0.12, 16) * 0.45)),
    # Wildfire: a crackling rumble.
    "sfx_fire": lambda: seq((0, noise(1.6, 1.6, 0.03) * 3.0), *[
        (float(rng.uniform(0, 1.3)), noise(0.03, 120, 0.6) * float(rng.uniform(0.3, 0.8))) for _ in range(28)
    ]),
}


def write_ogg(name, signal):
    peak = np.max(np.abs(signal)) or 1.0
    pcm = (signal / peak * 0.85 * 32767).astype(np.int16)
    fade = min(len(pcm), int(RATE * 0.01))  # no click at the end
    pcm[-fade:] = (pcm[-fade:] * np.linspace(1, 0, fade)).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        tmp = f.name
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(pcm.tobytes())
    out = os.path.join(OUT, name + ".ogg")
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "4",
         "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", out],
        check=True,
    )
    os.remove(tmp)
    return out


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, make in SOUNDS.items():
        path = write_ogg(name, make())
        print(f"{os.path.getsize(path):>7,} B  {os.path.relpath(path)}")


if __name__ == "__main__":
    sys.exit(main())
