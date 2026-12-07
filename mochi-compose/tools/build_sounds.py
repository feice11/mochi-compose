#!/usr/bin/env python3
# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0
"""生成 Mochi 物理建模音效 WAV、波形摘要与频谱图。"""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Callable

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
from scipy import signal
from scipy.io import wavfile

SR = 44100
REPO_ROOT = Path(__file__).resolve().parents[2]
ASSET_DIR = REPO_ROOT / "mochi-compose" / "src" / "main" / "assets" / "mochi-sound"
ARTIFACT_DIR = REPO_ROOT / "artifacts" / "feedback"
ARTIFACT_WAV_DIR = ARTIFACT_DIR / "wav"
ARTIFACT_SPEC_DIR = ARTIFACT_DIR / "spectrograms"


def hertzian_pulse(n: int, contact_ms: float, amp: float = 1.0, offset_ms: float = 0.0) -> np.ndarray:
    out = np.zeros(n, dtype=np.float64)
    i0 = max(0, int(round(offset_ms * 1e-3 * SR)))
    nc = max(3, int(round(contact_ms * 1e-3 * SR)))
    i1 = min(n, i0 + nc)
    if i1 <= i0:
        return out
    t = np.linspace(0.0, math.pi, i1 - i0, endpoint=False)
    out[i0:i1] = amp * (np.sin(t) ** 1.5)
    return out


def shaped_noise_burst(
    n: int,
    rng: np.random.Generator,
    offset_ms: float,
    attack_ms: float,
    decay_ms: float,
    band_hz: tuple[float, float],
    amp: float = 1.0,
) -> np.ndarray:
    out = np.zeros(n, dtype=np.float64)
    i0 = max(0, int(round(offset_ms * 1e-3 * SR)))
    if i0 >= n:
        return out
    rem = n - i0
    raw = rng.standard_normal(rem)
    lo = max(50.0, min(band_hz[0], SR * 0.44))
    hi = max(lo + 100.0, min(band_hz[1], SR * 0.47))
    sos = signal.butter(2, [lo, hi], btype="bandpass", fs=SR, output="sos")
    filtered = signal.sosfilt(sos, raw)
    t_ms = (np.arange(rem, dtype=np.float64) / SR) * 1000.0
    att = np.clip(t_ms / max(attack_ms, 0.06), 0.0, 1.0)
    env = att * np.exp(-t_ms / max(decay_ms, 0.20))
    peak = np.max(np.abs(filtered)) + 1e-9
    out[i0:] = amp * (filtered / peak) * env
    return out


def modal_resonator_bank(
    excitation: np.ndarray,
    base_hz: float,
    modes: list[tuple[float, float, float]],
) -> np.ndarray:
    acc = np.zeros_like(excitation, dtype=np.float64)
    for ratio, gain, tau60_ms in modes:
        f = base_hz * ratio
        if f >= SR * 0.45 or f < 35.0:
            continue
        tau_s = max(tau60_ms * 1e-3, 0.0012)
        r = math.exp(-6.907755 / (tau_s * SR))
        w0 = 2.0 * math.pi * f / SR
        b0 = (1.0 - r) * math.sqrt(max(1e-6, 1.0 + r * r - 2.0 * r * math.cos(2.0 * w0)))
        b = np.array([b0 * gain, 0.0, 0.0], dtype=np.float64)
        a = np.array([1.0, -2.0 * r * math.cos(w0), r * r], dtype=np.float64)
        acc += signal.lfilter(b, a, excitation)
    return acc


