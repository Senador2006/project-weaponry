"""
Procedural sound effects for Project Weaponry.

Every sound is synthesized from scratch (sines, filtered noise, inharmonic metal partials and a
simple reverb), written as 16-bit mono WAV and encoded to Ogg Vorbis with ffmpeg into
src/main/resources/assets/betterpvp/sounds/. Mono so Minecraft plays them positionally.

Run from the project root:  python tools/sounds/synth.py <path to ffmpeg>
Re-running regenerates every file (the random seed is fixed, so the output is the same).

Not generated here (recorded sounds, imported by import_sounds.py): parry/success, weapon/stab,
weapon/mace_throw. Their synth recipes below are kept but unused.
"""
import math
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 44100
OUT = os.path.join("src", "main", "resources", "assets", "betterpvp", "sounds")
RNG = np.random.default_rng(1337)


# ---------------------------------------------------------------- building blocks

def n(dur):
    return int(SR * dur)


def time(dur):
    return np.arange(n(dur)) / SR


def noise(dur):
    return RNG.uniform(-1.0, 1.0, n(dur))


def pad(x, dur):
    out = np.zeros(n(dur))
    out[:min(len(x), len(out))] = x[:len(out)]
    return out


def at(x, start, dur):
    """x placed at `start` seconds inside a buffer of `dur` seconds."""
    out = np.zeros(n(dur))
    i = n(start)
    j = min(len(out), i + len(x))
    out[i:j] = x[:j - i]
    return out


def env(dur, attack, decay, hold=0.0):
    """Linear attack, optional hold, exponential decay (decay = time to ~-60 dB)."""
    t = time(dur)
    e = np.where(t < attack, t / max(attack, 1e-6), 1.0)
    after = np.clip(t - attack - hold, 0.0, None)
    return e * np.exp(-6.9 * after / max(decay, 1e-6))


def bell(dur, peak):
    """A smooth swell up to `peak` (0..1 of dur) and back down."""
    t = time(dur) / dur
    up = np.clip(t / peak, 0, 1)
    down = np.clip((1 - t) / (1 - peak), 0, 1)
    return np.sin(np.minimum(up, down) * math.pi / 2) ** 2


def glide(f0, f1, dur, curve="exp"):
    t = time(dur) / dur
    if curve == "exp":
        f = f0 * (f1 / f0) ** t
    else:
        f = f0 + (f1 - f0) * t
    return np.sin(2 * math.pi * np.cumsum(f) / SR)


def saw(f, dur, detune=0.0):
    t = time(dur)
    ph = (f + detune) * t
    return 2.0 * (ph - np.floor(ph + 0.5))


def svf(x, cutoff, q=0.7, mode="lp"):
    """Chamberlin state-variable filter; cutoff may be a number or a per-sample array."""
    cut = np.broadcast_to(np.asarray(cutoff, dtype=float), x.shape)
    f = 2.0 * np.sin(np.pi * np.minimum(cut, SR / 6.0) / SR)
    damp = 1.0 / max(q, 0.05)
    low = band = 0.0
    out = np.empty_like(x)
    for i in range(len(x)):
        low += f[i] * band
        high = x[i] - low - damp * band
        band += f[i] * high
        out[i] = low if mode == "lp" else band if mode == "bp" else high
    return out


def sweep(f0, f1, dur, curve="exp"):
    t = time(dur) / dur
    return f0 * (f1 / f0) ** t if curve == "exp" else f0 + (f1 - f0) * t


def metal(f0, dur, ratios, amps, decays, beat=2.5):
    """Inharmonic struck-metal partials, each a slightly detuned pair (beating shimmer)."""
    t = time(dur)
    out = np.zeros_like(t)
    for r, a, d in zip(ratios, amps, decays):
        f = f0 * r
        out += a * np.exp(-6.9 * t / d) * (np.sin(2 * math.pi * f * t) + 0.6 * np.sin(2 * math.pi * (f + beat) * t))
    return out


def reverb(x, mix, seconds=1.2, brightness=3000.0):
    """Convolution with exponentially decaying filtered noise (a cheap hall)."""
    ir = noise(seconds) * np.exp(-6.9 * time(seconds) / seconds)
    ir = svf(ir, brightness, 0.7, "lp")
    ir /= np.sqrt(np.sum(ir ** 2)) + 1e-9
    size = len(x) + len(ir)
    wet = np.fft.irfft(np.fft.rfft(x, size) * np.fft.rfft(ir, size), size)[:len(x)]
    wet *= np.max(np.abs(x)) / (np.max(np.abs(wet)) + 1e-9)
    return (1 - mix) * x + mix * wet


def finish(x, peak_db=-1.0, fade=0.03):
    x = x - np.mean(x)
    k = n(fade)
    if k > 0:
        x[-k:] *= np.linspace(1, 0, k)
    peak = np.max(np.abs(x)) + 1e-9
    return x / peak * 10 ** (peak_db / 20)


