"""Failures must survive stale output, skipped tests and absent measurements."""
import json
import tempfile
import tomllib
import unittest
from pathlib import Path

from slice_check import budget_checks, ledger_check, story_checks, suite_check


class SliceChecks(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.report = self.root / "facts.json"

    def test_missing_source_invalidates_an_earlier_accepted_result(self):
        app = self.root / "app"
        src = app / "src/test/kotlin/demo/GameTest.kt"
        xml = app / "build/test-results/testDebugUnitTest/TEST-demo.GameTest.xml"
        for path in (src, xml):
            path.parent.mkdir(parents=True)
        src.write_text("package demo\ninternal class GameTest\n")
        green = ('<testsuite name="demo.GameTest" tests="1" skipped="0" errors="0" failures="0">'
                 '<testcase name="play" classname="demo.GameTest"/></testsuite>')
        xml.write_text(green)
        self.assertTrue(suite_check(app, "demo.GameTest")[0])
        debug = app / "src/testDebug/kotlin/demo/GameTest.kt"
        release = app / "src/testRelease/kotlin/demo/GameTest.kt"
        for path in (debug, release):
            path.parent.mkdir(parents=True)
        debug.write_text(src.read_text())
        self.assertEqual(suite_check(app, "demo.GameTest"), (False, "duplicate source"))
        src.unlink()
        self.assertTrue(suite_check(app, "demo.GameTest")[0])
        debug.rename(release)
        self.assertEqual(suite_check(app, "demo.GameTest"), (False, "source missing"))
        src.write_text("package demo\nclass GameTest\n")
        for tag in ("skipped", "error", "failure"):
            xml.write_text(green.replace("/></testsuite>", f"><{tag}/></testcase></testsuite>"))
            self.assertFalse(suite_check(app, "demo.GameTest")[0])

    def test_only_the_release_campaign_task_supplies_campaign_results(self):
        sim = self.root / "sim"
        cls = "studio.sim.FinalCampaignTest"
        src = sim / "src/test/kotlin/studio/sim/FinalCampaignTest.kt"
        src.parent.mkdir(parents=True)
        src.write_text("package studio.sim\nclass FinalCampaignTest\n")
        result = sim / "build/test-results"
        xml = result / "test" / f"TEST-{cls}.xml"
        xml.parent.mkdir(parents=True)
        xml.write_text(f'<testsuite name="{cls}" tests="1" skipped="0" errors="0" failures="0">'
                       f'<testcase name="campaign" classname="{cls}"/></testsuite>')
        self.assertFalse(suite_check(sim, cls)[0])
        campaign = result / "finalCampaign"
        campaign.mkdir()
        xml.rename(campaign / xml.name)
        self.assertTrue(suite_check(sim, cls)[0])

    def test_repeated_episode_cannot_substitute_for_another(self):
        spec = dict(report=self.report.name, episodes=[1, 2], fields=["pins"],
                    errors=0, coverage=100, packBytes=60000)
        row = {"episode": 1, "bytes": 60000}
        self.report.write_text(json.dumps(dict(episodes=[row, row], errors=0, bindingErrors=0, pins=99)))
        failed = {name for name, passed, _ in story_checks(self.root, spec) if not passed}
        self.assertEqual(failed, {"e01.packBytes", "e02.packBytes", "e01.pinsPercent"})

    def test_only_missing_device_readings_may_wait(self):
        spec = {"report": self.report.name, "below": {"ms": 90}}

        def outcome():
            return next(budget_checks(self.root, "timing", spec))[1]

        self.assertFalse(outcome())
        spec["device"] = True
        self.assertIsNone(outcome())
        for value in (90, 91, -1, True, None, "0", float("nan")):
            self.report.write_text(json.dumps({"ms": value}))
            self.assertIs(outcome(), False)
        self.report.write_text('{"ms":89.9}')
        self.assertTrue(outcome())

    def test_release_producers_require_positive_whole_readings(self):
        spec = tomllib.loads((Path(__file__).parents[1] / "docs/book1/slice.toml").read_text())
        for name, key, upper in (("release", "baseBytes", 15000000),
                                 ("release", "largestEpisodeBytes", 60000),
                                 ("campaign", "elapsedMs", 89999)):
            budget = dict(spec["budgets"][name], report=self.report.name)
            for value, expected in ((0, False), (True, False), (1.5, False), (1, True),
                                    (upper, True), (upper + 1, False)):
                with self.subTest(key=key, value=value):
                    self.report.write_text(json.dumps({key: value}))
                    results = {label: ok for label, ok, _ in budget_checks(self.root, name, budget)}
                    self.assertIs(results[f"{name}.{key}"], expected)

    def test_device_readings_at_zero(self):
        spec = tomllib.loads((Path(__file__).parents[1] / "docs/book1/slice.toml").read_text())
        for tier in ("floor", "reference"):
            budget = dict(spec["budgets"][tier], report=self.report.name)
            limits = budget["maximum"]
            for key in limits:
                with self.subTest(tier=tier, key=key):
                    self.report.write_text(json.dumps({**limits, key: 0, "driverFailures": 0}))
                    failed = {name for name, ok, _ in budget_checks(self.root, tier, budget) if not ok}
                    expected = set() if key in ("jankPercent", "returnMb") else {f"{tier}.{key}"}
                    self.assertEqual(failed, expected)

    def test_ledger_count_rejects_a_duplicate(self):
        ledger = self.root / "ledger.csv"
        ledger.write_text("id,checks\nP01.01,1\nP01.01,2\n")
        self.assertFalse(ledger_check(ledger, 2)[0])