def swept_fluid_mode(
    n: int,
    offset_ms: float,
    dur_ms: float,
    f_start: float,
    f_end: float,
    tau_ms: float,
    amp: float,
) -> np.ndarray:
    out = np.zeros(n, dtype=np.float64)
    i0 = max(0, int(round(offset_ms * 1e-3 * SR)))
    cnt = min(n - i0, max(16, int(round(dur_ms * 1e-3 * SR))))
    if cnt <= 8:
        return out
    t_s = np.arange(cnt, dtype=np.float64) / SR
    u = np.linspace(0.0, 1.0, cnt)
    f_inst = f_start + (f_end - f_start) * (u ** 1.30)
    phase = 2.0 * math.pi * np.cumsum(f_inst) / SR
    att = np.sin(0.5 * math.pi * np.clip(u / 0.08, 0.0, 1.0)) ** 2
    tail_win = np.where(u <= 0.65, 1.0, 0.5 * (1.0 + np.cos(math.pi * (u - 0.65) / 0.35)))
    env = att * np.exp(-t_s / max(tau_ms * 1e-3, 0.002)) * tail_win
    sig = np.sin(phase) + 0.20 * np.sin(2.38 * phase + 0.3) * np.exp(-t_s / max(tau_ms * 0.45e-3, 0.001))
    out[i0:i0 + cnt] = amp * sig * env
    return out


def early_micro_space(x: np.ndarray, wet: float = 0.07) -> np.ndarray:
    if wet <= 0.0:
        return x
    sos_lp = signal.butter(1, 3400.0, btype="low", fs=SR, output="sos")
    lp = signal.sosfilt(sos_lp, x)
    y = x.copy()
    for delay_ms, g in ((4.9, 0.55 * wet), (10.8, -0.30 * wet)):
        d = int(round(delay_ms * 1e-3 * SR))
        if d < len(y):
            y[d:] += g * lp[:-d]
    return y


def finalize_clip(x: np.ndarray, peak_dbfs: float, tail_fade_ms: float = 3.5) -> np.ndarray:
    sos_hp = signal.butter(2, 55.0, btype="high", fs=SR, output="sos")
    y = signal.sosfilt(sos_hp, x)
    peak = float(np.max(np.abs(y)))
    if peak > 1e-8:
        y = y / peak
    y = np.tanh(1.10 * y) / math.tanh(1.10)
    fade_n = min(len(y) // 3, max(16, int(round(tail_fade_ms * 1e-3 * SR))))
    if fade_n > 0:
        w = 0.5 * (1.0 + np.cos(np.linspace(0.0, math.pi, fade_n)))
        y[-fade_n:] *= w
    target_lin = 10.0 ** (peak_dbfs / 20.0)
    cur_peak = float(np.max(np.abs(y))) + 1e-9
    return np.clip(y * (target_lin / cur_peak), -0.99, 0.99)


def variant_factors(variant: int) -> tuple[float, float, np.random.Generator]:
    detunes = (-0.016, 0.0, +0.018)
    damps = (0.95, 1.00, 1.05)
    return 1.0 + detunes[variant], damps[variant], np.random.default_rng(202605 + variant * 97)


def synth_tap(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.018 * SR)
    exc = hertzian_pulse(n, 0.44, 0.88) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.1, (1400, 5800), 0.26)
    body = modal_resonator_bank(exc, 900.0 * pf, [(1.00, 0.78, 7.2 * df), (1.78, 0.50, 4.5 * df), (2.92, 0.24, 2.6 * df)])
    return finalize_clip(body, peak_dbfs=-13.5, tail_fade_ms=2.5)


def synth_light(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.022 * SR)
    exc1 = hertzian_pulse(n, 0.34, 1.0, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.08, 1.3, (1800, 8200), 0.34)
    cap = modal_resonator_bank(
        exc1, 1160.0 * pf, [(1.00, 0.84, 8.2 * df), (1.71, 0.62, 5.1 * df), (2.68, 0.36, 3.0 * df), (4.10, 0.18, 1.8 * df)]
    )
    exc2 = hertzian_pulse(n, 0.75, 0.54, 2.1)
    seat = modal_resonator_bank(exc2, 420.0 * pf, [(1.00, 0.70, 8.8 * df), (2.15, 0.32, 4.8 * df)])
    return finalize_clip(early_micro_space(cap + seat, 0.05), peak_dbfs=-9.5, tail_fade_ms=3.0)