# ---------------------------------------------------------------- the sounds

def parry_success():
    d = 1.8
    click = at(svf(noise(0.006), 4000, 0.7, "hp") * env(0.006, 0.0005, 0.006), 0, d)
    ring = metal(1320, d, [1, 2.76, 5.40, 8.93, 13.34], [1, .6, .35, .2, .1], [1.5, 1.0, .55, .35, .22]) * env(d, 0.002, 2.5)
    shing = pad(svf(noise(0.16), sweep(3000, 9000, 0.16), 4.0, "bp") * env(0.16, 0.003, 0.15), d)
    thump = pad(glide(120, 70, 0.14) * env(0.14, 0.002, 0.13), d)
    sparkle = at(glide(2600, 5200, 0.25) * env(0.25, 0.01, 0.25) * 0.15, 0.04, d)
    return finish(reverb(click * 0.8 + ring * 0.55 + shing * 0.5 + thump * 0.6 + sparkle, 0.25, 1.4, 6000))


def parry_fail():
    d = 0.5
    whiff = svf(noise(d), sweep(900, 260, d), 2.5, "bp") * env(d, 0.02, 0.32)
    thud = pad(np.sin(2 * math.pi * 140 * time(0.07)) * env(0.07, 0.002, 0.07), d)
    return finish(whiff + thud * 0.4, -6.0)


def finisher_start():
    d = 2.4
    braam = sum(svf(saw(f, d, det), 650, 0.9, "lp") for f, det in ((55, 0), (55, 0.4), (82.5, -0.3))) / 3
    braam *= env(d, 0.03, 1.9)
    sub = glide(55, 28, d) * env(d, 0.005, 1.8)
    crack = pad(svf(noise(0.015), 3000, 0.7, "hp") * env(0.015, 0.0005, 0.015), d)
    body = pad(svf(noise(0.35), 400, 0.8, "lp") * env(0.35, 0.002, 0.3), d)
    return finish(reverb(braam * 0.7 + sub * 0.8 + crack * 0.5 + body * 0.6, 0.35, 1.8, 2500))


def finisher_impact():
    d = 1.5
    crack = pad(svf(noise(0.012), 3500, 0.7, "hp") * env(0.012, 0.0003, 0.012), d)
    body = pad(svf(noise(0.3), sweep(1400, 180, 0.3), 0.8, "lp") * env(0.3, 0.001, 0.25), d)
    sub = glide(72, 34, d) * env(d, 0.002, 1.0)
    return finish(reverb(crack * 0.7 + body * 0.9 + sub, 0.3, 1.4, 3000))


def finisher_slash():
    d = 0.4
    swish = svf(noise(d), sweep(6500, 1400, d), 3.0, "bp") * env(d, 0.004, 0.2)
    ting = metal(3200, d, [1, 2.3], [1, .4], [.15, .08]) * env(d, 0.001, 0.2)
    return finish(reverb(swish + ting * 0.25, 0.12, 0.6, 7000))


def finisher_whoosh():
    d = 0.75
    t = time(d) / d
    f = 400 + 1800 * np.sin(np.pi * t) ** 2
    w = svf(noise(d), f, 2.0, "bp") * bell(d, 0.55)
    return finish(w, -2.0)


def finisher_slowmo():
    d = 1.4
    tone = glide(420, 55, d) * env(d, 0.25, 1.4)
    air = svf(noise(d), sweep(2500, 200, d), 1.2, "lp") * bell(d, 0.3)
    return finish(reverb(tone * 0.8 + air * 0.6, 0.4, 1.6, 2000))


def finisher_heartbeat():
    d = 0.9

    def beat(f, length):
        t = time(length)
        b = np.sin(2 * math.pi * f * t) + 0.4 * np.sin(2 * math.pi * 2 * f * t)
        return svf(b * env(length, 0.008, length), 300, 0.7, "lp")

    x = at(beat(58, 0.12), 0.0, d) + at(beat(68, 0.09) * 0.75, 0.28, d)
    return finish(reverb(x, 0.15, 0.6, 1200), -1.5)


def finisher_kill():
    d = 2.4
    hit = pad(finisher_impact(), d) * 0.8
    dong = metal(220, d, [1, 2.4, 3.9, 6.1], [1, .5, .3, .15], [2.2, 1.3, .8, .5], beat=1.2) * env(d, 0.004, 2.6)
    return finish(reverb(hit + dong * 0.5, 0.3, 2.0, 2500))


def weapon_stab():
    d = 0.3
    swish = svf(noise(0.12), sweep(2500, 5200, 0.12), 3.0, "bp") * env(0.12, 0.003, 0.1)
    ting = metal(4200, 0.12, [1, 2.1], [1, .3], [.08, .04])
    return finish(pad(swish, d) + at(ting * 0.35, 0.05, d), -2.0)


