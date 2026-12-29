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
                   "layers": [{"kind", "left", "right", "picture", "sum"}]}
                  SHA-256 sums, "note" is the note's; breaks are the ms at which the hum of the room does not run on
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
import hashlib
from itertools import product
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
SLOW = 3000  # samples a second, enough for a hum
STEP = SLOW // 200  # 5 ms
SPAN = 32  # steps, 160 ms: eight turns of the mains, so that its harmonics do not disturb each other
JUMP = .12  # 0 for a hum that runs on, 1 for a quarter turn, 2 for a half
NEAR = .040  # seconds
ALIKE = 4  # dB between the same line of one room in two recordings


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


def trace(voice, other):
    """How loud the voice is inside another channel, in dB of the voice."""
    size = 2048
    zone = np.flatnonzero(np.diff(ear(np.fft.rfftfreq(size, 1 / RATE)).astype(int), prepend=-1))
    ours, both = np.zeros((2, len(zone)), complex)
    for a, b in zip(frames(voice, size, size), frames(other, size, size)):
        quiet = 1 / (np.add.reduceat(np.abs(b) ** 2, zone, 1) + 1e-11)  # a trace counts where the layer cannot hide it
        ours += (np.add.reduceat(np.abs(a) ** 2, zone, 1) * quiet).sum(0)
        both += (np.add.reduceat(a.conj() * b, zone, 1) * quiet).sum(0)
    share = (np.abs(both) ** 2 / (ours.real + 1e-20)).sum() / (ours.real.sum() + 1e-20)
    return 10 * np.log10(share + 1e-12)


def lines(hum):
    """The steady tones of a room: [(Hz, dB)], the strongest first."""
    size = min(2 * SLOW, len(hum))
    power, count = 0, 0
    for part in frames(hum, size, SLOW // 2):
        power, count = power + (np.abs(part) ** 2).sum(0), count + len(part)
    level, hz = 10 * np.log10(power / count + 1e-14), SLOW / size
    found, reach = [], int(12 / hz)
    for i in range(int(LOWEST / hz), int(1000 / hz)):
        if level[i] == level[i - 2:i + 3].max() and level[i] > np.median(level[max(0, i - reach):i + reach]) + 15:
            a, b, c = level[i - 1:i + 2]
            found.append((float(i + (a - c) / (2 * (a - 2 * b + c))) * hz, float(b)))
    found.sort(key=lambda line: -line[1])
    return [line for line in found[:8] if line[1] > found[0][1] - 24]


def breaks(hum, tones):
    """Seconds at which the steady tones of a room do not run on."""
    n = len(hum) // STEP
    if n <= 2 * SPAN or not tones:
        return []
    jump, time = np.zeros(n - 2 * SPAN + 1), np.arange(n * STEP) / SLOW
    weight = np.array([10 ** (level / 20) for _, level in tones])
    for (hz, _), part in zip(tones, weight / weight.sum()):
        turned = (hum[:n * STEP] * np.exp(-2j * np.pi * hz * time)).reshape(n, STEP).sum(1)
        whole = np.concatenate([[0], np.cumsum(turned)])
        mean = whole[SPAN:] - whole[:-SPAN]
        before, after = mean[:-SPAN], mean[SPAN:]
        drift = np.exp(-1j * np.angle(np.sum(after * before.conj() / (np.abs(after * before) + 1e-12))))
        jump += np.abs(after * drift - before) ** 2 / (np.abs(after) ** 2 + np.abs(before) ** 2 + 1e-12) * part
    found = []
    while jump.max() >= JUMP:
        i = int(jump.argmax())
        found.append((i + SPAN) * STEP / SLOW)
        jump[max(0, i - SPAN):i + SPAN] = 0
    return sorted(found)


def unlike(one, two):
    """Why two rooms are not the same, or nothing."""
    if not one or not two:
        return "one of them has no hum to compare"
    gaps = []
    for mine, other in ((one, two), (two, one)):
        for hz, level in mine:
            near = [line[1] for line in other if abs(line[0] - hz) < max(.5, hz / 100)]
            if near:
                gaps.append((hz, level - near[0] if mine is one else near[0] - level))
            elif level > mine[0][1] - 20:
                return f"only one of them has a tone at {hz:.1f} Hz"
    louder = np.median([gap for _, gap in gaps])  # one recorder stood closer, or was turned up
    hz, gap = max(gaps, key=lambda line: abs(line[1] - louder))
    return f"the tone at {hz:.1f} Hz is {abs(gap - louder):.1f} dB off" if abs(gap - louder) > ALIKE else None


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


def apart(given, heard, used):
    """Refuse a layer that carries the voice. Gives back the traces in dB."""
    # Opus keeps the loudness of a faint trace but not its phase, so the input is measured as well as the output.
    traces = {}
    for layer in [layer for layer in used if layer != "voice"]:
        for side, place, sound in product(sorted(set(used.get("voice", ()))), sorted(set(used[layer])), (given, heard)):
            voice, other = sound[:, side], sound[:, place]
            level = trace(voice, other)
            traces[layer] = max(level, traces.get(layer, level))
            if level > LEAK and level > 6 + max(trace(voice[:-late], other[late:]) for late in (RATE // 3, RATE // 2)):
                raise Refused(f"{layer}: the voice is in it at {level:.1f} dB, at most {LEAK} dB is allowed")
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
        if why := unlike(tones, lines(slower(heard.mean(1), RATE // SLOW))):
            raise Refused(f"--same-room {other}: {why}")
    return tones, found


def road(out, made):
    """Where a file goes: where a title keeps its kind, or beside the bench outside of a title."""
    kind = "img" if made.suffix == ".webp" else "audio/voice" if made.stem == out.name else "audio/bench"
    return Path(re.sub(r"audio/bench(?=/e\d+$)", kind, out.parent.as_posix())) / made.name


def export(paths, out, cuts=(), others=()):
    if not re.fullmatch(r"[a-z0-9]+(-[a-z0-9]+)*", out.name):
        raise Refused(f"{out.name}: an asset is named in lower case, digits and -")
    whole, used = gather(paths)
    plain = together(whole, used)
    with tempfile.TemporaryDirectory(dir=out.parent) as folder:
        sound, note = Path(folder) / f"{out.name}-layers.ogg", Path(folder) / f"{out.name}.ogg"
        encode(plain, note)
        heard = encode(whole, sound)
        for layer, places in used.items():
            meant = whole[:, places].astype(np.float32)
            if ((heard[:, places] - meant) ** 2).mean() > (meant ** 2).mean() / 4:
                raise Refused(f"{layer}: the encoder did not put it on the channels {places}")
        traces = apart(whole, heard, used)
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
                               "sum": digest(image)})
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
    print("  hum: " + (", ".join(f"{hz:.1f} Hz {level:.0f} dB" for hz, level in tones) or "none"))
    print("  breaks: " + (", ".join(f"{at:.3f}" for at in found) or "none"))


if __name__ == "__main__":
    main()