def synth_selection(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.026 * SR)
    exc = hertzian_pulse(n, 0.54, 1.0) + shaped_noise_burst(n, rng, 0.0, 0.12, 1.4, (1200, 5200), 0.22)
    wood_ceramic = modal_resonator_bank(
        exc, 820.0 * pf, [(1.00, 0.92, 13.0 * df), (2.31, 0.54, 6.8 * df), (3.86, 0.26, 3.8 * df), (5.58, 0.12, 2.0 * df)]
    )
    return finalize_clip(early_micro_space(wood_ceramic, 0.06), peak_dbfs=-8.5, tail_fade_ms=3.5)


def synth_tick(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.013 * SR)
    exc = hertzian_pulse(n, 0.26, 1.0) + shaped_noise_burst(n, rng, 0.0, 0.07, 0.85, (2200, 9000), 0.28)
    crown = modal_resonator_bank(exc, 1520.0 * pf, [(1.00, 0.78, 5.0 * df), (2.09, 0.52, 3.0 * df), (3.58, 0.24, 1.8 * df)])
    body = modal_resonator_bank(hertzian_pulse(n, 0.55, 0.44), 500.0 * pf, [(1.00, 0.52, 5.4 * df)])
    return finalize_clip(crown + body, peak_dbfs=-11.0, tail_fade_ms=2.0)


def synth_soft_tick(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.016 * SR)
    exc = hertzian_pulse(n, 0.68, 0.90) + shaped_noise_burst(n, rng, 0.0, 0.12, 1.1, (550, 2600), 0.16)
    felt_wood = modal_resonator_bank(exc, 560.0 * pf, [(1.00, 0.88, 7.6 * df), (1.94, 0.36, 4.2 * df), (3.12, 0.14, 2.2 * df)])
    return finalize_clip(felt_wood, peak_dbfs=-12.5, tail_fade_ms=2.4)


def synth_toggle_on(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.034 * SR)
    e1 = hertzian_pulse(n, 0.52, 0.48, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.12, 1.3, (900, 3800), 0.16)
    pre = modal_resonator_bank(e1, 720.0 * pf, [(1.00, 0.62, 7.5 * df), (2.22, 0.30, 4.2 * df)])
    e2 = hertzian_pulse(n, 0.30, 1.0, 11.0) + shaped_noise_burst(n, rng, 11.0, 0.08, 1.3, (1900, 7800), 0.28)
    latch = modal_resonator_bank(e2, 1360.0 * pf, [(1.00, 0.92, 11.5 * df), (1.89, 0.54, 6.5 * df), (3.12, 0.26, 3.5 * df)])
    return finalize_clip(early_micro_space(pre + latch, 0.06), peak_dbfs=-7.4, tail_fade_ms=3.5)


def synth_toggle_off(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.032 * SR)
    e1 = hertzian_pulse(n, 0.38, 0.72, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.2, (1400, 5800), 0.20)
    unlatch = modal_resonator_bank(e1, 1060.0 * pf, [(1.00, 0.68, 7.2 * df), (2.05, 0.34, 4.0 * df)])
    e2 = hertzian_pulse(n, 0.75, 0.84, 10.0) + shaped_noise_burst(n, rng, 10.0, 0.14, 1.5, (550, 2500), 0.14)
    rest = modal_resonator_bank(e2, 540.0 * pf, [(1.00, 0.88, 12.5 * df), (1.92, 0.36, 6.8 * df)])
    return finalize_clip(early_micro_space(unlatch + rest, 0.05), peak_dbfs=-8.8, tail_fade_ms=3.5)


def synth_snap(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.028 * SR)
    exc = hertzian_pulse(n, 0.34, 1.0, 0.3) + shaped_noise_burst(n, rng, 0.0, 0.12, 1.3, (1800, 7400), 0.24)
    glass_mag = modal_resonator_bank(exc, 1020.0 * pf, [(1.00, 0.90, 13.5 * df), (2.41, 0.54, 7.6 * df), (4.22, 0.24, 3.8 * df)])
    sub = modal_resonator_bank(hertzian_pulse(n, 0.80, 0.50, 0.7), 385.0 * pf, [(1.00, 0.56, 10.5 * df)])
    return finalize_clip(early_micro_space(glass_mag + sub, 0.07), peak_dbfs=-7.8, tail_fade_ms=3.2)


