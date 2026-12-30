"""Same score, same bytes; the hum breaks at a cut only; a layer is silent where its score is silent."""
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
import unittest
import wave

import numpy as np

import soundscape

SCORES = sorted((Path(__file__).resolve().parents[2] / "titles/_fixtures/p62/sound").glob("*.toml"))
TURN = soundscape.RATE // 50  # samples in one turn of the mains, 20 ms


def turns(room):
    """How far the 50 Hz of a room jumps from one 20 ms to the next, in radians."""
    whole = room[:len(room) // TURN * TURN, 0].reshape(-1, TURN) @ np.exp(-2j * np.pi * np.arange(TURN) / TURN)
    return np.abs(np.angle(whole[1:] * whole[:-1].conj()))


class SoundscapeTest(unittest.TestCase):
    def test_same_score_same_bytes(self):
        self.assertTrue(SCORES)
        with tempfile.TemporaryDirectory() as one, tempfile.TemporaryDirectory() as two:
            for folder in (one, two):
                for score in SCORES:
                    subprocess.run([sys.executable, soundscape.__file__, score, "--out", folder], check=True,
                                   stdout=subprocess.DEVNULL)
            made = sorted(path.name for path in Path(one).iterdir())
            self.assertEqual(3 * len(SCORES), len(made))
            for name in made:
                self.assertEqual(Path(one, name).read_bytes(), Path(two, name).read_bytes(), name)

    def test_the_title_has_its_words_where_the_sounds_are(self):
        """Whoever reads must meet each sound in the second in which the others hear it."""
        binding = tomllib.loads((SCORES[0].parents[1] / "seasons/s1/e1.bind.toml").read_text("utf-8"))
        self.assertEqual({score.stem for score in SCORES}, {bench["note"] for bench in binding["bench"]})
        for bench in binding["bench"]:
            layers, places = soundscape.render(
                tomllib.loads((SCORES[0].parent / f"{bench['note']}.toml").read_text("utf-8")))
            for layer in ("voice", "behind"):
                told = [(mark["from"], mark["to"]) for mark in bench["mark"] if mark["layer"] == layer.upper()]
                made = [(round(start, 3), round(end, 3)) for one, _, start, end in places if one == layer]
                self.assertEqual(sorted(made), sorted(told), f"{bench['note']}, {layer}")
            hums = sorted((mark["from"], mark["to"]) for mark in bench["mark"] if mark["layer"] == "ROOM")
            ends = [0, *(end for _, end in hums)]
            self.assertEqual([start for start, _ in hums], ends[:-1], "one hum begins where the other ends")
            self.assertEqual(round(len(layers["room"]) / soundscape.RATE, 3), ends[-1])

    def test_hum_breaks_at_the_cut_and_nowhere_else(self):
        for name in ("porch", "stair"):  # their tones are all multiples of the mains and leave its turn alone
            score = tomllib.loads((SCORES[0].parent / f"{name}.toml").read_text("utf-8"))
            layers, _ = soundscape.render(score)
            self.assertEqual(1, len({len(sound) for sound in layers.values()}))
            jumps = (np.flatnonzero(turns(layers["room"]) > .3) + 1) * TURN / soundscape.RATE
            cuts = [cut["at"] for cut in score.get("cut", ())]
            self.assertEqual(bool(cuts), bool(len(jumps)))
            for jump in jumps:
                self.assertLessEqual(min(abs(jump - cut) for cut in cuts), .02)

    def test_two_cuts(self):
        room = [{"kind": "room", "tones": [[50, -30]], "noise": -90}]
        score = {"length": 6, "room": room, "behind": [{"kind": "bell", "at": 5, "for": .5}]}
        layers, places = soundscape.render({**score, "cut": [{"at": 4, "drop": .505}, {"at": 1.5, "drop": .31}]})
        self.assertEqual([round(5.185 * soundscape.RATE)] * 2, [len(sound) for sound in layers.values()])
        jumps = np.flatnonzero(turns(layers["room"]) > .3) * TURN / soundscape.RATE
        for at in (1.5, 3.69):  # the second one moved by what the first one took
            self.assertTrue((abs(jumps - at) <= .04).any(), jumps)
        self.assertTrue(all(min(abs(jump - 1.5), abs(jump - 3.69)) <= .04 for jump in jumps), jumps)
        self.assertEqual(("behind", "bell"), places[1][:2])
        self.assertAlmostEqual(4.185, places[1][2])
        struck = np.flatnonzero(layers["behind"])[0] / soundscape.RATE
        self.assertAlmostEqual(4.185 + .02, struck, delta=.002)

    def test_the_command_prints_where_a_sound_begins_after_a_cut(self):
        with tempfile.TemporaryDirectory() as folder:
            score = Path(folder, "two.toml")
            score.write_text("length = 6\ncut = [{at = 1.5, drop = 0.31}, {at = 4, drop = 0.505}]\n"
                             "[[room]]\nkind = 'room'\n[[behind]]\nkind = 'bell'\nat = 5\nfor = 0.5\n")
            told = subprocess.run([sys.executable, soundscape.__file__, score, "--out", folder], check=True,
                                  capture_output=True, text=True).stdout.splitlines()
            with wave.open(str(Path(folder, "two.behind.wav"))) as made:
                sound = np.frombuffer(made.readframes(made.getnframes()), "<i2")
        self.assertEqual(["room", "room", "0.000", "5.185"], told[0].split(), "what a cut runs through ends sooner")
        layer, kind, start, end = told[-1].split()
        self.assertEqual(("behind", "bell"), (layer, kind))
        heard = np.flatnonzero(sound)[[0, -1]] / soundscape.RATE  # the bell itself needs 20 ms to be struck
        self.assertAlmostEqual(float(start) + .02, heard[0], delta=.002)
        self.assertAlmostEqual(float(end), heard[1], delta=.002)

    def test_a_splice_does_not_click(self):
        score = {"length": 3, "room": [{"kind": "room", "tones": [[50, -20]], "noise": -90}]}
        for drop in (.505, .51, .515):  # a quarter, a half and three quarters of a turn
            sound = soundscape.render({**score, "cut": [{"at": 1.5, "drop": drop}]})[0]["room"][:, 0].astype(int)
            step = np.abs(np.diff(sound))
            self.assertLess(step.max(), 5 * step[:soundscape.RATE].max(), drop)

    def test_a_sound_is_as_loud_as_the_score_says(self):
        for level in (-20, -32):
            sound = soundscape.render({"length": 3, "voice": [{"kind": "babble", "level": level}]})[0]["voice"]
            self.assertEqual(1, sound.shape[1], "one side: a single channel, as loud as both ears together")
            self.assertAlmostEqual(level, 10 * np.log10(np.mean((sound / 32768) ** 2)), delta=.3)

    def test_a_room_hums_as_the_score_says(self):
        room = {"kind": "room", "tones": [[50, -40], [120, -46]], "noise": -52}
        sound = soundscape.render({"length": 6, "room": [room]})[0]["room"][:, 0] / 32768
        sound, time = sound[soundscape.RATE:][:4 * soundscape.RATE], np.arange(4 * soundscape.RATE) / soundscape.RATE
        for hz, level in room["tones"]:
            turn = np.exp(2j * np.pi * hz * time)
            tone = np.mean(sound * turn.conj()) * turn
            self.assertAlmostEqual(level, 10 * np.log10(2 * np.mean(np.abs(tone) ** 2)), delta=.3)
            sound = sound - 2 * tone.real
        self.assertAlmostEqual(-52, 10 * np.log10(np.mean(sound ** 2)), delta=.5)

    def test_a_sound_has_the_pitch_the_score_says(self):
        def pitch(kind, hz, first, last, low, high):
            """The strongest tone between two pitches, in a piece of a sound of three seconds."""
            sound = soundscape.render({"length": 3, "behind": [{"kind": kind, "hz": hz}]})[0]["behind"][:, 0]
            piece = sound[round(first * soundscape.RATE):round(last * soundscape.RATE)]
            loud = np.abs(np.fft.rfft(piece * np.hanning(len(piece)), 8 * len(piece)))
            tones = np.fft.rfftfreq(8 * len(piece), 1 / soundscape.RATE)
            return tones[np.argmax(loud * ((tones >= low) & (tones <= high)))]
        for hz in (330, 440):
            self.assertAlmostEqual(1, pitch("horn", hz, .2, 1.1, 200, 700) / hz, delta=.02)
            self.assertAlmostEqual(1.26, pitch("horn", hz, 1.5, 2.6, 200, 700) / hz, delta=.02, msg="a third higher")
        for kind, hz in (("bell", 620), ("bell", 500), ("whistle", 2700), ("whistle", 2000)):
            self.assertAlmostEqual(1, pitch(kind, hz, .5, 1.3, .8 * hz, 1.15 * hz) / hz, delta=.03, msg=kind)
        for hz in (110, 200):  # a voice rises and falls around its pitch
            voice = soundscape.render({"length": 6, "voice": [{"kind": "babble", "hz": hz}]})[0]["voice"][:, 0]
            alike = np.fft.irfft(np.abs(np.fft.rfft(voice, 2 * len(voice))) ** 2)
            turn = 200 + alike[200:800].argmax()
            self.assertAlmostEqual(1, soundscape.RATE / turn / hz, delta=.3, msg="babble")

    def test_another_seed_is_another_recording(self):
        for kind in ("babble", "room", "wheels"):
            one, two, again = (soundscape.render({"length": 2, "seed": seed, "voice": [{"kind": kind}]})[0]["voice"]
                               for seed in (1, 2, 1))
            self.assertTrue((one == again).all() and (one != two).any(), kind)

    def test_silent_where_the_score_is_silent(self):
        first, last = soundscape.RATE, round(2.6 * soundscape.RATE)
        for kind in soundscape.KINDS:
            for layer in soundscape.LAYERS:
                sound = soundscape.render({"length": 4, layer: [{"kind": kind, "at": 1, "for": 1.6}]})[0][layer]
                self.assertFalse(sound[:first].any() or sound[last:].any(), kind)
                loud = np.abs(sound[first:last].astype(int)).max(1)
                self.assertTrue(loud.max() > 50, kind)
                self.assertLess(max(loud[:48].max(), loud[-48:].max()), .12 * loud.max() + 1, f"{kind} comes softly")

    def test_sides(self):
        sound = soundscape.render({"length": 2, "voice": [{"kind": "babble", "side": -1}]})[0]["voice"]
        self.assertEqual(2, sound.shape[1])
        self.assertTrue(sound[:, 0].any())
        self.assertFalse(sound[:, 1].any())

    def test_a_wrong_score_says_what_is_wrong(self):
        voice = [{"kind": "babble"}]
        for told, score in {
            "kind is one of": {"length": 2, "voice": [{"kind": "song"}]},
            "unknown pitch": {"length": 2, "voice": [{"kind": "babble", "pitch": 3}]},
            "unknown music": {"length": 2, "music": voice},
            "length = nan": {"length": float("nan"), "voice": voice},
            "length = None": {"voice": voice},
            "runs over the end": {"length": 2, "voice": voice, "cut": [{"at": 1.5, "drop": .45}]},
            "two cuts touch": {"length": 9, "voice": voice, "cut": [{"at": 1, "drop": 1}, {"at": 1.5, "drop": 1}]},
            "too loud": {"length": 2, "voice": [{"kind": "babble", "level": 0}]},
        }.items():
            with self.assertRaisesRegex(ValueError, told):
                soundscape.render(score)


if __name__ == "__main__":
    unittest.main()
