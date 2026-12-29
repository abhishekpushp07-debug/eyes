#!/usr/bin/env python3
"""Turn the layers of a recording into a sound bench: the note, the layers in one file, a picture of each, the facts.

soundprint.py voice.wav room.wav behind.wav --out <title>/assets/audio/bench/e1/yard      "-" for a missing layer

Writes the files below, or nothing at all: what the bench would claim and the sound does not hold is refused. A title
keeps the note in assets/audio/voice/e1/ and the pictures in assets/img/e1/, so they go there; outside of a title all
lie side by side. The hum and the pictures are taken from the decoded file, as the phone will play it. Requires ffmpeg
with libopus.

yard.ogg          the plain voice note, mono: the bench as it opens, on one loudspeaker. A title knows only this name
yard-layers.ogg   Opus 5.0 in the order left, right, centre, back left, back right: voice on 0 and 1, room on 2, behind
                  on 3 and 4. A decoder that gives the raw order of the file has the centre before the right.
yard-<layer>.webp an alpha mask, 1 column for 20 ms, rows of 2000 columns and 128 pixels under each other. In a row from
                  the top: 32 pixels of wave, 94 of pitch from 8 kHz down to 40 Hz on the scale of the ear, 2 empty
yard-layers.bench.json
                  {"lengthMs", "channels", "sum", "note", "breaks",
                   "layers": [{"kind", "left", "right", "picture", "sum", "sides": [{"from", "to", "side"}]}]}
                  SHA-256 sums, "note" is the note's; breaks are the ms at which the hum of the room does not run on;
                  sides say from which ms to which one side of a layer is clearly the louder one
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

import numpy as np
from PIL import Image

RATE = 48_000
FRAME = 960  # 20 ms: a column of the picture and a packet of the file
SHORTEST, LONGEST = 1, 600  # seconds
# Opus 5.0 is the smallest layout above stereo that Android asks of every phone (compatibility definition, 5.1.3).
# Its pairs are left + right and back left + back right: no two layers ever share one.
PLACES = {"voice": (0, 1), "room": (2, 2), "behind": (3, 4)}
CHANNELS = 5
# Mapping family, bits a second. Constant: with a variable rate libopus spends up to 570 kbps on a silent channel.
# Family 1 is named on purpose: left to itself ffmpeg 6.1 puts the last three channels of 5.0 in each other's place.
LAYOUTS = {1: ("mono", 0, 40_000), CHANNELS: ("5.0", 1, 80_000)}
ACROSS = .5  # what the other ear gets of a voice on one side, as in LayerMix.kt

COLUMNS, WAVE, PITCH, FOOT = 2000, 32, 94, 2  # a row of the picture: columns, height of wave, pitch and empty foot
LOWEST, HIGHEST = 40, 8000  # Hz
# Low tones get long windows, quick ones short windows: samples taken together, window, from Hz, to Hz.
WINDOWS = ((8, 1024, 0, 300), (8, 512, 300, 900), (2, 1024, 900, 9000))
DEPTH = 34  # dB between the brightest and the darkest mark of a picture
SHADES = (15, 7, 3)  # steps from clear to full: the finest that keeps a picture under HEAVY bytes
HEAVY = 300_000

LEAK = -40  # dB, the loudest trace of the voice another layer may carry
HEAR = 16_000  # samples a second, enough for a voice
WORD, WHOLE = 6144, 8192  # samples: 384 ms of the voice, looked for in 512 ms of another channel
EARLY, LATE = 160, 800  # samples: a trace comes up to 10 ms before the voice and up to 50 ms after it
# How far a trace stands out of chance. Two synthetic voices came to 12.1 at most in 412 honest recordings, nine words
# of 0.3 s in ten to 11 or more. In between it has to stand out more than the voice of any other moment in its place.
SURE, SURER, SUREST = 7, 1.6, 14
SLOW = 3000  # samples a second, enough for a hum
STEP = SLOW // 200  # 5 ms
SPAN = 32  # steps, 160 ms: eight turns of the mains, so that its harmonics do not disturb each other
CALM = 101  # steps, half a second: what lies over the hum for less than half of it is not heard
JUMP = .12  # 0 for a hum that runs on, 1 for a quarter turn, 2 for a half
NEAR = .040  # seconds
ALIKE = 4  # dB between the same line of one room in two recordings
GRAIN = 100  # ms, how finely a side is told
LOUDER, FAINT = 3, -40  # dB: one side over the other before it is told, and under the loudest moment when nothing is
PAUSE = 1000  # ms that somebody may be silent and still stand where he stood


class Refused(ValueError):
    pass


def run(*args, data=None, into=subprocess.DEVNULL):
    done = subprocess.run(["ffmpeg", "-nostdin", "-v", "error", *args], input=data, stdout=into, stderr=subprocess.PIPE)
    if done.returncode:
        raise Refused(f"ffmpeg: {done.stderr.decode(errors='replace').strip()[:300]}")


def read(path):
    """Samples as 16 bit, one column a channel, whatever the file was. They stay on the disk: ten minutes are large."""
    with tempfile.TemporaryFile() as wav:
        run("-protocol_whitelist", "file,pipe", "-i", f"file:{path}", "-map", "0:a:0", "-ar", str(RATE),
            "-c:a", "pcm_s16le", "-fflags", "+bitexact", "-f", "wav", "pipe:1", into=wav)
        size = wav.tell()
        wav.seek(0)
        head = wav.read(200)
        channels, start = int.from_bytes(head[22:24], "little"), head.index(b"data") + 8
        if size - start < 2 * channels:
            raise Refused(f"{path}: there is no sound in it")
        return np.memmap(wav, "<i2", "r", start, ((size - start) // (2 * channels), channels))


def gather(paths):
    """The samples of the shipped file, each layer in its places, and which places each layer really uses."""
    sounds = {layer: read(path) for layer, path in paths.items()}
    lengths = {layer: len(sound) for layer, sound in sounds.items()}
    if max(lengths.values()) - min(lengths.values()) >= RATE // 1000:
        told = ", ".join(f"{layer} {n / RATE:.3f} s" for layer, n in lengths.items())
        raise Refused(f"the layers are not equally long: {told}")
    n = min(lengths.values()) // 48 * 48  # whole milliseconds, so that every reader counts the same columns
    if not SHORTEST * RATE <= n <= LONGEST * RATE:
        raise Refused(f"{n / RATE:.3f} s: a bench is {SHORTEST} s to {LONGEST} s long")
    whole, used = np.zeros((n, CHANNELS), "<i2"), {}
    for layer, sound in sounds.items():
        left, right = PLACES[layer]
        if sound.shape[1] > 1 + (left != right):
            raise Refused(f"{layer}: {sound.shape[1]} channels, expected {'one or two' if left != right else 'one'}")
        if not sound.any():
            raise Refused(f"{layer}: there is no sound in it; leave the layer out with -")
        # A layer without sides fills both places of its pair: alike, they cost the file nothing.
        whole[:, left], whole[:, right] = sound[:n, 0], sound[:n, -1]
        used[layer] = (left, right if sound.shape[1] == 2 else left)
    return whole, used


def together(whole, used):
    """The plain note: every layer whole, the two sides of a layer as one loudspeaker gives both ears."""
    note = np.zeros(len(whole), np.float32)
    for left, right in used.values():
        sides = whole[:, left].astype(np.float32)
        note += sides if left == right else (sides + whole[:, right]) * ((1 + ACROSS) / 2)
    if (loudest := peaks(note)) > 32767:
        raise Refused(f"together the layers are {20 * np.log10(loudest / 32767):.1f} dB too loud: turn them all down")
    return note.round().astype("<i2")[:, None]


def encode(whole, target):
    layout, family, rate = LAYOUTS[whole.shape[1]]
    # "lowdelay" keeps to the half of Opus that follows the wave itself, so the hum keeps its phase.
    run("-f", "s16le", "-ar", str(RATE), "-ch_layout", layout, "-i", "pipe:0", "-c:a", "libopus", "-mapping_family",
        str(family), "-application", "lowdelay", "-b:a", str(rate), "-vbr", "off", "-frame_duration", "20",
        "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", "-f", "ogg", "-y", str(target),
        data=whole.data)
    heard = read(target)
    if heard.shape != whole.shape:
        raise Refused(f"the file holds {heard.shape} samples instead of {whole.shape}")
    return heard


def slower(sound, times):
    return sound[:len(sound) // times * times].reshape(-1, times).mean(1)


def frames(sound, size, hop):
    """Spectra of 16 bit samples, a thousand at a time. A steady tone reads as its loudness (RMS), 1 is full scale."""
    window = np.hanning(size).astype(np.float32) * (8 ** .5 / size / 32768)
    for first in range(0, max(1, len(sound) - size + 1), hop * 1000):
        part = sound[first:first + hop * 999 + size]
        yield np.fft.rfft(np.lib.stride_tricks.sliding_window_view(part, size)[::hop] * window, axis=1)


def ear(hz):
    """Place of a tone on the scale of the ear (ERB, Glasberg and Moore 1990)."""
    return 21.4 * np.log10(1 + .00437 * np.asarray(hz, float))


def windows(sound):
    padded = np.pad(slower(sound.astype(np.float32), RATE // HEAR), (WORD, WHOLE))
    return np.lib.stride_tricks.sliding_window_view(padded, WHOLE)[::WORD // 4]


def trace(voice, other):
    """The voice inside another channel: its level in dB on the whole, and (level, how sure, second) of each word."""
    side = (WHOLE - WORD - EARLY - LATE) // 2
    first, lags = side + EARLY, np.arange(-EARLY, LATE)
    word = np.pad(np.sin(np.pi * np.arange(WORD) / WORD), (first, side + LATE)).astype(np.float32)
    wide = np.interp(np.arange(WHOLE), (0, side, WHOLE - side, WHOLE), (0, 1, 1, 0)).astype(np.float32)
    ours, others = windows(voice), windows(other)
    usual, words, met, own = np.square(voice, dtype=np.float32).mean() + 1e-9, [], 0, 0
    for i in range(0, len(ours), 256):
        part = ours[i:i + 256]
        a, b, all_ = (np.fft.rfft(x) for x in (part * word, others[i:i + 256] * wide, part * wide))
        # Weighed so that the other channel is equally loud at every pitch: a trace counts where it cannot be hidden.
        sums = np.cumsum(np.pad(np.abs(b) ** 2, ((0, 0), (5, 4)), "edge"), 1, dtype=float)
        weight = ((sums[:, 9:] - sums[:, :-9]) / 9 + WHOLE / 12) ** -.5
        share = 2 / WHOLE * (a.conj() * all_ * weight ** 2).real.sum(1).clip(1e-6)
        a, b = a * weight, b * weight
        alike = np.fft.irfft(a.conj() * b)[:, lags]
        squares = (np.fft.rfft(np.fft.irfft(x) ** 2) for x in (a, b))
        chance = np.fft.irfft(next(squares).conj() * next(squares))[:, lags]
        sure = np.abs(alike) / np.sqrt(chance.clip(0) + 1e-9)
        best = np.arange(len(part)), sure.argmax(1)
        soft = np.sqrt(np.minimum(1, np.square(part[:, first:first + WORD]).mean(1) / usual))
        at = (np.arange(i, i + len(part)) * (WORD // 4) + first - WORD // 2) / HEAR
        words += zip(20 * np.log10(np.abs(alike[best]) / share * soft + 1e-9), sure[best], at)
        met, own = met + alike.sum(0), own + share.sum()
    return 20 * np.log10(np.abs(met).max() / own + 1e-9), words


def lines(hum):
    """The steady tones of a room: [(Hz, dB)], the strongest first. The quiet quarter of the time tells: no bell."""
    size = min(2 * SLOW, len(hum))
    power = np.concatenate([np.abs(part) ** 2 for part in frames(hum, size, SLOW // 2)])
    level, hz = 10 * np.log10(np.quantile(power, .25, 0) + 1e-14), SLOW / size
    found, reach = [], int(12 / hz)
    for i in range(int(LOWEST / hz), int(1000 / hz)):
        if level[i] == level[i - 2:i + 3].max() and level[i] > np.median(level[max(0, i - reach):i + reach]) + 15:
            a, b, c = level[i - 1:i + 2]
            found.append((float(i + (a - c) / (2 * (a - 2 * b + c))) * hz, float(b)))
    found.sort(key=lambda line: -line[1])
    return [line for line in found[:8] if line[1] > found[0][1] - 24]


def running(what, values, size):
    """The mean or the median of so many values around each."""
    return what(np.lib.stride_tricks.sliding_window_view(np.pad(values, (size // 2, (size - 1) // 2), "edge"), size), 1)


def steady(hum, hz):
    """One tone at each step, as it is and without what passes over it, and how loud it is as a rule."""
    n = len(hum) // STEP
    turned = hum[:n * STEP] * np.exp(-2j * np.pi * hz / SLOW * np.arange(n * STEP))
    short = running(np.mean, turned.reshape(n, STEP).mean(1), 8)
    calm = running(np.median, short.real, CALM) + 1j * running(np.median, short.imag, CALM)
    return short, calm, np.median(np.abs(calm)) + 1e-9


def jumps(short, calm, usual):
    """How far a tone jumps at each step, and how far it can be trusted there: 1, less under something louder."""
    louder = np.minimum(np.abs(short - calm), 3 * usual) ** 2 + np.maximum(np.abs(calm) - usual, 0) ** 2
    trust = 1 / (1 + 10 * running(np.mean, louder, 2 * SPAN) / usual ** 2)
    mean = np.convolve(calm, np.ones(SPAN) / SPAN, "valid")
    before, after = mean[:-SPAN], mean[SPAN:]
    far = np.abs(after - before) ** 2 / (np.abs(after) ** 2 + np.abs(before) ** 2 + usual ** 2 / 100)
    return far, trust[SPAN:SPAN + len(far)]


def breaks(hum, tones):
    """Seconds at which the steady tones of a room do not run on."""
    n = len(hum) // STEP
    if n <= 2 * SPAN or not tones:
        return []
    weight = np.array([10 ** (level / 20) for _, level in tones])
    all_, sure, trusted = np.zeros((3, n - 2 * SPAN + 1))
    for (hz, _), part in zip(tones, weight / weight.sum()):
        far, trust = jumps(*steady(hum, hz))
        all_, sure, trusted = all_ + far * part, sure + far * trust * part, trusted + trust * part
    sure, found = sure / np.maximum(trusted, .4), []
    while sure.max() >= JUMP:
        i = max(0, int(sure.argmax()) - SPAN // 2)
        i += int(all_[i:i + SPAN].argmax())  # the trust has holes of its own: it tells whether, not where
        found.append((i + SPAN) * STEP / SLOW)
        sure[max(0, i - 3 * SPAN // 2):i + 3 * SPAN // 2] = 0
    return sorted(found)


def unlike(one, two):
    """Why the hum of two rooms is not the same, or nothing."""
    tones = lines(one), lines(two)
    if not all(tones):
        return "one of them has no hum to compare"
    pitches = [hz for found in tones for hz, level in found if level > found[0][1] - 20]
    gaps = [20 * np.log10(steady(one, hz)[2] / steady(two, hz)[2]) for hz in pitches]
    gaps = np.abs(gaps - np.median(gaps))  # one recorder stood closer, or was turned up
    if gaps.max() > ALIKE:
        return f"the tone at {pitches[gaps.argmax()]:.1f} Hz is {gaps.max():.1f} dB off"
    return None


def wave(sides, loudest):
    """Height of the wave in 20 ms: a bright core for what is loud on the whole, a soft edge for the peaks."""
    parts = np.pad(sides, ((0, -len(sides) % FRAME), (0, 0))).reshape(-1, FRAME * sides.shape[1])
    place = np.abs(np.arange(WAVE) - (WAVE - 1) / 2)[:, None]
    height = lambda value: (value / loudest) ** .65 * (WAVE / 2 - 1)
    mean = np.einsum("ij,ij->i", parts, parts, dtype=np.float64) / parts.shape[1]
    peak, core = height(peaks(parts, 1)), height(np.sqrt(mean) * 1.4)
    cover = lambda size: np.clip(size - place + .5, 0, 1) * (size > .15)
    return .45 * cover(peak) + .55 * cover(np.minimum(core, peak))


def peaks(samples, axis=None):
    return np.maximum(samples.max(axis).astype(float), -samples.min(axis).astype(float))


def pitch(sides):
    """Loudness of each tone of the scale in each 20 ms, 0 to 1, the highest tone first."""
    count, scale = -(-len(sides) // FRAME), np.linspace(ear(LOWEST), ear(HIGHEST), PITCH + 1)
    edge = (10 ** (scale / 21.4) - 1) / .00437
    middle = (edge[1:] + edge[:-1]) / 2
    power = np.zeros((PITCH, count), np.float32)
    for times, size, low, high in WINDOWS:
        rows = np.flatnonzero((middle >= low) & (middle < high))
        step = RATE / times / size
        width = np.maximum(np.diff(edge)[rows], step)[:, None]
        weight = np.clip(1 - np.abs(np.arange(size // 2 + 1) * step - middle[rows, None]) / width, 0, None).T
        for side in sides.T:
            padded, first = np.pad(side, ((size * times - FRAME) // 2, size * times + FRAME)), 0
            for part in frames(slower(padded, times), size, FRAME // times):
                part = part[:count - first]
                power[rows, first:first + len(part)] += (np.abs(part) ** 2 @ weight).T.astype(np.float32)
                first += len(part)
    level = 10 * np.log10(power + 1e-12)
    beside = np.pad(level, ((1, 1), (0, 0)), "edge")
    level -= np.maximum(np.maximum(beside[:-2], beside[2:]) - level, 0)  # a line is thin: its flanks step back
    return np.clip((level - np.percentile(level.max(0), 99)) / DEPTH + 1, 0, 1)[::-1]


def picture(sides, loudest, gaps=()):
    """An alpha mask, 0 to 1: rows of 2000 columns, each the wave above and the pitch below."""
    tones = pitch(sides)
    for gap in gaps:  # the hum breaks to the eye where it was measured to break
        middle = int(gap * RATE) // FRAME
        tones[:, max(0, middle - 2):middle + 3] = 0
    whole = np.concatenate([wave(sides, loudest), tones])
    whole = np.pad(whole, ((0, FOOT), (0, -whole.shape[1] % COLUMNS)))
    return np.concatenate(np.split(whole, whole.shape[1] // COLUMNS, 1))


def paint(mask, target):
    white = Image.new("L", mask.shape[::-1], 255)
    for shades in SHADES:
        alpha = Image.fromarray((mask * shades).round().astype(np.uint8) * (255 // shades))
        Image.merge("RGBA", (white, white, white, alpha)).save(target, "WEBP", lossless=True, quality=60, method=4)
        if target.stat().st_size <= HEAVY:
            return
    raise Refused(f"{target.name}: its picture is over {HEAVY} bytes; the layer is one long noise")


def leak(voice, other):
    """The voice inside another channel, in dB on the whole, and (level, second) of a word above LEAK, if one is."""
    whole, words = trace(voice, other)
    words = [word for word in words if word[0] > LEAK and word[1] > SURE]
    limit = SUREST
    if words and max(sure for _, sure, _ in words) <= SUREST:
        parts = int(np.clip(120 * RATE / len(voice), 2, 12)) + 1  # two minutes of other moments
        moved = (trace(np.roll(voice, len(voice) * part // parts), other)[1] for part in range(1, parts))
        limit = SURER * max((sure for more in moved for level, sure, _ in more if level > LEAK), default=0)
    return whole, max(((level, at) for level, sure, at in words if sure > limit), default=None)


def apart(whole, used):
    """Refuse a layer that carries the voice, be it one word. Gives back the traces on the whole in dB."""
    # Measured before the encoder: Opus keeps the loudness of a faint trace but not its phase, and hides it from us.
    pairs = [(layer, whole[:, side], whole[:, place]) for layer in used if layer != "voice"
             for side in sorted(set(used.get("voice", ()))) for place in sorted(set(used[layer]))]
    traces = {}
    with ThreadPoolExecutor() as pool:
        for (layer, *_), (level, word) in zip(pairs, pool.map(lambda pair: leak(*pair[1:]), pairs)):
            if word:
                raise Refused(f"{layer}: at {word[1]:.1f} s the voice is in it at {word[0]:.0f} dB, at most {LEAK} dB "
                              "is allowed")
            traces[layer] = max(level, traces.get(layer, level))
    return traces


def claims(room, cuts, others):
    """Measure the hum and refuse what it does not hold. Gives back its tones and its breaks."""
    hum = slower(room, RATE // SLOW)
    tones = lines(hum)
    found = breaks(hum, tones)
    told = ", ".join(f"{at:.3f}" for at in found) or "no place"
    for at in cuts:
        if not any(abs(at - one) <= NEAR for one in found):
            raise Refused(f"--cut {at:.3f}: the hum does not break there; it breaks at {told}")
    for other in others:
        heard = read(other)
        if heard.shape[1] == CHANNELS:
            heard = heard[:, PLACES["room"][:1]]
        if why := unlike(hum, slower(heard.mean(1), RATE // SLOW)):
            raise Refused(f"--same-room {other}: {why}")
    return tones, found


def sides(sound):
    """Where one side of a layer is clearly the louder: whoever writes the side of a voice by hand can swap the two."""
    if sound.shape[1] < 2:
        return []
    size = RATE // 1000 * GRAIN
    power = (sound[:len(sound) // size * size].astype(np.float32) ** 2).reshape(-1, size, 2).mean(1) + 1
    lean = 10 * np.log10(power[:, 0] / power[:, 1])
    louder = np.sign(lean) * (abs(lean) >= LOUDER) * (power.max(1) >= power.max() * 10 ** (FAINT / 10))
    edges = np.flatnonzero(np.diff(louder, prepend=0, append=0)).tolist()
    told = []
    for first, last in zip(edges, edges[1:]):
        if not louder[first]:
            continue
        side = "LEFT" if louder[first] > 0 else "RIGHT"
        if told and told[-1]["side"] == side and first * GRAIN - told[-1]["to"] <= PAUSE:
            told[-1]["to"] = last * GRAIN
        else:
            told.append({"from": first * GRAIN, "to": last * GRAIN, "side": side})
    return told


def road(out, made):
    """Where a file goes: where a title keeps its kind, or beside the bench outside of a title."""
    kind = "img" if made.suffix == ".webp" else "audio/voice" if made.stem == out.name else "audio/bench"
    return Path(re.sub(r"audio/bench(?=/e\d+$)", kind, out.parent.as_posix())) / made.name


def export(paths, out, cuts=(), others=()):
    if not re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", out.name):
        raise Refused(f"{out.name}: an asset is named in lower case, digits and -")
    whole, used = gather(paths)
    plain, traces = together(whole, used), apart(whole, used)
    with tempfile.TemporaryDirectory(dir=out.parent) as folder:
        sound, note = Path(folder) / f"{out.name}-layers.ogg", Path(folder) / f"{out.name}.ogg"
        with ThreadPoolExecutor() as pool:
            _, heard = pool.map(encode, (plain, whole), (note, sound))
        for layer, places in used.items():
            meant = whole[:, places].astype(np.float32)
            if ((heard[:, places] - meant) ** 2).mean() > (meant ** 2).mean() / 4:
                raise Refused(f"{layer}: the encoder did not put it on the channels {places}")
        tones, found = claims(heard[:, PLACES["room"][0]], cuts, others)
        loudest = peaks(heard)
        with ThreadPoolExecutor() as pool:
            masks = pool.map(lambda layer: picture(heard[:, sorted(set(used[layer]))], loudest,
                                                   found if layer == "room" else ()), used)
            layers = []
            for (layer, (left, right)), mask in zip(used.items(), masks):
                image = Path(folder) / f"{out.name}-{layer}.webp"
                paint(mask, image)
                layers.append({"kind": layer.upper(), "left": left, "right": right, "picture": image.stem,
                               "sum": digest(image), "sides": sides(heard[:, sorted({left, right})])})
        facts = {"lengthMs": len(heard) // (RATE // 1000), "channels": CHANNELS, "sum": digest(sound),
                 "note": digest(note), "breaks": [round(at * 1000) for at in found], "layers": layers}
        written = json.dumps(facts, separators=(",", ":")) + "\n"
        (Path(folder) / f"{out.name}-layers.bench.json").write_text(written, "utf-8")
        for made in sorted(Path(folder).iterdir(), key=lambda file: file.suffix, reverse=True):  # the sums come last
            road(out, made).parent.mkdir(parents=True, exist_ok=True)
            os.replace(made, road(out, made))
    return facts, traces, tones, found


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for layer in PLACES:
        parser.add_argument(layer)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--cut", type=float, action="append", default=[], metavar="SECOND", help="the hum breaks here")
    parser.add_argument("--same-room", type=Path, action="append", default=[], metavar="OGG", help="it has this hum")
    args = parser.parse_args()
    paths = {layer: Path(getattr(args, layer)) for layer in PLACES if getattr(args, layer) != "-"}
    try:
        if not paths:
            raise Refused("no layer")
        facts, traces, tones, found = export(paths, args.out, args.cut, args.same_room)
    except (OSError, ValueError) as wrong:
        sys.exit(f"refused: {wrong}")
    print(f"{args.out}: {facts['lengthMs'] / 1000:.3f} s")
    for layer, level in traces.items():
        print(f"  voice inside {layer}: {level:.0f} dB")
    for layer in facts["layers"]:
        if layer["sides"]:
            told = (f"{one['side']} {one['from'] / 1000:.1f} to {one['to'] / 1000:.1f}" for one in layer["sides"])
            print(f"  louder side of {layer['kind']}: " + ", ".join(told))
    print("  hum: " + (", ".join(f"{hz:.1f} Hz {level:.0f} dB" for hz, level in tones) or "none"))
    print("  breaks: " + (", ".join(f"{at:.3f}" for at in found) or "none"))


if __name__ == "__main__":
    main()