def synth_pull_out(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.022 * SR)
    exc = hertzian_pulse(n, 0.48, 0.82) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.1, (1100, 4600), 0.18)
    pop = modal_resonator_bank(exc, 760.0 * pf, [(1.00, 0.76, 8.8 * df), (2.18, 0.40, 4.8 * df)])
    glide = swept_fluid_mode(n, 0.0, 16.0, 620.0 * pf, 960.0 * pf, 5.5 * df, 0.20)
    return finalize_clip(pop + glide, peak_dbfs=-10.2, tail_fade_ms=3.0)


def synth_threshold_activate(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.044 * SR)
    e_pre = hertzian_pulse(n, 0.85, 0.52, 0.0)
    pre = modal_resonator_bank(e_pre, 540.0 * pf, [(1.00, 0.72, 12.0 * df), (2.14, 0.32, 6.5 * df)])
    tension = swept_fluid_mode(n, 0.0, 21.0, 520.0 * pf, 840.0 * pf, 10.0 * df, 0.22)
    e_lock = hertzian_pulse(n, 0.34, 1.0, 20.0) + shaped_noise_burst(n, rng, 20.0, 0.08, 1.2, (1800, 7200), 0.22)
    lock = modal_resonator_bank(e_lock, 1220.0 * pf, [(1.00, 0.92, 13.5 * df), (2.28, 0.50, 7.2 * df), (3.90, 0.22, 3.6 * df)])
    return finalize_clip(early_micro_space(pre + tension + lock, 0.07), peak_dbfs=-7.0, tail_fade_ms=4.0)


def synth_threshold_deactivate(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.024 * SR)
    relax = swept_fluid_mode(n, 0.0, 19.0, 760.0 * pf, 460.0 * pf, 7.5 * df, 0.30)
    exc = hertzian_pulse(n, 0.68, 0.72) + shaped_noise_burst(n, rng, 0.0, 0.12, 1.3, (650, 2800), 0.14)
    soft = modal_resonator_bank(exc, 520.0 * pf, [(1.00, 0.78, 11.0 * df), (1.95, 0.26, 5.8 * df)])
    return finalize_clip(relax + soft, peak_dbfs=-10.5, tail_fade_ms=3.2)


def synth_rise(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.050 * SR)
    e_lift = hertzian_pulse(n, 0.95, 0.58, 0.0)
    base_lift = modal_resonator_bank(e_lift, 490.0 * pf, [(1.00, 0.78, 14.0 * df), (2.26, 0.34, 7.5 * df)])
    lift_sweep = swept_fluid_mode(n, 0.0, 24.0, 490.0 * pf, 780.0 * pf, 12.0 * df, 0.22)
    exc = hertzian_pulse(n, 0.42, 0.96, 20.0) + shaped_noise_burst(n, rng, 20.0, 0.10, 1.4, (1500, 6400), 0.18)
    bloom = modal_resonator_bank(exc, 1080.0 * pf, [(1.00, 0.90, 17.5 * df), (2.42, 0.48, 9.8 * df), (4.10, 0.20, 4.8 * df)])
    return finalize_clip(early_micro_space(base_lift + lift_sweep + bloom, 0.08), peak_dbfs=-7.4, tail_fade_ms=4.5)


def synth_pickup(v: int) -> np.ndarray:
    # 0ms 指腹剥离微释 + 9ms 卡片轻提浮空（30ms）
    pf, df, rng = variant_factors(v)
    n = int(0.030 * SR)
    detach = modal_resonator_bank(
        hertzian_pulse(n, 0.62, 0.50, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.0, (700, 2800), 0.14),
        610.0 * pf,
        [(1.00, 0.68, 8.0 * df), (2.06, 0.28, 4.2 * df)],
    )
    lift = modal_resonator_bank(
        hertzian_pulse(n, 0.38, 0.94, 9.0) + shaped_noise_burst(n, rng, 9.0, 0.09, 1.2, (1350, 5600), 0.20),
        940.0 * pf,
        [(1.00, 0.88, 11.2 * df), (2.19, 0.44, 6.0 * df), (3.62, 0.18, 3.0 * df)],
    )
    return finalize_clip(early_micro_space(detach + lift, 0.06), peak_dbfs=-8.4, tail_fade_ms=3.2)


