import unittest
from unittest.mock import patch

from kill_robot import Frame, observations, places, play, uptime_ms, verify


class KillRobotTest(unittest.TestCase):
    def setUp(self):
        self.shown = [Frame("BEFORE", 4, "a" * 64, 10, 100),
                      Frame("BEFORE", 5, "b" * 64, 11, 1000),
                      Frame("BEFORE", 5, "b" * 64, 12, 1001)]
        self.after = Frame("AFTER", 5, "b" * 64, 11, 9000)

    def test_only_matching_process_and_round_count(self):
        log = f"321 FAIL 8 DiskFull\n123 FAIL 9 Timeout\n123 AFTER 8 5 {'b' * 64} 11 9000"
        self.assertEqual([self.after], observations(log, "123", 8))
        with self.assertRaises(RuntimeError):
            observations(log, "123", 9)

    def read_frames(self, *frames):
        log = "\n".join(f"123 {f.event} 8 {f.inputs} {f.digest} {f.revealed} {f.elapsed}" for f in frames)
        return observations(log, "123", 8)

    def test_prediction_can_precede_an_older_count_acknowledgement(self):
        pending = Frame("NEXT", 6, "c" * 64, 12, 1002)
        frames = [self.after._replace(elapsed=999), *self.shown[1:], pending, self.shown[-1]._replace(elapsed=1003)]
        self.assertEqual(frames, self.read_frames(*frames))

    def test_rejects_duplicate_or_out_of_order_launch_events(self):
        before = self.after._replace(event="BEFORE")
        ended = self.after._replace(event="ENDED")
        for frames in [(self.after, self.after), (before, self.after), (ended, before),
                       (self.after._replace(event="UNKNOWN"),)]:
            with self.subTest(frames=frames), self.assertRaises((RuntimeError, ValueError)):
                self.read_frames(*frames)

    def test_new_count_requires_one_matching_prediction(self):
        prediction = Frame("NEXT", 6, "c" * 64, 11, 9000)
        ack = prediction._replace(event="BEFORE")
        self.assertEqual([self.after, prediction, ack], self.read_frames(self.after, prediction, ack))
        for tail in [(ack,), (prediction, prediction), (prediction, ack._replace(digest="d" * 64)),
                     (prediction._replace(inputs=7),), (prediction._replace(revealed=12),),
                     (ack._replace(inputs=5),), (ack._replace(inputs=4),)]:
            with self.subTest(tail=tail), self.assertRaises(RuntimeError):
                self.read_frames(self.after, *tail)

    def test_rejects_elapsed_time_moving_backwards(self):
        with self.assertRaises((RuntimeError, ValueError)):
            self.read_frames(self.after, self.after._replace(event="BEFORE", elapsed=8999))

    def test_counts_and_elapsed_time_are_unsigned_decimal_fields(self):
        for field in ("inputs", "revealed", "elapsed"):
            for value in ("-1", "+1", "1_0", "unknown"):
                with self.subTest(field=field, value=value), self.assertRaises((RuntimeError, ValueError)):
                    self.read_frames(self.after._replace(**{field: value}))

    def test_failure_hides_run_id_and_raw_detail(self):
        token = "960015321"
        detail = "synthetic-private-detail"
        with self.assertRaises(RuntimeError) as failure:
            observations(f"{token} FAIL 8 {detail}", token, 8)
        self.assertNotIn(token, str(failure.exception))
        self.assertNotIn(detail, str(failure.exception))

    def test_read_the_last_published_checkpoint_not_the_first(self):
        verify(self.shown, 3000, self.after)
        for bad in [self.after._replace(inputs=4, digest="a" * 64), self.after._replace(digest="a" * 64),
                    self.after._replace(inputs=6), self.after._replace(revealed=10)]:
            with self.assertRaises(RuntimeError):
                verify(self.shown, 3000, bad)

    def test_uptime_preserves_the_exact_two_second_deadline(self):
        checkpoint = self.shown[-1]._replace(elapsed=10)
        shown = [self.shown[0]._replace(elapsed=9), checkpoint]
        killed = uptime_ms("2.01 0.00\r\n")
        self.assertEqual(2010, killed)
        with self.assertRaises(RuntimeError):
            verify(shown, killed, self.after)
        for report in ["-1.00 0.00", "", "NaN", "2.01", "2.01 0.00\n3.25 0.00"]:
            with self.subTest(report=report), self.assertRaises(ValueError):
                uptime_ms(report)

    def test_deadline_uses_kill_time_not_last_event_or_restart_time(self):
        verify(self.shown, 3000, self.after)
        with self.assertRaises(RuntimeError):
            verify(self.shown, 3001, self.after)

    def test_unpublished_write_requires_the_actual_predicted_hash(self):
        self.shown.append(Frame("NEXT", 6, "c" * 64, 12, 1100))
        self.shown.append(self.shown[-2]._replace(elapsed=1101))
        verify(self.shown, 3000, self.after._replace(inputs=6, digest="c" * 64))
        with self.assertRaises(RuntimeError):
            verify(self.shown, 3000, self.after._replace(inputs=6))

    def test_the_places_of_a_seed_are_always_the_same_and_never_the_end(self):
        self.assertEqual(places("a-1", 40), places("a-1", 40))
        self.assertEqual(20, len({tuple(places(f"a-{number}", 400)) for number in range(20)}))
        for answers, most in ((0, 0), (1, 0), (2, 1), (3, 2), (40, 3)):
            for seed in range(50):
                found = places(seed, answers)
                self.assertEqual((most, sorted(set(found))), (len(found), found))
                self.assertTrue(all(1 <= answer < answers for answer in found), found)

    def test_twenty_live_stops_use_the_frame_published_during_each_delay(self):
        launch = -1
        stopped = False
        stops = 0

        def adb(cmd, text, **kwargs):
            nonlocal launch, stopped, stops
            if cmd[1] == "logcat":
                def frame(event, n):
                    return f"123 {event} {launch} {n} {n:064x} {n} 1000\n"
                log = frame("AFTER", launch + 1) if launch else ""
                log += frame("BEFORE", launch + 1)
                pending = f"123 NEXT {launch} {launch+2} {launch+2:064x} {launch+1} 1000\n"
                return log + pending + frame("BEFORE", launch + 2) if stopped else log
            if "start" in cmd:
                launch += 1
                stopped = False
                self.assertEqual(str(launch == 0).lower(), cmd[-1])
            if "/proc/uptime" in cmd[-1]:
                self.assertIn("am force-stop", cmd[-1])
                stops += 1
                stopped = True
                return "3.25 0.00"
            return ""

        moments = []
        for seed in (None, "7", "7"):
            launch, stops = -1, 0
            with patch("kill_robot.subprocess.check_output", adb), patch("kill_robot.time.sleep") as sleep, patch("builtins.print") as said:
                play("adb", "studio.app.devicetest", "123", seed)
            self.assertEqual((20, 20), (stops, launch))
            self.assertRegex(said.call_args_list[0].args[0], r"^Seed \d+$")
            moments.append(sleep.call_args_list)
        self.assertEqual(moments[1], moments[2], "the same seed kills at the same moments")
        self.assertNotEqual(moments[0], moments[1])


if __name__ == "__main__":
    unittest.main()
