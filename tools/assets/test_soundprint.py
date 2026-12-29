"""Soundprint refuses what the sound does not hold, draws a tone where it is, and exports ten minutes in time."""
import json
from pathlib import Path
import subprocess
import tempfile
import time
import tomllib
import unittest

import numpy as np
from PIL import Image

import soundprint
import soundscape

SCORES = Path(__file__).resolve().parents[2] / "titles/_fixtures/p62/sound"
RATE, ROW = soundprint.RATE, soundprint.WAVE + soundprint.PITCH + soundprint.FOOT


class SoundprintTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.layers = {path.stem: soundscape.render(tomllib.loads(path.read_text("utf-8")))[0]
                      for path in SCORES.glob("*.toml")}

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)

    def export(self, layers, name="made", **claims):
        paths = {}
        for layer, sound in layers.items():
            paths[layer] = self.folder / f"{layer}.wav"
            soundscape.save(paths[layer], sound)
        return soundprint.export(paths, self.folder / name, **claims)

    def refused(self, told, layers, **claims):
        with self.assertRaisesRegex(soundprint.Refused, told):
            self.export(layers, "never", **claims)
        self.assertEqual([], list(self.folder.glob("never*")), "a refusal leaves nothing behind")

    def mask(self, name):
        with Image.open(self.folder / f"{name}.webp") as image:
            self.assertEqual("RGBA", image.mode)
            return np.asarray(image)[:, :, 3]

    def test_voice_in_another_layer(self):
        for layer in ("room", "behind"):
            for trace, allowed in ((-37, False), (-44, True)):
                layers = dict(self.layers["porch"])
                layers[layer] = (layers[layer] + 10 ** (trace / 20) * layers["voice"]).round().astype("<i2")
                if allowed:
                    self.assertAlmostEqual(trace, self.export(layers)[1][layer], delta=2)
                else:
                    self.refused(f"{layer}: the voice is in it at -3[5-9]", layers)

    def test_layers_of_different_length(self):
        layers = dict(self.layers["porch"])
        layers["room"] = layers["room"][:-RATE // 50]
        self.refused("not equally long: voice 16.000 s, room 15.980 s", layers)

    def test_a_cut_that_is_not_there(self):
        facts, _, _, found = self.export(self.layers["stair"], cuts=[6.4])
        self.assertEqual([round(at * 1000) for at in found], facts["breaks"])
        self.assertEqual(1, len(found))
        self.refused("--cut 6.300: the hum does not break there; it breaks at 6.[34]", self.layers["stair"], cuts=[6.3])
        self.refused("it breaks at no place", self.layers["porch"], cuts=[6.4])

    def test_another_room(self):
        self.export(self.layers["porch"], "porch")
        porch = [self.folder / "porch-layers.ogg"]
        self.export(self.layers["stair"], others=porch)
        self.refused("--same-room .*porch-layers.ogg: only one of them has a tone at 143", self.layers["attic"],
                     others=porch)
        tones = [[50, -40], [100, -36], [150, -49], [300, -54]]
        louder = soundscape.render({"length": 9, "room": [{"kind": "room", "tones": tones}]})[0]
        self.refused("the tone at 100.0 Hz is [5-7]\\.. dB off", louder, others=porch)
        self.refused("no hum to compare", {"voice": self.layers["porch"]["voice"]}, others=porch)

    def test_a_tone_is_drawn_where_it_is(self):
        first, last = 61, 130  # columns
        time_ = np.arange(3 * RATE) / RATE
        tone = np.where((time_ >= first / 50) & (time_ < last / 50), 9000 * np.sin(2 * np.pi * 1000 * time_), 0)
        self.export({"voice": tone.round().astype("<i2")[:, None]})
        pitch = self.mask("made-voice")[soundprint.WAVE:]
        self.assertEqual((ROW, soundprint.COLUMNS), self.mask("made-voice").shape)
        low, tall, high = (21.4 * np.log10(1 + .00437 * hz) for hz in (40, 1000, 8000))
        row = (high - tall) / (high - low) * soundprint.PITCH
        self.assertAlmostEqual(row, pitch[:, (first + last) // 2].argmax(), delta=2)
        lit = np.flatnonzero(pitch.max(0) >= 128)
        self.assertAlmostEqual(first, lit[0], delta=1)
        self.assertAlmostEqual(last - 1, lit[-1], delta=1)

    def test_what_the_files_say(self):
        facts = self.export(self.layers["attic"])[0]
        self.assertEqual(facts, json.loads((self.folder / "made-layers.bench.json").read_text("utf-8")))
        self.assertEqual([("VOICE", 0, 1), ("ROOM", 2, 2), ("BEHIND", 3, 3)],
                         [(layer["kind"], layer["left"], layer["right"]) for layer in facts["layers"]])
        raw = (self.folder / "made-layers.ogg").read_bytes()
        head = raw[raw.index(b"OpusHead"):][:26]
        self.assertEqual((5, 1, 3, 2, [0, 4, 1, 2, 3]), (head[9], head[18], head[19], head[20], [*head[21:26]]))
        end = int.from_bytes(raw[raw.rindex(b"OggS") + 6:][:8], "little") - int.from_bytes(head[10:12], "little")
        self.assertEqual((14_000, 14_000, []), (end // 48, facts["lengthMs"], facts["breaks"]))
        self.assertLessEqual(len(raw) * 8 / 14, 96_000)
        before = {path.name: path.read_bytes() for path in self.folder.glob("made*")}
        self.export(self.layers["attic"])
        self.assertEqual(before, {path.name: path.read_bytes() for path in self.folder.glob("made*")})

    def test_the_note_is_the_bench_as_it_opens(self):
        facts = self.export(self.layers["attic"])[0]
        note, bench = (soundprint.read(self.folder / f"{name}.ogg").astype(float) for name in ("made", "made-layers"))
        self.assertEqual((len(bench), 1), note.shape)
        self.assertEqual(soundprint.digest(self.folder / "made.ogg"), facts["note"])
        left, right, room, behind = bench[:, :4].T
        whole = .75 * (left + right) + room + behind
        for layer in (0 * whole, room, behind, .25 * (left + right)):  # without any one it is another
            error = ((note[:, 0] - whole + layer) ** 2).mean() / (whole ** 2).mean()
            (self.assertGreater if layer.any() else self.assertLess)(error, .025)
        loud = {layer: (sound * 2.5).clip(-32767, 32767).astype("<i2") for layer, sound in self.layers["attic"].items()}
        self.refused("together the layers are [0-9.]+ dB too loud", loud)

    def test_every_file_goes_where_a_title_keeps_it(self):
        bench = self.folder / "assets/audio/bench/e12"
        bench.mkdir(parents=True)
        self.export({layer: self.layers["stair"][layer] for layer in ("voice", "room")}, "assets/audio/bench/e12/yard")
        assets = bench.parents[2]
        self.assertEqual(["audio/bench/e12/yard-layers.bench.json", "audio/bench/e12/yard-layers.ogg",
                          "audio/voice/e12/yard.ogg", "img/e12/yard-room.webp", "img/e12/yard-voice.webp"],
                         sorted(path.relative_to(assets).as_posix() for path in assets.rglob("*.*")))

    def test_a_voice_on_one_side_only(self):
        voice = self.layers["porch"]["voice"]
        facts = self.export({"voice": np.concatenate([voice, 0 * voice], 1), "room": self.layers["porch"]["room"]})[0]
        self.assertEqual((0, 1), (facts["layers"][0]["left"], facts["layers"][0]["right"]))

    def test_the_command(self):
        soundscape.save(self.folder / "v.wav", self.layers["stair"]["voice"])
        soundscape.save(self.folder / "r.wav", self.layers["stair"]["room"])
        for cut, code, told in (("6.4", 0, "breaks: 6."), ("2", 1, "refused: --cut 2.000")):
            done = subprocess.run(["python3", soundprint.__file__, "v.wav", "r.wav", "-", "--out", "two", "--cut", cut],
                                  cwd=self.folder, capture_output=True, text=True)
            self.assertEqual(code, done.returncode, done.stderr)
            self.assertIn(told, done.stdout + done.stderr)

    def test_ten_minutes(self):
        ten = {}
        for layer, sound in self.layers["porch"].items():  # played over and over, each time at another speed
            speed = np.repeat(np.linspace(.85, 1.15, 40), 15 * RATE)
            ten[layer] = sound[np.cumsum(speed).astype(int) % len(sound)]
        started = time.monotonic()
        facts = self.export(ten)[0]
        self.assertLess(time.monotonic() - started, 60)
        self.assertEqual(600_000, facts["lengthMs"])
        for layer in facts["layers"]:
            self.assertEqual((15 * ROW, soundprint.COLUMNS), self.mask(layer["picture"]).shape)
            self.assertLess((self.folder / f"{layer['picture']}.webp").stat().st_size, 300_000)


if __name__ == "__main__":
    unittest.main()
