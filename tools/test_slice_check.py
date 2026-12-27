"""Failures must survive stale output, skipped tests and absent measurements."""
import json
import re
import tempfile
import tomllib
import unittest
import xml.etree.ElementTree as ET
from contextlib import redirect_stderr, redirect_stdout
from io import StringIO
from pathlib import Path
from unittest.mock import patch

from slice_check import FALLBACK_KINDS, budget_checks, checks, ledger_check, story_checks, suite_check
from test_campaign_proof import fixture as campaign_fixture


ROOT = Path(__file__).resolve().parents[1]
REVISION = "a" * 40
SEASON = "studio.app.SeasonUiSmokeTest"
MOUNTED = {
    "studio.app.E1SliceTest": ("firstRight", "otherRegion", "voiceAndSecondChance", "allEngineOutcomes"),
    SEASON: ("firstRight", "seeded"),
    "studio.app.A11yAuditTest": ("episodeOnePicturesAndLabels", "largeText", "doubleText"),
}
SECOND = "studio.app.SecondTitleTest"
SHIP = "shippedCatalogAndSaves"
INTERRUPTIONS = "studio.app.AbuseRunTest"
BEST_RUN = ("interruptionsAndRecreationPreserveTheBESTRoute",)
RELEASE = "studio.app.ReleaseAuditTest"
AUDITS = ("bothReleaseHostsAndSecondaryDexAreChecked", "inspectReleaseOrVerifyTheChecks")
CAMPAIGN = "studio.sim.FinalCampaignTest"
SHIPPING = "shippingSeason"
ANDROID = {
    **MOUNTED, INTERRUPTIONS: BEST_RUN, RELEASE: AUDITS, SECOND: (SHIP,),
    "studio.app.LeakTest": ("releaseEachJourneyBeforeOpeningTheNext",),
    "studio.app.ContinueTest": ("launchRestoresOnlyPlayAdvancesAndFailuresReleaseTheWriter",),
    "studio.app.StrictJourneyTest": ("androidDiskReportsFailTheJourneyAndRestoreThePreviousListener",),
    "studio.app.PlaytestLogTest": ("activeTimesEventsAndExportAgreeWithoutDialogue",
                                   "pickerWaitsForQueuedWritesAndRefusesMissingOrFailedCapture"),
    "studio.app.DeferredFeaturesTest": ("everyCompiledBodyAndEventHasAMountedRoute",),
}
JVM = {
    CAMPAIGN: (SHIPPING,),
    "studio.engine.director.PacingTuneTest": ("installedProfileIsValidAndWaitingForTheFirstPlaytest",),
    "studio.engine.HurryObserverTest": ("onlyLiveDebugReaderReportsAttemptsAndOldDetachIsHarmless",),
    "studio.script.compiler.TareekhE1BindingTest": ("explicitDecisionsCoverTheWholeFirstEpisode",),
    "studio.script.cli.ScanBundleTest": (
        "locationsOnlyAcrossAssetsResourcesAndCode", "directoryRecordsCannotHidePrivateNamesOrPayloads",
        "modifiedUtf8CodeStringFailsWithoutPrintingTheNote",
        "releaseNotesCannotHideInsideCompressedEpisodes", "regionDescriptionsStayPublicWhileLabelsAndBriefsDoNot",
        "privateFieldsRemainProtectedThroughCsvAndJsonQuoting",
        "mixedCaseBuilderDirectoriesProtectBothApkAndBundleEntries"),
}


def season_output(summary, unseen, unsettled=(0,) * 6):
    episodes = (f"episode={n} unseen={missing} recordedUnsettled={recorded}"
                for n, (missing, recorded) in enumerate(zip(unseen, unsettled, strict=True), 1))
    skipped = sum(unseen) + sum(unsettled)
    return "\n".join(("episode=6 inputs=23 toolListSelections={}",
                      "renderedFallbacks=5 renderedFallbacksByLaneAndKind={body={}, event={app.notice=5}}",
                      *episodes, f"{summary} definitions=90 skipped={skipped} pages=5 endings=6\n"))