def synth_settle(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.038 * SR)
    edge = modal_resonator_bank(
        hertzian_pulse(n, 0.45, 0.48, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.2, (1100, 4400), 0.16),
        860.0 * pf,
        [(1.00, 0.54, 7.2 * df), (2.15, 0.26, 4.0 * df)],
    )
    seat_exc = hertzian_pulse(n, 0.88, 1.0, 14.0) + shaped_noise_burst(n, rng, 14.0, 0.16, 2.0, (380, 2300), 0.20)
    wood_seat = modal_resonator_bank(
        seat_exc, 365.0 * pf, [(1.00, 0.96, 15.5 * df), (2.12, 0.52, 8.8 * df), (3.64, 0.20, 4.5 * df)]
    )
    return finalize_clip(early_micro_space(edge + wood_seat, 0.07), peak_dbfs=-7.8, tail_fade_ms=4.0)


def synth_boundary(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.028 * SR)
    exc = hertzian_pulse(n, 1.25, 1.0, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.20, 1.8, (220, 1700), 0.20)
    bumper = modal_resonator_bank(exc, 210.0 * pf, [(1.00, 1.00, 14.5 * df), (2.08, 0.56, 8.5 * df), (3.55, 0.20, 4.2 * df)])
    sos_lp = signal.butter(2, 2200.0, btype="low", fs=SR, output="sos")
    return finalize_clip(signal.sosfilt(sos_lp, bumper), peak_dbfs=-8.0, tail_fade_ms=3.8)


def synth_coalesce(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.032 * SR)
    drop = swept_fluid_mode(n, 0.0, 29.0, 450.0 * pf, 730.0 * pf, 11.0 * df, 0.68)
    velvet = shaped_noise_burst(n, rng, 0.0, 0.25, 1.8, (500, 2400), 0.12)
    body = modal_resonator_bank(hertzian_pulse(n, 0.90, 0.56), 510.0 * pf, [(1.00, 0.56, 11.5 * df)])
    return finalize_clip(early_micro_space(drop + velvet + body, 0.07), peak_dbfs=-9.2, tail_fade_ms=3.5)


def synth_pinch_off(v: int) -> np.ndarray:
    pf, df, rng = variant_factors(v)
    n = int(0.032 * SR)
    neck = swept_fluid_mode(n, 0.0, 15.0, 660.0 * pf, 520.0 * pf, 7.0 * df, 0.24)
    snap = swept_fluid_mode(n, 14.0, 16.0, 860.0 * pf, 1420.0 * pf, 6.0 * df, 0.62)
    pop = modal_resonator_bank(
        hertzian_pulse(n, 0.34, 0.78, 14.0) + shaped_noise_burst(n, rng, 14.0, 0.08, 1.1, (1500, 6200), 0.18),
        1240.0 * pf,
        [(1.00, 0.68, 7.8 * df), (2.22, 0.34, 4.0 * df)],
    )
    return finalize_clip(early_micro_space(neck + snap + pop, 0.06), peak_dbfs=-8.6, tail_fade_ms=3.5)


def _struck_warm_glass_note(
    n: int,
    rng: np.random.Generator,
    offset_ms: float,
    freq_hz: float,
    amp: float,
    decay_scale: float,
    bright: float = 1.0,
) -> np.ndarray:
    exc = (
        hertzian_pulse(n, 1.35 / max(bright, 0.7), amp, offset_ms)
        + shaped_noise_burst(n, rng, offset_ms, 0.30, 2.2, (550, 3800 * bright), 0.14 * amp)
    )
    return modal_resonator_bank(
        exc,
        freq_hz,
        [
            (0.500, 0.24, 95.0 * decay_scale),
            (1.000, 1.00, 138.0 * decay_scale),
            (1.0025, 0.30, 122.0 * decay_scale),
            (2.756, 0.28 * bright, 34.0 * decay_scale),
            (3.988, 0.22 * bright, 20.0 * decay_scale),
        ],
    )


