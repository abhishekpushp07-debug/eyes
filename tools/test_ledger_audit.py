import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from ledger_audit import IDS, audit, candidate_tree, history, main, matches_commit, measured, pending_ids, report_path, resolved


class LedgerAuditTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.index = [{"id": p, "checks": [{"kind": "JVM"}]} for p in IDS]
        self.index[-2]["deps"] = ["P25.19", "P01.18"]
        self.index[-1]["deps"] = ["P25.04", "P25.05", "P25.07", "P25.11", "P25.14", "P25.22", "P25.23", "P25.24"]
        self.commits = {f"{i:040x}": p + ": Example" for i, p in enumerate(IDS)}
        self.rows = [dict(id=p, status="done", commit=":/^" + p + ":", checks="tests=1", notes="") for p in IDS]

    def errors(self):
        return audit(self.root, self.rows, self.index, self.commits)[0]

    def test_candidate_matches_the_entire_clean_publication_tree(self):
        def git(*args):
            return subprocess.check_output(["git", *args], cwd=self.root, encoding="utf-8").strip()

        git("init", "-q")
        (self.root / ".gitignore").write_text("ignored.xml\n")
        source = self.root / "source.kt"
        source.write_text("original")
        git("add", ".")
        git("-c", "user.name=Audit", "-c", "user.email=audit@example.invalid", "commit", "-qm", "P25.24: test")
        head, tree = git("rev-parse", "HEAD"), git("rev-parse", "HEAD^{tree}")
        self.assertEqual(tree, candidate_tree(self.root, head))
        with self.assertRaises(SystemExit):
            candidate_tree(self.root, "0" * 40)
        for name in ("ignored.xml", "untracked.xml", "source.kt"):
            path = self.root / name
            path.write_text("extra")
            with self.subTest(name=name), self.assertRaises(SystemExit):
                candidate_tree(self.root, head)
            path.unlink()
        git("add", "-u")
        with self.assertRaises(SystemExit):
            candidate_tree(self.root, head)
        git("restore", "--source=HEAD", "--staged", "--worktree", "source.kt")
        self.assertEqual(tree, candidate_tree(self.root, head))

    def test_shallow_history_cannot_hide_a_duplicate_subject(self):
        subprocess.run(["git", "init", "-q"], cwd=self.root, check=True)
        for title in ("Earlier", "Later"):
            subprocess.run(
                ["git", "-c", "user.name=Audit", "-c", "user.email=audit@example.invalid",
                 "commit", "-qm", "P25.24: " + title, "--allow-empty"],
                cwd=self.root, check=True,
            )
        self.assertFalse(matches_commit("P25.24", ":/^P25.24:", history(self.root)))
        clone = self.root / "copy"
        subprocess.run(["git", "clone", "-q", "--depth=1", self.root.as_uri(), clone], check=True)
        with self.assertRaisesRegex(SystemExit, "full history"):
            history(clone)

    def test_wait_counts_are_not_measurements(self):
        self.rows[-1]["checks"] = "open dependencies=2 | named files present=3/3 | unverified"
        self.assertIn("P25.25 lacks measured JVM evidence", self.errors())
        self.rows[-1]["checks"] = "JVM#1=unverified, 3 sources"
        self.assertIn("P25.25 unverified JVM#1", self.errors())

    def test_final_dependencies_cannot_move_after_acceptance(self):
        self.assertEqual([], self.errors())
        for pocket, parent, other in (("P25.24", "P01.18", "P01.17"), ("P25.25", "P25.07", "P25.06")):
            deps = self.index[IDS.index(pocket)]["deps"]
            i = deps.index(parent)
            for replacement in (other, deps[0]):
                with self.subTest(pocket=pocket, replacement=replacement):
                    deps[i] = replacement
                    self.assertEqual([f"{pocket} mismatched direct parents"], self.errors())
            deps[i] = parent

    def test_final_dependencies_require_arrays_of_pocket_ids(self):
        for pocket in self.index[-2:]:
            parents = pocket["deps"]
            for malformed in (dict.fromkeys(parents, 1), None, [parents]):
                with self.subTest(pocket=pocket["id"], malformed=malformed):
                    pocket["deps"] = malformed
                    self.assertEqual([f"{pocket['id']} mismatched direct parents"], self.errors())
            pocket["deps"] = parents

    def test_final_pockets_cannot_depend_on_themselves_or_each_other(self):
        self.assertEqual([], self.errors())
        for extra in ("P25.24", "P25.25"):
            with self.subTest(parent=extra):
                self.index[-2]["deps"] = ["P25.19", "P01.18", extra]
                self.assertTrue(any("cyclic pocket dependencies" in error for error in self.errors()))

    def test_pending_owner_decision_cannot_clear_a_blocked_audit(self):
        self.index[-1]["checks"].append({"kind": "DEV"})
        self.rows[-1]["status"] = "pending-device"
        self.write_inventory("| P25.25 | owner | pending-device |")
        self.rows[-2]["status"] = "blocked"
        note = self.root / "docs/blockers/P25.24.md"
        note.parent.mkdir()
        note.write_text("Owner acknowledgement: accepted risk", encoding="utf-8")
        self.assertEqual(["P25.25 requires P25.24"], self.errors())

    def test_complete_then_missing_measurement(self):
        self.assertEqual([], self.errors())
        self.rows[-1]["checks"] = "ok"
        self.assertIn("P25.25 lacks measured JVM evidence", self.errors())
        self.assertFalse(measured("see P25.25", self.root))

    def test_check_ordinals_are_not_results(self):
        for label in ("JVM#1: ok", "JVM #1=ok", "jvm#1=ok", "JVM# 1 ok"):
            self.assertFalse(measured(label, self.root), label)
        self.assertTrue(measured("JVM#1=exit=0", self.root))

    def test_waiting_fails_exit_without_conflating_waits_and_faults(self):
        self.rows[0].update(status="waiting")
        self.index[1]["deps"] = [IDS[0]]
        self.index[1]["checks"].append({"kind": "DEV"})
        self.rows[1].update(status="pending-device")
        path = self.root / "docs/book1/pending-device.md"
        path.parent.mkdir(parents=True)
        path.write_text("| P01.02 | device | pending-device |")
        self.assertEqual(["P01.01 awaiting acceptance"], self.errors())
        self.rows[1].update(status="done", checks="tests=1; device=Phone-A")
        self.assertIn("P01.02 requires P01.01", self.errors())

    def test_only_the_first_github_run_can_wait_and_the_local_check_stays_required(self):
        file = self.root / "docs/book1/pending-device.md"
        file.parent.mkdir(parents=True)
        file.write_text("| P01.16 | GitHub | pending-device |")
        i = IDS.index("P01.16")
        self.index[i]["checks"] = [{"kind": "BUILD"}, {"kind": "DOC"}]
        self.rows[i].update(status="pending-device", checks="workflows=2",
                            notes="waits for the first green run on GitHub")
        self.assertEqual([], self.errors())
        self.rows[i]["checks"] = "ok"
        self.assertIn("P01.16 lacks measured BUILD evidence", self.errors())
        self.rows[i]["notes"] = "pending"
        self.assertIn("P01.16 has no DEV check", self.errors())

    def test_physical_installation_is_pending_but_manifest_still_required(self):
        i = IDS.index("P13.01")
        self.index[i]["checks"].append({"kind": "BUILD", "text": "debug build installs and shows the hub placeholder"})
        self.rows[i].update(status="pending-device", checks="tests=1")
        file = self.root / "docs/book1/pending-device.md"
        file.parent.mkdir(parents=True)
        file.write_text("| P13.01 | handset | pending-device |")
        self.assertEqual([], self.errors())
        self.rows[i].update(checks="ok")
        self.assertIn("P13.01 lacks measured JVM evidence", self.errors())

    def test_named_decision_requires_the_file_in_the_decisions_directory(self):
        name = "ADR-0005-save-integrity.md"
        self.assertFalse(measured(name, self.root))
        file = self.root / "docs/decisions" / name
        file.parent.mkdir(parents=True)
        file.write_text("Reviewed")
        self.assertTrue(measured(name, self.root))
        self.assertFalse(measured("missing/" + name, self.root))

    def test_duplicate_and_gap_and_bad_commit(self):
        self.rows[0] = self.rows[1].copy()
        self.rows[2]["commit"] = self.rows[3]["commit"]
        self.assertEqual(3, len(self.errors()))

    def test_separate_checks_and_device(self):
        self.index[0]["checks"] += [{"kind": "JVM"}, {"kind": "DEV"}]
        self.rows[0]["checks"] = "JVM#1=2; JVM#2=ok"
        self.assertEqual(2, len(self.errors()))
        self.rows[0].update(checks="JVM#1=2; JVM#2=3", status="pending-device")
        self.assertEqual(1, len(self.errors()))
        file = self.root / "docs/book1/pending-device.md"
        file.parent.mkdir(parents=True)
        file.write_text("| P01.01 | pending |", encoding="utf-8")
        self.assertEqual([], self.errors())

    def test_blocker_resolution_must_exist(self):
        self.rows[0]["status"] = "blocked"
        note = self.root / "docs/blockers/P01.01.md"
        note.parent.mkdir(parents=True)
        note.write_text("Resolved: deadbeef", encoding="utf-8")
        self.assertEqual(1, len(self.errors()))
        note.write_text("Resolved: " + next(iter(self.commits)), encoding="utf-8")
        self.assertEqual([], self.errors())

    def test_unmeasured_placeholders_and_artifacts(self):
        for item in ("JVM#1=ok", "v1.2.3", "missing/42.xml", "deadbeef", "sha=1234567", "P01.17"):
            self.assertFalse(measured(item, self.root), item)
        result = self.root / "actual.xml"
        result.write_text("<testsuite/>", encoding="utf-8")
        self.assertTrue(measured("actual.xml", self.root))
        self.assertTrue(measured("JVM#1=19.45ms", self.root))
        self.assertTrue(measured("bytes=9628979", self.root))

    def test_unresolved_dependency_ambiguous_commit_and_placeholder(self):
        self.index[1]["deps"] = ["P01.01"]
        self.rows[0]["status"] = "blocked"
        self.commits["a" * 40] = "P01.01: Another"
        note = self.root / "docs/blockers/P01.01.md"
        note.parent.mkdir(parents=True)
        note.write_text("Owner acknowledgement: pending", encoding="utf-8")
        failures = self.errors()
        self.assertIn("P01.02 requires P01.01", failures)
        self.assertIn("P01.01 missing or mismatched reachable commit", failures)
        self.assertIn("P01.01 unresolved or unacknowledged blocker", failures)

    def test_an_explicit_check_cannot_borrow_unrelated_numbers(self):
        self.index[0]["checks"].append({"kind": "DEV"})
        for value in ("JVM#1=ok | skipped=0", "device=Phone 8", "date=2026-04-08", "DOC#1=3", "ok"):
            self.rows[0]["checks"] = value + " | device=Phone 8"
            self.assertTrue(self.errors(), value)
        self.rows[0]["checks"] = "JVM#1=1 | JVM#1=2 | device=Phone 8"
        self.assertIn("P01.01 duplicate check label", self.errors())

    def test_blocker_acknowledgement_does_not_replace_a_result(self):
        note = self.root / "docs/blockers/P01.01.md"
        note.parent.mkdir(parents=True)
        self.rows[0].update(status="blocked", checks="ok")
        note.write_text("Owner acknowledgement: false", encoding="utf-8")
        self.assertEqual(2, len(self.errors()))
        for reply in ("unverified", " UNVERIFIED "):
            note.write_text(f"Owner acknowledgement: {reply}", encoding="utf-8")
            self.assertIn("P01.01 unresolved or unacknowledged blocker", self.errors())
        note.write_text("Owner acknowledgement: accepted risk", encoding="utf-8")
        self.assertEqual(["P01.01 lacks measured JVM evidence"], self.errors())

    def test_formatted_placeholders_cannot_clear_a_blocker_or_explain_a_deviation(self):
        note = self.root / "docs/blockers/P25.24.md"
        note.parent.mkdir(parents=True)
        for value in (
            "`pending-device`", "**UNVERIFIED**", "Unverified — awaiting owner", "__unverified__ — waiting",
            "_unverified_: waiting", "`pending-device`.", "**PENDING-DEVICE** — waiting", "pending-device:",
            "No.", "Pending.", "~~pending~~", "False!", "**TBD** — awaiting evidence", "**UNKNOWN**: no reply",
            "**\u00a0pending\u00a0**.",
        ):
            with self.subTest(value=value):
                note.write_text(f"Owner acknowledgement: {value}", encoding="utf-8")
                self.rows[-2]["notes"] = f"Deviation: {value}"
                errors, _, reasons = audit(self.root, self.rows, self.index, self.commits)
                self.assertCountEqual(errors, [
                    "P25.24 unresolved or unacknowledged blocker", "P25.24 missing deviation reason",
                ])
                self.assertEqual([], reasons)
        note.write_text("Owner acknowledgement: accepted the pending-device risk", encoding="utf-8")
        reason = "Pending-device measurements were consolidated to avoid duplicate runs"
        self.rows[-2]["notes"] = "Deviation: " + reason
        errors, _, reasons = audit(self.root, self.rows, self.index, self.commits)
        self.assertEqual([], errors)
        self.assertEqual([("P25.24", reason)], reasons)

    def test_device_name_cannot_be_a_placeholder(self):
        self.index[0]["checks"].append({"kind": "DEV"})
        self.rows[0]["checks"] = "tests=2; device=pending-device"
        self.assertIn("P01.01 device not named", self.errors())
        self.rows[0]["checks"] = "tests=2 | device=pending-device | skipped=0"
        self.assertIn("P01.01 device not named", self.errors())
        self.rows[0]["checks"] = "tests=2; device=Example handset"
        self.assertEqual([], self.errors())

    def test_every_supplied_device_must_be_named(self):
        self.index[0]["checks"].append({"kind": "DEV"})
        for value in (
            "ok", "unverified", "Example | device=pending-device", "Example; DEVICE = ", " | device=Example",
            "**OK**.", "__unknown__.", "**TBD** — waiting", "**N/A**: absent", "` **OK** `", "~~pending-device~~",
            "**OK**", "`pending-device`", "__UNVERIFIED__", "Example | device=**pending-device** — waiting",
        ):
            self.rows[0]["checks"] = "tests=2; device=" + value
            with self.subTest(value=value):
                self.assertIn("P01.01 device not named", self.errors())
        self.rows[0]["checks"] = "tests=2; device=OK Phone | device=Unknown Galaxy"
        self.assertEqual([], self.errors())
        self.rows[0]["checks"] = "tests=2; device=Example A | device=Example B"
        self.assertEqual([], self.errors())

    def test_only_an_exact_regular_artifact_in_the_root_is_evidence(self):
        artifact = self.root / "actual.md"
        artifact.write_text("result", encoding="utf-8")
        folder = self.root / "BuiLders"
        folder.mkdir()
        (folder / "actual.md").write_text("excluded", encoding="utf-8")
        self.assertTrue(measured("report=actual.md", self.root))
        for name in ("actual.md.invalid", "/actual.md", "../actual.md", "BuiLders/actual.md", "actual.md/other"):
            self.assertFalse(measured(name, self.root), name)
        self.assertIsNone(report_path(self.root, artifact))

    def test_links_and_link_loops_never_resolve_as_evidence(self):
        artifact = self.root / "actual.md"
        artifact.write_text("result", encoding="utf-8")
        (self.root / "alias.md").symlink_to(artifact)
        loop = self.root / "loop.log"
        loop.symlink_to(loop)
        self.assertFalse(measured("alias.md", self.root))
        self.assertFalse(measured("loop.log", self.root))
        blocker = self.root / "docs/blockers/P01.01.md"
        blocker.parent.mkdir(parents=True)
        artifact.write_text("Owner acknowledgement: accepted", encoding="utf-8")
        blocker.symlink_to(artifact)
        self.assertIn("invalid blocker path", self.errors())

    def test_device_cross_references_and_completed_rows_do_not_count_as_pending(self):
        path = self.root / "status.md"
        path.write_text(
            "| P01.01 | done |\n| P01.02 | needs P01.01 | pending-device |\n"
            "| P01.03 | pending |\nP01.04 relates to P01.02\n", encoding="utf-8",
        )
        self.assertEqual({"P01.02", "P01.03"}, pending_ids(path))

    def write_inventory(self, *rows):
        path = self.root / "docs/book1/pending-device.md"
        path.parent.mkdir(parents=True)
        path.write_text("\n".join(rows) + "\n", encoding="utf-8")

    def test_inventory_rejects_a_stale_workflow_after_completion(self):
        i = IDS.index("P01.16")
        self.index[i]["checks"] = [{"kind": "BUILD"}, {"kind": "DOC"}]
        self.rows[i].update(status="done", checks="BUILD#1=2; DOC#1=1")
        self.write_inventory("| P01.16 | GitHub | pending-device |")
        self.assertEqual(["P01.16 unexpected in pending-device.md"], self.errors())

    def test_inventory_rejects_two_active_rows_for_one_device_check(self):
        self.index[1]["checks"].append({"kind": "DEV"})
        self.rows[1].update(status="pending-device")
        self.write_inventory("| P01.02 | handset | pending-device |", "| `P01.02` | handset | Pending |")
        self.assertEqual(["P01.02 duplicate in pending-device.md"], self.errors())

    def test_inventory_rejects_a_well_formed_id_outside_book_one(self):
        self.write_inventory("| P26.01 | handset | pending-device |")
        self.assertEqual(["P26.01 unexpected in pending-device.md"], self.errors())

    def test_inventory_keeps_a_mixed_waiting_row_in_the_device_queue(self):
        self.index[0]["checks"].append({"kind": "DEV"})
        self.rows[0].update(status="waiting")
        self.write_inventory("| P01.01 | handset | pending-device |")
        self.assertEqual(["P01.01 awaiting acceptance"], self.errors())

    def test_inventory_ignores_completed_rows_and_prose(self):
        self.index[1]["checks"].append({"kind": "DEV"})
        self.rows[1].update(status="pending-device")
        self.write_inventory(
            "| P01.16 | GitHub | done |",
            "P26.01 is outside the book. P01.16 is no longer pending-device.",
            "| P01.02 | old handset | done |",
            "| P01.02 | needs P01.16 | pending-device |",
        )
        self.assertEqual([], self.errors())

    def test_pending_device_is_not_owner_consent_or_a_handset_name(self):
        note = self.root / "docs/blockers/P01.01.md"
        note.parent.mkdir(parents=True)
        note.write_text("Owner acknowledgement: pending-device", encoding="utf-8")
        self.index[1]["checks"].append({"kind": "DEV"})
        self.rows[1]["checks"] = "tests=2 | device=false"
        errors = self.errors()
        self.assertIn("P01.01 unresolved or unacknowledged blocker", errors)
        self.assertIn("P01.02 device not named", errors)

    def test_deviation_list_includes_only_the_explicit_reason(self):
        self.rows[0]["notes"] = "other field | Deviation: smaller component\nunrelated line"
        self.rows[1]["notes"] = "Different approach: pending"
        errors, _, reasons = audit(self.root, self.rows, self.index, self.commits)
        self.assertEqual([("P01.01", "smaller component")], reasons)
        self.assertIn("P01.02 missing deviation reason", errors)
        self.rows[1]["notes"] = "Alternative: UNVERIFIED"
        self.assertIn("P01.02 missing deviation reason", self.errors())

    def test_resolution_requires_a_local_same_line_marker_and_valid_input_paths(self):
        commit = next(iter(self.commits))
        self.assertFalse(resolved("Resolved:\n" + commit, self.commits))
        self.assertTrue(resolved("Resolved: " + commit, self.commits))
        ledger = self.root / "docs/ledger.csv"
        index = self.root / "docs/book1/pockets.json"
        index.parent.mkdir(parents=True)
        ledger.write_text("synthetic", encoding="utf-8")
        index.symlink_to(ledger)
        with patch("sys.argv", ["ledger_audit.py", "--root", str(self.root)]):
            with self.assertRaisesRegex(SystemExit, "Expected regular ledger"):
                main()
            index.unlink()
            index.write_text("[]", encoding="utf-8")
            ledger.unlink()
            ledger.symlink_to(index)
            with self.assertRaisesRegex(SystemExit, "Expected regular ledger"):
                main()


if __name__ == "__main__":
    unittest.main()
