"""A tiny 8-bit (NES-style) synthesiser shared by generate_sfx.py and generate_music.py.

Everything is built from scratch: two pulse channels (12.5 / 25 / 50 % duty), a stepped
triangle, and an LFSR noise channel, with volumes stepped to 16 levels like the old consoles.
No samples or third-party recordings, so the output is original and free to use.
"""
import os
import subprocess
import tempfile
import wave

import numpy as np

RATE = 32_000

_NAMES = {"C": -9, "D": -7, "E": -5, "F": -4, "G": -2, "A": 0, "B": 2}


def hz(name):
    """'C5', 'F#4', 'Bb3' → Hz (A4 = 440)."""
    s = _NAMES[name[0]]
    rest = name[1:]
    if rest.startswith("#"):
        s += 1
        rest = rest[1:]
    elif rest.startswith("b"):
        s -= 1
        rest = rest[1:]
    return 440.0 * 2 ** ((s + 12 * (int(rest) - 4)) / 12)


def _steps(x, levels=16):
    """Volume / amplitude stepped like a 4-bit DAC."""
    return np.round(np.clip(x, 0, 1) * (levels - 1)) / (levels - 1)


def envelope(n, attack=0.0, decay=0.0, sustain=1.0, release=0.02, gate=None):
    """Attack, decay to [sustain], hold until [gate] samples, then release. Stepped to 16 levels."""
    gate = n if gate is None else min(gate, n)
    x = np.arange(n) / RATE
    e = np.ones(n)
    if attack > 0:
        e = np.minimum(e, x / attack)
    if decay > 0:
        d = np.clip((x - attack) / decay, 0, 1)
        e = np.where(x > attack, 1 - (1 - sustain) * d, e)
    else:
        e = np.where(x > attack, sustain, e)
    if gate < n:
        r = np.clip((np.arange(n) - gate) / max(1, release * RATE), 0, 1)
        e = e * (1 - r)
    return _steps(e)


def _phase(freq, n, vibrato=0.0, vib_delay=0.15, slide_to=None):
    if slide_to is not None:
        f = np.geomspace(freq, slide_to, n)
    else:
        f = np.full(n, float(freq))
    if vibrato > 0:
        x = np.arange(n) / RATE
        depth = np.clip((x - vib_delay) / 0.2, 0, 1) * vibrato
        f = f * (1 + depth * np.sin(2 * np.pi * 5.5 * x))
    return np.cumsum(f) / RATE


def pulse(freq, n, duty=0.5, **kw):
    ph = _phase(freq, n, **kw) % 1.0
    return np.where(ph < duty, 1.0, -1.0)


def triangle(freq, n, **kw):
    """The NES triangle: 32 steps, so it buzzes a little."""
    ph = _phase(freq, n, **kw) % 1.0
    tri = 1 - 4 * np.abs(ph - 0.5)
    return np.round(tri * 7.5) / 7.5


_rng = np.random.default_rng(8)


def noise(n, rate=8000.0, short=False):
    """LFSR-style noise held at [rate] Hz (low = rumble, high = hiss); short = metallic loop."""
    hold = max(1, int(RATE / rate))
    count = n // hold + 2
    if short:
        pattern = _rng.choice([-1.0, 1.0], 93)
        vals = np.resize(pattern, count)
    else:
        vals = _rng.choice([-1.0, 1.0], count)
    return np.repeat(vals, hold)[:n]


def soften(x, amount=0.45):
    """One-pole low-pass: takes the edge off aliasing without losing the 8-bit buzz."""
    out = np.empty_like(x)
    acc = 0.0
    a = amount
    for i, v in enumerate(x):  # small buffers only (or use soften_fast)
        acc += a * (v - acc)
        out[i] = acc
    return out


def soften_fast(x, amount=0.45):
    """The same filter for long buffers (scipy-free: done in blocks with numpy)."""
    try:
        from scipy.signal import lfilter  # type: ignore
        return lfilter([amount], [1, -(1 - amount)], x)
    except Exception:
        return soften(x, amount)


def mix_at(buf, start, sig):
    end = min(len(buf), start + len(sig))
    if end > start:
        buf[start:end] += sig[: end - start]


def write_ogg(path, signal, quality="3", normalise=0.85, fade_ms=8, loop=False):
    """Writes [signal] as mono Ogg Vorbis at [RATE]. Loops get no fade at the end."""
    peak = np.max(np.abs(signal)) or 1.0
    pcm = signal / peak * normalise
    if not loop and fade_ms:
        f = min(len(pcm), int(RATE * fade_ms / 1000))
        pcm[-f:] *= np.linspace(1, 0, f)
    pcm = (pcm * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        tmp = f.name
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(pcm.tobytes())
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", quality,
         "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", path],
        check=True,
    )
    os.remove(tmp)
    return path