def synth_success(v: int) -> np.ndarray:
    # 0ms D5 -> 72ms A5 上行五度双音（210ms）
    pf, df, rng = variant_factors(v)
    n = int(0.210 * SR)
    n1 = _struck_warm_glass_note(n, rng, 0.0, 587.33 * pf, 0.64, 0.76 * df, bright=0.88)
    n2 = _struck_warm_glass_note(n, rng, 72.0, 880.00 * pf, 1.00, 1.00 * df, bright=1.02)
    return finalize_clip(early_micro_space(n1 + n2, 0.11), peak_dbfs=-5.4, tail_fade_ms=16.0)


def synth_warning(v: int) -> np.ndarray:
    # 0ms F#4 -> 96ms D#4 制音双叩（185ms）
    pf, df, rng = variant_factors(v)
    n = int(0.185 * SR)
    acc = np.zeros(n, dtype=np.float64)
    for off_ms, hz, gain in ((0.0, 369.99 * pf, 0.88), (96.0, 311.13 * pf, 1.00)):
        exc = hertzian_pulse(n, 1.30, gain, off_ms) + shaped_noise_burst(n, rng, off_ms, 0.25, 2.2, (400, 2800), 0.18 * gain)
        acc += modal_resonator_bank(exc, hz, [(1.000, 1.00, 54.0 * df), (2.460, 0.40, 20.0 * df), (4.350, 0.14, 9.0 * df)])
    return finalize_clip(early_micro_space(acc, 0.09), peak_dbfs=-5.8, tail_fade_ms=14.0)


def synth_error(v: int) -> np.ndarray:
    # 0 / 62 / 124ms 三连顿挫（180ms）
    pf, df, rng = variant_factors(v)
    n = int(0.180 * SR)
    acc = np.zeros(n, dtype=np.float64)
    for off_ms, hz, gain in ((0.0, 285.0 * pf, 1.00), (62.0, 246.0 * pf, 0.82), (124.0, 208.0 * pf, 0.66)):
        exc = hertzian_pulse(n, 0.72, gain, off_ms) + shaped_noise_burst(n, rng, off_ms, 0.14, 1.8, (450, 3400), 0.24 * gain)
        acc += modal_resonator_bank(exc, hz, [(1.000, 1.00, 26.0 * df), (2.180, 0.50, 12.5 * df), (3.760, 0.20, 6.5 * df)])
    return finalize_clip(early_micro_space(acc, 0.06), peak_dbfs=-5.0, tail_fade_ms=10.0)


def synth_destructive(v: int) -> np.ndarray:
    # 0ms 薄壳切入 + 18ms 低频腔体消散（82ms）
    pf, df, rng = variant_factors(v)
    n = int(0.082 * SR)
    e_snap = hertzian_pulse(n, 0.32, 0.88, 0.0) + shaped_noise_burst(n, rng, 0.0, 0.10, 1.6, (1500, 7600), 0.30)
    crisp = modal_resonator_bank(e_snap, 1380.0 * pf, [(1.00, 0.76, 9.5 * df), (2.24, 0.44, 5.2 * df), (3.84, 0.20, 2.8 * df)])
    e_thud = hertzian_pulse(n, 1.20, 1.00, 18.0) + shaped_noise_burst(n, rng, 18.0, 0.22, 2.8, (220, 2100), 0.22)
    thud = modal_resonator_bank(e_thud, 228.0 * pf, [(1.00, 1.00, 42.0 * df), (2.06, 0.54, 22.0 * df), (3.42, 0.18, 10.0 * df)])
    return finalize_clip(early_micro_space(crisp + thud, 0.08), peak_dbfs=-5.2, tail_fade_ms=8.0)


