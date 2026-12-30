import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import tomllib
import unittest

from PIL import Image

HERE = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(HERE))
import intake  # noqa: E402
import make_film  # noqa: E402

TOLD = ["--episode", "2", "--source", "composed", "--by", "tests", "--licence", "own work", "--date", "2026-01-01"]
CLIP, IMG = "assets/clip/e2", "assets/img/e2"
FILMS = tomllib.loads((HERE / "films.toml").read_text("utf-8"))


def boxes(data):
    at, found = 0, []
    while at < len(data):
        found.append(data[at + 4:at + 8].decode())
        at += int.from_bytes(data[at:at + 4])
    return found


class IntakeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.work = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.work.cleanup)
        cls.dir = Path(cls.work.name)
        make_film.write(make_film.Film(FILMS, "street-count"), cls.dir / "street.mp4")
        cls.ffmpeg("-i", cls.dir / "street.mp4", "-f", "lavfi", "-i", "sine=d=12", "-ac", 2, "-c:v", "copy",
                   "-metadata", "title=whose garden", "-metadata:s:v", "handler_name=whose camera", cls.dir / "loud.mov")
        cls.loud = cls.take("loud.mov", "loud")

    @staticmethod
    def ffmpeg(*words):
        subprocess.run(["ffmpeg", "-v", "error", "-y", *map(str, words)], check=True)

    @classmethod
    def take(cls, source, name, *more, folder="out"):
        return subprocess.run([sys.executable, HERE / "intake.py", cls.dir / source, name, "--out", cls.dir / folder,
                               *(more or TOLD)], capture_output=True, text=True)

    def test_what_comes_out_is_what_every_phone_can_play(self):
        self.assertEqual("", self.loud.stderr)
        for size, wide, high in (("", 640, 360), (".large", 960, 540)):
            film = self.dir / f"out/{CLIP}/loud{size}.mp4"
            told = json.loads(intake.run("ffprobe", "-v", "error", "-show_streams", "-show_packets", "-of", "json", film))
            picture, sound = told["streams"]
            self.assertEqual(("h264", "Main", wide, high, 0, "15/1", "150", "bt709", "tv"), tuple(picture[key] for key in (
                "codec_name", "profile", "width", "height", "has_b_frames", "r_frame_rate", "nb_frames", "color_space",
                "color_range")))
            self.assertEqual(("aac", 1, "48000"), tuple(sound[key] for key in ("codec_name", "channels", "sample_rate")))
            self.assertLess(float(sound["duration"]), 10.05)
            frames = [p for p in told["packets"] if p["codec_type"] == "video"]
            self.assertEqual([i * 1000 for i in range(150)], [p["pts"] for p in frames])
            self.assertEqual([p["pts"] for p in frames], [p["dts"] for p in frames])
            self.assertEqual(list(range(0, 150, 7)), [i for i, p in enumerate(frames) if "K" in p["flags"]])
            data = film.read_bytes()
            self.assertLess(boxes(data).index("moov"), boxes(data).index("mdat"))
            for word in (b"whose", b"x264 - core"):
                self.assertNotIn(word, data)

    def test_the_record_says_where_it_came_from_and_what_it_is(self):
        whence = {"source": "composed", "maker": "tests", "licence": "own work", "date": "2026-01-01"}
        size, strip = {"frames": 150, "fps": 15}, {"columns": 4, "rows": 6, "count": 24}
        row = {"id": "loud", "size": size, "poster": "loud-poster", "strip": {"sheet": "loud-strip", **strip}}
        self.assertEqual({"film": [row]}, tomllib.loads(self.loud.stdout))
        part = {"part_of": f"{CLIP}/loud.mp4"}
        for place, more, names in ((CLIP, size | strip, ("loud.mp4", "loud.large.mp4")), (IMG, part, ("loud-poster.webp",)),
                                   (IMG, part, ("loud-strip.webp",))):
            folder = self.dir / "out" / place
            told = tomllib.loads((folder / (names[0].partition(".")[0] + ".asset.toml")).read_text("utf-8"))
            sums = told.pop("sha256")
            self.assertEqual({**whence, **more}, told)
            self.assertEqual({"input", *names}, set(sums))
            for name, value in sums.items():
                path = self.dir / "loud.mov" if name == "input" else folder / name
                self.assertEqual(value, hashlib.sha256(path.read_bytes()).hexdigest())

    def test_each_still_of_the_strip_is_its_frame(self):
        with Image.open(self.dir / "out" / IMG / "loud-strip.webp") as sheet:
            self.assertEqual((640, 540), sheet.size)
            read = [make_film.read_number(sheet.crop((i % 4 * 160, i // 4 * 90, i % 4 * 160 + 160, i // 4 * 90 + 90)))
                    for i in range(24)]
        self.assertEqual([i * 150 // 24 for i in range(24)], read)
        with Image.open(self.dir / "out" / IMG / "loud-poster.webp") as poster:
            self.assertEqual(((960, 540), 0), (poster.size, make_film.read_number(poster)))

    def test_a_second_run_gives_the_same_bytes_and_mute_takes_the_sound_away(self):
        self.take("loud.mov", "loud", folder="again")
        again = [path for path in (self.dir / "again").rglob("*") if path.is_file()]
        self.assertEqual(7, len(again))
        for path in again:
            self.assertEqual(path.read_bytes(), (self.dir / "out" / path.relative_to(self.dir / "again")).read_bytes(), path.name)
        self.take("loud.mov", "loud", *TOLD, "--mute", folder="mute")
        self.assertFalse(intake.probe(self.dir / "mute" / CLIP / "loud.mp4")[3])

    def test_a_quick_film_is_thinned_and_a_standing_one_stays_upright(self):
        self.ffmpeg("-f", "lavfi", "-i", "testsrc2=s=1080x1920:r=60:d=1", "-preset", "ultrafast", self.dir / "tall.mp4")
        done = self.take("tall.mp4", "tall")
        row = tomllib.loads(done.stdout)["film"][0]
        self.assertEqual({"frames": 30, "fps": 30}, row["size"])
        self.assertEqual({"sheet": "tall-strip", "columns": 6, "rows": 4, "count": 24}, row["strip"])
        track, _, keys, _ = intake.probe(self.dir / "out" / CLIP / "tall.mp4")
        self.assertEqual((360, 640, [0, 15]), (track["width"], track["height"], keys))

    def test_bad_films_are_refused_in_one_sentence(self):
        flat = ("-preset", "ultrafast")
        self.ffmpeg("-f", "lavfi", "-i", "testsrc2=s=960x540:r=20:d=2", "-vf", "setpts='PTS+gt(N,25)*0.3/TB'",
                    "-fps_mode", "vfr", *flat, self.dir / "uneven.mp4")
        self.ffmpeg("-f", "lavfi", "-i", "color=s=960x540:r=5:d=91", *flat, self.dir / "long.mp4")
        self.ffmpeg("-f", "lavfi", "-i", "color=s=1280x540:r=20:d=1", *flat, self.dir / "wide.mp4")
        self.ffmpeg("-f", "lavfi", "-i", "color=s=640x360:r=20:d=1", *flat, self.dir / "little.mp4")
        (self.dir / "text.mp4").write_text("not a film")
        for name, words in (("uneven", "steady rate"), ("long", "91.0 seconds and may run 90"), ("wide", "1280 by 540"),
                            ("little", "360 pixels"), ("text", "cannot work with it")):
            done = self.take(f"{name}.mp4", name, folder="refused")
            with self.subTest(name=name):
                self.assertEqual((1, "", 1), (done.returncode, done.stdout, len(done.stderr.splitlines())))
                self.assertIn(words, done.stderr)
        self.assertEqual([], list((self.dir / "refused").iterdir()))
        self.assertEqual(5, intake.check(*intake.probe(self.dir / "long.mp4")[:2], "opening"))

    def test_nothing_comes_in_without_its_maker_and_licence(self):
        for gone in ("--by", "--licence", "--source", "--episode"):
            at = TOLD.index(gone)
            self.assertEqual(2, self.take("loud.mov", "loud", *TOLD[:at], *TOLD[at + 2:]).returncode)
        for name, words in (("Loud", TOLD), ("loud", [*TOLD, "--by", " "]), ("loud", [*TOLD, "--episode", "0"]),
                            ("loud", [*TOLD, "--source", "generated"])):
            self.assertEqual(1, self.take("loud.mov", name, *words).returncode)

    def test_whoever_was_filmed_has_said_yes(self):
        filmed = ["filmed" if word == "composed" else word for word in TOLD]
        for name, more, told in (("unsaid", [], "say --person or --no-person"),
                                 ("asked", ["--person"], "CLIP_CONSENT_MISSING"),
                                 ("empty", ["--person", "--consent", " "], "plain words")):
            done = self.take("street.mp4", name, *filmed, *more, folder="people")
            self.assertEqual(1, done.returncode, name)
            self.assertIn(told, done.stderr)
        for name, more, person in (("signed", ["--person", "--consent", "folder 7"], True), ("nobody", ["--no-person"], False)):
            self.assertEqual("", self.take("street.mp4", name, *filmed, *more, folder="people").stderr)
            record = tomllib.loads((self.dir / f"people/{CLIP}/{name}.asset.toml").read_text("utf-8"))
            self.assertEqual((person, "folder 7" if person else None), (record["person"], record.get("consent")))
        made = self.take("street.mp4", "drawn", *TOLD, "--person", folder="people")
        self.assertIn("CLIP_CONSENT_MISSING", made.stderr)

    def test_a_strip_wastes_no_place_and_stays_small_enough(self):
        for wide, high in ((160, 90), (90, 160), (160, 160)):
            for count in range(1, 121):
                columns, rows = intake.grid(count, wide, high)
                self.assertTrue(columns * wide <= 2048 and rows * high <= 2048 and 0 <= columns * rows - count < columns)


if __name__ == "__main__":
    unittest.main()
