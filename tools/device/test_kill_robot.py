import unittest
from unittest.mock import patch

from kill_robot import Frame, observations, play, verify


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

    def test_read_the_last_published_checkpoint_not_the_first(self):
        verify(self.shown, 3000, self.after)
        for bad in [self.after._replace(inputs=4, digest="a" * 64), self.after._replace(digest="a" * 64),
                    self.after._replace(inputs=6), self.after._replace(revealed=10)]:
            with self.assertRaises(RuntimeError):
                verify(self.shown, 3000, bad)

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

    def test_twenty_live_stops_use_the_frame_published_during_each_delay(self):
        launch = -1
        stopped = False
        stops = 0

        def adb(cmd, text):
            nonlocal launch, stopped, stops
            if cmd[1] == "logcat":
                def frame(event, n):
                    return f"123 {event} {launch} {n} {n:064x} {n} 1000\n"
                log = frame("AFTER", launch + 1) if launch else ""
                log += frame("BEFORE", launch + 1)
                return log + frame("BEFORE", launch + 2) if stopped else log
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

        with patch("kill_robot.subprocess.check_output", adb), patch("kill_robot.time.sleep"), patch("builtins.print"):
            play("adb", "studio.app.devicetest", "123")
        self.assertEqual(20, stops)
        self.assertEqual(20, launch)
