#!/usr/bin/env python3
"""Composes and renders the game's 8-bit background music (app/src/main/res/raw/bgm_*.ogg).

Every tune here is original, written for this game, and played on the chiptune.py channels:
pulse 1 (melody), pulse 2 (arpeggios), triangle (bass) and noise (drums). Each track is
rendered as a seamless loop: the tail of the last bar is folded back onto the start.

    python3 tools/generate_music.py        # needs numpy and ffmpeg (libvorbis)

Melody notation: one bar = 16 steps (16th notes); "E5:2" is E5 for 2 steps, "r:4" a rest.
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
from chiptune import RATE, envelope, hz, mix_at, noise, pulse, soften, triangle, write_ogg  # noqa: E402

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")

CHORDS = {
    "C": ["C", "E", "G"], "Dm": ["D", "F", "A"], "Em": ["E", "G", "B"], "F": ["F", "A", "C"],
    "G": ["G", "B", "D"], "Am": ["A", "C", "E"], "Bb": ["Bb", "D", "F"], "Gm": ["G", "Bb", "D"],
    "E": ["E", "G#", "B"], "D": ["D", "F#", "A"], "Bm": ["B", "D", "F#"], "A": ["A", "C#", "E"],
}


def parse_bar(bar):
    out, step = [], 0
    for tok in bar.split():
        note, length = tok.split(":")
        length = int(length)
        if note != "r":
            out.append((step, note, length))
        step += length
    assert step == 16, f"bar has {step} steps: {bar}"
    return out


class Track:
    def __init__(self, bpm, chords, melody, bass, arp, drums, lead_duty=0.5, lead_vol=0.5,
                 arp_vol=0.16, bass_vol=0.55, drum_vol=0.25, lead_gate=0.85, arp_rate=1, vibrato=0.008,
                 lead_decay=0.25, lead_sustain=0.65):
        assert len(chords) == len(melody)
        self.bpm, self.chords, self.melody = bpm, chords, melody
        self.bass, self.arp, self.drums = bass, arp, drums
        self.lead_duty, self.lead_vol, self.arp_vol, self.bass_vol, self.drum_vol = lead_duty, lead_vol, arp_vol, bass_vol, drum_vol
        self.lead_gate, self.arp_rate, self.vibrato = lead_gate, arp_rate, vibrato
        self.lead_decay, self.lead_sustain = lead_decay, lead_sustain

    @property
    def step(self):
        return RATE * 60.0 / self.bpm / 4  # samples per 16th

    def render(self):
        st = self.step
        bars = len(self.chords)
        length = int(round(bars * 16 * st))
        tail = int(RATE * 2)
        buf = np.zeros(length + tail)

        def at(bar, step):
            return int(round((bar * 16 + step) * st))

        for b, (chord, bar) in enumerate(zip(self.chords, self.melody)):
            tones = CHORDS[chord]
            # Melody (pulse 1).
            for s, note, ln in parse_bar(bar):
                n = int(ln * st)
                gate = int(n * self.lead_gate)
                sig = pulse(hz(note), n + int(0.05 * RATE), self.lead_duty, vibrato=self.vibrato if ln >= 4 else 0)
                env = envelope(len(sig), decay=self.lead_decay, sustain=self.lead_sustain, release=0.04, gate=gate)
                mix_at(buf, at(b, s), sig * env * self.lead_vol)
            # Arpeggio (pulse 2, 12.5 %): chord tones cycling.
            if self.arp:
                every = self.arp_rate
                for k, s in enumerate(range(0, 16, every)):
                    octave = self.arp
                    name = tones[k % 3]
                    o = octave + (1 if CHORDS_ORDER(name) < CHORDS_ORDER(tones[0]) else 0)
                    n = int(every * st * 0.9)
                    sig = pulse(hz(f"{name}{o}"), n, 0.125)
                    env = envelope(n, decay=0.06, sustain=0.4, gate=n)
                    mix_at(buf, at(b, s), sig * env * self.arp_vol)
            # Bass (triangle).
            for s, which, ln in self.bass:
                root = tones[0]
                name = root if which == 0 else tones[2] if which == 2 else tones[1]
                o = 2 + (1 if which and CHORDS_ORDER(name) < CHORDS_ORDER(root) else 0)
                n = int(ln * st)
                sig = triangle(hz(f"{name}{o}") * 2, n)  # the triangle sits an octave up for weight on phones
                env = envelope(n, sustain=1.0, release=0.02, gate=n - int(0.02 * RATE))
                mix_at(buf, at(b, s), sig * env * self.bass_vol)
            # Drums (noise; the kick is a fast triangle drop).
            for s, kind in self.drums:
                if kind == "k":
                    n = int(0.09 * RATE)
                    sig = triangle(160, n, slide_to=45) * envelope(n, decay=0.09, sustain=0.0)
                    mix_at(buf, at(b, s), sig * self.drum_vol * 2.2)
                elif kind == "s":
                    n = int(0.12 * RATE)
                    mix_at(buf, at(b, s), noise(n, 6000) * envelope(n, decay=0.12, sustain=0.0) * self.drum_vol)
                elif kind == "h":
                    n = int(0.03 * RATE)
                    mix_at(buf, at(b, s), noise(n, 16000, short=True) * envelope(n, decay=0.03, sustain=0.0) * self.drum_vol * 0.5)
        # Fold the tail onto the start so the loop has no seam.
        buf[:tail] += buf[length:length + tail]
        return buf[:length]


_ORDER = {"C": 0, "C#": 1, "Db": 1, "D": 2, "D#": 3, "Eb": 3, "E": 4, "F": 5, "F#": 6, "Gb": 6,
          "G": 7, "G#": 8, "Ab": 8, "A": 9, "A#": 10, "Bb": 10, "B": 11}


def CHORDS_ORDER(name):  # noqa: N802
    return _ORDER[name]


# Bass and drum patterns: (step, chord tone 0/1/2, length) and (step, kind).
BASS_BOUNCE = [(0, 0, 3), (4, 2, 3), (8, 0, 3), (12, 2, 3)]
BASS_DRIVE = [(i, 0 if i % 4 == 0 else 2 if i % 4 == 2 else 0, 2) for i in range(0, 16, 2)]
BASS_HALF = [(0, 0, 7), (8, 2, 7)]
BASS_WHOLE = [(0, 0, 15)]
BASS_OOMPAH = [(0, 0, 2), (4, 2, 2), (8, 0, 2), (12, 1, 2)]
DRUMS_POP = [(0, "k"), (4, "s"), (8, "k"), (10, "k"), (12, "s")] + [(i, "h") for i in range(2, 16, 4)]
DRUMS_SHOP = [(0, "k"), (4, "h"), (6, "h"), (8, "k"), (12, "s"), (14, "h")]
DRUMS_MARCH = [(0, "k"), (4, "s"), (8, "k"), (12, "s"), (14, "s")] + [(i, "h") for i in range(2, 16, 4)]
DRUMS_SOFT = [(8, "h")]

TRACKS = {
    # Island, daytime: cheerful and bouncy (C major, 132 bpm).
    "bgm_island": Track(
        132,
        ["C", "G", "Am", "F", "C", "G", "F", "G", "F", "G", "Em", "Am", "Dm", "G", "C", "C"],
        [
            "E5:2 G5:2 C6:4 B5:2 G5:2 E5:4",
            "D5:2 G5:2 B5:4 A5:2 G5:2 D5:4",
            "C5:2 E5:2 A5:4 G5:2 E5:2 C5:2 E5:2",
            "F5:4 A5:2 G5:2 F5:2 E5:2 D5:4",
            "E5:2 G5:2 C6:4 D6:2 C6:2 G5:4",
            "B5:2 A5:2 G5:2 A5:2 B5:4 D6:4",
            "C6:3 A5:1 F5:4 G5:2 A5:2 G5:4",
            "D5:2 E5:2 F5:2 G5:2 G5:6 r:2",
            "A5:4 C6:4 A5:2 G5:2 F5:4",
            "G5:4 B5:4 D6:4 B5:4",
            "E5:2 G5:2 B5:4 A5:2 G5:2 E5:4",
            "A5:6 G5:2 E5:4 C5:4",
            "D5:2 F5:2 A5:4 C6:4 A5:4",
            "B5:4 G5:2 A5:2 B5:4 D6:4",
            "C6:4 G5:2 E5:2 G5:2 E5:2 D5:4",
            "C5:8 r:4 G4:2 B4:2",
        ],
        BASS_BOUNCE, 4, DRUMS_POP, lead_duty=0.25, lead_vol=0.42, arp_vol=0.12, drum_vol=0.22,
    ),
    # Island at night: a slow lullaby (A minor, 80 bpm).
    "bgm_night": Track(
        80,
        ["Am", "F", "C", "G", "Am", "F", "E", "E", "F", "G", "Em", "Am", "Dm", "E", "Am", "Am"],
        [
            "E5:8 C5:4 A4:4",
            "F5:8 E5:4 C5:4",
            "E5:6 D5:2 C5:4 G4:4",
            "D5:12 B4:4",
            "E5:8 A5:4 G5:4",
            "F5:6 E5:2 D5:4 C5:4",
            "B4:8 G#4:4 B4:4",
            "E5:12 r:4",
            "A5:8 G5:4 F5:4",
            "G5:8 F5:4 D5:4",
            "E5:8 B4:4 G4:4",
            "A4:8 C5:4 E5:4",
            "F5:8 E5:4 D5:4",
            "E5:6 D5:2 B4:4 G#4:4",
            "A4:12 E5:4",
            "A4:12 r:4",
        ],
        BASS_HALF, 4, DRUMS_SOFT, lead_duty=0.5, lead_vol=0.34, arp_vol=0.09, bass_vol=0.45, drum_vol=0.12,
        arp_rate=2, lead_gate=0.95, vibrato=0.012, lead_decay=0.6, lead_sustain=0.55,
    ),
    # Focus page: calm and sparse, easy to think over (D major, 70 bpm).
    "bgm_focus": Track(
        70,
        ["D", "Bm", "G", "A", "D", "Bm", "G", "A", "D", "Bm", "G", "A", "D", "Bm", "G", "A"],
        [
            "F#5:4 A5:4 r:8",
            "D6:4 C#6:2 B5:2 r:8",
            "B5:4 A5:4 F#5:8",
            "E5:8 r:8",
            "F#5:4 A5:4 B5:4 A5:4",
            "F#5:8 D5:4 E5:4",
            "D5:4 B4:4 D5:8",
            "C#5:8 E5:8",
            "A5:4 F#5:4 r:8",
            "B5:4 D6:4 r:8",
            "D6:4 B5:4 A5:8",
            "E5:4 F#5:4 E5:8",
            "F#5:4 E5:4 D5:8",
            "B4:8 D5:8",
            "B4:4 A4:4 B4:8",
            "A4:16",
        ],
        BASS_WHOLE, 4, [], lead_duty=0.5, lead_vol=0.26, arp_vol=0.07, bass_vol=0.35,
        arp_rate=2, lead_gate=0.9, vibrato=0.01, lead_decay=0.8, lead_sustain=0.35,
    ),
    # Shop: bouncy and playful (F major, 116 bpm).
    "bgm_shop": Track(
        116,
        ["F", "Dm", "Gm", "C", "F", "Dm", "Bb", "C", "Bb", "C", "Am", "Dm", "Gm", "C", "F", "F"],
        [
            "C5:2 F5:2 A5:2 F5:2 C6:4 A5:4",
            "D5:2 F5:2 A5:2 F5:2 D6:4 A5:4",
            "Bb5:2 A5:2 G5:2 F5:2 G5:4 D5:4",
            "E5:2 G5:2 C6:2 Bb5:2 A5:2 G5:2 E5:4",
            "A5:2 C6:2 A5:2 F5:2 A5:4 C6:4",
            "D6:4 C6:2 A5:2 F5:4 A5:4",
            "D6:2 Bb5:2 F5:2 D5:2 F5:4 Bb5:4",
            "C6:4 Bb5:2 G5:2 C5:8",
            "F5:2 Bb5:2 D6:4 C6:2 Bb5:2 F5:4",
            "E5:2 G5:2 C6:4 Bb5:2 G5:2 E5:4",
            "E5:2 A5:2 C6:4 A5:2 E5:2 C5:4",
            "D5:2 F5:2 A5:4 D6:4 A5:4",
            "G5:2 Bb5:2 D6:4 C6:2 Bb5:2 G5:4",
            "C6:2 Bb5:2 A5:2 G5:2 E5:4 C5:4",
            "F5:4 A5:2 C6:2 F6:4 C6:4",
            "F5:8 r:4 C5:2 E5:2",
        ],
        BASS_OOMPAH, 4, DRUMS_SHOP, lead_duty=0.125, lead_vol=0.4, arp_vol=0.1, drum_vol=0.2,
        arp_rate=2, lead_gate=0.6,
    ),
    # Title, sign-in and story: an adventure setting out (G major, 108 bpm).
    "bgm_title": Track(
        108,
        ["G", "D", "Em", "C", "G", "D", "C", "D", "Em", "C", "G", "D", "C", "D", "G", "G"],
        [
            "G4:2 B4:2 D5:4 G5:6 F#5:2",
            "A5:4 F#5:4 D5:8",
            "E5:2 G5:2 B5:4 A5:4 G5:4",
            "E5:6 D5:2 C5:4 E5:4",
            "D5:2 G5:2 B5:4 D6:6 C6:2",
            "B5:4 A5:4 F#5:4 A5:4",
            "G5:4 E5:4 C6:4 B5:2 A5:2",
            "A5:12 F#5:2 A5:2",
            "B5:6 A5:2 G5:4 E5:4",
            "C6:6 B5:2 A5:4 E5:4",
            "D5:4 G5:4 B5:4 D6:4",
            "F#5:6 E5:2 D5:8",
            "E5:4 G5:4 C6:4 E6:4",
            "D6:4 C6:2 B5:2 A5:4 F#5:4",
            "G5:12 D5:4",
            "G5:8 r:4 D5:2 F#5:2",
        ],
        BASS_DRIVE, 4, DRUMS_MARCH, lead_duty=0.5, lead_vol=0.4, arp_vol=0.1, drum_vol=0.22,
    ),
}


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, track in TRACKS.items():
        sig = soften(track.render(), 0.5)
        path = write_ogg(os.path.join(OUT, name + ".ogg"), sig, quality="2", normalise=0.7, loop=True)
        secs = len(sig) / RATE
        print(f"{os.path.getsize(path):>8,} B  {secs:5.1f} s  {os.path.relpath(path)}")


if __name__ == "__main__":
    sys.exit(main())