def weapon_heavy_charge():
    d = 1.0
    t = time(d) / d
    grow = t ** 1.6
    tone = svf(saw(1, d) * 0 + np.sign(np.sin(2 * math.pi * np.cumsum(sweep(90, 260, d)) / SR)) * 0.5, sweep(300, 1600, d), 0.9, "lp")
    air = svf(noise(d), sweep(500, 3000, d), 1.5, "bp")
    return finish((tone * 0.7 + air * 0.4) * grow, -3.0, 0.08)


def weapon_heavy_swing():
    d = 0.55
    t = time(d) / d
    f = 280 + 650 * np.sin(np.pi * t) ** 2
    w = svf(noise(d), f, 1.6, "bp") * bell(d, 0.4)
    return finish(w + pad(glide(160, 90, 0.3) * env(0.3, 0.05, 0.3) * 0.3, d), -1.5)


def weapon_heavy_hit():
    d = 0.9
    sub = glide(85, 40, d) * env(d, 0.002, 0.6)
    crunch = pad(svf(noise(0.07), 2200, 0.8, "lp") * env(0.07, 0.001, 0.07), d)
    return finish(reverb(sub + crunch * 0.9, 0.18, 0.7, 2000))


def weapon_grapple_fire():
    d = 0.35
    chirp = pad(glide(600, 2400, 0.08) * env(0.08, 0.002, 0.08), d)
    zip_ = svf(noise(d), sweep(1500, 6000, d), 3.0, "bp") * env(d, 0.003, 0.25)
    return finish(chirp * 0.5 + zip_, -2.0)


def weapon_grapple_reel():
    d = 0.7
    x = np.zeros(n(d))
    click = svf(noise(0.003), 3000, 0.7, "hp")
    pos = 0.0
    gap = 0.045
    while pos < d - 0.01:
        x += at(click * (0.6 + 0.4 * pos / d), pos, d)
        pos += gap
        gap = max(0.018, gap * 0.9)
    whir = glide(300, 520, d) * bell(d, 0.6) * 0.15
    return finish(x + whir, -3.0)


def weapon_mace_throw():
    d = 0.65
    x = np.zeros(n(d))
    for _ in range(18):
        start = RNG.uniform(0.0, 0.5)
        f0 = RNG.uniform(2000, 5000)
        link = metal(f0, 0.06, [1, 1.7], [1, .5], [.05, .03])
        x += at(link * RNG.uniform(0.3, 1.0), start, d)
    whoosh = svf(noise(d), sweep(500, 1600, d), 1.5, "bp") * bell(d, 0.4) * 0.6
    return finish(x * 0.5 + whoosh, -2.0)


def dual_dash():
    d = 0.8
    thump = pad(glide(110, 42, 0.28) * env(0.28, 0.002, 0.25), d)
    crack = pad(svf(noise(0.012), 3500, 0.7, "hp") * env(0.012, 0.0003, 0.012), d)
    rise = svf(noise(0.12), sweep(300, 5200, 0.12), 2.2, "bp") * np.linspace(0.3, 1.0, n(0.12))
    fall = svf(noise(0.6), sweep(5200, 700, 0.6), 1.8, "bp") * env(0.6, 0.002, 0.5)
    air = at(rise, 0.0, d) + at(fall, 0.12, d)
    return finish(reverb(thump * 0.9 + crack * 0.4 + air * 0.8, 0.2, 0.9, 4000))


def dual_spin():
    d = 0.6
    t = time(d)
    f = (700 + 1700 * np.abs(np.sin(2 * math.pi * 3.2 * t))) * (1 + 0.6 * t / d)
    whirl = svf(noise(d), f, 2.4, "bp") * (0.35 + 0.65 * np.abs(np.sin(2 * math.pi * 3.2 * t))) * bell(d, 0.35)
    shimmer = metal(2700, d, [1, 2.2, 3.4], [1, .5, .3], [.3, .2, .12]) * env(d, 0.01, 0.4) * 0.15
    return finish(reverb(whirl + shimmer, 0.15, 0.7, 6000), -2.0)


def _dual_slash(hi, lo, ring, z0, z1):
    d = 0.45
    swish = pad(svf(noise(0.09), sweep(hi, lo, 0.09), 3.0, "bp") * env(0.09, 0.002, 0.08), d)
    shing = at(metal(ring, 0.4, [1, 2.31, 3.76, 5.1], [1, .6, .35, .2], [.35, .22, .14, .08]), 0.012, d)
    zing = (glide(z0, z1, 0.25) + 0.7 * glide(z0 * 1.007, z1 * 1.007, 0.25)) * env(0.25, 0.004, 0.22)
    zing = pad(svf(zing, 5000, 0.7, "lp"), d)
    thud = pad(glide(150, 70, 0.08) * env(0.08, 0.001, 0.08), d)
    return finish(reverb(swish + shing * 0.35 + zing * 0.18 + thud * 0.45, 0.14, 0.5, 7000))


