"""Chill synthwave 'night drive' backing track, synthesized with numpy (royalty-free, made here).

make_music(total, intro_end, outro_start) -> float array (n, 2), stereo, peak ~0.9.
100 BPM, Am - F - C - G, two bars per chord.
Intro: pads + arpeggio, filter opening. Main: + bass, soft kick, clap, hats, sidechain pump.
Outro: drums drop out, pads and arpeggio ring to a final chord.
"""
import numpy as np

SR = 44100
BPM = 100
BEAT = 60 / BPM
BAR = BEAT * 4
CHORD_LEN = BAR * 2
CHORDS = [[57, 60, 64], [53, 57, 60], [48, 52, 55], [55, 59, 62]]  # Am F C G


def hz(m):
    return 440.0 * 2 ** ((m - 69) / 12)


def saw(f, t, harm=8, tilt=1.35, phase=0.0):
    out = np.zeros_like(t)
    for k in range(1, harm + 1):
        if f * k > 9000:
            break
        out += np.sin(2 * np.pi * f * k * t + phase * k) / k ** tilt
    return out


def make_music(total, intro_end, outro_start, seed=3):
    rng = np.random.default_rng(seed)
    n = int(total * SR) + SR
    L = np.zeros(n); R = np.zeros(n)
    t_all = np.arange(n) / SR

    # ---------- pads (wide, detuned) ----------
    nseg = int(np.ceil(total / CHORD_LEN)) + 1
    for i in range(nseg):
        s0 = int(i * CHORD_LEN * SR)
        if s0 >= n:
            break
        ln = int((CHORD_LEN + 1.2) * SR)  # overlap for smooth chord changes
        e0 = min(n, s0 + ln)
        t = np.arange(e0 - s0) / SR
        env = np.minimum(1, t / 0.9) * np.clip((CHORD_LEN + 1.2 - t) / 1.2, 0, 1)
        chord = CHORDS[i % 4]
        # brightness opens during the intro
        mid = (s0 / SR)
        harm = 4 if mid < intro_end * 0.5 else 6 if mid < intro_end else 8
        for m in chord + [chord[0] - 12]:
            f = hz(m)
            for det, side in ((-0.09, 'L'), (0.0, 'C'), (0.09, 'R')):
                ff = f * 2 ** (det / 12)
                v = saw(ff, t, harm=harm, phase=rng.uniform(0, 6.28)) * env * 0.055
                if side == 'L':
                    L[s0:e0] += v
                elif side == 'R':
                    R[s0:e0] += v
                else:
                    L[s0:e0] += v * 0.7; R[s0:e0] += v * 0.7

    # ---------- arpeggio pluck with ping-pong delay ----------
    step = BEAT / 4
    arpL = np.zeros(n); arpR = np.zeros(n)
    pattern = [0, 1, 2, 3, 2, 1, 2, 3]
    k = 0
    while k * step < total:
        tt0 = k * step
        chord = CHORDS[int(tt0 / CHORD_LEN) % 4]
        notes = chord + [chord[0] + 12]
        m = notes[pattern[k % 8]] + 12
        s0 = int(tt0 * SR)
        ln = min(n - s0, int(0.45 * SR))
        t = np.arange(ln) / SR
        v = np.zeros(ln)
        for h in range(1, 7):
            v += np.sin(2 * np.pi * hz(m) * h * t) * np.exp(-t * (7 + h * 4)) / h
        accent = 1.0 if k % 4 == 0 else 0.7
        v *= 0.06 * accent * np.minimum(1, t / 0.004)
        arpL[s0:s0 + ln] += v; arpR[s0:s0 + ln] += v
        k += 1
    d = int(BEAT * 0.75 * SR)  # dotted eighth
    for rep, (gain, to_left) in enumerate([(0.42, True), (0.25, False), (0.14, True)]):
        sh = d * (rep + 1)
        src = (arpL[:n - sh] + arpR[:n - sh]) * 0.5 * gain
        if to_left:
            arpL[sh:] += src
        else:
            arpR[sh:] += src

    # ---------- drums + bass (main section only) ----------
    kick = np.zeros(n); clap = np.zeros(n); hat = np.zeros(n); bass = np.zeros(n)
    pump = np.ones(n)
    nb = int(total / BEAT)
    for b in range(nb):
        tb = b * BEAT
        if tb < intro_end or tb >= outro_start:
            continue
        s0 = int(tb * SR)
        # kick
        ln = min(n - s0, int(0.35 * SR)); t = np.arange(ln) / SR
        fsw = 45 + 85 * np.exp(-t * 28)
        ph = 2 * np.pi * np.cumsum(fsw) / SR
        kick[s0:s0 + ln] += np.sin(ph) * np.exp(-t * 9) * 0.5
        # sidechain pump on pads/arp
        pl = min(n - s0, int(BEAT * SR)); tp = np.arange(pl) / SR
        pump[s0:s0 + pl] = np.minimum(pump[s0:s0 + pl], 1 - 0.38 * np.exp(-tp / 0.13))
        # clap on 2 and 4
        if b % 2 == 1:
            ln = min(n - s0, int(0.25 * SR)); t = np.arange(ln) / SR
            nz = rng.standard_normal(ln)
            nz = nz - np.concatenate([[0], nz[:-1]]) * 0.6
            clap[s0:s0 + ln] += nz * np.exp(-t * 20) * 0.07
        # hats on the off-beat eighths
        s1 = int((tb + BEAT / 2) * SR)
        if s1 < n:
            ln = min(n - s1, int(0.06 * SR)); t = np.arange(ln) / SR
            nz = rng.standard_normal(ln); nz = nz - np.concatenate([[0], nz[:-1]])
            hat[s1:s1 + ln] += nz * np.exp(-t * 70) * 0.035
        # bass: eighth notes on the chord root
        chord = CHORDS[int(tb / CHORD_LEN) % 4]
        for half in (0, 1):
            s2 = int((tb + half * BEAT / 2) * SR)
            if s2 >= n:
                continue
            ln = min(n - s2, int(BEAT / 2 * SR)); t = np.arange(ln) / SR
            f = hz(chord[0] - 24 + (12 if (b % 4 == 3 and half == 1) else 0))
            v = (np.sin(2 * np.pi * f * t) + 0.3 * np.sin(4 * np.pi * f * t) + 0.08 * np.sin(6 * np.pi * f * t))
            bass[s2:s2 + ln] += v * np.exp(-t * 2.5) * np.minimum(1, t / 0.005) * np.minimum(1, (BEAT / 2 - t) / 0.01) * 0.16

    L = (L + arpL) * pump + kick + clap + bass + hat * 0.8
    R = (R + arpR) * pump + kick + clap + bass + hat * 1.2

    # final chord swell after the outro starts, then fade out
    fade = np.minimum(1, t_all / 2.0) * np.clip((total - t_all) / 3.0, 0, 1)
    L *= fade; R *= fade
    st = np.stack([L, R], axis=1)[: int(total * SR)]
    st = np.tanh(st * 1.4) / np.tanh(1.4)
    return st * (0.9 / np.abs(st).max())
