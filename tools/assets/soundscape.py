#!/usr/bin/env python3
"""Synthesise the layers of a test recording from a score in TOML: soundscape.py score.toml --out FOLDER

length = 12.0                  seconds, before anything is cut out
seed = 7
[[voice]] [[room]] [[behind]]  one table for each sound; its layer becomes <score>.<layer>.wav
  kind, at, for, level         a name from KINDS, seconds, seconds, dB of its loudness (RMS)
  side                         -1 left to 1 right; a layer with a side becomes stereo
  hz                           the voice, the lower note of the horn, the bell or the whistle
  tones, noise                 a room: [[Hz, dB], ...] of its steady lines, and the dB of its air
[[cut]] at, drop               seconds taken out of every layer, so that the hum jumps there

Everything is computed: no recording, nobody's voice, no word of any language.
"""

import argparse
from pathlib import Path
import sys
import tomllib
import wave
import zlib

import numpy as np

RATE = 48_000
LAYERS = ("voice", "room", "behind")
SPLICE = 240  # 5 ms: a careful hand hides the click of a cut, never the jump of the hum
EDGE = 480  # 10 ms in which a sound comes and goes
STEP = 0.005  # seconds between two positions of the mouth
# The resonances of a throat (Hz) in seven open positions, and how wide each resonance is.
MOUTH = np.array([[730, 1190, 2540], [570, 940, 2410], [310, 2120, 2890], [360, 980, 2240],
                  [500, 1760, 2500], [420, 1500, 2350], [640, 1650, 2450]], float)
WIDTH = (80, 100, 140, 220)
PARTIALS = ((.5, .5, .5), (1, 1, .7), (1.19, .6, 1), (1.51, .35, 1.3), (2, .55, 1.6), (2.66, .3, 2.4), (3.01, .2, 3.2))


def shaped(rng, n, gain):
    """White noise whose spectrum is multiplied by gain(Hz)."""
    return np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) * gain(np.fft.rfftfreq(n, 1 / RATE)), n)


def band(low, high):
    return lambda f: 1 / (1 + (low / np.maximum(f, 1)) ** 4) / (1 + (f / high) ** 4)


def babble(rng, n, hz):
    """Syllables with pauses, a falling melody and moving resonances. The order of the vowels is pure chance."""
    seconds, now, tune = n / RATE, 0.0, 1.1
    keys, hiss = [(0.0, 0.0, tune, MOUTH[0])], []  # (second, loudness, melody, mouth); (second, length)
    while now < seconds:
        count = rng.integers(4, 10)
        for i in range(count):
            size = rng.uniform(.14, .26) * (1.6 if i == count - 1 else 1)
            soft = rng.random() < .5  # a soft syllable flows out of the last one, a hard one starts from silence
            start, end = now + (.015 if soft else rng.uniform(.03, .06)), now + size
            if not soft and rng.random() < .6:
                hiss.append((now - .03, rng.uniform(.07, .13)))
            high = 1.24 - .4 * i / count + rng.uniform(-.13, .13)
            mouth, load = MOUTH[rng.integers(len(MOUTH))], rng.uniform(.6, 1)
            keys += [(start, .35 if soft else .03, tune, mouth * (.8, 1.05, 1)), (start + .05, load, high, mouth),
                     (end - .04, load * .75, tune := high * rng.uniform(.82, 1.04), mouth),
                     (end, .35 if i < count - 1 else 0.0, tune * .99, mouth)]
            now = end
        now += rng.uniform(.25, .65)
        keys.append((now, 0.0, tune := 1.1, MOUTH[5]))
    grid = np.arange(0, seconds + STEP, STEP)
    when = [key[0] for key in keys]
    loud = np.interp(grid, when, [key[1] for key in keys])
    pitch = hz * np.interp(grid, when, [key[2] for key in keys]) * (1 + .012 * np.sin(2 * np.pi * 5.3 * grid))
    centres = [np.interp(grid, when, [key[3][i] for key in keys]) for i in range(3)] + [np.full(len(grid), 3500.0)]
    time = np.arange(n) / RATE
    turn = np.exp(2j * np.pi * np.cumsum(np.interp(time, grid, pitch)) / RATE)
    sound, wheel = np.zeros(n), np.ones(n, complex)
    for k in range(1, int(5000 / hz)):
        wheel *= turn
        gain = loud / k
        for centre, width in zip(centres, WIDTH):
            gain = gain * centre ** 2 / np.hypot(centre ** 2 - (k * pitch) ** 2, width * k * pitch)
        sound += np.interp(time, grid, gain) * wheel.imag
    air = shaped(rng, n, band(2800, 7000))
    breath = sum((np.exp(-((grid - at) / size * 2 - 1) ** 2 * 3) for at, size in hiss), np.zeros(len(grid)))
    return sound / sound.std() + .35 * np.interp(time, grid, breath) * air / air.std()


