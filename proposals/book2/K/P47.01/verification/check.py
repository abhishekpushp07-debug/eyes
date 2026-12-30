"""Offline document checks for edition 2 draft 1."""
import re
import runpy
import sys
import tomllib
import unittest
from pathlib import Path

root = Path(__file__).resolve().parents[1]
ref = Path(sys.argv.pop(1))
preview = runpy.run_path(str(root.parent / "P47.22/tools/device/bench_book2.py"))
budget = (root / "docs/budgets.md").read_text()
adr = (root / "docs/decisions/ADR-0019-budgets-II.md").read_text()


def rows(source):
    return [s.strip("| ").split(" | ") for s in source.splitlines()
            if s.startswith("| ") and not s.startswith(("| Budget |", "| ---"))]


table = rows(budget)
phones = [r for r in table if len(r) == 7]
keyed = {r[-1]: r for r in phones if r[-1] != "—"}
shared = [r for r in table if len(r) == 3]


class Budgets(unittest.TestCase):
    def test_all_rows_and_assignments(self):
        self.assertEqual((88, 65, 23), (len(table), len(phones), len(shared)))
        self.assertEqual(len(table), len({r[0] for r in table}))
        self.assertEqual(budget.count("| Budget | Lite | Floor | Mid | Reference | Measuring pocket | Phone key |"), 2)
        for r in table:
            for source in r[-2 if len(r) == 7 else -1].split(", "):
                self.assertRegex(source, r"^P[0-9]{2}\.[0-9]{2}\*?$")

    def test_legacy_targets_and_assets(self):
        legacy = (ref / "docs/budgets.md").read_text()
        self.assertEqual(len(rows(legacy)), 15)
        self.assertEqual([r[:3] for r in rows(legacy)], [[r[0], r[2], r[4]] for r in phones[:15]])
        # Changing returnMb from 10 MB to 10 ms preserves both numeric maxima and the key set.
        routes = (
            ("P13.25, P25.07", "coldMs"), ("P13.10, P25.07", "lockMs"),
            ("P25.07", "scrollP95Ms"), ("P25.07", "jankPercent"), ("P12.09", "touchFrames"),
            ("P25.08", "chatPssMb"), ("P25.08", "viewerPssMb"), ("P07.15*", "—"),
            ("P06.22", "decodeMs"), ("P10.08", "loadMs"), ("P21.03", "—"),
            ("P13.22, P25.09", "—"), ("P06.22, P25.09", "—"), ("P06.10", "—"),
            ("P11.25, P25.04", "—"), ("P25.08", "returnMb"),
        )
        self.assertEqual(phones[15][:5], ["Absolute hub PSS delta on return", "—", "10 MB", "—", "10 MB"])
        for row, (route, key) in zip(phones[:16], routes, strict=True):
            self.assertEqual((row[1], row[3], row[5], row[6]), ("—", "—", route, key), row[0])
        self.assertIn(next(s for s in legacy.splitlines() if s.startswith("Asset limits:")), budget)
        self.assertIn("Change zero Book 1 numbers", adr)
        self.assertIn("P07.15*", budget)
        self.assertIn("P46.09*, P46.10*", budget)

    def test_pinned_phone_maxima(self):
        limits = tomllib.loads((ref / "docs/book1/slice.toml").read_text())["budgets"]
        for key, maximum in limits["floor"]["maximum"].items():
            reference = limits["reference"]["maximum"].get(key)
            expected = (None, str(maximum), None, None if reference is None else str(reference))
            self.assertEqual(preview["BUDGETS"][key], expected, key)
        for tier, cell in [("floor", 2), ("reference", 4)]:
            for key, maximum in limits[tier]["maximum"].items():
                value = keyed[key][cell].split(" / ")[-1].split()[0]
                self.assertEqual(str(maximum), value, key)
        self.assertEqual(limits["release"]["maximum"],
                         dict(baseBytes=15000000, stackBytes=6500000, largestEpisodeBytes=60000))

    def test_all_driver_keys_and_tiers(self):
        owners = preview["claims"]()
        self.assertEqual(59, len(owners))
        self.assertEqual(owners.keys(), keyed.keys())
        self.assertEqual(59, sum(r[-1] != "—" for r in phones))
        self.assertEqual(preview["BUDGETS"]["pairMb"], (None, None, None, "<110"))
        self.assertEqual(preview["BUDGETS"]["objectSwitchMs"], (None, "120", "120", "120"))
        for row in phones[16:]:
            key = row[-1]
            owner = owners[key].split("/")[0] if "/" in owners[key] else "P25.07"
            self.assertIn(owner, row[5].split(", "))
            tier = [v or "—" for v in preview["BUDGETS"][key]]
            if key == "sceneFrameMs":
                self.assertEqual(tier, ["—"] * 4)
                tier[1] = "frame budget or shed"
            self.assertEqual(row[1:5], tier, key)

    def test_separate_evidence(self):
        for row, (source, label, value) in zip(shared, preview["OTHER"][9:], strict=True):
            self.assertTrue(row[0].startswith(label))
            self.assertTrue(row[2].startswith(source))
            self.assertEqual(row[1], value, label)

    def test_all_addendum_routes(self):
        targets = [*shared[:4], keyed["pairMb"], keyed["warmVoiceMs"], shared[4], keyed["languageMs"],
                   keyed["verify12MbMs"], keyed["servicesDeltaMs"], *shared[5:17],
                   keyed["firstFrameMs"], keyed["seekMs"], *shared[17:19]]
        self.assertEqual(len(targets), 26)
        sources = ("35.04 35.04 35.16,50.04 36.04 37.14 38.24 39.06 42.24 43.24 45.24 46.06 46.09 "
                   "46.10 47.09 47.11 47.17 47.18 47.20 48.08 48.08 48.20 48.04 48.24 48.24 49.02 49.24")
        for ids, row in zip(sources.split(), targets, strict=True):
            for source in ids.split(","):
                self.assertIn("P" + source, row[-2 if len(row) == 7 else -1])

    def test_external_snapshot_separate_from_results(self):
        external = budget.split("## External limits")[1]
        for part in ["2026-12-29", "https://developer.android.com/google/play/vitals", "1.09%", "0.47%",
                     "daily P90", "API 33", "API 36", "200 MB in background", "400 MB cached"]:
            self.assertIn(part, external)
        self.assertEqual(external.count("8% per phone model"), 2)
        self.assertEqual(len(re.findall(r"^- \d+ to below \d+ MB", external, re.M)), 5)


if __name__ == "__main__":
    unittest.main(verbosity=2)
