"""Recordings are drawn here with known times, so the ruler is held against a ruler."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

import numpy as np

sys.path.insert(0, str(Path(__file__).parents[1]))
import measure

FPS, WIDE, HIGH = 60, 360, 640
FRAME = 1000 / FPS


def film(path, frame_at, count, sound_at=None, keep=lambda i: True):
    """A lossless recording. Skipped pictures leave a hole in its clock, as a screen recorder does."""
    frames = b"".join(frame_at(i).astype(np.uint8).tobytes() for i in range(count))
    kept = "+".join(f"eq(n\\,{i})" for i in range(count) if keep(i)) if not all(map(keep, range(count))) else "1"
    sound = ["-f", "lavfi", "-t", str(count / FPS), "-i",
             f"aevalsrc='if(between(t,{(sound_at or 0) / 1000},{(sound_at or 0) / 1000 + .1}),0.5*sin(2*PI*440*t),0)':s=48000"] if sound_at else []
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "gray", "-s", f"{WIDE}x{HIGH}", "-r", str(FPS),
                    "-i", "-", *sound, "-vf", f"select='{kept}'", "-fps_mode", "passthrough", "-c:v", "libx264", "-qp", "4",
                    "-preset", "ultrafast", "-c:a", "pcm_s16le", str(path)], input=frames, check=True)


class MeasureTest(unittest.TestCase):
    def setUp(self):
        place = tempfile.TemporaryDirectory()
        self.addCleanup(place.cleanup)
        self.path = Path(place.name) / "take.mkv"
        self.box = [{"name": "it", "box": [0.0, 0.0, 1.0, 1.0], "kind": "change"}]
        texture = np.random.default_rng(1).integers(40, 220, (HIGH * 3 // 8, WIDE // 8))
        self.tall = np.kron(texture, np.ones((8, 8)))

    def near(self, wanted, found, frames=1.0):
        self.assertLessEqual(abs(wanted - found), frames * FRAME + .6, f"{found} instead of {wanted}")

    def fade(self, start, length, curve=lambda t: t):
        def frame(i):
            part = curve(min(1, max(0, (i - start) / length)))
            picture = np.full((HIGH, WIDE), 30.0)
            picture[300:420, 20:300] = 30 + 180 * part
            return picture
        return frame

    def test_a_fade_begins_and_lasts_as_drawn(self):
        film(self.path, self.fade(20, 12), 60)
        row, = measure.measure(self.path, self.box)
        self.near(20 * FRAME, row["at"])
        self.near(12 * FRAME, row["ms"])
        for goal in (10, 50, 90):
            self.near(12 * FRAME * goal / 100, row[f"t{goal}"])
        self.assertEqual((0, None), (row["past"], row["sound"]))

    def test_a_slide_is_followed_with_its_curve_and_its_swing(self):
        def curve(t):
            return 1 - np.exp(-6 * t) * np.cos(9 * t) if t < 1 else 1.0

        def frame(i):
            top = round(300 * curve(min(1, max(0, (i - 15) / 30))))
            return self.tall[400 - top: 400 - top + HIGH]
        film(self.path, frame, 60)
        row, = measure.measure(self.path, [dict(self.box[0], kind="move")])
        self.near(15 * FRAME, row["at"])
        self.assertLessEqual(abs(row["pixels"] - 300), 8)
        clock = np.linspace(0, 1, 3001)
        way = np.array([curve(t) for t in clock])
        for goal in (10, 50, 90):
            self.near(clock[np.argmax(way >= goal / 100)] * 30 * FRAME, row[f"t{goal}"], 1.5)
        self.assertLessEqual(abs(row["past"] - (way.max() - 1) * 100), 3)

    def test_the_sound_is_set_beside_the_picture(self):
        film(self.path, self.fade(30, 10), 60, sound_at=30 * FRAME - 50)
        row, = measure.measure(self.path, self.box)
        self.near(50, row["sound"])

    def test_a_recorder_that_skips_pictures_does_not_stretch_time(self):
        film(self.path, self.fade(30, 12), 70, keep=lambda i: i not in range(3, 28) and i != 35)
        row, = measure.measure(self.path, self.box)
        self.near(12 * FRAME, row["ms"])
        self.near(30 * FRAME, row["at"], 2)

    def test_a_recorder_that_sleeps_until_something_moves_does_not_move_the_beginning(self):
        film(self.path, self.fade(30, 12), 70, keep=lambda i: i not in range(3, 31))
        row, = measure.measure(self.path, self.box)
        self.near(30 * FRAME, row["at"])
        self.near(12 * FRAME, row["ms"])
        self.near(6 * FRAME, row["t50"])

    def test_two_movements_with_a_sleep_between_stay_two(self):
        first, second = self.fade(10, 8), self.fade(60, 8)
        film(self.path, lambda i: (first(i) + second(i)) / 2, 90, keep=lambda i: i not in range(19, 61))
        rows = measure.measure(self.path, self.box)
        self.assertEqual(2, len(rows))
        for wanted, row in zip((10, 60), rows):
            self.near(wanted * FRAME, row["at"])
            self.near(8 * FRAME, row["ms"])

    def test_the_soft_end_of_a_curve_belongs_to_it(self):
        film(self.path, self.fade(20, 36, lambda t: 1 - 2 ** (-10 * t) if t < 1 else 1), 90)
        row, = measure.measure(self.path, self.box)
        self.near(20 * FRAME, row["at"])
        self.near(.1 * 36 * FRAME, row["t50"])
        self.near(.332 * 36 * FRAME, row["t90"])

    def test_the_soft_beginning_of_a_curve_belongs_to_it(self):
        film(self.path, self.fade(20, 36, lambda t: 2 ** (10 * t - 10) if t > 0 else 0), 90)
        row, = measure.measure(self.path, self.box)
        self.assertLessEqual(row["at"], (20 + .5 * 36) * FRAME, "seen as soon as a fortieth of it is there")
        self.near((20 + .9 * 36) * FRAME, row["at"] + row["t50"])

    def test_a_picture_track_that_starts_late_keeps_its_distance_to_the_sound(self):
        film(self.path, self.fade(20, 10), 60, sound_at=500)
        late = self.path.with_name("late.mkv")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-itsoffset", "0.3", "-i", str(self.path), "-i", str(self.path),
                        "-map", "0:v", "-map", "1:a", "-c", "copy", str(late)], check=True)
        row, = measure.measure(late, self.box)
        self.near(20 * FRAME + 300 - 500, row["sound"])

    def test_one_picture_alone_is_refused(self):
        film(self.path, self.fade(0, 1), 1)
        with self.assertRaises(measure.Refused):
            measure.measure(self.path, self.box)

    def test_a_sound_track_that_starts_late_is_heard_when_it_is(self):
        film(self.path, self.fade(30, 10), 60, sound_at=30 * FRAME - 50)
        late = self.path.with_name("late.mkv")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", str(self.path), "-ss", "0.3", "-i", str(self.path), "-map", "0:v",
                        "-map", "1:a", "-c:v", "copy", "-c:a", "pcm_s16le", "-af", "asetpts=PTS+0.3/TB", str(late)], check=True)
        row, = measure.measure(late, self.box)
        self.near(50, row["sound"])

    def test_a_slow_slide_adds_up_from_parts_of_a_row(self):
        def frame(i):
            top = round(30 * min(1, max(0, (i - 15) / 60)))
            return self.tall[400 - top: 400 - top + HIGH]
        film(self.path, frame, 90)
        row, = measure.measure(self.path, [dict(self.box[0], kind="move")])
        self.assertLessEqual(abs(row["pixels"] - 30), 2)

    def test_a_recording_stored_on_its_side_is_measured_upright(self):
        def frame(i):
            top = round(300 * min(1, max(0, (i - 15) / 30)))
            return self.tall[400 - top: 400 - top + HIGH]
        film(self.path, frame, 60)
        side, turned = self.path.with_name("side.mp4"), self.path.with_name("turned.mp4")
        call = ["ffmpeg", "-v", "error", "-y"]
        subprocess.run([*call, "-i", str(self.path), "-vf", "transpose=2", "-c:v", "libx264", "-qp", "4", str(side)], check=True)
        subprocess.run([*call, "-display_rotation", "-90", "-i", str(side), "-c", "copy", str(turned)], check=True)
        row, = measure.measure(turned, [dict(self.box[0], kind="move")])
        self.assertLessEqual(abs(row["pixels"] - 300), 8)

    def test_a_trimmed_recording_keeps_the_clock_of_what_is_shown(self):
        film(self.path, self.fade(40, 12), 80, keep=lambda i: i not in (5, 6, 7, 8, 9, 10, 11, 44, 45))
        whole, cut = self.path.with_name("whole.mp4"), self.path.with_name("cut.mp4")
        call = ["ffmpeg", "-v", "error", "-y"]
        subprocess.run([*call, "-i", str(self.path), "-fps_mode", "passthrough", "-c:v", "libx264", "-qp", "4", "-g", "300",
                        str(whole)], check=True)
        subprocess.run([*call, "-ss", "0.3", "-i", str(whole), "-c", "copy", str(cut)], check=True)
        row, = measure.measure(cut, self.box)
        self.near(40 * FRAME - 300, row["at"], 2)
        self.near(12 * FRAME, row["ms"])

    def test_two_movements_stay_two_and_noise_is_none(self):
        first, second, dice = self.fade(10, 8), self.fade(50, 8), np.random.default_rng(2)

        def frame(i):
            return (first(i) + second(i)) / 2 + dice.integers(-3, 4, (HIGH, WIDE))
        film(self.path, frame, 80)
        self.assertEqual(2, len(measure.measure(self.path, self.box)))

    def test_two_recordings_give_the_difference(self):
        film(self.path, self.fade(10, 12), 40)
        quick = self.path.with_name("quick.mkv")
        film(quick, self.fade(10, 6), 40)
        ours, theirs = measure.measure(self.path, self.box), measure.measure(quick, self.box)
        text = measure.compare(ours, theirs, self.box)
        self.assertRegex(text, r"it, 1 and 1 times: ms \d+/\d+ \(\+(8|9|10|11)\d\)")

    def test_something_that_is_no_recording_is_refused(self):
        self.path.write_bytes(b"nothing")
        with self.assertRaises(measure.Refused):
            measure.measure(self.path, self.box)


if __name__ == "__main__":
    unittest.main()
