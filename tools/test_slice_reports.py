"""Synthetic report-boundary checks for the Book 1 reader."""
import json
import tempfile
import tomllib
import unittest
from pathlib import Path
from unittest.mock import patch

from slice_check import budget_checks, junit, story_checks

SPEC = tomllib.loads((Path(__file__).parents[1] / "docs/book1/slice.toml").read_text(encoding="utf-8"))
REVISION = "a" * 40


def phone(tier="floor"):
    return dict(SPEC["budgets"][tier]["maximum"], chatPssMb=65.536, driverFailures=0,
                tier=tier, revision=REVISION)


class SliceReports(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name).resolve()
        self.path = self.root / "report.json"
        self.head = self.enterContext(patch("slice_check.current_revision", return_value=REVISION))

    def budget(self, name):
        spec = dict(SPEC["budgets"][name], report=self.path.relative_to(self.root))
        return {label: ok for label, ok, _ in budget_checks(self.root, name, spec)}

    def story(self):
        spec = dict(SPEC["story"], report=self.path.name)
        return {label: ok for label, ok, _ in story_checks(self.root, spec)}

    def test_conflicting_keys_invalidate_the_entire_report(self):
        with self.subTest(level="top"):
            self.path.write_text('{"driverFailures":1,' + json.dumps(phone())[1:])
            self.assertEqual(set(self.budget("floor").values()), {False})
        with self.subTest(level="episode"):
            self.path.write_text('{"errors":0,"bindingErrors":0,"episodes":[{"episode":1,"bytes":0,"bytes":1}]}')
            self.assertEqual(set(self.story().values()), {False})

    def statuses(self):
        if self.path.suffix == ".xml":
            return {junit(self.path, "sample.C", ("probe",))[0]}
        return set(self.budget("floor").values())

    def test_junit_counts_require_ascii_decimal_digits(self):
        xml = ('<testsuite name="sample.C" tests="01" failures="0" errors="0" skipped="0">'
               '<testcase classname="sample.C" name="probe"/></testsuite>')
        self.path = self.root / "report.xml"
        self.path.write_text(xml)
        self.assertEqual(self.statuses(), {True})
        for field, value in (("tests", "0_1"), ("tests", "\u0661"), ("failures", "-0"),
                             ("errors", " 0 "), ("skipped", "+0"), ("skipped", "")):
            with self.subTest(field=field, value=value):
                old = "01" if field == "tests" else "0"
                self.path.write_text(xml.replace(f'{field}="{old}"', f'{field}="{value}"'), encoding="utf-8")
                self.assertEqual(junit(self.path, "sample.C", ("probe",)), (False, "missing or invalid JUnit result"))

    def test_redirected_reports_cannot_substitute_an_earlier_success(self):
        xml = ('<testsuite name="sample.C" tests="1" failures="0" errors="0" skipped="0">'
               '<testcase classname="sample.C" name="probe"/></testsuite>')
        for kind, body in (("xml", xml), ("json", json.dumps(phone()))):
            for level in ("file", "parent"):
                with self.subTest(kind=kind, level=level):
                    self.path = self.root / kind / level / "current" / f"report.{kind}"
                    self.path.parent.mkdir(parents=True)
                    self.path.write_text(body)
                    self.assertEqual(self.statuses(), {True})
                    source = self.path if level == "file" else self.path.parent
                    previous = source.rename(source.with_name("previous"))
                    source.symlink_to(previous, target_is_directory=level == "parent")
                    self.assertEqual(self.statuses(), {False})

    def test_campaign_fraction_rounded_to_the_goal_is_not_a_run_count(self):
        self.path.write_text('{"runs":23999.9999999999999999}')
        self.assertIs(self.budget("campaign")["campaign.runs"], False)

    def test_compiler_requires_whole_counts_and_percentages(self):
        spec = SPEC["story"]
        rows = [{"episode": i, "bytes": 1} for i in spec["episodes"]]
        data = dict.fromkeys(spec["fields"], 100)
        data.update(errors=0, bindingErrors=0, episodes=rows)
        self.path.write_text(json.dumps(data))
        self.assertEqual(set(self.story().values()), {True})
        for key in ("errors", "bindingErrors", *spec["fields"]):
            with self.subTest(key=key):
                label = f"e01.{key}Percent" if key in spec["fields"] else f"compile.{key}"
                self.path.write_text(json.dumps({**data, key: float(data[key])}))
                self.assertIs(self.story()[label], False)

    def test_budget_counts_are_integers_even_when_the_limit_would_pass(self):
        for name in ("release", "releaseAudit", "campaign"):
            spec = SPEC["budgets"][name]
            data = {key: n for op in ("maximum", "minimum", "exact") for key, n in spec.get(op, {}).items()}
            if name == "release":
                data["stackBytes"] = 0
            if name == "campaign":
                data["elapsedMs"] = 1
            self.path.write_text(json.dumps(data))
            self.assertEqual(set(self.budget(name).values()), {True})
            for key in data:
                with self.subTest(name=name, key=key):
                    value = float(data[key])
                    if key in spec.get("minimum", {}) or key == "stackBytes":
                        value += 0.5
                    self.path.write_text(json.dumps({**data, key: value}))
                    self.assertIs(self.budget(name)[f"{name}.{key}"], False)

    def test_phone_fractions_are_measurements_but_driver_failures_are_counts(self):
        self.assertEqual(set(self.budget("floor").values()), {None})
        self.path.write_text(json.dumps(phone()))
        self.assertEqual(set(self.budget("floor").values()), {True})
        self.path.write_text(json.dumps(dict(phone(), driverFailures=0.0)))
        self.assertIs(self.budget("floor")["floor.driverFailures"], False)

    def test_phone_identity_binds_every_measurement_to_this_revision_and_tier(self):
        stale = "b" * 40
        for tier, other in (("floor", "reference"), ("reference", "floor")):
            spec = SPEC["budgets"][tier]
            path = self.root / spec["report"]
            path.parent.mkdir(parents=True, exist_ok=True)
            data = phone(tier)
            labels = {f"{tier}.{key}" for key in (*spec["maximum"], *spec["exact"])}
            for case, change in (("current", {}), ("wrong tier", {"tier": other}),
                                 ("stale", {"revision": stale}), ("short", {"revision": REVISION[:8]}),
                                 ("no revision", {"revision": None}), ("no tier", {"tier": None}),
                                 ("no HEAD", {})):
                with self.subTest(tier=tier, case=case):
                    self.head.return_value = None if case == "no HEAD" else REVISION
                    path.write_text(json.dumps({k: v for k, v in (data | change).items() if v is not None}))
                    rows = list(budget_checks(self.root, tier, spec))
                    self.assertEqual({label: ok for label, ok, _ in rows}, dict.fromkeys(labels, case == "current"))
                    self.assertTrue(all(REVISION[:8] not in detail and stale[:8] not in detail
                                        for _, _, detail in rows))

    def test_present_phone_report_cannot_defer_a_missing_reading(self):
        self.assertEqual(set(self.budget("floor").values()), {None})
        data = phone()
        del data["coldMs"]
        self.path.write_text(json.dumps(data))
        results = self.budget("floor")
        self.assertIs(results.pop("floor.coldMs"), False)
        self.assertEqual(set(results.values()), {True})

    def test_dangling_phone_report_is_invalid_instead_of_pending(self):
        for level in ("file", "parent"):
            with self.subTest(level=level):
                self.path = self.root / level / "floor.json"
                if level == "file":
                    self.path.parent.mkdir()
                    self.path.symlink_to(self.root / "absent.json")
                else:
                    self.path.parent.symlink_to(self.root / "absent", target_is_directory=True)
                self.assertEqual(set(self.budget("floor").values()), {False})


if __name__ == "__main__":
    unittest.main()
