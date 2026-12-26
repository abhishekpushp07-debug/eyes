"""Failures must survive stale output, skipped tests and absent measurements."""
import json
import re
import tempfile
import tomllib
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

from slice_check import budget_checks, checks, ledger_check, story_checks, suite_check


ROOT = Path(__file__).resolve().parents[1]
MOUNTED = {
    "studio.app.E1SliceTest": ("firstRight", "otherRegion", "voiceAndSecondChance", "allEngineOutcomes"),
    "studio.app.SeasonUiSmokeTest": ("firstRight", "seeded"),
    "studio.app.A11yAuditTest": ("episodeOnePicturesAndLabels", "largeText", "doubleText"),
}
SECOND = "studio.app.SecondTitleTest"
SHIP = "shippedCatalogAndSaves"
INTERRUPTIONS = "studio.app.AbuseRunTest"
BEST_RUN = ("interruptionsAndRecreationPreserveTheBESTRoute",)
RELEASE = "studio.app.ReleaseAuditTest"
AUDITS = ("bothReleaseHostsAndSecondaryDexAreChecked", "inspectReleaseOrVerifyTheChecks")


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

    def test_required_methods_match_the_mounted_and_release_sources(self):
        spec = tomllib.loads((ROOT / "docs/book1/slice.toml").read_text())
        for cls, methods in {**MOUNTED, INTERRUPTIONS: BEST_RUN, RELEASE: AUDITS, SECOND: (SHIP,)}.items():
            with self.subTest(cls=cls):
                self.assertIn(cls, spec["suites"]["app"])
                self.assertCountEqual(spec.get("requiredMethods", {}).get(cls, []), methods)
                source = ROOT / "app/src/test/kotlin" / (cls.replace(".", "/") + ".kt")
                declared = re.findall(r"(?m)^\s*@Test\s+fun\s+(\w+)\s*\(", source.read_text())
                self.assertCountEqual(declared, methods)

    def app_result(self, cls, methods, task="testDebugUnitTest", skipped=None):
        package, name = cls.rsplit(".", 1)
        source = self.root / "app/src/test/kotlin" / (cls.replace(".", "/") + ".kt")
        source.parent.mkdir(parents=True, exist_ok=True)
        source.write_text(f"package {package}\ninternal class {name}\n")
        xml = self.root / "app/build/test-results" / task / f"TEST-{cls}.xml"
        xml.parent.mkdir(parents=True, exist_ok=True)
        suite = ET.Element("testsuite", name=cls, tests=str(len(methods)), failures="0", errors="0",
                           skipped="0" if skipped is None else "1")
        for method in methods:
            case = ET.SubElement(suite, "testcase", classname=cls, name=method)
            if method == skipped:
                ET.SubElement(case, "skipped")
        ET.ElementTree(suite).write(xml)
        spec = tomllib.loads((ROOT / "docs/book1/slice.toml").read_text())
        result, = (passed for label, passed, _ in checks(self.root, spec) if label == cls)
        return result

    def test_debug_xml_cannot_substitute_for_the_release_audit(self):
        with self.subTest(case="only debug"):
            self.assertFalse(self.app_result(RELEASE, AUDITS))
        with self.subTest(case="incomplete release with green debug"):
            self.assertFalse(self.app_result(RELEASE, AUDITS[:1], "releaseAudit"))
        with self.subTest(case="complete release"):
            self.assertTrue(self.app_result(RELEASE, AUDITS, "releaseAudit"))

    def test_only_complete_mounted_runs_count(self):
        with self.subTest(case="interruption route"):
            self.assertTrue(self.app_result(INTERRUPTIONS, BEST_RUN))
            self.assertFalse(self.app_result(INTERRUPTIONS, ("lostReaderRotationsAndInterruptionsPreserveTheJourney",)))
        for cls, methods in MOUNTED.items():
            with self.subTest(cls=cls, case="complete"):
                self.assertTrue(self.app_result(cls, methods[::-1]))
            with self.subTest(cls=cls, case="one passing method"):
                self.assertFalse(self.app_result(cls, methods[:1]))
            with self.subTest(cls=cls, case="duplicate with no missing method"):
                self.assertFalse(self.app_result(cls, methods + methods[:1]))
            for method in methods:
                others = tuple(name for name in methods if name != method)
                with self.subTest(cls=cls, missing=method):
                    self.assertFalse(self.app_result(cls, others + ("unrelated",)))
                with self.subTest(cls=cls, duplicate=method):
                    self.assertFalse(self.app_result(cls, others + others[:1]))
                with self.subTest(cls=cls, skipped=method):
                    self.assertFalse(self.app_result(cls, methods, skipped=method))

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