def dual_slash1():
    return _dual_slash(6800, 1500, 3300, 1800, 2600)


def dual_slash2():
    return _dual_slash(7500, 1800, 3700, 2000, 3100)


def dual_slash3():
    return _dual_slash(6000, 1300, 2900, 1600, 2300)


def dual_slash4():
    return _dual_slash(8000, 2000, 4100, 2300, 3500)


def dual_cross():
    d = 2.4
    hit = 0.2
    # charge: a shimmering riser that snaps off right before the cut
    c = hit
    t = time(c) / c
    charge = sum(glide(f, f * 4, c) for f in (600, 905, 1210)) / 3 * t ** 2
    charge += svf(noise(c), sweep(500, 6500, c), 2.0, "bp") * t ** 2 * 0.8
    charge = pad(charge, d)
    # two huge cuts 45 ms apart
    cuts = np.zeros(n(d))
    for offset, ring in ((0.0, 2600), (0.045, 2950)):
        swish = svf(noise(0.14), sweep(9000, 1200, 0.14), 2.5, "bp") * env(0.14, 0.002, 0.13)
        shing = metal(ring, 1.6, [1, 2.31, 3.76, 5.1, 7.2], [1, .6, .4, .25, .12], [1.4, .9, .55, .35, .2])
        cuts += at(pad(swish, 1.6) + shing * 0.45, hit + offset, d)
    boom = at(glide(72, 28, 1.4) * env(1.4, 0.002, 1.2), hit, d)
    crack = at(svf(noise(0.015), 3000, 0.7, "hp") * env(0.015, 0.0005, 0.015), hit, d)
    return finish(reverb(charge * 0.45 + cuts * 0.8 + boom * 0.9 + crack * 0.6, 0.32, 1.8, 4000))


def finisher_iai():
    d = 1.0
    cut = pad(svf(noise(0.06), sweep(10000, 2500, 0.06), 3.5, "bp") * env(0.06, 0.001, 0.055), d)
    ring = metal(5200, d, [1, 2.7, 4.1], [1, .45, .2], [.8, .4, .2]) * env(d, 0.002, 1.0)
    whomp = pad(glide(90, 50, 0.15) * env(0.15, 0.003, 0.14), d)
    return finish(reverb(cut + ring * 0.22 + whomp * 0.3, 0.3, 1.2, 8000))


def finisher_sheathe():
    d = 0.7
    slide_d = 0.36
    t = time(slide_d) / slide_d
    slide = svf(noise(slide_d), sweep(1800, 4200, slide_d), 4.0, "bp") * (0.2 + 0.8 * t) * 0.6
    slide += metal(2400, slide_d, [1, 1.9], [1, .5], [.3, .2]) * 0.05
    click = svf(noise(0.006), 5000, 0.7, "hp") * env(0.006, 0.0003, 0.006)
    click = pad(click, 0.2) + metal(3100, 0.2, [1, 2.3], [1, .4], [.06, .03]) * 0.6 + pad(glide(220, 140, 0.04) * env(0.04, 0.001, 0.04), 0.2) * 0.5
    return finish(reverb(at(slide, 0.0, d) + at(click, 0.37, d), 0.12, 0.5, 6000), -2.0)


def finisher_pierce():
    d = 0.9
    whoosh = pad(svf(noise(0.1), sweep(5000, 1200, 0.1), 2.5, "bp") * env(0.1, 0.003, 0.09), d)
    t = time(0.22)
    squelch = svf(noise(0.22), 900, 1.2, "lp") * env(0.22, 0.004, 0.2) * (0.6 + 0.4 * np.sin(2 * math.pi * 31 * t))
    thump = glide(120, 55, 0.22) * env(0.22, 0.002, 0.2)
    scrape = svf(noise(0.28), sweep(3000, 1500, 0.28), 5.0, "bp") * env(0.28, 0.01, 0.26) * 0.35
    body = at(squelch * 0.9 + thump, 0.05, d) + at(scrape, 0.05, d)
    return finish(reverb(whoosh * 0.5 + body, 0.16, 0.7, 2500))


def finisher_ground_slam():
    d = 2.2
    crack = pad(svf(noise(0.015), 3200, 0.7, "hp") * env(0.015, 0.0003, 0.015), d)
    crunch = pad(svf(noise(0.14), 2500, 0.8, "lp") * env(0.14, 0.001, 0.13), d)
    boom = glide(65, 26, d) * env(d, 0.002, 1.5)
    debris = np.zeros(n(d))
    for i in range(46):
        start = 0.08 + RNG.exponential(0.22)
        if start > d - 0.05:
            continue
        g = svf(noise(0.012), float(RNG.uniform(1500, 5000)), 3.0, "bp") * env(0.012, 0.0005, 0.012)
        debris += at(g * float(RNG.uniform(0.2, 1.0)) * math.exp(-start * 2.5), start, d)
    return finish(reverb(crack * 0.6 + crunch * 0.9 + boom * 1.0 + debris * 0.55, 0.28, 1.6, 2500))