def room(rng, n, tones, noise):
    """Mains hum with its harmonics, a machine that runs, and air. Phases follow the seconds of the score."""
    time, air = np.arange(n) / RATE, shaped(rng, n, lambda f: 1 / (1 + f / 250) / (1 + (f / 5000) ** 4))
    lines = sum(10 ** (db / 20) * np.sqrt(2) * np.sin(2 * np.pi * (hz * time + rng.random())) for hz, db in tones)
    return lines + air / air.std() * 10 ** (noise / 20)


def horn(rng, n, hz):
    """Two notes, the second a third higher, heard from afar."""
    time = np.arange(n) / RATE
    note = np.where(time < .42 * n / RATE, hz, hz * 1.26) * (1 + .002 * np.sin(2 * np.pi * 4.1 * time))
    turn = 2 * np.pi * np.cumsum(note) / RATE
    swell = np.interp(time * RATE / n, (0, .06, .4, .42, .46, .85, 1), (0, 1, .9, .35, 1, .8, 0))
    return swell * sum(np.sin(k * turn) / k ** 1.3 for k in range(1, 9))


def wheels(rng, n):
    """Pairs of dull knocks over a low rolling."""
    knock, sound = np.zeros(n), shaped(rng, n, band(50, 160))
    for beat in np.arange(.05, n / RATE, .74):
        for at in (beat, beat + .17):
            knock[int(at * RATE):][:1] = rng.uniform(.8, 1)
    time = np.arange(RATE // 4) / RATE
    body = np.exp(-time / .035) * (np.sin(2 * np.pi * 96 * time) + .6 * np.sin(2 * np.pi * 231 * time))
    size = n + len(body)
    return .12 * sound / sound.std() + np.fft.irfft(np.fft.rfft(knock, size) * np.fft.rfft(body, size), size)[:n]


def bell(rng, n, hz):
    """A struck bell: partials that no string has, each dying at its own speed."""
    sound = np.zeros(n)
    for start in range(int(.02 * RATE), n, int(1.35 * RATE)):
        time = np.arange(n - start) / RATE
        for ratio, load, decay in PARTIALS:
            sound[start:] += load * np.exp(-time * decay * 1.8) * np.sin(2 * np.pi * hz * ratio * time)
    return sound


def whistle(rng, n, hz):
    """Steam through a small hole: it climbs, holds and falls back."""
    time, place = np.arange(n) / RATE, np.linspace(0, 1, n)
    climb = hz * np.interp(place, (0, .12, .8, 1), (.72, 1, 1.02, .8))
    flutter = shaped(rng, n, lambda f: (f < 30) / 1.0)
    turn = 2 * np.pi * np.cumsum(climb * (1 + .004 * flutter / flutter.std())) / RATE
    steam = shaped(rng, n, band(hz * .8, hz * 1.5))
    swell = np.interp(place, (0, .1, .8, 1), (0, 1, .9, 0)) * (1 + .15 * np.sin(2 * np.pi * 11 * time))
    return swell * (np.sin(turn) + .12 * np.sin(2 * turn) + .22 * steam / steam.std())


# kind: (generator, its own keys and what they are when the score is silent about them)
KINDS = {
    "babble": (babble, {"hz": 120.0}),
    "room": (room, {"tones": [[50.0, -40.0], [100.0, -44.0], [150.0, -50.0]], "noise": -62.0}),
    "horn": (horn, {"hz": 330.0}),
    "wheels": (wheels, {}),
    "bell": (bell, {"hz": 620.0}),
    "whistle": (whistle, {"hz": 2700.0}),
}
COMMON = {"kind", "at", "for", "level", "side"}


def number(value, name, low, high):
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not low <= value <= high:
        raise ValueError(f"{name} = {value!r}: expected a number from {low} to {high}")
    return value


def play(event, name, seed, length):
    """One sound of the score: its first sample and its samples, one column for each channel."""
    if event.get("kind") not in KINDS:
        raise ValueError(f"{name}: kind is one of {', '.join(KINDS)}")
    make, own = KINDS[event["kind"]]
    if extra := event.keys() - COMMON - own.keys():
        raise ValueError(f"{name}: unknown {', '.join(sorted(extra))}")
    at = number(event.get("at", 0), f"{name}: at", 0, length - .1)
    size = number(event.get("for", length - at), f"{name}: for", .1, round(length - at, 6))
    values = own | {key: event[key] for key in own.keys() & event.keys()}
    if "hz" in own:
        number(values["hz"], f"{name}: hz", 40, 8000)
    for hz, db in values.get("tones", ()):
        number(hz, f"{name}: tone", 20, 8000), number(db, f"{name}: tone", -120, 0)
    n = round(size * RATE)
    sound = make(np.random.default_rng([seed, zlib.crc32(name.encode())]), n, **values)
    if make is not room:  # a room is written in dB already
        level = number(event.get("level", -20), f"{name}: level", -90, 0)
        sound = sound / np.sqrt(np.mean(sound ** 2)) * 10 ** (level / 20)
    ramp = np.linspace(0, 1, EDGE)
    sound[:EDGE] *= ramp
    sound[-EDGE:] *= ramp[::-1]
    side = number(event.get("side", 0), f"{name}: side", -1, 1)
    return round(at * RATE), sound[:, None] * np.sqrt([(1 - side) / 2, (1 + side) / 2])


def cut(sound, at, drop):
    """Take [at, at + drop) out and join the ends so that nothing clicks."""
    half, fade = SPLICE // 2, np.linspace(0, 1, SPLICE)[:, None]
    joint = sound[at - half:at + half] * (1 - fade) + sound[at - half + drop:at + half + drop] * fade
    return np.concatenate([sound[:at - half], joint, sound[at + half + drop:]])


def render(score):
    """The layers the score names, as 16 bit samples, and where each sound lies in the finished recording."""
    if extra := score.keys() - {"length", "seed", "cut", *LAYERS}:
        raise ValueError(f"unknown {', '.join(sorted(extra))}")
    length, seed = number(score.get("length"), "length", .2, 600), number(score.get("seed", 0), "seed", 0, 2 ** 31)
    cuts = sorted((number(c.get("at"), "cut: at", .1, length), number(c.get("drop"), "cut: drop", .02, length))
                  for c in score.get("cut", ()))
    if any(a + d + .1 > b for (a, d), b in zip(cuts, [at for at, _ in cuts[1:]] + [length])):
        raise ValueError("cut: two cuts touch, or one runs over the end")
    layers, places = {}, []
    for layer in (layer for layer in LAYERS if layer in score):
        whole = np.zeros((round(length * RATE), 2))
        for i, event in enumerate(score[layer]):
            start, sound = play(event, f"{layer}[{i}]", int(seed), length)
            whole[start:start + len(sound)] += sound
            ends = [t / RATE - sum(min(d, max(0, t / RATE - a)) for a, d in cuts) for t in (start, start + len(sound))]
            places.append((layer, event["kind"], *ends))
        for at, drop in reversed(cuts):
            whole = cut(whole, round(at * RATE), round(drop * RATE))
        if not any("side" in event for event in score[layer]):
            whole = whole[:, :1] * np.sqrt(2)
        if np.abs(whole).max() >= 1:
            raise ValueError(f"{layer}: too loud, lower its levels")
        layers[layer] = np.round(whole * 32767).astype("<i2")
    return layers, places


def save(path, samples):
    with wave.open(str(path), "wb") as out:
        out.setparams((samples.shape[1], 2, RATE, len(samples), "NONE", "NONE"))
        out.writeframes(samples.tobytes())


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("score", type=Path)
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    try:
        layers, places = render(tomllib.loads(args.score.read_text("utf-8")))
        args.out.mkdir(parents=True, exist_ok=True)
        for layer, samples in layers.items():
            save(args.out / f"{args.score.stem}.{layer}.wav", samples)
    except (OSError, TypeError, ValueError, AttributeError) as wrong:
        sys.exit(f"{args.score}: {wrong}")
    for layer, kind, start, end in places:
        print(f"{layer:7}{kind:8}{start:8.3f} {end:8.3f}")


if __name__ == "__main__":
    main()