CUES: list[tuple[str, str, Callable[[int], np.ndarray]]] = [
    ("tap", "轻点", synth_tap),
    ("light", "轻触", synth_light),
    ("selection", "选择", synth_selection),
    ("tick", "刻度", synth_tick),
    ("soft_tick", "柔刻度", synth_soft_tick),
    ("toggle_on", "开关开", synth_toggle_on),
    ("toggle_off", "开关关", synth_toggle_off),
    ("snap", "磁吸落槽", synth_snap),
    ("pull_out", "脱离凹槽", synth_pull_out),
    ("threshold_on", "越过阈值", synth_threshold_activate),
    ("threshold_off", "退回阈值", synth_threshold_deactivate),
    ("rise", "长按起势", synth_rise),
    ("pickup", "拖拽抓起", synth_pickup),
    ("settle", "松手落定", synth_settle),
    ("boundary", "边界止挡", synth_boundary),
    ("coalesce", "水滴粘连", synth_coalesce),
    ("pinch_off", "水滴拉断", synth_pinch_off),
    ("success", "成功", synth_success),
    ("warning", "警告", synth_warning),
    ("error", "错误", synth_error),
    ("destructive", "删除确认", synth_destructive),
]


def write_pcm16_wav(path: Path, samples: np.ndarray) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.round(np.clip(samples, -1.0, 1.0) * 32767.0).astype(np.int16)
    wavfile.write(str(path), SR, pcm)


def compute_waveform_bins(samples: np.ndarray, bins: int = 72) -> list[float]:
    chunks = np.array_split(samples, bins)
    vals = []
    for ch in chunks:
        if len(ch) == 0:
            vals.append(0.0)
        else:
            idx = int(np.argmax(np.abs(ch)))
            vals.append(round(float(ch[idx]), 4))
    return vals