def finisher_dive():
    d = 1.6
    t = time(d) / d
    rise = t ** 1.5
    wind = svf(noise(d), sweep(300, 2400, d), 2.2, "bp") * rise
    whistle = glide(700, 1600, d) * rise * 0.12
    return finish(wind + whistle, -1.5, 0.02)


def finisher_bow_release():
    d = 0.8
    t = time(d)
    f = 110 * (1 + 0.08 * np.exp(-t * 30))
    phase = 2 * math.pi * np.cumsum(f) / SR
    string = sum(np.sin(k * phase) / k for k in (1, 2, 3, 5)) * np.exp(-t * 7)
    snap = pad(svf(noise(0.008), 3500, 0.7, "hp") * env(0.008, 0.0003, 0.008), d)
    air = at(svf(noise(0.3), sweep(4000, 900, 0.3), 2.5, "bp") * env(0.3, 0.004, 0.28), 0.01, d)
    return finish(reverb(string * 0.7 + snap * 0.5 + air * 0.6, 0.14, 0.6, 5000))


def finisher_arrow_impact():
    d = 0.9
    thunk = pad(svf(noise(0.05), 1200, 0.8, "lp") * env(0.05, 0.001, 0.05), d)
    knock = pad(glide(180, 90, 0.12) * env(0.12, 0.001, 0.12), d)
    t = time(0.35)
    flutter = pad(np.sin(2 * math.pi * 330 * t) * (0.5 + 0.5 * np.sin(2 * math.pi * 25 * t)) * env(0.35, 0.002, 0.33), d)
    crack = pad(svf(noise(0.01), 3000, 0.7, "hp") * env(0.01, 0.0003, 0.01), d)
    return finish(reverb(thunk + knock * 0.8 + flutter * 0.25 + crack * 0.5, 0.18, 0.8, 3000))


def swap_rupture():
    """Quick Swap "Ruptura" (sword -> mace): a quick upward whoosh into a cracking metal clank."""
    d = 0.9
    whoosh = pad(svf(noise(0.12), sweep(700, 4200, 0.12), 2.5, "bp") * env(0.12, 0.01, 0.1), d)
    clank = at(metal(520, 0.8, [1, 2.4, 3.9, 6.1], [1, .55, .35, .2], [.5, .35, .22, .15]) * env(0.8, 0.001, 0.7), 0.1, d)
    crack = at(svf(noise(0.02), 3800, 0.7, "hp") * env(0.02, 0.0003, 0.02), 0.1, d)
    thump = at(glide(110, 45, 0.3) * env(0.3, 0.002, 0.28), 0.1, d)
    return finish(reverb(whoosh * 0.5 + clank * 0.5 + crack * 0.6 + thump * 0.8, 0.2, 0.9, 3500))


def swap_guard_break():
    """Quick Swap "Quebra-Guarda" (axe -> mace): a wooden crack and a heavy dull slam."""
    d = 1.0
    crack = pad(svf(noise(0.05), 1800, 1.2, "bp") * env(0.05, 0.0005, 0.05), d)
    splinter = at(svf(noise(0.12), sweep(2500, 800, 0.12), 2.0, "bp") * env(0.12, 0.002, 0.1), 0.01, d)
    slam = at(glide(95, 38, 0.45) * env(0.45, 0.002, 0.4), 0.06, d)
    thud = at(svf(noise(0.2), 500, 0.8, "lp") * env(0.2, 0.001, 0.18), 0.06, d)
    return finish(reverb(crack * 0.7 + splinter * 0.5 + slam + thud * 0.7, 0.2, 0.9, 2500))


def swap_meteor():
    """Quick Swap "Meteoro" (spear -> mace): a falling whistle into a deep boom."""
    d = 1.4
    whistle = pad(glide(2200, 600, 0.35) * env(0.35, 0.02, 0.3) * 0.25, d)
    air = pad(svf(noise(0.35), sweep(3000, 700, 0.35), 2.0, "bp") * env(0.35, 0.05, 0.3), d)
    boom = at(glide(70, 30, 0.9) * env(0.9, 0.002, 0.8), 0.33, d)
    rumble = at(svf(noise(0.7), 300, 0.7, "lp") * env(0.7, 0.003, 0.6), 0.33, d)
    return finish(reverb(whistle + air * 0.5 + boom + rumble * 0.8, 0.3, 1.4, 2000))


