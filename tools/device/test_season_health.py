"""The reports of the phone are written by hand after the form of each Android version. The first phone brings real ones (P75.12, [DEV])."""
import io
import json
import subprocess
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch

import season_health as health  # it opens the way to tools/book3 for the two below
import season_gate as gate
import test_season_run as run_samples
from season_reports import FAILED, PASSED, WAITING, judge
from test_screen_health import NEW, OLD, power

# Android 9 knows no state of the launch and no service for the heat. 10 and 13 say both, and 13 a few lines more.
STARTED = {
    9: "1767000000.250000001\nStarting: Intent { cmp=x/.A }\nStatus: ok\nActivity: x/.A\nThisTime: 610\nTotalTime: 610\nWaitTime: 640\nComplete\n",
    10: "1767000000.250000001\nStarting: Intent { cmp=x/.A }\nStatus: ok\nLaunchState: COLD\nActivity: x/.A\nTotalTime: 610\nWaitTime: 640\nComplete\n",
    13: "1767000000.250000001\nStarting: Intent { cmp=x/.A }\nStatus: ok\nLaunchState: COLD\nActivity: x/.A\nTotalTime: 610\nWaitTime: 640\nComplete\n",
}
HEAT = {
    9: "Can't find service: thermalservice\n",
    10: "IsStatusOverride: false\nThermalEventListeners:\n\tcallbacks: 1\nThermalStatusListeners:\n\tcallbacks: 0\nThermal Status: 1\nCached temperatures:\n",
    13: "IsStatusOverride: false\nThermalEventListeners:\n\tcallbacks: 2\nThermal Status: 1\nHAL Ready: true\nHAL connection:\n\tThermalHAL 2.0\n",
}
MEMORY = {9: OLD, 10: OLD, 13: NEW}
READY = "1767000001.050   481   481 I Studio  : title ready\n"


class Phone(run_samples.Phone):
    """Answers the questions about its health, too. Each question to the battery takes [draw] millionths of an ampere hour."""

    def __init__(self, *logs, version=13, draw=0, **answers):
        super().__init__(*logs)
        self.charge, self.draw = 4_000_000, draw
        self.answers = {"thermalservice": HEAT[version], "meminfo": MEMORY[version], "force-stop": STARTED[version], "-s Studio:I": READY, **answers}

    def __call__(self, *args):
        text = " ".join(args)
        if "dumpsys battery" in text and "battery" not in self.answers:
            self.charge -= self.draw
            return power(self.charge)
        answer = next((answer for key, answer in self.answers.items() if key in text), None)
        return super().__call__(*args) if answer is None else answer.pop(0) if isinstance(answer, list) else answer


class SeasonHealthTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.folder = Path(folder.name)
        self.hash = run_samples.build(self.folder)
        run_samples.computed(self.folder / "REPORTS", self.hash, run_samples.ENGINE)
        # The clock is asked three times more until an episode is measured, so each lasts ten minutes.
        clock = patch.object(health.time, "monotonic", side_effect=range(0, 10**9, health.TEN_MINUTES // 3))
        for change in (patch.object(health.season_run, "REPORTS", self.folder / "REPORTS"), patch.object(health, "FOLDER", self.folder / "FOLDER"),
                       patch.object(health, "READY_SECONDS", 0), clock):
            change.start()
            self.addCleanup(change.stop)

    def run_season(self, phone, tier="floor", *flags):
        """(exit code, {number: (word, the rest of the line)}, the claim that the gate reads)"""
        with redirect_stdout(io.StringIO()) as out, patch.object(health.time, "sleep"):
            code = health.main([tier, str(self.folder), run_samples.ENGINE, "--new", *flags], adb=phone)
        said = {line[13:29].strip(): (line[:13].strip(), line[29:]) for line in out.getvalue().splitlines()[1:]}
        file = self.folder / f"FOLDER/phone-{tier}.json"
        return code, said, judge(f"phone-{tier}", file.read_text() if file.is_file() else None, "p75", self.hash, run_samples.ENGINE)

    def test_the_reports_of_three_versions_are_read(self):
        for version, heat in {9: None, 10: 1, 13: 1}.items():
            phone = Phone(version=version)
            self.assertEqual((610, 800), health.startup(phone))
            self.assertEqual((heat, 200), (health.heat(HEAT[version]), health.screen_health.memory(health.look(phone)["memory"])))

    def test_a_title_that_opens_late_is_waited_for(self):
        phone = Phone(**{"-s Studio:I": ["", "", READY]})
        self.assertEqual((610, 800), health.startup(phone, wait=lambda pause: None, clock=iter((1, 0, 0)).__next__))

    def test_an_app_that_is_gone_is_not_weighed(self):
        """Without a number meminfo would list every app of the phone."""
        phone = Phone()
        phone.pid = ""
        self.assertEqual({""}, set(health.look(phone).values()))

    def test_a_missing_field_is_not_measured_and_nothing_is_claimed(self):
        whole = run_samples.WHOLE
        for name, answers in {"thermal_status": {"version": 9}, "memory_mb": {"meminfo": "No process found"}, "open_title_ms": {"-s Studio:I": ""},
                              "battery": {"battery": power(4_000_000).replace("Charge counter", "Voltage")}}.items():
            code, said, claim = self.run_season(Phone(*whole, **answers))
            self.assertEqual((2, (health.UNKNOWN, "-"), WAITING), (code, said.pop(name), claim.word), name)
            self.assertEqual({PASSED}, {word for word, _ in said.values()}, name)
        half = Phone(*whole, meminfo=[NEW, "No process found", *[NEW] * 4])
        self.assertEqual(health.UNKNOWN, self.run_season(half)[1]["memory_mb"][0], "one look of six is missing")
        for text in ("", "Thermal Status: ?", HEAT[13] * 2, HEAT[13].replace("Override: false", "Override: true")):
            self.assertIsNone(health.heat(text), text)
        for text in ("", STARTED[13].replace("COLD", "WARM"), STARTED[13].replace("ok", "timeout"), STARTED[13].replace("1767000000.250000001", ""),
                     STARTED[13].replace("TotalTime", "ThisTime")):
            self.assertEqual((None, None), health.startup(Phone(**{"force-stop": text})), text)

    def test_charging_voids_the_battery_line_and_no_other(self):
        code, said, claim = self.run_season(Phone(*run_samples.WHOLE, battery=power(4_000_000, usb="true")))
        self.assertEqual((2, (health.UNKNOWN, "-"), WAITING), (code, said.pop("battery"), claim.word))
        self.assertEqual({PASSED}, {word for word, _ in said.values()})

    def test_the_highest_value_and_its_episode_are_named(self):
        # The last look finds nothing, and that does not hide the heat of the episode before.
        for seen in ((0, 1, 1, 3, 2), (0, 1, 3, 1, 2)):
            heat = [HEAT[13].replace("Status: 1", f"Status: {status}") for status in seen] + [HEAT[9]]
            code, said, claim = self.run_season(Phone(*run_samples.WHOLE, thermalservice=heat))
            self.assertEqual((1, (FAILED, "3.0 of at most 2, episode 2")), (code, said.pop("thermal_status")))
            self.assertEqual({PASSED}, {word for word, _ in said.values()})
        self.assertEqual((FAILED, ("phone-floor: episode 2, phone thermal_status: over_limit",)), claim[:2])

    def test_each_kind_of_phone_has_its_own_limit(self):
        for tier, word in {"floor": PASSED, "middle": PASSED, "reference": FAILED}.items():
            code, said, claim = self.run_season(Phone(*run_samples.WHOLE), tier)
            self.assertEqual((word, word), (said["cold_start_ms"][0], claim.word), tier)
        self.assertEqual("610.0 of at most 400, episode 1", said["cold_start_ms"][1])
        # Two thousand megabytes are too many for any phone, and a limit without a place is no limit.
        self.assertEqual(FAILED, self.run_season(Phone(*run_samples.WHOLE, meminfo=NEW.replace("204800", "2048000")), "reference")[1]["memory_mb"][0])
        with patch.object(health, "limits", return_value=({"memory_mb": 1}, ["budgets.md has no such row"])), self.assertRaisesRegex(RuntimeError, "no such row"):
            health.bounds("floor")
        screens = health.tomllib.loads((health.ROOT / "docs/book3/screens.toml").read_text())["screen"]
        self.assertEqual([], [screen for screen in screens if screen["battery"] > health.bounds("floor")["battery"]])

    def test_the_battery_is_held_against_ten_minutes(self):
        limit = health.bounds("floor")["battery"]
        for percent, word in {limit: PASSED, limit + 0.1: FAILED}.items():
            # power() stands at 80 percent, and the counter begins at four million.
            draw = round(percent / 80 * 4_000_000)
            first = {"battery": [power(4_000_000), power(4_000_000 - draw), *[power(4_000_000)] * 4]}
            code, said, _ = self.run_season(Phone(*run_samples.WHOLE, **first))
            self.assertEqual((word, f"{percent:.1f} of at most {limit:g}, episode 1"), said["battery"])
        twenty = patch.object(health.time, "monotonic", side_effect=range(0, 10**9, 2 * health.TEN_MINUTES // 3))
        with twenty:
            first = {"battery": [power(4_000_000), power(4_000_000 - draw), *[power(4_000_000)] * 4]}
            self.assertEqual(f"{percent / 2:.1f} of at most {limit:g}, episode 1", self.run_season(Phone(*run_samples.WHOLE, **first))[1]["battery"][1])

    def test_the_gate_reads_what_a_whole_season_has_written(self):
        code, _, claim = self.run_season(Phone(*run_samples.WHOLE))
        most = {key: health.bounds("floor")[key] for key in gate.PHONE}
        self.assertEqual((0, PASSED, PASSED), (code, claim.word, gate.hold(claim, "phone-floor", most, gate.TAKEN).word))
        self.assertEqual((3, {"cold_start_ms": 610, "open_title_ms": 800, "memory_mb": 200, "thermal_status": 1, "battery": 0}),
                         (claim.report["seen"], claim.report["numbers"]))

    def test_a_plain_season_proves_the_plain_claim_and_no_other(self):
        code, _, floor = self.run_season(Phone(*run_samples.WHOLE), "floor", "--plain")
        said = judge("phone-plain", (self.folder / "FOLDER/phone-plain.json").read_text(), "p75", self.hash, run_samples.ENGINE)
        self.assertEqual((0, PASSED, 3, WAITING), (code, said.word, said.report["seen"], floor.word))

    def test_a_crash_is_reported_and_an_open_season_is_not(self):
        code, _, claim = self.run_season(Phone(run_samples.ended(1), run_samples.CRASHED))
        self.assertEqual((1, ("phone-floor: episode 2, season floor: crash",), 2), (code, claim.reasons, claim.report["seen"]))
        code, said, claim = self.run_season(Phone(*run_samples.WHOLE), "middle", "--live")
        self.assertEqual((2, {health.UNKNOWN}, WAITING), (code, {word for word, _ in said.values()}, claim.word))
        lines = (self.folder / "REPORTS/season-middle-live-health.jsonl").read_text().splitlines()
        self.assertEqual(["build", "engine", "tier", "episode", *health.bounds("middle")], list(json.loads(lines[0])))
        self.assertEqual(1, len(lines))

    def test_from_the_shell_a_stop_is_2_and_no_traceback(self):
        run_samples.build(self.folder, package="studio.app.phonecheck")
        for file in (health.__file__, health.season_run.__file__):
            said = subprocess.run([sys.executable, file, "floor", self.folder, "e1"], capture_output=True, text=True)
            self.assertEqual((2, "", "STOP  This app"), (said.returncode, said.stderr, said.stdout[:14]))


if __name__ == "__main__":
    unittest.main()
