"""Soundprint refuses what the sound does not hold, draws a tone where it is, and exports ten minutes in time."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import tomllib
import unittest
from unittest import mock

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
                    self.refused(f"{layer}: at [0-9.]+ s the voice is in it at -3[67]", layers)

    def with_voice(self, layer, level, first=0.0, last=16.0, late=0):
        """The porch with its voice in another layer too, from a second to a second, so many ms late."""
        layers, voice = dict(self.layers["porch"]), self.layers["porch"]["voice"]
        first, last, late = round(first * RATE), round(last * RATE), late * RATE // 1000
        sound = layers[layer].astype(float)
        sound[first + late:last] += 10 ** (level / 20) * voice[first:last - late]
        return {**layers, layer: sound.round().astype("<i2")}

    def test_voice_in_a_part_of_another_layer(self):
        for layer in ("room", "behind"):
            told = f"{layer}: at [0-9.]+ s the voice is in it at -"
            self.refused(told + "(19|2[01])", self.with_voice(layer, -20, last=14.4))
            word = self.with_voice(layer, -10, 4.47, 4.77)
            self.refused(f"{layer}: at 4\\.[67] s the voice is in it at -1[0-3]", word)
            for late in (10, 25, 45):
                self.refused(told + "(29|3[01])", self.with_voice(layer, -30, late=late))

    def test_a_voice_in_one_side_of_another_layer(self):
        voices = [{"kind": "babble", "hz": hz, "side": side, "level": -20} for hz, side in ((112, -1), (205, 1))]
        behind = [{"kind": "wheels", "side": 0, "level": -34}]
        layers = soundscape.render({"length": 9, "seed": 5, "voice": voices, "behind": behind})[0]
        self.assertLess(self.export(layers)[1]["behind"], -40)
        for speaker in (0, 1):
            for ear in (0, 1):
                heard = layers["behind"].astype(float)
                heard[:, ear] += .05 * layers["voice"][:, speaker]
                self.refused("behind: at [0-9.]+ s the voice is in it at -2[5-7]",
                             {**layers, "behind": heard.round().astype("<i2")})

    def test_somebody_else_may_speak_behind_the_voice(self):
        for hz, other in ((118, 119), (118, 236), (205, 112), (97, 96)):
            voice, behind = ({"kind": "babble", "hz": tone, "at": .2, "level": -24} for tone in (hz, other))
            layers = soundscape.render({"length": 10, "seed": hz, "voice": [voice], "behind": [behind]})[0]
            self.assertLess(self.export(layers)[1]["behind"], -40)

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

    def test_a_cut_is_found_within_40_ms(self):
        stair = {"room": self.layers["stair"]["room"]}
        found = self.export(stair)[3][0]
        for off in (-.038, .038):
            self.export(stair, cuts=[found + off])
        for off in (-.043, .043):
            self.refused("the hum does not break there", stair, cuts=[found + off])

    def test_how_far_a_tone_must_turn(self):
        for degrees, found in ((20, 0), (45, 1), (90, 1)):
            tone = {"kind": "room", "tones": [[100, -40]], "noise": -62}
            cut = {"at": 4, "drop": 1 + degrees / 360 / 100}
            room = {"room": soundscape.render({"length": 9, "room": [tone], "cut": [cut]})[0]["room"]}
            self.assertEqual(found, len(self.export(room)[3]), degrees)

    def test_knocks_over_the_hum_do_not_break_it(self):
        as_loud, louder = {"kind": "wheels", "at": .3, "level": -37}, {"kind": "wheels", "at": .3, "level": -30}
        beside = {"kind": "bell", "at": 3, "for": 7, "hz": 151, "level": -34}  # it beats with the tone at 150 Hz
        for name, over, cuts in (("porch", as_loud, []), ("porch", louder, []), ("porch", beside, []),
                                 ("stair", beside, [6.4]), ("stair", as_loud, [6.4])):
            score = tomllib.loads((SCORES / f"{name}.toml").read_text("utf-8"))
            score["room"].append(over)
            room = {"room": soundscape.render(score)[0]["room"]}
            found = self.export(room, cuts=cuts)[3]
            self.assertEqual(len(cuts), len(found), (name, over, found))
        self.refused("--cut 6.300: the hum does not break there", room, cuts=[6.3])
        tones = [[50, -47], [100, -39], [143, -45], [200, -50]]
        horn = {"kind": "horn", "at": 2, "for": 3, "hz": 200, "level": -34}  # it sounds on a tone of the room
        score = {"length": 14, "seed": 2, "room": [{"kind": "room", "tones": tones, "noise": -58}, horn]}
        self.assertEqual([], self.export({"room": soundscape.render(score)[0]["room"]})[3])

    def test_a_hum_that_stops_breaks_twice(self):
        room = self.layers["porch"]["room"].copy()
        room[5 * RATE:6 * RATE] = 0
        found = self.export({"room": room})[3]
        self.assertEqual(2, len(found), found)
        for at, one in zip((5, 6), found):
            self.assertAlmostEqual(at, one, delta=.02)

    def test_a_bell_does_not_make_it_another_room(self):
        score = tomllib.loads((SCORES / "porch.toml").read_text("utf-8"))
        score["room"].append({"kind": "bell", "at": 3, "for": 7, "hz": 440, "level": -36})
        self.export({"room": soundscape.render(score)[0]["room"]}, "bell")
        self.export(self.layers["stair"], others=[self.folder / "bell-layers.ogg"])
        self.export({"room": self.layers["porch"]["room"]}, "porch")
        self.export({"room": soundscape.render(score)[0]["room"]}, others=[self.folder / "porch-layers.ogg"])

    def test_another_room(self):
        self.export(self.layers["porch"], "porch")
        porch = [self.folder / "porch-layers.ogg"]
        self.export(self.layers["stair"], others=porch)
        self.refused("--same-room .*porch-layers.ogg: the tone at [0-9.]+ Hz is [1-9][0-9]\\.", self.layers["attic"],
                     others=porch)
        tones = [[50, -40], [100, -36], [150, -49], [300, -54]]
        louder = soundscape.render({"length": 9, "room": [{"kind": "room", "tones": tones}]})[0]
        self.refused("the tone at 100.0 Hz is [5-7]\\.. dB off", louder, others=porch)
        tones[1][1] = -40  # 3 dB more than on the porch, where nothing else has changed: a machine that works harder
        self.export(soundscape.render({"length": 9, "room": [{"kind": "room", "tones": tones}]})[0], others=porch)
        self.refused("no hum to compare", {"voice": self.layers["porch"]["voice"]}, others=porch)

    def test_the_same_room_from_farther_away_and_a_room_with_one_tone_less(self):
        self.export({"room": self.layers["porch"]["room"]}, "porch")
        porch = [self.folder / "porch-layers.ogg"]
        self.export({"room": self.layers["stair"]["room"] // 2}, others=porch)
        tones = [[50, -40], [100, -43], [150, -49]]
        less = soundscape.render({"length": 9, "room": [{"kind": "room", "tones": tones, "noise": -62}]})[0]
        self.refused("the tone at 300.0 Hz is", less, others=porch)
        self.export(less, "less")
        self.refused("the tone at 300.0 Hz is", {"room": self.layers["porch"]["room"]},
                     others=[self.folder / "less-layers.ogg"])

    def test_a_name_that_no_asset_may_have(self):
        with self.assertRaisesRegex(soundprint.Refused, "lower case"):
            self.export(self.layers["porch"], "Porch_1")

    def test_an_encoder_that_mixes_the_channels_up(self):
        encode = soundprint.encode
        with mock.patch.object(soundprint, "encode", lambda whole, target: np.roll(encode(whole, target), 1, 1)):
            self.refused("the encoder did not put it on the channels", self.layers["porch"])
        # The two sides of a voice are equally loud: changed for each other they would make the player's answer wrong.
        with mock.patch.object(soundprint, "encode", lambda whole, target: encode(whole, target)[:, [1, 0, 2, 3, 4]
                               if whole.shape[1] == soundprint.CHANNELS else [0]]):
            self.refused("voice: the encoder did not put it on the channels", self.layers["attic"])

    def test_an_encoder_that_loses_the_end(self):
        read = soundprint.read
        with mock.patch.object(soundprint, "read", lambda path: read(path)[:-960 if path.suffix == ".ogg" else None]):
            self.refused("the file holds", self.layers["porch"])

    def test_a_tone_is_drawn_where_it_is(self):
        first, last = 61, 130  # columns
        time_ = np.arange(3 * RATE) / RATE
        tone = np.where((time_ >= first / 50) & (time_ < last / 50), 9000 * np.sin(2 * np.pi * 1000 * time_), 0)
        tone = tone.round().astype("<i2")
        low, tall, high = (21.4 * np.log10(1 + .00437 * hz) for hz in (40, 1000, 8000))
        row = (high - tall) / (high - low) * soundprint.PITCH
        for sides in (tone[:, None], np.stack([0 * tone, tone], 1)):  # one voice, or two of which the right one speaks
            self.export({"voice": sides})
            self.assertEqual((ROW, soundprint.COLUMNS), self.mask("made-voice").shape)
            pitch = self.mask("made-voice")[soundprint.WAVE:]
            self.assertAlmostEqual(row, pitch[:, (first + last) // 2].argmax(), delta=2)
            lit = np.flatnonzero(pitch.max(0) >= 128)
            self.assertAlmostEqual(first, lit[0], delta=1)
            self.assertAlmostEqual(last - 1, lit[-1], delta=1)

    def test_after_40_seconds_the_picture_goes_on_in_the_row_below(self):
        time_ = np.arange(50 * RATE) / RATE
        tone = sum(((time_ >= at) & (time_ < at + 1)) * 9000 * np.sin(2 * np.pi * hz * time_)
                   for at, hz in ((10, 500), (45, 3000)))
        self.export({"voice": tone.round().astype("<i2")[:, None]})
        mask = self.mask("made-voice")
        self.assertEqual((2 * ROW, soundprint.COLUMNS), mask.shape)
        low, first, second, high = soundprint.ear([40, 500, 3000, 8000])
        for row, column, tall in ((0, 500, first), (1, 250, second)):  # 10 s, and 45 s: 5 s into the second row
            pitch = mask[row * ROW + soundprint.WAVE:(row + 1) * ROW - soundprint.FOOT]
            place = (high - tall) / (high - low) * soundprint.PITCH
            self.assertAlmostEqual(place, pitch[:, column + 25].argmax(), delta=2)
            lit = np.flatnonzero(pitch.max(0) >= 128)
            self.assertAlmostEqual(column, lit[0], delta=1)
            self.assertAlmostEqual(column + 49, lit[-1], delta=1)
        facts = self.export({"voice": tone.round().astype("<i2")[:40 * RATE + 40, None]})[0]
        self.assertEqual((40_000, ROW), (facts["lengthMs"], len(self.mask("made-voice"))), "no row for less than 1 ms")

    def test_the_hum_is_cut_to_the_eye_where_it_breaks(self):
        facts, _, _, (found,) = self.export(self.layers["stair"])
        column, rows = int(found * 50), slice(soundprint.WAVE, -soundprint.FOOT)
        room, voice = (self.mask(f"made-{layer}")[rows, :facts["lengthMs"] // 20] for layer in ("room", "voice"))
        self.assertEqual(list(range(column - 2, column + 3)), np.flatnonzero(~room.any(0)).tolist())
        self.assertTrue(voice[:, column - 2:column + 3].any())

    def test_the_wave_is_as_high_as_the_sound_is_loud(self):
        time_ = np.arange(4 * RATE) / RATE
        loud = np.select([time_ < 1, time_ < 2, time_ < 3], [16000, 4000, 1000], 0)
        self.export({"voice": (loud * np.sin(2 * np.pi * 500 * time_)).round().astype("<i2")[:, None]})
        wave = self.mask("made-voice")[:soundprint.WAVE]
        height = [int((wave[:, column] > 0).sum()) for column in (25, 75, 125, 175)]
        self.assertGreaterEqual(height[0], soundprint.WAVE - 3)
        self.assertAlmostEqual(.25 ** .65, height[1] / height[0], delta=.08)
        self.assertAlmostEqual(.0625 ** .65, height[2] / height[0], delta=.08)
        self.assertEqual(0, height[3])
        self.assertTrue((wave == wave[::-1]).all())
        self.assertGreater(wave[soundprint.WAVE // 2, 25], wave[1, 25], "the core is brighter than the peaks")
        knocks = np.where(time_ * 1000 % 20 < 2, 16000 * np.sin(2 * np.pi * 500 * time_), 0)
        self.export({"voice": knocks.round().astype("<i2")[:, None]})
        knock = self.mask("made-voice")[:soundprint.WAVE, 25]
        self.assertGreaterEqual((knock > 0).sum(), soundprint.WAVE - 4, "a knock is as high as it is loud")
        self.assertIn((knock > 200).sum(), range(10, 20), "and thin, because it is short")

    def test_a_picture_too_heavy_gets_fewer_shades_and_one_long_noise_gets_none(self):
        for rows, shades in ((1, 16), (4, 4), (7, None)):
            target = self.folder / "noise.webp"
            noise = np.random.default_rng(1).random((rows * ROW, soundprint.COLUMNS))
            if shades is None:
                with self.assertRaisesRegex(soundprint.Refused, "noise.webp: its picture is over 300000 bytes"):
                    soundprint.paint(noise, target)
            else:
                soundprint.paint(noise, target)
                self.assertEqual(shades, len(np.unique(self.mask("noise"))), rows)
                self.assertLessEqual(target.stat().st_size, 300_000)

    def test_a_layer_that_is_none(self):
        voice, room = self.layers["porch"]["voice"], self.layers["porch"]["room"]
        self.refused("room: there is no sound in it", {"voice": voice, "room": 0 * room})
        self.refused("room: 2 channels, expected one$", {"voice": voice, "room": np.concatenate([room, room], 1)})
        self.refused("behind: 3 channels, expected one or two", {"behind": np.concatenate([voice] * 3, 1)})
        self.refused("0.990 s: a bench is 1 s to 600 s long", {"voice": voice[RATE:][:RATE * 99 // 100]})
        self.refused("600.020 s: a bench is 1 s to 600 s long", {"room": np.ones((600 * RATE + RATE // 50, 1), "<i2")})
        self.export({"voice": voice[RATE:][:RATE]})

    def test_left_stays_left(self):
        self.export(self.layers["attic"])  # a deep voice from the left until 6.1 s, then a high one from the right
        sound = soundprint.read(self.folder / "made-layers.ogg").astype(float)
        deep, high = (np.square(sound[first * RATE:last * RATE, :2]).mean(0) for first, last in ((1, 6), (7, 13)))
        self.assertGreater(deep[0], 4 * deep[1])
        self.assertGreater(high[1], 4 * high[0])

    def test_what_the_files_say(self):
        facts = self.export(self.layers["attic"])[0]
        self.assertEqual(facts, json.loads((self.folder / "made-layers.bench.json").read_text("utf-8")))
        self.assertEqual([("VOICE", 0, 1), ("ROOM", 2, 2), ("BEHIND", 3, 3)],
                         [(layer["kind"], layer["left"], layer["right"]) for layer in facts["layers"]])
        self.assertEqual([facts["sum"]] + [layer["sum"] for layer in facts["layers"]],
                         [hashlib.sha256((self.folder / name).read_bytes()).hexdigest() for name in
                          ("made-layers.ogg", "made-voice.webp", "made-room.webp", "made-behind.webp")])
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
        self.assertEqual({"LEFT"}, {one["side"] for one in facts["layers"][0]["sides"]})

    def test_from_which_side_somebody_speaks(self):
        attic = self.layers["attic"]
        def told(voice):
            layers = self.export({**attic, "voice": voice})[0]["layers"]
            self.assertEqual([[], []], [layer["sides"] for layer in layers[1:]], "one channel has no sides")
            return [(one["side"], one["from"], one["to"]) for one in layers[0]["sides"]]
        left, right = told(attic["voice"])
        self.assertEqual((("LEFT", 500), ("RIGHT", 6600)), (left[:2], right[:2]))
        for end, meant in ((left[2], 6100), (right[2], 13_000)):
            self.assertAlmostEqual(meant, end, delta=300)
        self.assertEqual([("RIGHT", *left[1:]), ("LEFT", *right[1:])], told(attic["voice"][:, ::-1]))
        both = (attic["voice"].sum(1, keepdims=True) // 2).astype("<i2")
        self.assertEqual([], told(np.concatenate([both, both], 1)), "in the middle there is no side")

    def test_a_side_is_told_when_an_ear_would_know_it(self):
        def told(*parts):
            sounds = [np.sin(np.arange(int(seconds * RATE)) / 20)[:, None] * levels for seconds, *levels in parts]
            return [(one["side"], one["from"], one["to"]) for one in soundprint.sides(np.concatenate(sounds).round())]
        loud, less, clear, soft, gone = (10_000 * 10 ** (level / 20) for level in (0, -2, -4, -36, -44))
        self.assertEqual([], told((1, loud, less), (1, less, loud)), "2 dB are no side")
        self.assertEqual([("LEFT", 0, 1000), ("RIGHT", 1000, 2000)], told((1, loud, clear), (1, clear, loud)))
        self.assertEqual([("LEFT", 0, 1000), ("RIGHT", 1000, 2000)], told((1, loud, 0), (1, 0, soft)))
        self.assertEqual([("LEFT", 0, 1000)], told((1, loud, 0), (1, 0, gone)), "a breath is no voice")
        self.assertEqual([("LEFT", 0, 3000)], told((1, loud, 0), (1, 0, 0), (1, loud, 0)), "he only thinks")
        self.assertEqual([("LEFT", 0, 1000), ("LEFT", 2100, 3100)], told((1, loud, 0), (1.1, 0, 0), (1, loud, 0)))
        every_other = np.tile([[loud], [0]], (RATE, 1))
        self.assertEqual([], soundprint.sides(every_other), "one channel has no sides")

    def test_the_command(self):
        soundscape.save(self.folder / "v.wav", self.layers["stair"]["voice"])
        soundscape.save(self.folder / "r.wav", self.layers["stair"]["room"])
        for cut, code, told in (("6.4", 0, "breaks: 6."), ("2", 1, "refused: --cut 2.000")):
            done = subprocess.run(["python3", soundprint.__file__, "v.wav", "r.wav", "-", "--out", "two", "--cut", cut],
                                  cwd=self.folder, capture_output=True, text=True)
            self.assertEqual(code, done.returncode, done.stderr)
            self.assertIn(told, done.stdout + done.stderr)
        for score, code, told in (("porch", 0, "breaks: none"), ("attic", 1, "refused: --same-room two-layers.ogg")):
            soundscape.save(self.folder / "r.wav", self.layers[score]["room"])
            done = subprocess.run(["python3", soundprint.__file__, "-", "r.wav", "-", "--out", "one", "--same-room",
                                   "two-layers.ogg"], cwd=self.folder, capture_output=True, text=True)
            self.assertEqual(code, done.returncode, done.stderr)
            self.assertIn(told, done.stdout + done.stderr)

    def test_ten_minutes(self):
        ten = {}
        for layer, sound in self.layers["porch"].items():  # played over and over, each time at another speed
            speed = np.repeat(np.linspace(.85, 1.15, 40), 15 * RATE)
            ten[layer] = sound[np.cumsum(speed).astype(int) % len(sound)]
        started = os.times()
        facts = self.export(ten)[0]
        worked = sum(now - then for now, then in zip(os.times()[:4], started))
        self.assertLess(worked, 90, "seconds of one processor: a busy computer makes them no longer, four share them")
        self.assertEqual(600_000, facts["lengthMs"])
        for layer in facts["layers"]:
            self.assertEqual((15 * ROW, soundprint.COLUMNS), self.mask(layer["picture"]).shape)
            self.assertLess((self.folder / f"{layer['picture']}.webp").stat().st_size, 300_000)


if __name__ == "__main__":
    unittest.main()
