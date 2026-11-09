"""Synthesise Aether's sound effects (soft bells) and write them to app/src/main/res/raw/.

Original, deterministic, no samples: additive inharmonic handbell partials with a soft attack,
exponential decay and a gentle low-pass. 16-bit PCM mono 44.1 kHz WAV, peak ~ -6 dBFS.
Usage: python tools/make_sounds.py   (needs numpy)
"""
import wave
from pathlib import Path
import numpy as np

SR = 44100
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
# (frequency ratio, amplitude, decay-rate multiplier): hum, prime, tierce, quint, nominal, ...
PARTIALS = [(0.5, .5, .6), (1.0, 1.0, 1.0), (1.19, .6, 1.3), (1.5, .35, 1.7),
            (2.0, .4, 2.0), (2.5, .15, 2.6), (2.98, .12, 3.2)]


def bell(f0, dur, decay=3.0, amp=1.0, attack=0.008):
    t = np.arange(int(SR * dur)) / SR
    y = np.zeros_like(t)
    for i, (r, a, d) in enumerate(PARTIALS):
        f = f0 * r
        if f < SR / 2.2:
            y += a * np.sin(2 * np.pi * f * t + i) * np.exp(-decay * d * t)
    return amp * y * np.minimum(1, t / attack) ** 2


def place(total, *notes):  # notes: (start_seconds, signal)
    y = np.zeros(int(SR * total))
    for s, n in notes:
        i = int(SR * s)
        y[i:i + len(n)] += n[:len(y) - i]
    return y


def finish(y, cutoff=5000):
    spec = np.fft.rfft(y)
    f = np.fft.rfftfreq(len(y), 1 / SR)
    y = np.fft.irfft(spec / np.sqrt(1 + (f / cutoff) ** 4), len(y))  # soft 2nd-order roll-off
    n = int(.01 * SR)
    y[-n:] *= np.linspace(1, 0, n)
    y *= 10 ** (-6 / 20) / np.abs(y).max()
    return y


def write(name, y):
    pcm = (np.clip(y, -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / name), "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())


E5, A5, B5 = 659.26, 880.0, 987.77
SOUNDS = {
    "sfx_done.wav": place(1.2, (0, bell(E5, 1.2, decay=3.2))),
    "sfx_rest_end.wav": place(1.8, (0, bell(E5, 1.8, decay=2.6, amp=.8)),
                              (.35, bell(A5, 1.45, decay=2.6))),  # perfect fourth up
    "sfx_clear.wav": place(3.8, (0, bell(196.0, 3.8, decay=1.2)),
                           (.30, bell(392.0, 3.5, decay=1.3, amp=.5)),   # G major triad shimmer
                           (.55, bell(493.88, 3.25, decay=1.4, amp=.4)),
                           (.80, bell(587.33, 3.0, decay=1.5, amp=.35))),
    "sfx_skip.wav": place(.5, (0, bell(220.0, .5, decay=7.0, amp=.6, attack=.01))),
}

if __name__ == "__main__":
    for name, y in SOUNDS.items():
        y = finish(y, cutoff=2500 if name == "sfx_skip.wav" else 5000)
        write(name, y)
        with wave.open(str(OUT / name)) as w:
            d = np.frombuffer(w.readframes(w.getnframes()), "<i2")
            print(f"{name}: {w.getframerate()} Hz, {w.getnchannels()}ch, {len(d)/SR:.2f}s, "
                  f"peak {20*np.log10(np.abs(d).max()/32768):.1f} dBFS, {(OUT/name).stat().st_size} B")