def swap_reach():
    """Quick Swap "Alcance" (spear -> sword): a long thin steel zing."""
    d = 0.7
    zing = svf(noise(d), sweep(2500, 9000, d), 6.0, "bp") * env(d, 0.003, 0.35)
    ring = metal(1900, d, [1, 2.7, 5.2], [1, .4, .2], [.4, .25, .15]) * env(d, 0.002, 0.5) * 0.35
    return finish(reverb(zing * 0.7 + ring, 0.2, 0.8, 6000))


def swap_harpoon():
    """Gladiador "Arpão" (sword hit on the pulled target): a wet reel-in into a sharp slash."""
    d = 0.9
    reel = pad(svf(noise(0.3), sweep(500, 1800, 0.3), 3.0, "bp") * env(0.3, 0.02, 0.25), d)
    slash = at(svf(noise(0.12), sweep(6000, 2500, 0.12), 2.5, "bp") * env(0.12, 0.002, 0.1), 0.25, d)
    ring = at(metal(1500, 0.6, [1, 2.6, 4.9], [1, .5, .25], [.35, .25, .15]) * env(0.6, 0.002, 0.45), 0.26, d)
    return finish(reverb(reel * 0.5 + slash * 0.8 + ring * 0.4, 0.22, 1.0, 5000))


def swap_boarding():
    """Quick Swap "Abordagem" (crossbow -> axe): a rope snap into a big chop."""
    d = 1.0
    snap = pad(svf(noise(0.03), 3000, 1.0, "hp") * env(0.03, 0.0005, 0.03), d)
    swish = at(svf(noise(0.15), sweep(800, 3000, 0.15), 2.0, "bp") * env(0.15, 0.01, 0.12), 0.08, d)
    chop = at(glide(130, 55, 0.35) * env(0.35, 0.002, 0.3), 0.22, d)
    wood = at(svf(noise(0.08), 1500, 1.5, "bp") * env(0.08, 0.0005, 0.07), 0.22, d)
    return finish(reverb(snap * 0.6 + swish * 0.5 + chop + wood * 0.8, 0.2, 0.9, 3000))


def guardian_counter():
    """Dupla "Guardiao" counter-attack: a shield knock into a bright riposte ring."""
    d = 1.0
    knock = pad(svf(noise(0.06), 900, 1.0, "bp") * env(0.06, 0.0008, 0.06), d)
    wood = pad(glide(220, 140, 0.12) * env(0.12, 0.001, 0.1), d)
    ring = at(metal(1700, 0.85, [1, 2.76, 5.4, 8.9], [1, .5, .3, .15], [.7, .45, .25, .15]) * env(0.85, 0.001, 0.8), 0.05, d)
    swish = at(svf(noise(0.1), sweep(2500, 7000, 0.1), 3.0, "bp") * env(0.1, 0.002, 0.08), 0.04, d)
    return finish(reverb(knock * 0.8 + wood * 0.5 + ring * 0.5 + swish * 0.6, 0.25, 1.1, 5000))


def bulwark_charge():
    """Dupla "Muralha" shield charge: running steps of rumble into a heavy shield bash."""
    d = 1.1
    rush = svf(noise(0.5), sweep(300, 1400, 0.5), 1.5, "bp") * bell(0.5, 0.8)
    rush = pad(rush, d)
    bash = at(glide(110, 45, 0.5) * env(0.5, 0.002, 0.45), 0.42, d)
    clang = at(metal(420, 0.6, [1, 2.2, 3.6], [1, .5, .3], [.4, .3, .2]) * env(0.6, 0.001, 0.5), 0.42, d)
    crunch = at(svf(noise(0.08), 1800, 0.8, "lp") * env(0.08, 0.001, 0.07), 0.42, d)
    return finish(reverb(rush * 0.6 + bash + clang * 0.45 + crunch * 0.7, 0.22, 1.0, 2500))


def parry_riposte():
    """Riposte: a quick double steel flick into a bright crit ring."""
    d = 0.9
    flick1 = pad(svf(noise(0.05), sweep(3000, 8000, 0.05), 4.0, "bp") * env(0.05, 0.001, 0.045), d)
    flick2 = at(svf(noise(0.07), sweep(4000, 9500, 0.07), 4.0, "bp") * env(0.07, 0.001, 0.06), 0.06, d)
    ring = at(metal(2100, 0.8, [1, 2.76, 5.4], [1, .45, .2], [.55, .35, .2]) * env(0.8, 0.001, 0.7), 0.07, d)
    thump = at(glide(140, 70, 0.15) * env(0.15, 0.002, 0.13), 0.07, d)
    return finish(reverb(flick1 * 0.6 + flick2 * 0.7 + ring * 0.45 + thump * 0.6, 0.22, 1.0, 6000))