class SecondTitleChecks(unittest.TestCase):
    revision = "a" * 40

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)
        self.app = self.root / "app"
        source = self.app / "src/test/kotlin/studio/app/SecondTitleTest.kt"
        source.parent.mkdir(parents=True)
        source.write_text("package studio.app\ninternal class SecondTitleTest {\n"
                          "    @Test fun shippedCatalogAndSaves() {}\n}\n")
        results = self.app / "build/test-results"
        self.hub = results / "testDebugUnitTest" / f"TEST-{SECOND}.xml"
        self.solo = self.app / "build/reports/slice/soloDebugUnitTest" / self.hub.name
        for path, mode in ((self.hub, "hub"), (self.solo, "soloReference")):
            path.parent.mkdir(parents=True)
            path.write_text(self.xml(mode))
        self.head = self.enterContext(patch("slice_check.current_revision", return_value=self.revision))

    def xml(self, mode):
        return (f'<testsuite name="{SECOND}" tests="1" skipped="0" errors="0" failures="0">'
                f'<testcase name="{SHIP}" classname="{SECOND}"/>'
                f'<system-out><![CDATA[fixture-output\nsecondTitleProof={mode} revision={self.revision}\n'
                ']]></system-out><system-err/></testsuite>')

    def reject(self):
        passed, detail = suite_check(self.app, SECOND)
        self.assertFalse(passed)
        for token in ("fixture-output", "secondTitleProof=", self.revision):
            self.assertNotIn(token, detail)

    def test_only_a_current_pair_proves_both_title_modes(self):
        spec = tomllib.loads((ROOT / "docs/book1/slice.toml").read_text())

        def result():
            pair, = ((ok, detail) for name, ok, detail in checks(self.root, spec) if name == SECOND)
            return pair

        self.assertEqual(result(), (True, "2 title modes"))
        self.assertEqual(suite_check(self.app, SECOND), (True, "2 title modes"))
        self.solo.unlink()
        # An auxiliary result in the ordinary gate's discovery tree cannot stand in for the solo proof.
        legacy = self.hub.parent.parent / "soloDebugUnitTest" / self.hub.name
        legacy.parent.mkdir()
        legacy.write_text(self.xml("soloReference"))
        self.assertFalse(result()[0])
        self.solo.write_text(self.xml("soloReference"))
        self.hub.unlink()
        self.reject()

    def test_no_revision_or_stale_even_if_both_reports_agree(self):
        for revision in ("b" * 40, None):
            with self.subTest(current=revision):
                self.head.return_value = revision
                self.reject()

    def test_marker_must_be_unique_exact_and_in_the_suite_output(self):
        marker = f"secondTitleProof=soloReference revision={self.revision}"
        xml = self.xml("soloReference")
        other = marker.replace("soloReference", "hub")
        for invalid in ("", other, marker.replace("soloReference", "soloOther"),
                        "prefix " + marker, marker + " suffix", marker + "\n" + marker,
                        marker + "\n" + other, marker.split(" ")[0], marker[:-1] + "b"):
            with self.subTest(marker=invalid):
                self.solo.write_text(xml.replace(marker, invalid))
                self.reject()
        for extra in (f"<system-err>{other}</system-err>", f"<system-out>{other}</system-out>"):
            with self.subTest(extra=extra):
                self.solo.write_text(xml.replace("<system-err/>", extra))
                self.reject()
        self.solo.write_text(xml.replace("system-out", "system-err"))
        self.reject()

    def test_each_report_must_be_one_passing_case_for_the_actual_method(self):
        for path, mode in ((self.hub, "hub"), (self.solo, "soloReference")):
            xml = self.xml(mode)

            def extra_case(name):
                case = f'<testcase name="{name}" classname="{SECOND}"/>'
                return xml.replace('tests="1"', 'tests="2"').replace("<system-out>", case + "<system-out>")

            for invalid in (extra_case(SHIP), extra_case("unrelated"), xml.replace(SHIP, "unrelated"),
                            xml.replace(SECOND, "demo.OtherTest"),
                            xml.replace('tests="1"', ""), xml.replace('errors="0"', 'errors="1"'),
                            xml.replace("/>", "><skipped/></testcase>", 1),
                            xml.replace("/>", "><failure/></testcase>", 1)):
                with self.subTest(mode=mode, invalid=invalid):
                    path.write_text(invalid)
                    self.reject()
            path.write_text(xml)

    def test_a_copied_or_redirected_report_cannot_supply_a_second_run(self):
        self.solo.write_bytes(self.hub.read_bytes())
        self.reject()
        self.solo.unlink()
        self.solo.symlink_to(self.hub)
        self.reject()
        self.solo.unlink()
        self.solo.write_text(self.xml("soloReference"))
        other = self.root / "outside"
        self.solo.parent.rename(other)
        self.solo.parent.symlink_to(other, target_is_directory=True)
        self.reject()
