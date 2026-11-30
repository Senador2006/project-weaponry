"""
Imports the recorded sound effects (the ones not synthesized by synth.py).

Each source is decoded with ffmpeg, mixed to mono (so Minecraft plays it positionally),
resampled to 44.1 kHz, trimmed (leading silence, or a fixed segment), peak-normalized, given
short fades and encoded to Ogg Vorbis in src/main/resources/assets/betterpvp/sounds/.

Run from the project root:
  python tools/sounds/import_sounds.py <ffmpeg> <sword-slash.mp3> <chains.mp3> <parry.mp3>

Sources (see tools/sounds/SOURCES.md):
  weapon/stab        sword-slash-01 (Pixabay)
  weapon/mace_throw  chains, segment 5.05-6.30 s (Pixabay / freesound community)
  parry/success      "Parry" (ULTRAKILL) via myinstants.com
"""
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 44100
OUT = os.path.join("src", "main", "resources", "assets", "betterpvp", "sounds")


def decode(ffmpeg, path):
    raw = subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-i", path,
                          "-ac", "1", "-ar", str(SR), "-f", "s16le", "-"], check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype="<i2").astype(float) / 32768.0


def trim_silence(x, threshold_db=-45.0, pre=0.005):
    level = 10 ** (threshold_db / 20)
    loud = np.nonzero(np.abs(x) > level)[0]
    if len(loud) == 0:
        return x
    start = max(0, loud[0] - int(pre * SR))
    end = min(len(x), loud[-1] + int(0.02 * SR))
    return x[start:end]


def segment(x, start, end):
    return x[int(start * SR):int(end * SR)]


def shape(x, peak_db, fade_in=0.004, fade_out=0.05):
    x = x - np.mean(x)
    a, b = int(fade_in * SR), int(fade_out * SR)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x / (np.max(np.abs(x)) + 1e-9) * 10 ** (peak_db / 20)


def write(ffmpeg, name, x):
    path = os.path.join(OUT, name + ".ogg")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "x.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", wav,
                        "-c:a", "libvorbis", "-q:a", "6", "-ac", "1", path], check=True)
    print(f"{name:20s} {len(x) / SR:5.2f} s  {os.path.getsize(path):6d} bytes")


if __name__ == "__main__":
    ffmpeg, slash, chains, parry = sys.argv[1:5]
    write(ffmpeg, "weapon/stab", shape(trim_silence(decode(ffmpeg, slash)), -2.0, fade_out=0.06))
    write(ffmpeg, "weapon/mace_throw", shape(segment(decode(ffmpeg, chains), 5.05, 6.30), -2.0, fade_in=0.02, fade_out=0.15))
    write(ffmpeg, "parry/success", shape(trim_silence(decode(ffmpeg, parry)), -1.0, fade_out=0.08))