def dagger_stealth_in():
    """Adaga, Furtividade: fading into the shadows - a soft falling breath over a low swell."""
    d = 1.1
    breath = svf(noise(d), sweep(2600, 260, d), 1.6, "bp") * bell(d, 0.25)
    drone = sum(np.sin(2 * math.pi * f * time(d)) for f in (73.4, 110.0)) / 2 * bell(d, 0.45)
    shimmer = svf(noise(d), 5200, 3.0, "bp") * bell(d, 0.15) * 0.25
    return finish(reverb(breath * 0.8 + drone * 0.5 + shimmer, 0.35, 1.4, 2500), -4.0)


def dagger_stealth_out():
    """Adaga, Furtividade: stepping out of the shadows - a quick rising rush and a small steel glint."""
    d = 0.7
    rush = svf(noise(0.35), sweep(400, 3600, 0.35), 1.8, "bp") * bell(0.35, 0.8)
    rush = pad(rush, d)
    glint = at(metal(2600, 0.4, [1, 2.76, 5.4], [1, .4, .2], [.3, .2, .12]) * env(0.4, 0.001, 0.35), 0.3, d)
    return finish(reverb(rush * 0.8 + glint * 0.35, 0.25, 1.0, 5000), -3.0)


def dagger_backstab():
    """Adaga, Golpe Mortal: a quick steel slip into a deep, dull thrust with a dark low ring."""
    d = 1.0
    slip = pad(svf(noise(0.06), sweep(5000, 9000, 0.06), 4.0, "bp") * env(0.06, 0.001, 0.05), d)
    thrust = at(svf(noise(0.18), sweep(1400, 300, 0.18), 1.2, "bp") * env(0.18, 0.002, 0.16), 0.04, d)
    thud = at(glide(120, 45, 0.35) * env(0.35, 0.002, 0.32), 0.05, d)
    ring = at(metal(330, 0.8, [1, 2.1, 3.3], [1, .5, .25], [.6, .4, .25]) * env(0.8, 0.002, 0.75), 0.05, d)
    return finish(reverb(slip * 0.6 + thrust * 0.8 + thud + ring * 0.35, 0.3, 1.3, 2200))


def scythe_uppercut():
    """Foice, Uppercut: a low rising whoosh into a hooked steel ring and a body thump."""
    d = 0.9
    rise = svf(noise(0.3), sweep(300, 4200, 0.3), 1.6, "bp") * bell(0.3, 0.75)
    rise = pad(rise, d)
    ring = at(metal(1250, 0.6, [1, 2.4, 4.1], [1, .5, .25], [.45, .3, .2]) * env(0.6, 0.001, 0.55), 0.24, d)
    thump = at(glide(150, 70, 0.2) * env(0.2, 0.002, 0.18), 0.25, d)
    return finish(reverb(rise * 0.8 + ring * 0.4 + thump * 0.8, 0.22, 1.0, 4000))


def bleeding_tick():
    """Sangramento: a short, wet, low drip with a faint pulse under it."""
    d = 0.35
    drip = svf(noise(0.08), sweep(900, 350, 0.08), 3.0, "bp") * env(0.08, 0.002, 0.07)
    drip = pad(drip, d)
    blip = at(glide(520, 260, 0.06) * env(0.06, 0.001, 0.05), 0.01, d)
    pulse = at(glide(70, 50, 0.2) * env(0.2, 0.01, 0.18), 0.0, d)
    return finish(reverb(drip * 0.8 + blip * 0.35 + pulse * 0.6, 0.15, 0.6, 2000), -6.0)


def swap_reap():
    """Quick Swap "Ceifa" (scythe -> dagger): a rising scythe hiss cut by a quick, sharp dagger flick."""
    d = 0.8
    hiss = svf(noise(0.3), sweep(600, 5000, 0.3), 2.2, "bp") * bell(0.3, 0.7)
    hiss = pad(hiss, d)
    flick = at(svf(noise(0.06), sweep(4000, 9500, 0.06), 4.0, "bp") * env(0.06, 0.001, 0.05), 0.3, d)
    ring = at(metal(2400, 0.45, [1, 2.76, 5.4], [1, .4, .2], [.35, .22, .12]) * env(0.45, 0.001, 0.4), 0.31, d)
    return finish(reverb(hiss * 0.7 + flick * 0.8 + ring * 0.35, 0.22, 1.0, 5000))


def glove_jab():
    """Luva, jab: a short padded smack."""
    d = 0.3
    smack = svf(noise(0.05), 1400, 1.2, "bp") * env(0.05, 0.001, 0.045)
    smack = pad(smack, d)
    thump = pad(glide(170, 90, 0.12) * env(0.12, 0.002, 0.1), d)
    return finish(reverb(smack * 0.9 + thump * 0.7, 0.12, 0.5, 2500), -3.0)


