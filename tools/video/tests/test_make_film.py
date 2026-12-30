import functools
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
import unittest
from argparse import Namespace
from concurrent.futures import ThreadPoolExecutor

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(HERE))
import intake  # noqa: E402
import make_film  # noqa: E402

FILMS = tomllib.loads((HERE / "films.toml").read_text("utf-8"))
SIZES = {"": (640, 360), ".large": (960, 540)}
WIDE, HIGH = 320, 180
UNIT = WIDE // 16
CLEAR = 20  # A difference of brightness that the encoder alone hardly makes.
WORK = tempfile.TemporaryDirectory()
OUT = Path(WORK.name)


def setUpModule():
    def one(name):
        film = make_film.Film(FILMS, name)
        make_film.write(film, OUT / f"{name}.mp4")
        intake.intake(Namespace(source=OUT / f"{name}.mp4", id=name, out=OUT, kind="clip", episode=1, source_kind="composed",
                                by="tests", licence="own work", tool=None, person=None, consent=None, date="2026-01-01", mute=False))
    with ThreadPoolExecutor(4) as pool:
        list(pool.map(one, FILMS))


def tearDownModule():
    WORK.cleanup()


@functools.lru_cache(maxsize=None)
def shown(name, size):
    """Every frame of the finished film as numbers, brought to one small size."""
    found = intake.stills(OUT / f"assets/clip/e1/{name}{size}.mp4", WIDE, HIGH, range(1 << 12))
    return [np.asarray(found[at].convert("L"), dtype=int) for at in range(len(found))]


@functools.lru_cache(maxsize=None)
def without(name, actor):
    """The same film with nobody in the actor's place."""
    row = {**FILMS[name], "actors": [dict(a) for a in FILMS[name]["actors"]]}
    row["actors"][actor]["who"] = "nobody"
    return make_film.Film({**FILMS, name: row}, name)


@functools.lru_cache(maxsize=None)
def empty(name, actor, at):
    picture = without(name, actor).picture(at).resize((WIDE, HIGH), Image.Resampling.BOX)
    return np.asarray(picture.convert("L"), dtype=int)


def mark(name, actor, size, at):
    """Where the actor covers the picture."""
    return np.abs(shown(name, size)[at] - empty(name, actor, at)) > CLEAR


class MakeFilmTest(unittest.TestCase):
    def test_same_numbers_same_pictures_in_another_process(self):
        script = (f"import sys, tomllib, hashlib; sys.path.insert(0, {str(HERE)!r}); import make_film as m\n"
                  f"films = tomllib.load(open({str(HERE / 'films.toml')!r}, 'rb'))\n"
                  "for name in films: f = m.Film(films, name); "
                  "print(hashlib.sha256(b''.join(f.picture(a).tobytes() for a in range(0, f.frames, 9))).hexdigest())")
        runs = [subprocess.run([sys.executable, "-c", script], env={"PYTHONHASHSEED": seed, "PATH": "/usr/bin:/bin"},
                               capture_output=True, text=True, check=True).stdout.split() for seed in "17"]
        self.assertEqual(runs[0], runs[1])
        self.assertEqual(len(FILMS), len(set(runs[0])))

    def test_everybody_comes_and_goes_on_the_stated_frame(self):
        for name, row in FILMS.items():
            for i, actor in enumerate(row.get("actors", [])):
                (first, _), (gone, _) = actor["path"][0], actor["path"][-1]
                near = {*range(first - 2, first + 3), *range(gone - 3, gone + 3), *range(0, row["frames"], 10)}
                near &= set(range(row["frames"]))
                for size in SIZES:
                    there = [at for at in sorted(near) if mark(name, i, size, at).sum() > 12]
                    with self.subTest(name=name, who=actor["who"], size=size):
                        self.assertEqual([at for at in sorted(near) if first <= at < gone], there)

    def test_one_van_passes_two_cameras_in_the_same_frame(self):
        for name in ("gate-van", "street-van"):
            for size in SIZES:
                middle = []
                for at in (32, 33, 34):
                    columns = np.flatnonzero(mark(name, 0, size, at).sum(axis=0) > 3)
                    middle.append((columns[0] + columns[-1]) / 2 / WIDE - .5)
                with self.subTest(name=name, size=size):
                    self.assertLess(abs(middle[1]), .01)
                    self.assertLess(middle[0] * middle[2], 0)

    def test_the_window_goes_dark_on_its_frame(self):
        for name, window, first in (("yard-door", "window-left", 90), ("stairs-up", "window", 45)):
            x0, y0, x1, y1 = (round(v * UNIT) for v in make_film.SCENES[FILMS[name]["scene"]].windows[window])
            for size in SIZES:
                light = [picture[y0 + 2:y1 - 2, x0 + 2:x1 - 2].mean() for picture in shown(name, size)]
                with self.subTest(name=name, size=size):
                    self.assertGreater(min(light[:first]), 150)
                    self.assertLess(max(light[first:]), 100)

    def test_two_takes_differ_in_one_place_only(self):
        place = np.s_[round(5.7 * UNIT):round(7.7 * UNIT), round(9.3 * UNIT):round(12 * UNIT)]
        for size in SIZES:
            for one, two in zip(shown("store-one", size), shown("store-two", size), strict=True):
                other = np.abs(one - two) > CLEAR
                self.assertGreater(other[place].sum(), UNIT * UNIT)
                other[place] = False
                self.assertLess(other.sum(), 5)

    def test_every_frame_number_survives_both_sizes(self):
        for size, (wide, high) in SIZES.items():
            film = intake.stills(OUT / f"assets/clip/e1/street-count{size}.mp4", wide, high, range(1000))
            self.assertEqual(list(range(150)), [make_film.read_number(film[at]) for at in range(len(film))])

    def test_a_damaged_number_is_no_number(self):
        picture = make_film.Film(FILMS, "yard-door").picture(77)
        self.assertEqual(77, make_film.read_number(picture))
        cell = picture.width // 32
        for i in range(18):
            x, y = i * cell, picture.height - cell
            hurt = picture.copy()
            hurt.paste((0, 0, 0) if hurt.getpixel((x, y))[0] else (255, 255, 255), (x, y, x + cell, picture.height))
            self.assertIsNone(make_film.read_number(hurt), i)

    def test_a_word_nobody_knows_is_refused(self):
        for row in ({"scene": "yard", "frames": 5, "colour": 1}, {"scene": "attic", "frames": 5},
                    {"scene": "yard", "frames": 0},
                    {"scene": "yard", "frames": 5, "actors": [{"who": "cat", "path": [[0, "left"], [4, "door"]]}]},
                    {"scene": "yard", "frames": 5, "actors": [{"who": "hat", "path": [[0, "roof"], [4, "door"]]}]}):
            with self.assertRaises(ValueError):
                make_film.Film({"x": row}, "x")


if __name__ == "__main__":
    unittest.main()
