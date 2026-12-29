"""The samples are written by hand after the form of each Android version. The first phone brings real ones (P75.08, [DEV])."""
import unittest

import screen_health as health

LINE = {"memory_mb": 220, "decoders": 1, "frame_ms": 16.6, "battery": 2.5, "heat": 2}
COOL = "IsStatusOverride: false\nThermalEventListeners:\n\tcallbacks: 3\nThermal Status: 0\nCached temperatures:\n"
OLD = " App Summary\n     TOTAL:   204800       TOTAL SWAP PSS:     1200\n Objects\n"
NEW = "** MEMINFO in pid 481 [x] **\n        TOTAL   204800   1 2 3\n     TOTAL PSS:   204800            TOTAL RSS:   301556       TOTAL SWAP PSS:      1200\n"
DRAWN = "Stats since: 1ns\nTotal frames rendered: 1200\nJanky frames: 12 (1.00%)\n90th percentile: 9ms\n95th percentile: 14ms\n99th percentile: 30ms\n"


def codecs(*clients):
    text = "ResourceManagerService: 0x1\n  Policies:\n    SupportsMultipleSecureCodecs: 1\n  Processes:\n"
    for pid, resource in clients:
        text += f"    Pid: {pid}\n      Client:\n        Id: 9\n        Name: codec\n        Resources:\n          {resource}\n          graphic-memory/unspecified subtype:[6]\n"
    return text


def power(counter, level=80, usb="false"):
    return f"Current Battery Service state:\n  AC powered: false\n  USB powered: {usb}\n  Wireless powered: false\n  Charge counter: {counter}\n  level: {level}\n  scale: 100\n"


def look(memory=NEW, decoders=codecs((481, "non-secure-codec/video-codec:[1]")), battery=power(4_000_000), heat=COOL):
    return {"memory": memory, "decoders": decoders, "battery": battery, "heat": heat}


class ScreenHealthTest(unittest.TestCase):
    def test_the_forms_of_three_versions_are_read(self):
        self.assertEqual((200, 200), (health.memory(OLD), health.memory(NEW)))
        for resource in ("non-secure-codec/video-codec:[1]", "secure-codec/video-codec:[1]", "non-secure-codec/hw-video-codec:[1]"):
            self.assertEqual(1, health.decoders(codecs((481, resource)), 481))
        self.assertEqual(14, health.frames(DRAWN))
        self.assertAlmostEqual(2.0, health.battery(power(4_000_000), power(3_900_000)))

    def test_only_the_decoders_of_this_app_and_only_for_pictures_count(self):
        many = codecs((481, "non-secure-codec/video-codec:[1]"), (77, "non-secure-codec/video-codec:[1]"), (481, "non-secure-codec/audio-codec:[1]"), (481, "secure-codec/video-codec:[1]"))
        self.assertEqual((2, 1, 0), tuple(health.decoders(many, pid) for pid in (481, 77, 4)))

    def test_a_missing_field_is_not_measured_and_never_a_zero(self):
        for text in ("", "TOTAL PSS: unavailable", NEW + NEW, NEW.replace("204800            TOTAL RSS", "0            TOTAL RSS")):
            self.assertIsNone(health.memory(text))
        self.assertIsNone(health.decoders("Can't find service: media.resource_manager", 481))
        self.assertIsNone(health.frames(DRAWN.replace("95th", "96th")))
        self.assertIsNone(health.frames(DRAWN.replace("1200", "0")))
        found = health.numbers([look(), look(memory=""), look()], DRAWN, 481)
        self.assertEqual("not measured", dict((name, word) for name, _, _, word in health.judge(LINE, found))["memory_mb"])

    def test_charging_voids_the_battery_line(self):
        full, less = power(4_000_000), power(3_900_000)
        for pair in ((power(4_000_000, usb="true"), less), (full, power(3_900_000, usb="true")), (full, ""), (full, less.replace("Charge counter", "Voltage")), (power(0), less)):
            self.assertIsNone(health.battery(*pair))

    def test_the_worst_moment_counts_and_the_limit_itself_is_kept(self):
        heavy = NEW.replace("204800            TOTAL RSS", f"{221 * 1024}            TOTAL RSS")
        words = lambda looks: {name: word for name, _, _, word in health.judge(LINE, health.numbers(looks, DRAWN, 481))}
        self.assertEqual({"passed"}, set(words([look(), look(battery=power(3_875_000))]).values()))
        self.assertEqual("failed", words([look(), look(memory=heavy), look()])["memory_mb"])
        self.assertEqual("failed", words([look(), look(battery=power(3_874_000))])["battery"])

    def test_a_phone_that_grew_hot_in_between_is_named(self):
        hot = COOL.replace("Status: 0", "Status: 3")
        self.assertEqual((0, 3), (health.heat(COOL), health.heat(hot)))
        for text in ("", "Can't find service: thermalservice", COOL.replace("Override: false", "Override: true"), COOL + COOL):
            self.assertIsNone(health.heat(text))
        words = lambda middle: {name: word for name, _, _, word in health.judge(LINE, health.numbers([look(), look(heat=middle), look()], DRAWN, 481))}
        self.assertEqual(["failed", "passed", "not measured"], [words(text)["heat"] for text in (hot, COOL.replace("Status: 0", "Status: 2"), "")])

    def test_a_room_is_turned_to_and_fro_until_the_next_look(self):
        now, said = [0.0], []

        def adb(*args):
            said.append(args[1:])
            now[0] += health.SWIPE_MS / 1000 if args[1] == "input" else 0
            return "Physical size: 1440x3200\nOverride size: 1080x2400"

        health.turning(adb, lambda: now[0])(4)
        there, back = ("input", "swipe", "270", "800", "810", "800", "1500"), ("input", "swipe", "810", "800", "270", "800", "1500")
        self.assertEqual([("wm", "size"), there, back, there], said)
        with self.assertRaisesRegex(RuntimeError, "how large"):
            health.turning(lambda *args: "")

    def test_ten_minutes_are_watched_and_a_new_start_of_the_app_voids_them(self):
        now, pids = [0], ["481"]

        def wait(seconds):
            now[0] += seconds

        def adb(*args):
            return {"getprop": "0", "pidof": pids[-1 if now[0] >= health.SECONDS else 0]}.get(args[1], " ".join(args[1:]))

        looks, drawn, pid = health.watch(adb, "x", health.SECONDS, wait, lambda: now[0])
        self.assertEqual((31, "481", "dumpsys gfxinfo x", "dumpsys meminfo 481"), (len(looks), pid, drawn, looks[0]["memory"]))
        now[0] = 0
        pids.append("482")
        with self.assertRaisesRegex(RuntimeError, "again"):
            health.watch(adb, "x", health.SECONDS, wait, lambda: now[0])

    def test_no_app_and_an_emulator_are_refused(self):
        for answers in ({"getprop": "1", "pidof": "481"}, {"getprop": "", "pidof": ""}):
            with self.assertRaises(RuntimeError):
                health.watch(lambda *args: answers.get(args[1], ""), "x", 0)


if __name__ == "__main__":
    unittest.main()