FIRST = season_output("seeded=false choices=90 submissions=90", (0,) * 6)
SEED = season_output("seeded=true choices=81 submissions=108", (1, 0, 1, 0, 5, 1), (0, 0, 0, 0, 1, 0))
SHORT = season_output("seeded=false choices=82 submissions=82", (1, 0, 1, 0, 6, 0))


class SliceChecks(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name).resolve()
        self.report = self.root / "facts.json"
        self.spec = tomllib.loads((ROOT / "docs/book1/slice.toml").read_text())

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
        self.suite_xml(CAMPAIGN, (SHIPPING,), task="test", module="sim")
        self.assertFalse(self.results()[CAMPAIGN])
        self.suite_xml(CAMPAIGN, (SHIPPING,), task="finalCampaign", module="sim")
        self.assertTrue(self.results()[CAMPAIGN])

    def test_green_campaign_metrics_cannot_replace_the_shipping_method(self):
        report = self.root / self.spec["budgets"]["campaign"]["report"]
        report.parent.mkdir(parents=True)
        report.write_text(json.dumps(dict(runs=24000, faults=0, deadEnds=0, ruleViolations=0, elapsedMs=80000)))
        self.suite_xml(CAMPAIGN, ("campaign",), task="finalCampaign", module="sim")
        results = self.results()
        for field in ("runs", "faults", "deadEnds", "ruleViolations", "elapsedMs"):
            self.assertTrue(results["campaign." + field])
        self.assertFalse(results[CAMPAIGN])

    def test_missing_empty_or_duplicate_requirements_cannot_certify_a_passing_campaign(self):
        self.suite_xml(CAMPAIGN, (SHIPPING,), task="finalCampaign", module="sim")
        required = self.spec["requiredMethods"]
        self.assertTrue(self.results()[CAMPAIGN])
        del required[CAMPAIGN]
        self.assertFalse(self.results()[CAMPAIGN])
        for invalid in ([], [SHIPPING, SHIPPING], {SHIPPING: True}, [[SHIPPING]]):
            with self.subTest(required=invalid):
                required[CAMPAIGN] = invalid
                self.assertFalse(self.results()[CAMPAIGN])

    def test_required_methods_match_the_suite_sources(self):
        expected = ANDROID | JVM
        self.assertCountEqual(self.spec["requiredMethods"], expected.keys())
        self.assertCountEqual((cls for group in self.spec["suites"].values() for cls in group), expected.keys())
        for module, classes in self.spec["suites"].items():
            for cls in classes:
                with self.subTest(cls=cls):
                    self.assertCountEqual(self.spec["requiredMethods"][cls], expected[cls])
                    variant = "testDebug" if cls == "studio.app.PlaytestLogTest" else "test"
                    source = ROOT / module / "src" / variant / "kotlin" / (cls.replace(".", "/") + ".kt")
                    # A file can also declare a fixture class outside the task's include filter.
                    body = source.read_text().split("class " + cls.rsplit(".", 1)[1] + " {", 1)[1].split("\n}", 1)[0]
                    declared = re.findall(r"(?m)^\s*@Test\s+fun\s+(\w+)\s*\(", body)
                    self.assertCountEqual(declared, expected[cls])

    def results(self):
        return {label: passed for label, passed, _ in checks(self.root, self.spec)}

    def suite_xml(self, cls, methods, task="testDebugUnitTest", skipped=None, output=None, module="app"):
        package, name = cls.rsplit(".", 1)
        variant = "testDebug" if cls == "studio.app.PlaytestLogTest" else "test"
        source = self.root / module / "src" / variant / "kotlin" / (cls.replace(".", "/") + ".kt")
        source.parent.mkdir(parents=True, exist_ok=True)
        source.write_text(f"package {package}\ninternal class {name}\n")
        xml = self.root / module / "build/test-results" / task / f"TEST-{cls}.xml"
        xml.parent.mkdir(parents=True, exist_ok=True)
        suite = ET.Element("testsuite", name=cls, tests=str(len(methods)), failures="0", errors="0",
                           skipped="0" if skipped is None else "1")
        for method in methods:
            case = ET.SubElement(suite, "testcase", classname=cls, name=method)
            if method == skipped:
                ET.SubElement(case, "skipped")
        if cls == CAMPAIGN and output is None:
            self.enterContext(patch("slice_check.current_revision", return_value=REVISION))
            output = campaign_fixture(self.root, REVISION)
        if output is not None:
            ET.SubElement(suite, "system-out").text = output
        ET.ElementTree(suite).write(xml)

    def app_result(self, cls, methods, task="testDebugUnitTest", skipped=None):
        self.suite_xml(cls, methods, task, skipped, SEED + FIRST if cls == SEASON else None)
        return self.results()[cls]

    def test_uncaught_jvm_exception_invalidates_green_reports_without_echoing_output(self):
        app = self.root / "app"
        xml = app / "build/test-results/testDebugUnitTest" / f"TEST-{INTERRUPTIONS}.xml"
        self.suite_xml(INTERRUPTIONS, BEST_RUN)
        report = ET.parse(xml)
        suite = report.getroot()
        crash = 'Exception in thread "Test worker 2" java.lang.IllegalStateException: private-canary'
        for stream in ("system-err", "system-out"):
            for parent in (suite, suite.find("testcase")):
                output = ET.SubElement(parent, stream)
                for text, valid in (
                    (crash, False),
                    ("startup\n" + crash + "\n\tat example.Work.run(Work.kt:3)", False),
                    ("diagnostic example: " + crash, True),
                    ("Exception in thread pool handled\njava.lang.IllegalStateException: private-canary", True),
                ):
                    with self.subTest(stream=stream, parent=parent.tag, valid=valid):
                        output.text = text
                        report.write(xml)
                        captured = StringIO()
                        with redirect_stdout(captured), redirect_stderr(captured):
                            passed, detail = suite_check(app, INTERRUPTIONS, BEST_RUN)
                        self.assertIs(passed, valid)
                        self.assertNotIn("private-canary", detail + captured.getvalue())
                parent.remove(output)

    def test_complete_season_summary_does_not_override_an_uncaught_exception(self):
        passed, detail = self.season_result(FIRST + SEED + 'Exception in thread "main" java.lang.Error: private-canary')
        self.assertFalse(passed)
        self.assertNotIn("private-canary", detail)

    def test_jvm_reports_require_distinct_complete_method_names(self):
        for module, classes in self.spec["suites"].items():
            for cls in classes:
                if cls not in JVM:
                    continue
                names = JVM[cls]
                task = "finalCampaign" if cls == CAMPAIGN else "test"
                called = tuple(name + "()" for name in names)
                for cases, valid in (
                    (names, True), (called[::-1], True), (names[:-1], False),
                    (names[:-1] + ("renamed",), False), (names + names[:1], False),
                    (names + called[:1], False), (names[:-1] + (names[-1] + "(1)",), False),
                    (names[:-1] + (names[-1] + "()()",), False),
                ):
                    with self.subTest(cls=cls, cases=cases):
                        self.suite_xml(cls, cases, task, module=module)
                        self.assertIs(self.results()[cls], valid)

    def test_android_cases_keep_exact_names(self):
        for cls, names in ANDROID.items():
            if cls == SECOND:
                continue  # Both title modes are exercised in SecondTitleChecks.
            task = "releaseAudit" if cls == RELEASE else "testDebugUnitTest"
            with self.subTest(cls=cls):
                self.assertTrue(self.app_result(cls, names, task))
                self.assertFalse(self.app_result(cls, names[:-1], task))
                self.assertFalse(self.app_result(cls, names + names[:1], task))
                self.assertFalse(self.app_result(cls, names[:-1] + (names[-1] + "()",), task))
                self.assertFalse(self.app_result(cls, names[:-1] + (names[-1] + "[37]",), task))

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

    def season_result(self, output):
        self.suite_xml(SEASON, MOUNTED[SEASON], output=output)
        return suite_check(self.root / "app", SEASON)

    def test_season_claims_are_exclusive_to_the_route_blocks(self):
        app = self.root / "app"
        xml = app / "build/test-results/testDebugUnitTest" / f"TEST-{SEASON}.xml"
        for expected, extra in (
            (True, '<property name="cache" value="cache_pages=12"/>'),
            (True, '<system-err>unseeded=1</system-err>'),
            (False, '<row episode="5" unseen="8" recordedUnsettled="0"/>'),
            (False, '<property name="choices" value="82"/>'),
            (False, '<r:choices xmlns:r="urn:report">82</r:choices>'),
            (False, '<property><key> choices </key><value>82</value></property>'),
            (True, '<property><name>choicesNote</name><value>choices</value></property>'),
            (False, '<property key="skipped">8</property>'),
            (False, '<property xmlns:x="urn:report" x:skipped="8"/>'),
            (False, '<system-err>cho<b>ic</b>es=82</system-err>'),
            (False, '<message>x<property>cho<b>ic</b>es=82</property></message>'),
            (True, '<property>xc<b>hoices</b>=2</property>'),
        ):
            with self.subTest(extra=extra):
                self.suite_xml(SEASON, MOUNTED[SEASON], output=FIRST + SEED)
                report = ET.parse(xml)
                report.getroot().append(ET.fromstring(extra))
                report.write(xml)
                self.assertEqual(suite_check(app, SEASON)[0], expected)

    def test_season_rejects_unreviewed_or_misplaced_fallbacks(self):
        for body, event in (("app.notice=5", ""), ("", "photo=5"), ("", "unreviewed=5")):
            with self.subTest(body=body, event=event):
                route = FIRST.replace("body={}, event={app.notice=5}", f"body={{{body}}}, event={{{event}}}")
                passed, detail = self.season_result(route + SEED)
                self.assertFalse(passed)
                self.assertNotIn("unreviewed", detail)

    def test_season_kinds_match_the_mounted_debug_collector(self):
        path = ROOT / "app/src/testDebug/kotlin/studio/app/SeasonFrameApp.kt"
        source = path.read_text().split("private val allowedKinds =", 1)[1]
        lanes = re.findall(r'"(\w+)"\s+to\s+setOf\(([^)]*)\)', source)
        self.assertEqual({lane: set(re.findall(r'"([^"]+)"', kinds)) for lane, kinds in lanes}, FALLBACK_KINDS)

    def test_season_reports_each_route_with_its_own_fallback_count(self):
        mixed = FIRST.replace("body={}, event={app.notice=5}", "body={photo=1}, event={app.notice=4}")
        seed = SEED.replace("renderedFallbacks=5", "renderedFallbacks=0").replace("app.notice=5", "")
        passed, detail = self.season_result(mixed + seed)
        self.assertTrue(passed)
        self.assertIn("firstRight=90/90 submissions=90 unseen=0 recordedUnsettled=0 fallbacks=5", detail)
        self.assertIn("seeded=81/90 submissions=108 unseen=8 recordedUnsettled=1 fallbacks=0", detail)
        self.assertIn("fallbackKinds=body.photo=1,event.app.notice=4", detail)
        self.assertTrue(detail.endswith("fallbackKinds=none"))

    def test_season_counts_unique_answers_instead_of_definitions(self):
        # JUnit order and episode output order need not match the gameplay order.
        lines = SEED.splitlines(keepends=True)
        lines[2], lines[3] = lines[3], lines[2]
        passed, detail = self.season_result("".join(lines) + SHORT)
        self.assertFalse(passed)
        self.assertIn("firstRight=82/90 submissions=82 unseen=8 recordedUnsettled=0 fallbacks=5 "
                      "skippedByEpisode=1,0,1,0,6,0", detail)
        self.assertIn("seeded=81/90 submissions=108 unseen=8 recordedUnsettled=1 fallbacks=5 "
                      "skippedByEpisode=1,0,1,0,6,1", detail)

    def test_season_requires_distinct_routes_and_consistent_episode_and_fallback_counts(self):
        for case, output in (
            ("missing", None), ("first only", FIRST), ("duplicate seed", SEED + SEED),
            ("duplicate first", FIRST + SEED + FIRST),
            ("retry inflation", SHORT.replace("submissions=82", "submissions=90") + SEED),
            ("retried first", FIRST.replace("submissions=90", "submissions=91") + SEED),
            ("wrong seed submissions", FIRST + SEED.replace("submissions=108", "submissions=107")),
            ("moved seed skip", FIRST + season_output("seeded=true choices=81 submissions=108", (0, 1, 1, 0, 6, 1))),
            ("extra seed answer", FIRST + season_output("seeded=true choices=82 submissions=108", (1, 0, 1, 0, 5, 1))),
            ("too few submissions", FIRST + SEED.replace("submissions=108", "submissions=80")),
            ("missing episode", FIRST.replace("episode=3 unseen=0 recordedUnsettled=0\n", "") + SEED),
            ("split field", FIRST + SEED + "choices\n=82\n"),
            ("duplicate episode", FIRST + SEED.replace("episode=2 unseen", "episode=4 unseen")),
            ("skips", FIRST + SEED.replace("skipped=9", "skipped=8")),
            ("unsettled", FIRST + SEED.replace("recordedUnsettled=1", "recordedUnsettled=0")),
            ("fallback total", FIRST + SEED.replace("app.notice=5", "app.notice=4")),
            ("duplicate kind", FIRST + SEED.replace("app.notice=5", "app.notice=4, app.notice=1")),
            ("incomplete pages", FIRST.replace("pages=5", "pages=4") + SEED),
            ("incomplete endings", FIRST + SEED.replace("endings=6", "endings=5")),
        ):
            with self.subTest(case=case):
                self.assertFalse(self.season_result(output)[0])

    def test_repeated_episode_cannot_substitute_for_another(self):
        spec = dict(report=self.report.name, episodes=[1, 2], fields=["pins"],
                    errors=0, coverage=100, packBytes=60000)
        row = {"episode": 1, "bytes": 60000}
        self.report.write_text(json.dumps(dict(episodes=[row, row], errors=0, bindingErrors=0, pins=99)))
        failed = {name for name, passed, _ in story_checks(self.root, spec) if not passed}
        self.assertEqual(failed, {"e01.packBytes", "e02.packBytes", "e01.pinsPercent"})

    def test_only_missing_device_readings_may_wait(self):
        spec = {"report": self.report.name, "below": {"ms": 90}}
        self.enterContext(patch("slice_check.current_revision", return_value=REVISION))

        def outcome():
            return next(budget_checks(self.root, "timing", spec))[1]

        self.assertFalse(outcome())
        spec["device"] = True
        self.assertIsNone(outcome())
        self.report.write_text('{"ms":89.9}')
        self.assertIs(outcome(), False)
        for value in (90, 91, -1, True, None, "0", float("nan"), 89.9):
            self.report.write_text(json.dumps(dict(ms=value, tier="timing", revision=REVISION)))
            self.assertIs(outcome(), value == 89.9)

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
        self.enterContext(patch("slice_check.current_revision", return_value=REVISION))
        spec = tomllib.loads((Path(__file__).parents[1] / "docs/book1/slice.toml").read_text())
        for tier in ("floor", "reference"):
            budget = dict(spec["budgets"][tier], report=self.report.name)
            limits = budget["maximum"]
            for key in limits:
                with self.subTest(tier=tier, key=key):
                    data = dict(limits, driverFailures=0, tier=tier, revision=REVISION)
                    data[key] = 0
                    self.report.write_text(json.dumps(data))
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
        self.root = Path(folder.name).resolve()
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

    def test_stale_property_cannot_be_paired_with_a_valid_title_mode(self):
        for path in (self.hub, self.solo):
            original = path.read_text()
            for extra, accepted in (
                ('<property key="secondTitleProo&#102;">stale</property>', False),
                ('<property key="campaignProof">stale</property>', True),
                ('<secondTitleProof>stale</secondTitleProof>', False),
                ('<property xmlns="urn:report"><name> secondTitleProof </name><value>stale</value></property>', False),
                ('<property><name>campaignProof</name><value>stale</value></property>', True),
            ):
                path.write_text(original.replace("<system-err/>", f"<properties>{extra}</properties>"))
                with self.subTest(mode=path.parent.name, extra=extra):
                    if accepted:
                        self.assertTrue(suite_check(self.app, SECOND)[0])
                    else:
                        self.reject()
            path.write_text(original)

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
                            xml.replace(SHIP, SHIP + "()"),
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
