#!/usr/bin/env python3
"""Synthesises every sound effect in app/src/main/res/raw (sfx_*.ogg) in an 8-bit style.

Built only from the pulse, triangle and noise channels in chiptune.py (no samples), so the
sounds are original and free to use. Regenerating gives the same files.

    python3 tools/generate_sfx.py          # needs numpy and ffmpeg (libvorbis)
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from chiptune import RATE, envelope, hz, mix_at, noise, pulse, soften, triangle, write_ogg  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")


def n_of(seconds):
    return int(RATE * seconds)


def blip(note, dur, duty=0.5, vol=1.0, decay=0.0, sustain=1.0, release=0.02, **kw):
    n = n_of(dur)
    f = hz(note) if isinstance(note, str) else note
    return pulse(f, n, duty, **kw) * envelope(n, decay=decay, sustain=sustain, release=release, gate=n - n_of(release)) * vol


def tri(note, dur, vol=1.0, decay=0.0, sustain=1.0, **kw):
    n = n_of(dur)
    f = hz(note) if isinstance(note, str) else note
    return triangle(f, n, **kw) * envelope(n, decay=decay, sustain=sustain, gate=n - n_of(0.02)) * vol


def hiss(dur, rate=8000, vol=1.0, decay=0.1, short=False):
    n = n_of(dur)
    return noise(n, rate, short) * envelope(n, decay=decay, sustain=0.0) * vol


def seq(*parts):
    """[(start_seconds, signal), ...] mixed together."""
    end = max(n_of(s) + len(sig) for s, sig in parts)
    buf = np.zeros(end)
    for s, sig in parts:
        mix_at(buf, n_of(s), sig)
    return buf


def arp(notes, step, dur_each, duty=0.25, vol=1.0, decay=0.08, sustain=0.5):
    return seq(*[(i * step, blip(nm, dur_each, duty, vol, decay, sustain)) for i, nm in enumerate(notes)])


SOUNDS = {
    # Every button: a short, soft 8-bit "pip".
    "sfx_tap": lambda: blip("E6", 0.035, 0.25, decay=0.03, sustain=0.0, slide_to=hz("A6")),
    # Focus started: a rising two-note "ready".
    "sfx_focus_start": lambda: seq((0, blip("C5", 0.10, 0.5, decay=0.1, sustain=0.6)), (0.10, blip("G5", 0.28, 0.5, decay=0.25, sustain=0.3))),
    # Focus completed: a bright major fanfare.
    "sfx_focus_complete": lambda: seq(
        (0.00, arp(["C5", "E5", "G5"], 0.08, 0.09, 0.5, decay=0.08, sustain=0.6)),
        (0.26, blip("C6", 0.55, 0.5, decay=0.5, sustain=0.2, vibrato=0.01)),
        (0.26, tri("C4", 0.55, 0.8, decay=0.5, sustain=0.3)),
    ),
    # Gave up: a soft falling "wah-wah" (not a harsh punishment).
    "sfx_abandon": lambda: seq(
        (0.00, blip("G4", 0.18, 0.5, 0.8, decay=0.15, sustain=0.4)),
        (0.18, blip("E4", 0.18, 0.5, 0.8, decay=0.15, sustain=0.4)),
        (0.36, blip("C4", 0.45, 0.5, 0.8, decay=0.4, sustain=0.2, slide_to=hz("A3"))),
    ),
    # Coin: the classic two-note pickup.
    "sfx_coin": lambda: seq((0, blip("B5", 0.07, 0.5)), (0.07, blip("E6", 0.32, 0.5, decay=0.3, sustain=0.0))),
    # A building placed: a low thump with a little click.
    "sfx_place": lambda: seq((0, tri(220, 0.12, 1.0, decay=0.12, sustain=0.0, slide_to=70)), (0, hiss(0.05, 9000, 0.5, 0.05))),
    # New land: a rising sweep and a ding.
    "sfx_expand": lambda: seq((0, blip("C4", 0.25, 0.125, 0.6, slide_to=hz("C6"))), (0.24, blip("G6", 0.3, 0.25, decay=0.3, sustain=0.0))),
    # Daily chest: a sparkling run up.
    "sfx_chest": lambda: arp(["C6", "D6", "E6", "G6", "A6", "C7"], 0.05, 0.12, 0.125, decay=0.1, sustain=0.2),
    # Level up: an 8-bit fanfare.
    "sfx_level_up": lambda: seq(
        (0.00, arp(["G4", "C5", "E5", "G5"], 0.09, 0.09, 0.5, decay=0.08, sustain=0.6)),
        (0.36, blip("C6", 0.7, 0.5, decay=0.6, sustain=0.25, vibrato=0.012)),
        (0.36, blip("E5", 0.7, 0.25, 0.5, decay=0.6, sustain=0.2)),
        (0.36, tri("C4", 0.7, 0.9, decay=0.6, sustain=0.3)),
    ),
    # Purchase: "ka-ching".
    "sfx_purchase": lambda: seq((0, hiss(0.04, 12000, 0.5, 0.04)), (0.03, blip("E6", 0.06, 0.5)), (0.09, blip("A6", 0.35, 0.5, decay=0.3, sustain=0.0))),
    # Item used: a bubbly rising "bloop".
    "sfx_item": lambda: seq((0, blip("C5", 0.18, 0.25, 0.8, slide_to=hz("C6"))), (0.16, blip("E6", 0.18, 0.25, 0.6, decay=0.18, sustain=0.0))),
    # Not allowed: a low double buzz.
    "sfx_error": lambda: seq((0, blip(140, 0.08, 0.5, 0.7)), (0.11, blip(120, 0.12, 0.5, 0.7))),
    # Wildfire: crackling noise over a rumble.
    "sfx_fire": lambda: seq((0, hiss(1.4, 900, 0.9, 1.4)), *[
        (float(t), hiss(0.03, 14000, float(v), 0.03))
        for t, v in zip(np.random.default_rng(3).uniform(0, 1.2, 24), np.random.default_rng(4).uniform(0.3, 0.7, 24))
    ]),
    # Game Over: a slow falling phrase that ends low.
    "sfx_game_over": lambda: seq(
        (0.00, blip("G4", 0.22, 0.5, 0.8, decay=0.2, sustain=0.5)),
        (0.24, blip("F#4", 0.22, 0.5, 0.8, decay=0.2, sustain=0.5)),
        (0.48, blip("F4", 0.22, 0.5, 0.8, decay=0.2, sustain=0.5)),
        (0.72, blip("E4", 0.9, 0.5, 0.8, decay=0.8, sustain=0.2, vibrato=0.02, vib_delay=0.2)),
        (0.72, tri("C3", 0.9, 0.9, decay=0.8, sustain=0.3)),
    ),
}


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, make in SOUNDS.items():
        path = write_ogg(os.path.join(OUT, name + ".ogg"), soften(make(), 0.55), quality="4")
        print(f"{os.path.getsize(path):>7,} B  {os.path.relpath(path)}")


if __name__ == "__main__":
    sys.exit(main())