def plot_single_spectrogram(cue_id: str, samples: np.ndarray, out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    dur_ms = len(samples) / SR * 1000.0
    t_ms = np.linspace(0.0, dur_ms, len(samples))

    fig, (ax_wav, ax_spec) = plt.subplots(
        2, 1, figsize=(6.8, 4.4), dpi=150, gridspec_kw={"height_ratios": [1.0, 1.55]}
    )
    fig.patch.set_facecolor("#0F1115")
    for ax in (ax_wav, ax_spec):
        ax.set_facecolor("#161920")
        ax.tick_params(colors="#B8C0CC", labelsize=8)
        for spine in ax.spines.values():
            spine.set_color("#2A303C")

    ax_wav.plot(t_ms, samples, color="#67B7FF", linewidth=1.0)
    ax_wav.fill_between(t_ms, samples, 0.0, color="#67B7FF", alpha=0.18)
    ax_wav.set_xlim(0.0, dur_ms)
    ax_wav.set_ylim(-1.0, 1.0)
    ax_wav.set_ylabel("Amp", color="#B8C0CC", fontsize=8)
    ax_wav.set_title(f"{cue_id}  ({dur_ms:.1f} ms, 44.1 kHz)", color="#EDF2F7", fontsize=10, pad=6)

    nperseg = min(256, max(64, len(samples) // 4))
    noverlap = int(nperseg * 0.82)
    f, t_spec, sxx = signal.spectrogram(
        samples, fs=SR, window="hann", nperseg=nperseg, noverlap=noverlap, nfft=512, scaling="spectrum"
    )
    sxx_db = 10.0 * np.log10(np.maximum(sxx, 1e-12))
    vmax = float(np.max(sxx_db))
    vmin = vmax - 65.0
    ax_spec.pcolormesh(
        t_spec * 1000.0, f / 1000.0, sxx_db, shading="gouraud", cmap="magma", vmin=vmin, vmax=vmax
    )
    ax_spec.set_ylim(0.05, 16.0)
    ax_spec.set_xlim(0.0, dur_ms)
    ax_spec.set_xlabel("Time (ms)", color="#B8C0CC", fontsize=8)
    ax_spec.set_ylabel("Freq (kHz)", color="#B8C0CC", fontsize=8)

    fig.tight_layout()
    fig.savefig(str(out_path), facecolor=fig.get_facecolor())
    plt.close(fig)


def plot_overview_grid(rendered: list[tuple[str, np.ndarray]], out_path: Path) -> None:
    cols = 3
    rows = math.ceil(len(rendered) / cols)
    fig, axes = plt.subplots(rows, cols, figsize=(13.5, rows * 2.25), dpi=140)
    fig.patch.set_facecolor("#0F1115")
    flat_axes = axes.flatten()

    for idx, (cue_id, samples) in enumerate(rendered):
        ax = flat_axes[idx]
        ax.set_facecolor("#161920")
        dur_ms = len(samples) / SR * 1000.0
        nperseg = min(256, max(64, len(samples) // 4))
        f, t_spec, sxx = signal.spectrogram(
            samples, fs=SR, window="hann", nperseg=nperseg, noverlap=int(nperseg * 0.8), nfft=512
        )
        sxx_db = 10.0 * np.log10(np.maximum(sxx, 1e-12))
        vmax = float(np.max(sxx_db))
        ax.pcolormesh(
            t_spec * 1000.0, f / 1000.0, sxx_db, shading="gouraud", cmap="magma", vmin=vmax - 62.0, vmax=vmax
        )
        ax.set_ylim(0.05, 14.0)
        ax.set_title(f"{cue_id} ({dur_ms:.0f}ms)", color="#EDF2F7", fontsize=8.5, pad=3)
        ax.tick_params(colors="#9AA4B2", labelsize=7)
        for sp in ax.spines.values():
            sp.set_color("#2A303C")

    for idx in range(len(rendered), len(flat_axes)):
        flat_axes[idx].axis("off")

    fig.tight_layout()
    out_path.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(str(out_path), facecolor=fig.get_facecolor())
    plt.close(fig)


def main() -> None:
    ASSET_DIR.mkdir(parents=True, exist_ok=True)
    ARTIFACT_WAV_DIR.mkdir(parents=True, exist_ok=True)
    ARTIFACT_SPEC_DIR.mkdir(parents=True, exist_ok=True)

    manifest: dict[str, dict] = {}
    overview_samples: list[tuple[str, np.ndarray]] = []
    total_bytes = 0

    for cue_id, _label, fn in CUES:
        variants_samples = [fn(v) for v in range(3)]
        dur_ms = round(len(variants_samples[0]) / SR * 1000.0, 1)
        for v_idx, samples in enumerate(variants_samples):
            asset_file = ASSET_DIR / f"{cue_id}_{v_idx}.wav"
            write_pcm16_wav(asset_file, samples)
            total_bytes += asset_file.stat().st_size
            write_pcm16_wav(ARTIFACT_WAV_DIR / f"{cue_id}_v{v_idx + 1}.wav", samples)

        rep = variants_samples[1]
        write_pcm16_wav(ARTIFACT_DIR / f"{cue_id}.wav", rep)
        plot_single_spectrogram(cue_id, rep, ARTIFACT_SPEC_DIR / f"{cue_id}.png")
        overview_samples.append((cue_id, rep))

        peak_db = round(20.0 * math.log10(float(np.max(np.abs(rep))) + 1e-9), 2)
        onset_idx = int(np.argmax(np.abs(rep) >= 0.15 * float(np.max(np.abs(rep)))))
        onset_ms = round(onset_idx / SR * 1000.0, 2)
        manifest[cue_id] = {
            "variants": 3,
            "durationMs": dur_ms,
            "onsetMs": onset_ms,
            "peakDbfs": peak_db,
            "waveform": compute_waveform_bins(rep, bins=72),
        }

    plot_overview_grid(overview_samples, ARTIFACT_DIR / "spectrogram_overview.png")
    (ASSET_DIR / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    (ARTIFACT_DIR / "sound_manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    print(f"Generated {len(CUES) * 3} WAV files ({total_bytes / 1024:.1f} KB total) and {len(CUES)} spectrograms.")


if __name__ == "__main__":
    main()
