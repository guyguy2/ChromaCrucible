#!/usr/bin/env python3
"""Offline 16-bit / Galway-inspired 22050 Hz mono PCM WAV music & SFX synthesizer for Chroma Crucible."""

from __future__ import annotations

import math
import wave
from pathlib import Path
import numpy as np

SR = 22050
ROOT_DIR = Path(__file__).resolve().parent.parent
MUSIC_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "music"
SFX_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "sfx"


def midi_to_hz(midi: float) -> float:
    return 440.0 * (2.0 ** ((midi - 69.0) / 12.0))


def write_wav(path: Path, samples: np.ndarray, target_peak_db: float) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    peak = float(np.max(np.abs(samples)))
    target_amp = 10.0 ** (target_peak_db / 20.0)
    if peak > 1e-8:
        samples = samples * (target_amp / peak)
    # Soft fade at extremes to prevent clicks
    fade_n = min(64, len(samples) // 10)
    if fade_n > 1:
        ramp = np.linspace(0.0, 1.0, fade_n)
        samples[:fade_n] *= ramp
        samples[-fade_n:] *= ramp[::-1]
    pcm = np.clip(samples * 32767.0, -32767.0, 32767.0).astype(np.int16)
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def pulse_wave(phase: np.ndarray, duty: float = 0.25) -> np.ndarray:
    frac = phase % 1.0
    return np.where(frac < duty, 1.0, -1.0)


def saw_wave(phase: np.ndarray) -> np.ndarray:
    return 2.0 * (phase % 1.0) - 1.0


def tri_wave(phase: np.ndarray) -> np.ndarray:
    frac = phase % 1.0
    return 1.0 - 4.0 * np.abs(frac - 0.5)


def env_ad(n: int, attack_s: float = 0.005, decay_exp: float = 6.0) -> np.ndarray:
    t = np.linspace(0.0, n / SR, n, endpoint=False)
    att_n = max(1, int(attack_s * SR))
    env = np.exp(-decay_exp * t)
    env[:att_n] *= np.linspace(0.0, 1.0, att_n)
    return env


def synth_note(freq_hz: float, dur_s: float, wave_fn, decay: float = 5.0, vibrato_hz: float = 0.0, vibrato_depth: float = 0.0) -> np.ndarray:
    n = max(1, int(dur_s * SR))
    t = np.linspace(0.0, dur_s, n, endpoint=False)
    inst_freq = freq_hz * (1.0 + vibrato_depth * np.sin(2.0 * math.pi * vibrato_hz * t)) if vibrato_hz > 0 else freq_hz
    phase = np.cumsum(inst_freq / SR) if isinstance(inst_freq, np.ndarray) else freq_hz * t
    return wave_fn(phase) * env_ad(n, 0.004, decay)


def generate_chroma_overture() -> np.ndarray:
    """~48s seamless Galway-style D minor driving prog-synth loop (32 bars @ 160 BPM)."""
    bpm = 160.0
    step_s = 60.0 / bpm / 4.0  # 16th note = 0.09375s
    total_steps = 512  # 512 * 0.09375 = 48.0s
    total_n = int(round(total_steps * step_s * SR))
    mix = np.zeros(total_n, dtype=np.float64)

    # Chord progression (8-bar phrase repeated 4x with lead variations): Dm - Bb - C - Am - Dm - Gm - Bb - A7
    chords = [
        (50, [62, 65, 69, 74]),  # Dm
        (46, [58, 62, 65, 70]),  # Bb
        (48, [60, 64, 67, 72]),  # C
        (45, [57, 60, 64, 69]),  # Am
        (50, [62, 65, 69, 74]),  # Dm
        (43, [55, 58, 62, 67]),  # Gm
        (46, [58, 62, 65, 70]),  # Bb
        (45, [57, 61, 64, 69]),  # A7
    ]
    lead_pattern = [74, None, 77, 76, 74, None, 72, 69, 70, None, 74, 72, 69, None, 67, 69]

    rng = np.random.default_rng(1987)
    for step in range(total_steps):
        pos = int(round(step * step_s * SR))
        bar = (step // 16) % len(chords)
        bass_midi, arp_notes = chords[bar]

        # 1. Fast SID-style 16th-note pulse arpeggio
        arp_midi = arp_notes[step % len(arp_notes)]
        duty = 0.20 + 0.15 * math.sin(step * 0.12)
        arp = synth_note(midi_to_hz(arp_midi), step_s * 1.15, lambda ph, d=duty: pulse_wave(ph, d), decay=11.0) * 0.28
        end = min(total_n, pos + len(arp))
        mix[pos:end] += arp[: end - pos]

        # 2. Driving octave bass on 8th notes
        if step % 2 == 0:
            oct_jump = 12 if (step % 4 == 2) else 0
            bass = synth_note(midi_to_hz(bass_midi - 12 + oct_jump), step_s * 1.9, saw_wave, decay=7.5) * 0.38
            end = min(total_n, pos + len(bass))
            mix[pos:end] += bass[: end - pos]

        # 3. Expressive vibrato lead on bars 2..7 & 10..15 etc.
        if (step // 16) % 4 >= 1:
            lm = lead_pattern[step % 16]
            if lm is not None:
                transpose = 2 if (bar == 2 or bar == 6) else 0
                lead = synth_note(
                    midi_to_hz(lm + transpose),
                    step_s * 2.1,
                    lambda ph: 0.65 * pulse_wave(ph, 0.42) + 0.35 * tri_wave(ph),
                    decay=4.2,
                    vibrato_hz=5.8,
                    vibrato_depth=0.009,
                ) * 0.34
                end = min(total_n, pos + len(lead))
                mix[pos:end] += lead[: end - pos]

        # 4. Crisp 16-bit kick/snare/hat pulse
        if step % 4 == 0:
            kn = int(0.08 * SR)
            kt = np.linspace(0.0, 0.08, kn, endpoint=False)
            kf = 140.0 * np.exp(-38.0 * kt) + 42.0
            kick = np.sin(2.0 * math.pi * np.cumsum(kf / SR)) * np.exp(-26.0 * kt) * 0.42
            end = min(total_n, pos + kn)
            mix[pos:end] += kick[: end - pos]
        if step % 8 == 4:
            sn = int(0.07 * SR)
            st = np.linspace(0.0, 0.07, sn, endpoint=False)
            snare = (rng.uniform(-1.0, 1.0, sn) * 0.7 + tri_wave(190.0 * st) * 0.3) * np.exp(-32.0 * st) * 0.25
            end = min(total_n, pos + sn)
            mix[pos:end] += snare[: end - pos]
        elif step % 2 == 1:
            hn = int(0.025 * SR)
            ht = np.linspace(0.0, 0.025, hn, endpoint=False)
            hat = rng.uniform(-1.0, 1.0, hn) * np.exp(-90.0 * ht) * 0.09
            end = min(total_n, pos + hn)
            mix[pos:end] += hat[: end - pos]

    return mix


def generate_cauldron_harvest() -> np.ndarray:
    """~22s triumphant major-key synth arpeggio loop for Bonus Wave & Sanctuary Lab."""
    bpm = 172.0
    step_s = 60.0 / bpm / 4.0
    total_steps = 256  # ~22.3s
    total_n = int(round(total_steps * step_s * SR))
    mix = np.zeros(total_n, dtype=np.float64)

    chords = [
        (48, [60, 64, 67, 72]),  # C
        (43, [55, 59, 62, 67]),  # G
        (45, [57, 60, 64, 69]),  # Am
        (41, [53, 57, 60, 65]),  # F
    ]
    for step in range(total_steps):
        pos = int(round(step * step_s * SR))
        bar = (step // 16) % len(chords)
        bass_m, arp = chords[bar]
        note = arp[(step + (step // 4)) % len(arp)]
        s1 = synth_note(midi_to_hz(note), step_s * 1.2, lambda ph: pulse_wave(ph, 0.33), decay=10.0) * 0.30
        end = min(total_n, pos + len(s1))
        mix[pos:end] += s1[: end - pos]
        if step % 2 == 0:
            b = synth_note(midi_to_hz(bass_m - 12 + (12 if step % 4 == 2 else 0)), step_s * 1.7, tri_wave, decay=6.0) * 0.36
            end = min(total_n, pos + len(b))
            mix[pos:end] += b[: end - pos]
        if step % 4 == 0:
            mel = arp[(step // 4) % len(arp)] + 12
            m = synth_note(midi_to_hz(mel), step_s * 3.0, saw_wave, decay=4.5, vibrato_hz=6.0, vibrato_depth=0.008) * 0.22
            end = min(total_n, pos + len(m))
            mix[pos:end] += m[: end - pos]
    return mix


def synth_sfx() -> dict[str, np.ndarray]:
    rng = np.random.default_rng(42)
    sfx: dict[str, np.ndarray] = {}

    # 1. orb_bounce
    t = np.linspace(0.0, 0.14, int(0.14 * SR), endpoint=False)
    f = 150.0 + 180.0 * np.exp(-26.0 * t)
    sfx["orb_bounce"] = (0.7 * tri_wave(np.cumsum(f / SR)) + 0.3 * np.sin(2 * math.pi * np.cumsum(f / SR))) * np.exp(-18.0 * t)

    # 2. laser_pulse
    t = np.linspace(0.0, 0.11, int(0.11 * SR), endpoint=False)
    f = 1280.0 * np.exp(-18.0 * t) + 220.0
    sfx["laser_pulse"] = (0.65 * pulse_wave(np.cumsum(f / SR), 0.28) + 0.35 * saw_wave(np.cumsum(f / SR))) * np.exp(-22.0 * t)

    # 3. spread_spray
    t = np.linspace(0.0, 0.18, int(0.18 * SR), endpoint=False)
    f1 = 980.0 * np.exp(-12.0 * t) + 260.0
    f2 = 1480.0 * np.exp(-14.0 * t) + 390.0
    sfx["spread_spray"] = (pulse_wave(np.cumsum(f1 / SR), 0.3) + 0.6 * saw_wave(np.cumsum(f2 / SR))) * np.exp(-16.0 * t)

    # 4. droplet_chime
    n = int(0.24 * SR)
    chime = np.zeros(n)
    for idx, midi in enumerate([76, 80, 83]):
        pos = int(idx * 0.045 * SR)
        part = synth_note(midi_to_hz(midi), 0.15, lambda ph: 0.7 * tri_wave(ph) + 0.3 * pulse_wave(ph, 0.5), decay=14.0)
        end = min(n, pos + len(part))
        chime[pos:end] += part[: end - pos]
    sfx["droplet_chime"] = chime

    # 5. droplet_shatter
    t = np.linspace(0.0, 0.12, int(0.12 * SR), endpoint=False)
    sfx["droplet_shatter"] = rng.uniform(-1.0, 1.0, len(t)) * np.exp(-34.0 * t) + 0.4 * tri_wave(280.0 * np.exp(-20 * t) * t) * np.exp(-28.0 * t)

    # 6. cauldron_bubble
    t = np.linspace(0.0, 0.22, int(0.22 * SR), endpoint=False)
    f = 240.0 + 360.0 * (1.0 - np.exp(-14.0 * t)) + 35.0 * np.sin(2 * math.pi * 24.0 * t)
    sfx["cauldron_bubble"] = np.sin(2.0 * math.pi * np.cumsum(f / SR)) * np.exp(-12.0 * t)

    # 7. paint_splash
    t = np.linspace(0.0, 0.24, int(0.24 * SR), endpoint=False)
    noise = rng.uniform(-1.0, 1.0, len(t)) * np.exp(-18.0 * t) * 0.55
    pop = synth_note(520.0, 0.16, tri_wave, decay=16.0)
    out = noise.copy()
    out[: len(pop)] += pop * 0.65
    sfx["paint_splash"] = out

    # 8. prism_pickup
    n = int(0.26 * SR)
    prism = np.zeros(n)
    for idx, midi in enumerate([79, 83, 86, 91]):
        pos = int(idx * 0.04 * SR)
        part = synth_note(midi_to_hz(midi), 0.12, lambda ph: pulse_wave(ph, 0.35), decay=16.0)
        end = min(n, pos + len(part))
        prism[pos:end] += part[: end - pos]
    sfx["prism_pickup"] = prism

    # 9. upgrade_claim
    n = int(0.42 * SR)
    fanfare = np.zeros(n)
    for idx, midi in enumerate([64, 68, 71, 76]):
        pos = int(idx * 0.075 * SR)
        part = synth_note(midi_to_hz(midi), 0.22, saw_wave, decay=8.5, vibrato_hz=5.5, vibrato_depth=0.008)
        end = min(n, pos + len(part))
        fanfare[pos:end] += part[: end - pos]
    sfx["upgrade_claim"] = fanfare

    # 10. smart_blast
    t = np.linspace(0.0, 0.52, int(0.52 * SR), endpoint=False)
    sub = np.sin(2.0 * math.pi * np.cumsum((180.0 * np.exp(-6.0 * t) + 38.0) / SR)) * np.exp(-5.0 * t)
    shimmer = pulse_wave(np.cumsum((420.0 + 700.0 * (1.0 - np.exp(-4.0 * t))) / SR), 0.22) * np.exp(-6.5 * t) * 0.4
    noise = rng.uniform(-1.0, 1.0, len(t)) * np.exp(-8.5 * t) * 0.45
    sfx["smart_blast"] = sub + shimmer + noise

    # 11. familiar_swoop
    t = np.linspace(0.0, 0.20, int(0.20 * SR), endpoint=False)
    f = 380.0 + 740.0 * np.sin(math.pi * (t / 0.20))
    sfx["familiar_swoop"] = (0.7 * tri_wave(np.cumsum(f / SR)) + 0.3 * pulse_wave(np.cumsum(f / SR), 0.4)) * np.exp(-10.0 * t)

    # 12. conduit_warp
    t = np.linspace(0.0, 0.40, int(0.40 * SR), endpoint=False)
    f = 220.0 + 620.0 * (t / 0.40) + 45.0 * np.sin(2 * math.pi * 18.0 * t)
    sfx["conduit_warp"] = (0.6 * saw_wave(np.cumsum(f / SR)) + 0.4 * tri_wave(np.cumsum(f * 1.5 / SR))) * np.exp(-5.0 * t)

    # 13. world_repaint
    n = int(0.75 * SR)
    wash = np.zeros(n)
    for idx, midi in enumerate([60, 64, 67, 71, 74, 79]):
        pos = int(idx * 0.055 * SR)
        part = synth_note(midi_to_hz(midi), 0.52, lambda ph: 0.5 * saw_wave(ph) + 0.5 * tri_wave(ph), decay=4.0, vibrato_hz=5.0, vibrato_depth=0.007)
        end = min(n, pos + len(part))
        wash[pos:end] += part[: end - pos]
    sfx["world_repaint"] = wash

    # 14. orb_hit
    t = np.linspace(0.0, 0.24, int(0.24 * SR), endpoint=False)
    f = 210.0 * np.exp(-10.0 * t) + 55.0
    sfx["orb_hit"] = (0.65 * saw_wave(np.cumsum(f / SR)) + 0.45 * rng.uniform(-1.0, 1.0, len(t))) * np.exp(-13.0 * t)

    # 15. ui_tap
    t = np.linspace(0.0, 0.055, int(0.055 * SR), endpoint=False)
    sfx["ui_tap"] = (0.6 * tri_wave(860.0 * t) + 0.4 * pulse_wave(1290.0 * t, 0.5)) * np.exp(-52.0 * t)

    return sfx


def main() -> None:
    print("Synthesizing chroma_overture.wav and cauldron_harvest.wav...")
    write_wav(MUSIC_DIR / "chroma_overture.wav", generate_chroma_overture(), target_peak_db=-6.0)
    write_wav(MUSIC_DIR / "cauldron_harvest.wav", generate_cauldron_harvest(), target_peak_db=-6.0)

    print("Synthesizing 15 SFX WAVs...")
    for name, data in synth_sfx().items():
        write_wav(SFX_DIR / f"{name}.wav", data, target_peak_db=-0.7)
    print("Audio generation complete.")


if __name__ == "__main__":
    main()