def glove_heavy():
    """Luva, Soco Pesado: a whoosh into a deep padded slam and a ringing crack."""
    d = 0.9
    whoosh = svf(noise(0.18), sweep(500, 2500, 0.18), 1.8, "bp") * bell(0.18, 0.8)
    whoosh = pad(whoosh, d)
    slam = at(glide(110, 40, 0.4) * env(0.4, 0.002, 0.38), 0.17, d)
    smack = at(svf(noise(0.08), 1100, 1.0, "bp") * env(0.08, 0.001, 0.07), 0.17, d)
    crack = at(svf(noise(0.04), 4500, 2.0, "bp") * env(0.04, 0.001, 0.035), 0.17, d)
    return finish(reverb(whoosh * 0.6 + slam + smack * 0.9 + crack * 0.5, 0.25, 1.1, 2500))


def glove_barrage():
    """Luva, Barragem: eight fast padded smacks in a second, rising a little in pitch."""
    d = 1.15
    out = np.zeros(n(d))
    for k in range(8):
        hit = svf(noise(0.05), 1200 + 90 * k, 1.2, "bp") * env(0.05, 0.001, 0.045)
        thump = glide(160 + 8 * k, 85, 0.1) * env(0.1, 0.002, 0.09)
        out += at(hit * 0.9, 0.02 + 0.125 * k, d)
        out += at(thump * 0.6, 0.02 + 0.125 * k, d)
    return finish(reverb(out, 0.15, 0.6, 2500))


def bandage_use():
    """Bandagem: cloth being unrolled and pulled tight - soft scratchy rustles."""
    d = 0.9
    out = np.zeros(n(d))
    for k, (start, length, f0, f1) in enumerate(((0.0, 0.22, 2500, 5000), (0.28, 0.2, 2200, 4400), (0.55, 0.28, 2800, 6000))):
        rustle = svf(noise(length), sweep(f0, f1, length), 1.0, "bp") * bell(length, 0.4)
        out += at(rustle * (0.8 if k < 2 else 1.0), start, d)
    return finish(reverb(out, 0.1, 0.4, 5000), -6.0)


SOUNDS = {
    "parry/fail": parry_fail,
    "parry/riposte": parry_riposte,
    "finisher/start": finisher_start,
    "finisher/impact": finisher_impact,
    "finisher/slash": finisher_slash,
    "finisher/whoosh": finisher_whoosh,
    "finisher/slowmo": finisher_slowmo,
    "finisher/heartbeat": finisher_heartbeat,
    "finisher/kill": finisher_kill,
    "weapon/heavy_charge": weapon_heavy_charge,
    "weapon/heavy_swing": weapon_heavy_swing,
    "weapon/heavy_hit": weapon_heavy_hit,
    "weapon/grapple_fire": weapon_grapple_fire,
    "weapon/grapple_reel": weapon_grapple_reel,
    "finisher/dual_dash": dual_dash,
    "finisher/dual_spin": dual_spin,
    "finisher/dual_slash1": dual_slash1,
    "finisher/dual_slash2": dual_slash2,
    "finisher/dual_slash3": dual_slash3,
    "finisher/dual_slash4": dual_slash4,
    "finisher/dual_cross": dual_cross,
    "finisher/iai": finisher_iai,
    "finisher/sheathe": finisher_sheathe,
    "finisher/pierce": finisher_pierce,
    "finisher/ground_slam": finisher_ground_slam,
    "finisher/dive": finisher_dive,
    "finisher/bow_release": finisher_bow_release,
    "finisher/arrow_impact": finisher_arrow_impact,
    "swap/rupture": swap_rupture,
    "swap/guard_break": swap_guard_break,
    "swap/meteor": swap_meteor,
    "swap/reach": swap_reach,
    "swap/boarding": swap_boarding,
    "gladiator/harpoon": swap_harpoon,
    "guardian/counter": guardian_counter,
    "bulwark/charge": bulwark_charge,
    "dagger/stealth_in": dagger_stealth_in,
    "dagger/stealth_out": dagger_stealth_out,
    "dagger/backstab": dagger_backstab,
    "scythe/uppercut": scythe_uppercut,
    "bleeding/tick": bleeding_tick,
    "swap/reap": swap_reap,
    "glove/jab": glove_jab,
    "glove/heavy": glove_heavy,
    "glove/barrage": glove_barrage,
    "bandage/use": bandage_use,
}


def write(name, samples, ffmpeg):
    path = os.path.join(OUT, name + ".ogg")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(samples, -1, 1) * 32767).astype("<i2")
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "x.wav")
        with wave.open(wav, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run([ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", wav,
                        "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", path], check=True)
    return path


if __name__ == "__main__":
    # python tools/sounds/synth.py <ffmpeg> [only these names...]
    ffmpeg = sys.argv[1] if len(sys.argv) > 1 else "ffmpeg"
    only = set(sys.argv[2:])
    for name, fn in SOUNDS.items():
        if only and name not in only:
            continue
        p = write(name, fn(), ffmpeg)
        print(f"{name:24s} {os.path.getsize(p):7d} bytes")
