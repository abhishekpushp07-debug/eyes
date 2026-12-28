import os
import re
import runpy
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from textwrap import dedent
from xml.etree.ElementTree import ParseError

SCRIPT = Path(__file__).with_name("gate_metrics.py").resolve()
PACK = "script/compiler", "studio.script.compiler.PackBudgetTest", "everyEpisodeFitsBothBudgets"
REPLAY = "engine", "studio.engine.ReplayerTest", "reproducesTwoHundredLiveJournalsAtTheReplayBudget"
PICKER = "apps/evidence", "studio.apps.evidence.PickerFrameTest", "measureSixtyPinsFromPreparedOwnerToFirstLayout"
BOOT = "app", "studio.app.SavedBootBudgetTest", "verifiedMidpointBootFitsTheJvmBudget"
RATE = "Replay: 200 journals, 8500 inputs, 45000.375 inputs/s"
LAYOUT = "First layout samples in ms [5.0, 1.5, 7.1, 6.4, 2.2, 3.4, 9.0, 4.5, 8.0], median 5.0"
CANARY = "never-print-this"


class GreenReportTest(unittest.TestCase):
    suite = "studio.apps.ledger.FillStateTest"

    def setUp(self):
        temp = tempfile.TemporaryDirectory(dir=".")
        self.addCleanup(temp.cleanup)
        self.path = Path(temp.name).resolve().relative_to(Path.cwd()) / f"TEST-{self.suite}.xml"
        self.read = runpy.run_path(str(SCRIPT))["green_report"]
        self.xml = (
            f'<testsuite name="{self.suite}" tests="2" skipped="0" errors="0" failures="0">'
            f'<testcase classname="{self.suite}" name="second()"/>'
            f'<testcase classname="{self.suite}" name="first"/></testsuite>'
        )

    def test_exact_methods_in_any_order(self):
        self.path.write_text(self.xml)
        expected = {"first", "second"}
        self.assertEqual(self.read(self.path, self.suite, expected).get("tests"), "2")
        self.path.write_text(self.xml.replace("second()", "second[37]"))
        with self.assertRaises(ValueError):
            self.read(self.path, self.suite, expected)
        self.read(str(self.path), self.suite, expected, robolectric=True)

    def test_skipped_sibling_makes_the_selection_ambiguous(self):
        self.path.write_text(self.xml)
        other = self.path.with_name("TEST-foreign.FillStateTest.xml")
        other.write_text('<testsuite name="foreign.FillStateTest" tests="1" skipped="1"/>')
        with self.assertRaises(ValueError):
            self.read(self.path, self.suite, {"first", "second"})

    def test_report_at_one_mib_over_limit_and_truncated(self):
        expected = {"first", "second"}
        exact = self.xml.encode().ljust(1024 * 1024)
        self.path.write_bytes(exact)
        self.read(self.path, self.suite, expected)
        self.path.write_bytes(exact + b" ")
        with self.assertRaises(ValueError):
            self.read(self.path, self.suite, expected)
        self.path.write_text(self.xml[:-1])
        with self.assertRaises(ParseError):
            self.read(self.path, self.suite, expected)

    def test_rejects_replacements_and_malformed_reports(self):
        for before, after in (
            ("second()", "other"), ("second()", "first()"), ("second()", "second[36]"),
            ("second()", "second[37]()"), (f'name="{self.suite}"', 'name="wrong"'),
            (f'classname="{self.suite}"', 'classname="wrong"'), ('tests="2"', 'tests="3"'),
            ('skipped="0"', 'skipped="1"'), ('errors="0"', 'errors="1"'), ('failures="0"', 'failures="1"'),
            ("</testsuite>", "<failure/></testsuite>"), ("</testsuite>", "<error/></testsuite>"),
            ("</testsuite>", "<skipped/></testsuite>"), ("</testsuite>", "<extra><testcase/></extra></testsuite>"),
            ("</testsuite>", '<testsuite name="other" tests="1" skipped="1"/></testsuite>'),
            ("<testsuite ", '<testsuite disabled="1" '), ("<testsuite ", '<testsuite status="skipped" '),
            ("<testsuite ", '<testsuite result="suppressed" '),
            ("<testcase ", '<testcase status="skipped" '), ("<testcase ", '<testcase result="suppressed" '),
            ("<testcase ", '<testcase skipped="1" '), ("<testcase ", '<testcase disabled="true" '),
            ("<testsuite ", "<!DOCTYPE testsuite><testsuite "),
        ):
            self.path.write_text(self.xml.replace(before, after, 1))
            with self.subTest(after=after), self.assertRaises(ValueError):
                self.read(self.path, self.suite, {"first", "second"}, robolectric=True)


class PassageTest(unittest.TestCase):
    def setUp(self):
        helpers = runpy.run_path(SCRIPT)
        self.parse = helpers["passage_compiler"]
        self.check = helpers["passage_attribution"]
        self.fingerprints = helpers["passage_fingerprints"]
        self.slots = [(slot, 0) for slot in range(6)]
        self.rows = [
            f"passage slot={i} ref={ref} op={op} page=0 first={ref} source={source} briefLines=1 captionLines=0"
            for i, (ref, op, source) in enumerate((
                (0, 3, "fallback"), (1, 104, "fallback"), (3, 124, "explicit"),
                (4, 137, "fallback"), (5, 143, "explicit"), (6, 193, "explicit")))
        ]
        self.compiler = self.parse(self.rows)
        self.briefs = {(slot, dark): (24, top, 216, 69, ranges, ellipsis)
                       for dark in ("false", "true") for slot, top, ranges, ellipsis in (
                           (0, 550, ((0, 13),), False),
                           (1, 738, ((0, 13),), False),
                           (2, 550, ((0, 28), (29, 59), (60, 65)), False),
                           (3, 738, ((0, 13),), False),
                           (4, 550, ((0, 29), (30, 61), (62, 85)), False),
                           (5, 738, ((0, 34), (35, 70), (71, 102)), True))}
        # Pair 2 digests from job 161380912994. Use synthetic boundary locations.
        changes = [[4, 1, 24, 550, 24, 550], [5, 2, 238, 806, 239, 806]]
        self.pairs = [
            [2, "false", "3ee06ea1f44baf04ad8b998657a4903592fd72a5295e0f40ca7299e33937093f",
             "cd9836fdeac276fc61ee34008f05cbaaa2f0884653558ce9fac67a0e71911274", 3, changes],
            [2, "true", "c0e6ada9d9355b440d2690e85fa4e924659ee0f88215a11e2f587deb1d02a8da",
             "813bf5b861fdb0cacfbe793be902b4a12d970dce7477608c444a7878aadbf1dc", 3, changes],
        ]

    def test_ordered_compiler_rows_and_rendered_pages(self):
        self.assertEqual(self.compiler[2], (2, 0, "explicit", 1, 0))
        for before, after in (("slot=2", "slot=1"), ("ref=3", "ref=1"), ("op=124", "op=104"),
                              ("op=124", "op=99"), ("page=0", "page=1"), ("first=3", "first=1"),
                              ("explicit", "unknown"), ("captionLines=0", "captionLines=0 extra")):
            rows = self.rows.copy()
            rows[2] = rows[2].replace(before, after)
            with self.subTest(after=after), self.assertRaises(ValueError):
                self.parse(rows)
        for rows in (self.rows[1:], self.rows + self.rows[:1]):
            with self.assertRaises(ValueError):
                self.parse(rows)
        for slots in (self.slots[:2] + [(2, 1)] + self.slots[3:], self.slots[::-1]):
            with self.assertRaises(ValueError):
                self.check(self.briefs, self.pairs, slots, self.compiler)

    def test_same_canvas_cannot_hide_changed_source_or_line_counts(self):
        for slot in range(6):
            source = self.compiler[slot][2]
            for before, after in ((source, "adjacent"), ("briefLines=1", "briefLines=2"),
                                  ("captionLines=0", "captionLines=1")):
                rows = self.rows.copy()
                rows[slot] = rows[slot].replace(before, after)
                with self.subTest(slot=slot, after=after), self.assertRaises(ValueError):
                    self.check(self.briefs, self.pairs, self.slots, self.parse(rows))

    def test_both_themes_require_exact_wrap_and_ellipsis_at_the_same_bounds(self):
        for key, (*rect, ranges, ellipsis) in self.briefs.items():
            changed = ((0, ranges[0][1] - 1), *ranges[1:])
            for bad in ((*rect, changed, ellipsis), (*rect, ranges[:-1], ellipsis), (*rect, ranges, not ellipsis)):
                with self.subTest(key=key, bad=bad), self.assertRaises(ValueError):
                    self.check({**self.briefs, key: bad}, self.pairs, self.slots, self.compiler)
        for other in (2, 5):
            swapped = self.briefs.copy()
            swapped[4, "true"], swapped[other, "true"] = swapped[other, "true"], swapped[4, "true"]
            with self.assertRaises(ValueError):
                self.check(swapped, self.pairs, self.slots, self.compiler)

    def test_partial_changes_preserve_every_other_pair_and_theme(self):
        explicit = {k: v for k, v in self.briefs.items() if k[0] in (2, 4, 5)}
        conflicts = self.briefs.keys() - explicit.keys()
        pairs = self.pairs.copy()
        for pair in (0, 1):
            changes = [[2 * pair, 1, 24, 550, 24, 550], [2 * pair + 1, 2, 238, 806, 239, 806]]
            pairs.extend([pair, dark, "", "", 3, changes] for dark in ("true", "false"))
        expected = {(pair, dark): (2, pair) for dark in ("false", "true") for pair in range(3)}
        for index, (pair, dark, ref, actual, _, changes) in enumerate(pairs):
            for rows in (changes[:1], changes[1:], changes, []):
                others = pairs[:index] + pairs[index + 1:]
                coverage = expected.copy()
                if rows:
                    others.append([pair, dark, ref, actual, sum(row[1] for row in rows), rows])
                    coverage[pair, dark] = len(rows), sum(row[0] in (2, 4, 5) for row in rows)
                else:
                    # The collector omits a frame with no changed pixels.
                    del coverage[pair, dark]
                with self.subTest(pair=pair, dark=dark, rows=rows):
                    self.assertEqual(self.check(explicit, others, self.slots, self.compiler, conflicts), coverage)
                    self.assertEqual(self.check(explicit, others, self.slots, None, conflicts),
                                     {key: (changed, 0) for key, (changed, _) in coverage.items()})
        self.assertEqual(self.check(self.briefs, [], self.slots, self.compiler), {})
        with self.assertRaises(ValueError):
            self.check(explicit, [[0, "false", "", "", 1, [[0, 1, 23, 550, 23, 550]]]],
                       self.slots, self.compiler, conflicts)

    def test_fallback_slots_need_their_own_observations_and_compiler_sources(self):
        briefs = self.briefs
        for slot in (0, 1, 3):
            pair = slot // 2
            key = slot, "true"
            x, y, w, h, ranges, flag = briefs[key]
            pairs = [[pair, "true", "", "", 1, [[slot, 1, x, y, x, y]]]]
            self.assertEqual(self.check(briefs, pairs, self.slots, self.compiler), {(pair, "true"): (1, 1)})
            missing = briefs.copy()
            del missing[key]
            self.assertEqual(self.check(missing, pairs, self.slots, self.compiler, {key}), {(pair, "true"): (1, 0)})
            self.assertEqual(self.check(briefs, pairs, self.slots, None), {(pair, "true"): (1, 0)})
            for bad in ((x, y + 1, w, h, ranges, flag), (x, y, w, h, ranges, True),
                        (x, y, w, h, ((0, 5), (4, 6)), flag), (x, y, w, h, ((0, 0),), flag)):
                with self.assertRaises(ValueError):
                    self.check({**briefs, key: bad}, pairs, self.slots, self.compiler)
            swapped = self.compiler.copy()
            swapped[slot] = (slot, 0, "explicit", 1, 0)
            swapped[2] = (2, 0, "fallback", 1, 0)
            with self.assertRaises(ValueError):
                self.check(briefs, pairs, self.slots, swapped)

    def test_complete_attribution_requires_both_real_theme_samples_and_compiler(self):
        complete = runpy.run_path(SCRIPT)["passage_complete"]
        briefs = self.briefs
        pairs = [[i, dark, "", "", 2, [[2*i, 1, 24, 550, 24, 550], [2*i+1, 1, 24, 738, 24, 738]]]
                 for dark in ("true", "false") for i in range(3)]
        full = self.check(briefs, pairs, self.slots, self.compiler)
        self.assertTrue(complete(full))
        self.assertFalse(complete(self.check(briefs, pairs, self.slots, None)))
        self.assertFalse(complete(self.check(briefs, pairs[:-1], self.slots, self.compiler)))
        self.assertFalse(complete(self.check(briefs, [], self.slots, self.compiler)))
        for slot in range(6):
            for missing in ({"true"}, {"false"}, {"true", "false"}):
                conflicts = {(slot, dark) for dark in missing}
                partial = {k: v for k, v in briefs.items() if k not in conflicts}
                with self.subTest(missing=conflicts), self.assertRaises(ValueError):
                    self.check(partial, pairs, self.slots, self.compiler)
                with self.subTest(conflicts=conflicts):
                    coverage = self.check(partial, pairs, self.slots, self.compiler, conflicts)
                    self.assertFalse(complete(coverage))
                    self.assertEqual(coverage, full | {(slot // 2, dark): (2, 1) for dark in missing})
                    self.assertEqual(sum(count for _, count in coverage.values()), 12 - len(missing))
        for slot in (0, 1, 3):
            for end, flag in ((12, False), (14, False), (13, True)):
                wrong = briefs.copy()
                for dark in ("true", "false"):
                    wrong[slot, dark] = (*briefs[slot, dark][:4], ((0, end),), flag)
                with self.subTest(slot=slot, end=end, flag=flag), self.assertRaises(ValueError):
                    self.check(wrong, pairs, self.slots, self.compiler)

    def test_conflicts_require_unique_disjoint_keys_and_correct_source(self):
        key = (0, "true")
        partial = self.briefs.copy()
        del partial[key]
        for bad in ([key, key], [key, (2, "false")], [(0, "false")], [(False, "true")],
                    [(6, "true")], [(0, "light")], [None]):
            with self.subTest(conflicts=bad), self.assertRaises(ValueError):
                self.check(partial, [], self.slots, self.compiler, bad)
        swapped = self.compiler.copy()
        swapped[0], swapped[2] = (0, 0, "explicit", 1, 0), (2, 0, "fallback", 1, 0)
        with self.assertRaises(ValueError):
            self.check(partial, [], self.slots, swapped, {key})
        del partial[2, "false"]
        with self.assertRaises(ValueError):
            self.check(partial, [], self.slots, self.compiler, [key, key])

    def test_metadata_is_still_checked_when_all_frames_pass(self):
        for briefs, compiler in (({}, self.compiler), (self.briefs, []),
                                 ({**self.briefs, (4, "true"): self.briefs[5, "true"]}, self.compiler)):
            with self.assertRaises(ValueError):
                self.check(briefs, [], self.slots, compiler)

    def test_rejects_invalid_slot_evidence_even_without_measured_bounds(self):
        first, second = [0, 1, 24, 550, 24, 550], [1, 2, 238, 806, 239, 806]
        for total, rows in (
            (0, []), (3, [first]), (3, [second]), (2, [first, first]), (3, [second, first]),
            (4, [first, second, first]), (1, [[2, *first[1:]]]), (2, [[3, *second[1:]]]),
            (0, [[0, 0, 24, 550, 24, 550]]), (2, [[0, 2, 24, 550, 24, 550]]),
            (1, [[0, 1, 23, 550, 23, 550]]), (2, [[1, 2, 238, 806, 239, 807]]),
            (1, [[0, 1, 24, 738, 24, 738]]), (1, [[0, 1, 25, 550, 24, 550]]),
            (1, [[False, *first[1:]]]), (1, [first[:-1]]), (1, None), (True, [first]),
        ):
            with self.subTest(total=total, rows=rows), self.assertRaises(ValueError):
                self.check(self.briefs, [[0, "false", "", "", total, rows]], self.slots, self.compiler)
        for pairs in (self.pairs * 2, [None], [self.pairs[0][:-1]], [[3, *self.pairs[0][1:]]]):
            with self.assertRaises(ValueError):
                self.check(self.briefs, pairs, self.slots, self.compiler)
        with self.assertRaises(ValueError):
            self.check(self.briefs, self.pairs, self.slots, [])
        first, second = self.pairs[0][5]
        for index, bad in ((4, 4), (5, [second, first]), (5, [first, [5, 2, 239, 806, 240, 806]])):
            changed = self.pairs[0].copy()
            changed[index] = bad
            with self.assertRaises(ValueError):
                self.check(self.briefs, [changed], self.slots, self.compiler)

    def test_full_frame_colours_and_pair_identity(self):
        from hashlib import sha256

        failed = {f"media-passage-2-true width=412 dark={dark}" for dark in ("false", "true")}
        pairs = self.pairs
        self.fingerprints(pairs, failed)
        self.fingerprints([], set())
        with self.assertRaises(ValueError):
            self.fingerprints(pairs, set())
        for index, bad in ((0, 1), (1, "true"), (2, pairs[1][2]), (3, sha256(b"wrong colour").hexdigest()),
                           (2, None), (3, pairs[0][3][:-1])):
            changed = pairs[0].copy()
            changed[index] = bad
            with self.assertRaises(ValueError):
                self.fingerprints([changed, pairs[1]], failed)
        for bad in (pairs[:1], pairs * 2):
            with self.assertRaises(ValueError):
                self.fingerprints(bad, failed)


class DraftResolutionTest(unittest.TestCase):
    def test_only_pretest_dependency_throttling_can_retry(self):
        workflow = (SCRIPT.parents[1] / ".github/workflows/focus-e.yml").read_text()
        block = workflow.split("# Warm the shared Gradle", 1)[1].split("<<'PY'\n", 1)[1]
        script = dedent(block.split("\n          PY\n", 1)[0])
        cause = ("> Could not resolve all files for configuration ':app:debugRuntimeClasspath'.\n"
                 "  > Could not GET 'https://example.invalid/a'. Received status code 429\n")
        prefix = "Execution failed for task ':app:checkDebugAarMetadata'.\n"
        for failure, attempts in (
            (prefix + cause, 3),
            (prefix.replace("checkDebugAarMetadata", "compileDebugUnitTestKotlin") + cause, 3),
            (prefix.replace("checkDebugAarMetadata", "testReleaseUnitTest") + cause, 1),
            (prefix + "> Compilation error\n" + cause, 1),
            (prefix + cause + "status code 403\n", 1),
            (prefix + cause + "Gradle Test Executor 1\n", 1),
            (prefix + cause + "ExampleTest > method FAILED\n", 1),
        ):
            with self.subTest(failure=failure), tempfile.TemporaryDirectory() as folder:
                stub = ("import subprocess, time\n"
                        "def run(args, stdout, stderr):\n"
                        f"    stdout.write({failure.encode()!r})\n"
                        "    return subprocess.CompletedProcess(args, 1)\n"
                        "subprocess.run = run\ntime.sleep = lambda _: None\n")
                result = subprocess.run([sys.executable, "-BI", "-"], input=stub + script, text=True,
                                        cwd=folder, env={"RUNNER_TEMP": folder}, capture_output=True)
                self.assertEqual(result.returncode, 1)
                self.assertIn("draft_reports=0", result.stderr)
                self.assertEqual(result.stdout.count("draft_attempt="), attempts)
                self.assertNotIn("example.invalid", result.stdout + result.stderr)


class NoticeMetricsTest(unittest.TestCase):
    def test_reply_pairs_keep_their_own_identity_and_first_short_side(self):
        metrics = runpy.run_path(SCRIPT)["reveal_metrics"]
        full = "Rect.fromLTRB(0.0, 0.0, 279.0, 48.0)"
        short = full.replace("48.0", "22.0")
        refused = "noticeReply accepted=false dismissVisible=false"
        photo = "notice=104 visible=22.0 touch=22.0 revealed=209.0"
        lines = []
        for hold, node in (("false", 7), ("true", 9)):
            menu = f"noticeMore hold={hold} opening="
            owner = f"noticeReply revealed=false id={node} window={full} touch={short} first=touchHeight"
            lines.extend([owner, refused, menu + "1 frame=0", owner, menu + "2 frame=0"])
            before = owner.replace(f"id={node}", f"id={node + 1}")
            after = before.replace("false", "true").replace(short, full).replace("touchHeight", "null")
            lines.extend([f"noticePath=104 hold={hold}", before, photo, after, refused])
        self.assertEqual(len(list(metrics(lines))), 4)
        for index, old, new in (
            (3, "id=7", "id=9"), (8, "id=8", "id=10"), (16, "id=10", "id=9"),
            (0, "279.0", "0.0"), (3, "touchHeight", "windowHeight"), (6, "touchHeight", "null"),
            (7, "visible=22.0", "visible=48.0"), (17, "revealed=209.0", "revealed=22.0"),
        ):
            changed = lines.copy()
            changed[index] = changed[index].replace(old, new)
            with self.subTest(index=index, change=new), self.assertRaises(ValueError):
                list(metrics(changed))

    def test_revealed_reply_requires_its_own_visible_locked_alternative_only_when_short(self):
        metrics = runpy.run_path(SCRIPT)["reveal_metrics"]
        full = "Rect.fromLTRB(8.0, 8.0, 296.0, 56.0)"
        short = "Rect.fromLTRB(8.0, 8.0, 296.0, 30.0)"
        owner = f"noticeReply revealed=false id=3 window={short} touch={short} first=windowHeight"
        after = owner.replace("false", "true")
        refused = "noticeReply accepted=false dismissVisible=false"
        photo = "notice=104 visible=22.0 touch=22.0 revealed=209.0"
        lines = []
        for hold in ("false", "true"):
            menu = f"noticeMore hold={hold} opening="
            lines.extend([owner, refused, menu + "1 frame=0", owner, menu + "2 frame=0"])
        lines.extend(["noticePath=104 hold=false", owner, photo, after, refused])
        start = len(lines)
        for frame in range(6):
            head = (f"noticeRevealedMore hold=false frame={frame} ready=true span=Offset(1024.0, 1024.0) "
                    f"viewport={full} key=chat.a11y.reply id=7")
            lines.append(f"{head} enabled=false layout=288 x 48 window={full} touch={full} first=null")
            lines.append(f"visibility {head} placed=true rootEmpty=false windowEmpty=false alpha=1.0 "
                         "visible=true disabled=true click=false")
        direct = after.replace(short, full).replace("windowHeight", "null")
        stop = len(lines)
        lines.extend(["noticePath=104 hold=true", owner, photo, direct, refused])
        result = list(metrics(lines))
        self.assertEqual(len(result), 10)
        self.assertIn("touch=288.0x22.0", result[1])
        self.assertIn("touch=288.0x48.0", result[3])
        recovered = lines[:start - 2] + [direct, refused] + lines[stop:]
        self.assertEqual(len(list(metrics(recovered))), 4)
        # Preserve all four refusals but give one gesture another gesture's result.
        for index in (1, 6, start - 1, len(lines) - 1):
            moved = lines.copy()
            moved.insert(start + 2, moved.pop(index))
            with self.subTest(moved=index), self.assertRaises(ValueError):
                list(metrics(moved))
        for bad in (lines + ["noticeReply mystery=false"], lines[1:], lines[:-1], lines[:start] + lines[stop:], lines + [refused],
                    lines[:start] + lines[start + 2:], lines + [after], lines[:-2] + [after, refused],
                    lines[:start - 3] + lines[start - 2:], recovered[:start] + lines[start:]):
            with self.assertRaises(ValueError):
                list(metrics(bad))
        for index, old, new in (
            (2, "opening=1", "opening=2"), (4, "hold=false", "hold=true"),
            (start - 2, "windowHeight", "null"), (start - 2, "id=3", CANARY), (start, "hold=false", "hold=true"),
            (start + 1, "disabled=true", "disabled=false"), (start + 1, "click=false", "click=true"),
            (stop - 2, "touch=" + full, "touch=" + short), (stop - 1, "placed=true", "placed=false"),
            (-5, "hold=true", "hold=false"), (-1, "accepted=false", "accepted=true"),
        ):
            changed = lines.copy()
            changed[index] = changed[index].replace(old, new)
            with self.subTest(index=index, change=new), self.assertRaises(ValueError):
                list(metrics(changed))

    def notice_samples(self):
        rect = "Rect.fromLTRB(8.0, 8.0, 296.0, 56.0)"
        keys = ("chat.a11y.reply", "chat.media.photo", "decision.showOptions", "chat.earlier.message")
        lines = []
        for hold in ("true", "false"):
            for opening, ready in ((1, 0), (2, 24)):
                for frame in range(max(5, ready) + 1):
                    for node, key in enumerate(keys):
                        head = (f"noticeMore hold={hold} opening={opening} frame={frame} "
                                f"ready={str(frame >= ready).lower()} "
                                f"span=Offset(1024.0, 1024.0) viewport={rect} key={key} id={node}")
                        enabled = str(node != 0).lower()
                        lines.append(f"{head} enabled={enabled} layout=288 x 48 window={rect} touch={rect} first=null")
                        lines.append(f"visibility {head} placed=true rootEmpty=false windowEmpty=false alpha=1.0 "
                                     f"visible=true disabled={str(node == 0).lower()} click={enabled}")
        return rect, lines

    def test_complete_notice_openings_and_every_entry_frame(self):
        metrics = runpy.run_path(SCRIPT)["notice_metrics"]
        rect, lines = self.notice_samples()
        summaries = list(metrics([CANARY] + lines))
        self.assertEqual(len(summaries), 248)
        self.assertNotRegex(str(summaries), f"{CANARY}|true|false")
        self.assertIn("hold=0 opening=2 frame=24 ready=1", summaries[-1])
        gated = lines.copy()
        gated[50] = lines[50].replace("enabled=true", "enabled=false")
        gated[51] = (lines[51].replace("alpha=1.0 visible=true", "alpha=0.0 visible=false")
                     .replace("disabled=false click=true", "disabled=true click=false"))
        self.assertIn("hidden=1", list(metrics(gated))[25])
        gated[51] = gated[51].replace("click=false", "click=true")
        diagnostics = []
        with self.assertRaises(ValueError):
            diagnostics.extend(metrics(gated))
        self.assertEqual(len(diagnostics), 248)
        self.assertIn("hidden=1 disabled=1 click=1", diagnostics[25])
        for bad in ([], lines[48:], lines[:-2], lines[:8] + lines[16:], lines + lines[:2],
                    lines[:-2] + lines[:2], lines + ["noticeMore " + CANARY], lines[:-1], lines[1:],
                    lines + lines[-1:], lines[:51] + lines[52:], lines[:51] + [lines[53]] + lines[52:],
                    [line.replace("id=1", "id=2") for line in lines],
                    [line.replace("chat.media.photo", "chat.media.other") for line in lines],
                    [line.replace("1024.0", "1023.0") for line in lines],
                    [line.replace("frame=24 ready=true", "frame=24 ready=false") for line in lines],
                    [line.replace("frame=6 ready=false", "frame=6 ready=true") for line in lines]):
            with self.assertRaises(ValueError):
                list(metrics(bad))
        # Opening two starts at row 48 and reaches its terminal Reply at row 240.
        for index, old, new in (
            (48, "enabled=false", "enabled=true"), (240, "enabled=false", "enabled=true"),
            (49, "visible=true", "visible=false"),
            (49, "disabled=true", "disabled=false"), (49, "click=false", "click=true"),
            (241, "disabled=true", "disabled=false"), (241, "click=false", "click=true"),
            (50, "first=null", "first=hidden"), (51, "ready=false", "ready=true"),
            (51, "id=1", "id=2"), (51, "frame=0", "frame=1"), (51, "opening=2", "opening=1"),
            (51, "visible=true", "visible=false"), (51, "click=true", "click=false"),
            (51, "disabled=false", "disabled=true"), (51, "alpha=1.0", "alpha=NaN"),
            (51, "placed=true", "placed=false"), (51, "rootEmpty=false", "rootEmpty=true"),
            (51, "windowEmpty=false", "windowEmpty=true"), (51, "alpha=1.0", "alpha=0.0"),
            (51, "alpha=1.0", "alpha=1.01"), (51, "alpha=1.0", "alpha=-0.01"),
            (50, "key=chat.media.photo", "key=" + CANARY), (50, "frame=0", "frame=25"),
            (50, "window=" + rect, "window=" + rect.replace("56.0", "55.0")),
            (50, "touch=" + rect, "touch=" + rect.replace("296.0", "55.0")),
            (242, "enabled=true", "enabled=false"), (244, "enabled=true", "enabled=false"),
            (246, "enabled=true", "enabled=false"), (50, "key=chat.media.photo", "key=chat.media.other"),
            (240, "first=null", "first=windowHeight"),
        ):
            bad = lines.copy()
            bad[index] = bad[index].replace(old, new)
            with self.subTest(index=index, change=new), self.assertRaises(ValueError):
                list(metrics(bad))

    def test_entry_samples_follow_the_popup_clock_and_report_the_actual_short_side(self):
        metrics = runpy.run_path(SCRIPT)["notice_metrics"]
        rect, lines = self.notice_samples()
        # Opening two starts at line 48. Reply is locked during entry.
        short = lines.copy()
        short[48] = short[48].replace("window=" + rect, "window=" + rect.replace("56.0", "55.0"))
        corrected = short.copy()
        corrected[48] = corrected[48].replace("first=null", "first=windowHeight")
        self.assertEqual(len(list(metrics(corrected))), 248)
        # Rect prints one decimal. A raw 47.99 px edge can be reported as 48.0.
        rounded = lines.copy()
        rounded[48] = rounded[48].replace("first=null", "first=windowHeight")
        self.assertEqual(len(list(metrics(rounded))), 248)
        reversed_frames = lines[:48] + lines[56:64] + lines[48:56] + lines[64:]
        for name, bad in (("stale frame", reversed_frames), ("wrong side", short)):
            with self.subTest(name=name), self.assertRaises(ValueError):
                list(metrics(bad))

    def focus_blocks(self):
        workflow = (SCRIPT.parents[1] / ".github/workflows/focus-e.yml").read_text()
        step = workflow.split('python3 -BI - "$RUNNER_TEMP" "$audit" "$ledger"', 1)[1].split("\n      - ", 1)[0]
        return dedent(step.split("<<'PY'\n", 1)[1]).split("\nPY\n", 1)

    def test_focus_requires_every_exit(self):
        _, tail = self.focus_blocks()
        flags = ("reports", "tests", "ledger", "audit")
        for failed in (None, *flags):
            with self.subTest(failed=failed), tempfile.TemporaryDirectory() as folder:
                env = {name: str(int(name == failed)) for name in flags}
                result = subprocess.run(["bash", "--noprofile", "--norc", "-eo", "pipefail", "-c", tail],
                                        cwd=folder, env=dict(env, MATRIX_ONLY="false", TMPDIR=folder),
                                        capture_output=True)
                self.assertEqual(result.returncode, int(failed is not None))

    def test_focus_rejected_app_keeps_media_without_paired_or_journey_samples(self):
        reader, _ = self.focus_blocks()
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        root = Path(temp.name)
        (root / "tools").mkdir()
        (root / "tools/gate_metrics.py").write_bytes(SCRIPT.read_bytes())
        (root / "audit").write_text("audit\nrows 1 checks {} issues 0\n")
        (root / "ledger").write_text("> Task :ledgerCheck FAILED\nP19.24: MediaShotsTest failed\n")
        (root / "pairs").write_text("[]")
        frames = ["voice width=360 dark=false failed=true", "album width=360 dark=false failed=false"]
        names = ["album", "document", "note-true", "note-false"]
        names += [f"passage-{i}-{state}" for i in range(3) for state in ("true", "false")]
        frames += [f"{name} width=412 dark={night} failed=false" for name in names for night in ("true", "false")]
        outputs = {
            "MediaShotsTest": "\n".join("frame=media-" + frame for frame in frames),
            "NoticePhotoRecipientTest": "\n".join(self.notice_samples()[1] + ["noticePath=104 hold=true"]),
            "A11yAuditTest": "\n".join(f"scale={s} screens=118 nodes=1 contrastPairs=1 issues=1 targets=0"
                                       for s in ("1.0", "1.3", "2.0")),
        }
        # Populate the reader's full selection without copying unrelated method lists.
        modules = {n: (m, p) for n, m, p in re.findall(r'"(\w+)": \("([\w/]+)", "([\w.]+)"\)', reader)}
        reports = {}
        for name, expected in re.findall(r'check\("(\w+)", \{([^}]+)\}\)', reader):
            module, package = modules.get(name, ("apps/chat", "studio.apps.chat."))
            suite = package + name
            path = root / module / f"build/test-results/testDebugUnitTest/TEST-{suite}.xml"
            path.parent.mkdir(parents=True, exist_ok=True)
            reports[name] = path
            failure = "<failure/>" if name in ("MediaShotsTest", "A11yAuditTest") else ""
            cases = [f'<testcase classname="{suite}" name="{m}">{failure}</testcase>'
                     for m in re.findall(r'"(\w+)"', expected)]
            path.write_text(f'<testsuite name="{suite}" tests="{len(cases)}" skipped="0" errors="0" '
                            f'failures="{len(cases) if failure else 0}">{"".join(cases)}'
                            f'<system-out>{CANARY}\n{outputs.get(name, "")}</system-out></testsuite>')
        app = reports["A11yAuditTest"]
        xml = app.read_text()
        header = "headerEdge:2 12 0 2.0 55 1 0 -1 -1 -1 0 -1 -1 -1 0 -1 -1\n"
        sample = ("routeEdge:1 12 0 2.0 55 1 0 12 1 0 0 0 0 -1 -1 -1 1\n" + header +
                  "accessEdge:1 12 0 2.0 55 1 0 12 1 0 -1 1 0 -1 0 0 0 -1 -1 0 0 0 -1\n")
        paired = xml.replace("scale=2.0", sample + "scale=2.0").ljust(1024 * 1024)
        for case, data in (("control", xml), ("truncated", xml[:-1]),
                           ("exact", paired), ("oversize", paired + " "), ("stripped", paired.replace(header, "")),
                           ("legacy", paired.replace(header, "headerEdge:1 12 0 2.0 55 1 0 -1 -1 -1 0 -1 -1 -1\n")),
                           ("duplicate", xml.replace("</system-out>", "</system-out><system-out/>")),
                           ("partial", xml.replace("2.0 screens=118", "2.0 screens=117")), ("stray", xml)):
            with self.subTest(case=case):
                app.write_text(data)
                if case == "stray":
                    (root / "focus-start").touch()
                    suite = "studio.apps.chat.UnselectedTest"
                    extra = reports["MediaShotsTest"].with_name(f"TEST-{suite}.xml")
                    extra.write_text(f'<testsuite name="{suite}" tests="1" skipped="0" errors="0" failures="0">'
                                     f'<testcase classname="{suite}" name="other"/></testsuite>')
                    os.utime(extra, (1, 1))
                result = subprocess.run([sys.executable, "-BI", "-", ".", "0", "1"], cwd=root,
                                        env={"MATRIX_ONLY": "false", "TMPDIR": str(root)},
                                        input=reader, text=True, capture_output=True)
                self.assertEqual(result.returncode, 1)
                self.assertNotIn(CANARY, result.stdout)
                self.assertEqual(result.stdout.count("ScrollingDateShotsTest."), 2)
                if case == "stray":
                    self.assertIn("unexpected_reports_apps/chat=1", result.stdout)
                    self.assertNotIn("media_observed=", result.stdout)
                    continue
                self.assertIn("media_observed=22 media_assertions=1", result.stdout)
                if case in ("control", "exact"):
                    self.assertEqual(result.stdout.count("_failed=1\n"), 4)
                    self.assertEqual(result.stdout.count("noticeMore hold="), 248)
                    self.assertEqual(result.stdout.count(" screens=118 "), 3)
                else:
                    self.assertIsNone(re.search(r"(?m)^(?:notice|reply_owner|scale=|window_links=|headerEdge)",
                                                result.stdout))
                    self.assertIn("diagnostics_only=1 journey_observed=0 paired_observed=0", result.stdout)


class JourneyMetricsTest(unittest.TestCase):
    key = "control8 root=0 observation=104 scale=1.3"
    target = (f"target={key} layout.dp=0,0,48,48 visible.dp=0,0,48,4 touch.dp=0,0,48,48 "
              "viewport.dp=none focused=false placed=true")
    context = (f"targetContext={key} host=true placed=true root.dp=0,0,50,60 clip.dp=0,0,48,4 "
               "tap=true hold=false custom=0 parent=-1")
    window = (f"targetWindow={key} owner.dp=0,0,48,60 slot.dp=0,0,48,4 paint.dp=0,0,48,4 "
              "touch.dp=0,0,48,48 hit.dp=0,0,48,1")
    action = "actionEdge=8 root=0 scale=1.3 observation=104 merged=-1 raw=37,21 tap=8 hold=-1 custom=-1"

    route = ("routeEdge=12 root=0 scale=1.3 observation=104 reply=1 proof=0 node=12 placed=0 tap=0 hold=0 "
             "singleLabel=0 route=0 available=-1 replyShort=-1 photoShort=-1 canReply=1")
    access = ("accessEdge=12 root=0 scale=1.3 observation=104 reply=1 proof=0 node=12 placed=0 "
              "photo=0 photoOption=-1 text=0")
    compact_route = "routeEdge:1 12 0 1.3 104 1 0 12 0 0 0 0 0 -1 -1 -1 1"
    compact_access = "accessEdge:1 12 0 1.3 104 1 0 12 0 0 -1 0"
    compact_text = compact_access[:-1] + "1 1 1 1 1 0 1 1 1 1 0 -1"
    compact_available = compact_access[:-1] + "1 1 1 1 1 1 1 1 1 1 0 -1"
    compact_header = "headerEdge:1 12 0 1.3 104 0 1 1 1 1 1 -1 -1 -1"
    header_v2 = compact_header.replace(":1 ", ":2 ") + " 1 1 1"

    def summaries(self, rows, total=1, **options):
        lines = rows + [
            f"scale={scale} screens=118 nodes=2293 contrastPairs=148 issues={2 if scale == '1.3' else 0} "
            f"targets={total if scale == '1.3' else 0}"
            for scale in ("1.3", "1.0", "2.0")
        ]
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        return list(metrics(lines, failed_methods={"largeText"}, **options))

    def test_all_three_journeys_require_exact_coverage_and_cannot_hide_issues(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        scales = {"1.0": "episodeOnePicturesAndLabels", "1.3": "largeText", "2.0": "doubleText"}
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0" for s in scales]
        self.assertEqual(6, len(list(metrics(clean, failed_methods=set()))))
        for i, method in enumerate(scales.values()):
            for count in (1, 117, 119):
                partial = clean.copy()
                partial[i] = partial[i].replace("screens=118", f"screens={count}")
                with self.subTest(method=method, screens=count), self.assertRaises(ValueError):
                    list(metrics(partial, failed_methods={method}))
            reported = clean.copy()
            reported[i] = reported[i].replace("issues=0", "issues=1")
            for failed in (set(), set(scales.values()) - {method}):
                with self.subTest(method=method, failed=failed), self.assertRaises(ValueError):
                    list(metrics(reported, failed_methods=failed))
            self.assertIn("issues=1", list(metrics(reported, failed_methods={method}))[2 * i])

    def test_root_from_context_and_unplaced_parent(self):
        second = self.context.replace("root=0", "root=1").replace("host=true placed=true", "host=false placed=false")
        rows = [self.target, self.context, self.window, self.action,
                self.target.replace("root=0", "root=1"), second, self.action.replace("root=0", "root=1")]
        summaries = self.summaries(rows, total=2)
        self.assertEqual(len(summaries), 12)
        self.assertIn("action_scale=1.3 required=2 matched=2 absent=4 unresolved=0 resolved=2", summaries)
        with self.assertRaises(ValueError):
            self.summaries(rows[:-1], total=2)
        self.assertIn("edge_scale=1.3 required=0 matched=0 parentless_matched=0 parentless_unmatched=2 "
                      "parentless_310_matched=0 parentless_310_unmatched=0", summaries)
        self.assertIn("placed=2 unplaced=0 chain_placed=1 affected=1", summaries[0])
        self.assertIn("window_links=1 placed=1", summaries[1])
        self.assertNotIn("control8", str(summaries))

    def test_rank_actions_without_ids_or_unvalidated_fields(self):
        top = self.context.replace("host=true", "host=false")
        rows = [self.target, top, self.action, self.target.replace("104", "105"), top.replace("104", "105"),
                self.action.replace("104", "105")]
        summary = self.summaries(rows, total=2)
        self.assertIn("short_scale=1.3 count=2 root=0 host=false live=1 tap=true hold=false", summary[2])
        self.assertIn("custom=0 parent=0 touch=48x48 clip=48x4 observations=104,105", summary[2])
        self.assertNotIn("control8", str(summary))
        for value in ("tap=true", "hold=false", "custom=0", "parent=-1", "clip.dp=0,0,48,4"):
            bad = top.replace(value, value.split("=")[0] + "=" + CANARY)
            with self.subTest(value=value), self.assertRaises(ValueError):
                self.summaries([self.target, bad, self.action])

    def test_window_required_only_for_host_nodes_at_the_recorded_scale(self):
        t, c, w = self.target, self.context, self.window
        top = c.replace("host=true", "host=false")
        self.assertIn("window_links=0", self.summaries([t, top, self.action])[1])
        for rows in ([], [t, c, w.split(" owner.dp")[0]], [t, c.replace(" clip.dp=0,0,48,4", ""), w],
                     [t, c], [t, top, w], [t, c.replace(" host=true", ""), w],
                     [t, c, w.replace("1.3", "2.0")], [s.replace("1.3", "1.0") for s in (t, c, w)]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                self.summaries(rows + [self.action])

    def test_every_target_rectangle_validates_before_any_scale_is_emitted(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0" for s in ("1.0", "2.0")]
        rows = [self.target.replace("none", "-2.5,-1,48,60"), self.context,
                self.window.replace("hit.dp=0,0,48,1", "hit.dp=-1,-2,0,0"), self.action,
                "scale=1.3 screens=118 nodes=2293 contrastPairs=148 issues=1 targets=1"]
        result = list(metrics(clean + rows, failed_methods={"largeText"}))
        self.assertIn("window_links=1 placed=1 unplaced=0 unmatched=0", result)
        for i, row in enumerate(rows[:3]):
            for field in row.split():
                name, value = field.split("=", 1)
                if not name.endswith(".dp"):
                    continue
                parts = value.split(",")
                invalid = [value + ",1", "0,0,48"]
                if name != "viewport.dp":
                    invalid.append("none")
                for j in range(4):
                    for replacement in ("", "NaN"):
                        invalid.append(",".join(parts[:j] + [replacement] + parts[j + 1:]))
                for bad in invalid:
                    changed = rows.copy()
                    changed[i] = row.replace(field, f"{name}={bad}")
                    with self.subTest(record=i, name=name, bad=bad), self.assertRaises(ValueError):
                        next(metrics(clean + changed, failed_methods={"largeText"}))

    def test_missing_duplicate_and_mismatched_evidence(self):
        t, c, w = self.target, self.context, self.window
        for rows in ([t], [c], [t, t, c], [t, c, t, c], [t, c, w, w], [t, c, w.replace("root=0", "root=1")],
                     [t, c.replace("104", "105")], [t, c.replace("control8", "control9")],
                     [t + " root=1", c], [t.replace("true", "false"), c]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                self.summaries(rows + [self.action])

    def test_each_surviving_bubble_needs_its_own_edge(self):
        target = self.target.replace("104", "10").replace("48,48", "310,48").replace("placed=true", "placed=false")
        context = (self.context.replace("104", "10").replace("host=true placed=true", "host=false placed=false")
                   .replace("hold=false custom=0", "hold=true custom=2"))
        edge = ("bubbleEdge=8 root=0 scale=1.3 observation=10 merged=-1 raw=37 scroll=23 localCustom=0 "
                "reply=1 proof=1 rowPx=-20.5,49.0 depth=1 cutPx=0.0,48.0")
        later = [line.replace("observation=10", "observation=98") for line in (target, context, edge)]
        rows = [target, context, edge, *later[:2]]
        unrelated = edge.replace("bubbleEdge=8", "bubbleEdge=99")  # Node 9 owns raw actions below.
        summaries = self.summaries([*rows, unrelated, later[2]], total=2)
        self.assertEqual([edge, later[2]], [s for s in summaries if s.startswith("bubbleEdge=")])
        self.assertIn("parentless_matched=2 parentless_unmatched=0", " ".join(summaries))
        self.assertIn("parentless_310_matched=2 parentless_310_unmatched=0", " ".join(summaries))
        for extra in ([], [unrelated], [edge], [later[2]] * 2, [later[2].replace("root=0", "root=1")],
                      [later[2].replace("1.3", "2.0")], [later[2].replace("49.0", CANARY)],
                      [later[2].replace("observation=98", "observation=11")]):
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                self.summaries(rows + extra, total=2)

        # Other owners and partial action sets need actionEdge instead. Empty bounds need neither.
        action = "actionEdge=8 root=0 scale=1.3 observation=10 merged=-1 raw=37 tap=8 hold=8 custom=9,9"
        for before, after, record in (
                ("root=0", "root=1", action.replace("root=0", "root=1")),
                ("visible.dp=0,0,48,4", "visible.dp=0,0,48,0", None),
                ("visible.dp=0,0,48,4", "visible.dp=0,0,0,4", None),
                ("tap=true", "tap=false", action.replace("tap=8", "tap=-1")),
                ("hold=true", "hold=false", action.replace("hold=8", "hold=-1")),
                ("custom=2", "custom=0", action.replace("custom=9,9", "custom=-1"))):
            rows = [s.replace(before, after) for s in (target, context)] + [unrelated]
            if record:
                with self.subTest(field=before), self.assertRaises(ValueError):
                    self.summaries(rows)
                rows.append(record)
                for record in (self.route, self.access):
                    rows.append(record.replace("=12 ", "=9 ").replace("104", "10").replace(before, after))
            summaries = self.summaries(rows)
            self.assertIn("parentless_matched=0 parentless_unmatched=1", " ".join(summaries))
            self.assertIn("parentless_310_matched=0 parentless_310_unmatched=1", " ".join(summaries))

    def test_action_edges_distinguish_nested_controls_at_the_same_step(self):
        context = self.context.replace("host=true", "host=false")
        parent = context.replace("tap=true hold=false custom=0", "tap=false hold=false custom=1")
        child = context.replace("hold=false", "hold=true").replace("parent=-1", "parent=8")
        rows = [self.target, parent, *(s.replace("control8", "control9") for s in (self.target, child))]
        custom = self.action.replace("tap=8", "tap=-1").replace("custom=-1", "custom=12")
        gestures = "actionEdge=9 root=0 scale=1.3 observation=104 merged=8 raw=8,37,21 tap=9 hold=9 custom=-1"
        unrelated = self.action.replace("actionEdge=8", "actionEdge=10")
        summaries = self.summaries([gestures, unrelated, self.route, self.access, *rows, custom], total=2)
        self.assertEqual([custom, gestures], [s for s in summaries if s.startswith("actionEdge=")])
        self.assertIn("action_scale=1.3 required=2 matched=2 absent=3 unresolved=0 resolved=3", summaries)
        for candidates in ([custom], [gestures], [custom, gestures, custom],
                           [custom.replace("Edge=8", "Edge=9"), gestures.replace("Edge=9", "Edge=8")],
                           [custom.replace("custom=12", "custom=12,12"), gestures],
                           [custom, gestures.replace("hold=9", "hold=-1")],
                           [custom, gestures.replace("root=0", "root=1")],
                           [custom, gestures.replace("104", "105")]):
            with self.subTest(candidates=candidates), self.assertRaises(ValueError):
                self.summaries(rows + candidates + [unrelated, self.route, self.access], total=2)

    def test_route_follows_the_raw_custom_owner_and_never_a_sibling(self):
        context = self.context.replace("tap=true hold=false custom=0", "tap=false hold=false custom=1")
        action = self.action.replace("tap=8", "tap=-1").replace("custom=-1", "custom=12")
        rows = [self.target, context, self.window, action, self.access]
        source = self.route
        child = (source.split("node=")[0] + "node=19 placed=1 tap=1 hold=1 singleLabel=1 route=1 "
                 "available=0 replyShort=1 photoShort=0 canReply=0")
        sibling = source.replace("=12 ", "=18 ")
        other = self.access.replace("=12 ", "=18 ")
        binding = (child.split(" tap=")[0].replace("routeEdge=", "bindingEdge=") +
                   " registered=1 header=1 current=1 photoExposed=0 replyExposed=1")
        routes = [sibling, other, source, child, binding]
        result = self.summaries(routes + rows)
        self.assertEqual([source, child], [s for s in result if s.startswith("routeEdge=")])
        self.assertEqual([self.access], [s for s in result if s.startswith("accessEdge=")])
        self.assertIn(binding, result)
        self.assertIn(source, self.summaries(rows + [source]))
        active = binding.replace("photoExposed=0", "photoExposed=1")
        live = child.replace("available=0", "available=1")
        self.assertIn(active, self.summaries(rows + [source, active, live]))
        for bad in ([], [binding, binding], [active], [binding + CANARY]):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                self.summaries(rows + [source, child, *bad])
        for before, after in (("root=0", "root=1"), ("104", "105"), ("1.3", "1.0"), ("placed=1", "placed=0"),
                              ("reply=1", "reply=0"), ("proof=0", "proof=1"), ("node=19", "node=12"),
                              ("Edge=12", "Edge=18"), ("current=1", "current=-1"), ("header=1", "header=2")):
            with self.subTest(binding=after), self.assertRaises(ValueError):
                self.summaries(rows + [source, child, binding.replace(before, after)])
        for extra in ([sibling, other], [child], [source, source], [source, child, child],
                      [source, child.replace("reply=1", "reply=0")],
                      [source, child.replace("route=1", "route=0")],
                      [source, child.replace("node=19", "node=12")],
                      [source, sibling, other, child, child.replace("Edge=12", "Edge=18")]):
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                self.summaries(rows + extra)
        for before, after in (("root=0", "root=1"), ("104", "105"), ("104", "119"), ("1.3", "1.0"),
                              ("placed=0", "placed=2"), ("canReply=1", "canReply=" + CANARY),
                              ("route=0", "route=1"), ("node=12", "node=012"), ("reply=1", "reply=-2")):
            with self.subTest(after=after), self.assertRaises(ValueError):
                self.summaries(rows + [source.replace(before, after)])

    def test_compact_families_preserve_selected_rows_and_child_bindings(self):
        action = self.action.replace("custom=-1", "custom=12")
        target = [self.target, self.context.replace("custom=0", "custom=1"), self.window, action]
        child = (self.route.split("node=")[0] + "node=19 placed=1 tap=1 hold=0 singleLabel=1 route=1 "
                 "available=0 replyShort=1 photoShort=0 canReply=0")
        binding = (child.split(" tap=")[0].replace("routeEdge=", "bindingEdge=") +
                   " registered=1 header=1 current=1 photoExposed=0 replyExposed=1")
        compact_child = "routeEdge:1 12 0 1.3 104 1 0 19 1 1 0 1 1 0 1 0 0"
        text = (self.access[:-1] + "1 selection=1 owner=0 registered=1 short=1 header=1 token=1 visible=1 "
                "replyBound=1 labelBound=1 option=1 optionReply=0")
        compact_text = self.compact_access[:-1] + "1 1 0 1 1 1 1 1 1 1 1 0"
        sibling = [s.replace("=12 ", "=18 ") for s in (self.route, self.access)]
        for access, encoded in ((self.access, self.compact_access), (text, compact_text)):
            expected = self.summaries(target + [self.route, access, child, binding])
            actual = self.summaries(target + sibling + [encoded, self.compact_route, compact_child, binding])
            self.assertEqual(expected, actual)
            self.assertIn(access, actual)
        for rows in ([self.compact_route, self.compact_access, compact_child],
                     [self.compact_route, self.compact_access, child, binding],
                     [self.route, self.access, compact_child, binding]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                self.summaries(target + rows)

    def test_compact_last_scale_rejects_corruption_before_any_output(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
                 for s in ("1.0", "2.0", "1.3")]
        start = clean[:2] + [self.action.replace("custom=-1", "custom=12")]
        route, access = self.compact_route, self.compact_access
        self.assertEqual(6, len(list(metrics(start + [route, access, clean[-1]], failed_methods=set()))))
        for rows in ([], [route], [access], [route, access, route], [route, access, access],
                     [route, self.access], [self.route, access], [route, access + " 0"],
                     [route, access[:-1] + "1"], [route, access[:-1] + "0 1 0 1 1 1 1 1 1 1 1 0"],
                     [route, access.replace("1.3", "2.0")], [route, access.replace("104", "105")],
                     [route, access.replace(" 12 0 0 -1", " 13 0 0 -1")],
                     [route, access.replace(" 1 0 12", " 0 1 12")], [route, access.replace(" 12 0 0 -1", " 12 1 0 -1")],
                     [route, access.replace("0 -1 0", "1 0 0")], [route[:-2], access], [route + " 0", access],
                     [route.replace("104", "0104"), access], [route.replace("12 ", "12345678901 "), access]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                next(metrics(start + rows + [clean[-1]], failed_methods=set()))
        for line in (route, access):
            for replacement in (":0 ", ":2 ", ":01 ", ":1  ", ":1\t", ":1 " + CANARY):
                bad = line.replace(":1 ", replacement)
                rows = [bad if row == line else row for row in (route, access)]
                with self.subTest(row=line, change=replacement), self.assertRaises(ValueError):
                    next(metrics(start + rows + [clean[-1]], failed_methods=set()))
        for ending in ([], [clean[-1], access], [route.replace(":1", ":2"), clean[-1]]):
            with self.assertRaises(ValueError):
                next(metrics(start + [route, access] + ending, failed_methods=set()))

    def test_header_history_preserves_absence_inactive_full_and_replacement(self):
        route, header, access = self.compact_route, self.compact_header, self.compact_text
        target = [self.target, self.context.replace("custom=0", "custom=1"), self.window,
                  self.action.replace("custom=-1", "custom=12")]
        prior = [s.replace("12 0 1.3 104", "18 1 1.3 103").replace(" 12 ", " 18 ")
                 for s in (route, self.compact_available)]
        gap = [s.replace("103", "102") for s in prior]
        prefix = "headerEdge=12 root=0 scale=1.3 observation=104 sourcePlaced=0 "
        for state, fields in (
            ("0 -1 -1 -1 0", "attached=0 headerPlaced=-1 fullWindowAndTouch=-1 pressToken=-1 measuredHeader=0"),
            ("1 -1 -1 0 0", "attached=1 headerPlaced=-1 fullWindowAndTouch=-1 pressToken=0 measuredHeader=0"),
            ("1 0 -1 1 0", "attached=1 headerPlaced=0 fullWindowAndTouch=-1 pressToken=1 measuredHeader=0"),
            ("1 1 0 1 0", "attached=1 headerPlaced=1 fullWindowAndTouch=0 pressToken=1 measuredHeader=0"),
            ("1 1 1 1 1", "attached=1 headerPlaced=1 fullWindowAndTouch=1 pressToken=1 measuredHeader=1"),
        ):
            row = header.replace("104 0 1 1 1 1 1", "104 0 " + state)
            result = self.summaries(target + gap + [route, row, access], header_edges=True)
            self.assertIn(prefix + fields + " mountChanged=-1 tokenChanged=-1 intervalChanged=-1", result)
            self.assertIn("header=0", result[result.index(self.route) + 2])
        for changes in ("0 0 0", "0 0 1", "0 1 0", "1 1 1"):
            row = header.replace("-1 -1 -1", changes)
            output = self.summaries(target + prior + [route, row, access], header_edges=True)
            mount, token, interval = changes.split()
            changed, = [s for s in output if s.startswith("headerEdge=")]
            self.assertTrue(changed.endswith(f"mountChanged={mount} tokenChanged={token} intervalChanged={interval}"))
            with self.assertRaises(ValueError):
                self.summaries(target + gap + [route, row, access], header_edges=True)
        self.summaries(target + [route, access])
        with self.assertRaises(ValueError):
            self.summaries(target + [route, header, access])

    def test_v2_header_preserves_coordinate_evidence_and_prior_changes(self):
        target = [self.target, self.context.replace("custom=0", "custom=1"), self.window,
                  self.action.replace("custom=-1", "custom=12")]
        prior = [s.replace("104", "103") for s in (self.compact_route, self.compact_available)]
        for state, evidence in (
            ("0 -1 -1 -1 0", "0 -1 -1"),
            ("1 -1 -1 0 1", "0 -1 -1"),
            ("1 -1 -1 0 1", "1 0 1"),
            ("1 -1 -1 0 1", "1 1 0"),
            ("1 -1 -1 0 1", "1 1 2"),
            ("1 0 -1 0 1", "1 1 1"),
            ("1 1 0 1 0", "1 1 1"),
            ("1 1 1 1 1", "1 1 1"),
        ):
            header = f"headerEdge:2 12 0 1.3 104 0 {state} 1 0 1 {evidence}"
            rows = [self.compact_route, header, self.compact_text]
            result = self.summaries(target + prior + rows, header_version=2)
            present, connected, count = evidence.split()
            detail = result[result.index(self.route) + 1]
            suffix = f"coordinatesPresent={present} isAttached={connected} rawMatchCount={count}"
            self.assertTrue(detail.endswith("mountChanged=1 tokenChanged=0 intervalChanged=1 " + suffix))
            with self.assertRaises(ValueError):
                self.summaries(target + [s.replace("103", "102") for s in prior] + rows, header_version=2)

    def test_v2_validates_every_scale_before_emitting_any_rows(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        route, header, access = self.compact_route, self.header_v2, self.compact_text
        summary = "scale=1.3 screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
        start = [row.replace("1.3", scale) for scale in ("1.0", "2.0") for row in (route, header, access, summary)]
        sibling, other, text = (s.replace(" 12 ", " 18 ") for s in (route, header, access))
        valid = start + [route, header, access, sibling, other, text, summary]
        self.assertEqual(6, len(list(metrics(valid, failed_methods=set(), header_version=2))))
        for options in ({}, {"header_version": 1}, {"header_version": 3}, {"header_version": True},
                        {"header_edges": True, "header_version": 2}):
            with self.subTest(options=options), self.assertRaises(ValueError):
                next(metrics(valid, failed_methods=set(), **options))
        for rows in ([route, access], [route, header, header, access], [route, header, self.compact_available],
                     [route, header, self.compact_access], [route, other, access, sibling, header, text],
                     [route, header.replace("104 0", "104 1"), access], [route, header.replace("1.3", "2.0"), access],
                     [route, self.compact_header, access], [route, header[:-2], access], [route, header + " 1", access],
                     [route, header.replace("-1 -1 -1", "-1 0 -1"), access], [route, access, header]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                next(metrics(start + rows + [summary], failed_methods=set(), header_version=2))
        unknown = "1 -1 -1 0 1 -1 -1 -1 "
        tails = [unknown + value for value in ("0 0 -1", "0 -1 0", "1 -1 0", "1 1 -1", "1 1 01", "1 1 1",
                                                "1 2 1", "2 1 1", "1 1 " + CANARY)]
        tails += ["1 1 1 1 1 -1 -1 -1 " + value for value in ("0 -1 -1", "1 0 1", "1 1 0", "1 1 2")]
        tails += ["0 -1 -1 -1 0 -1 -1 -1 1 1 0", "1 0 1 1 1 -1 -1 -1 1 1 1", "1 1 -1 1 1 -1 -1 -1 1 1 1"]
        for tail in tails:
            bad = "headerEdge:2 12 0 1.3 104 0 " + tail
            with self.subTest(tail=tail), self.assertRaises(ValueError):
                next(metrics(start + [route, bad, access, summary], failed_methods=set(), header_version=2))

    def test_last_scale_requires_header_only_for_its_exact_raw_text_source(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
                 for s in ("1.0", "2.0", "1.3")]
        route, header, access = self.compact_route, self.compact_header, self.compact_text
        active = self.compact_available
        sibling, other, text, available = (s.replace(" 12 ", " 18 ") for s in (route, header, access, active))
        child = route.replace(" 12 0 0 0 0", " 19 0 1 0 0")
        valid = [route, header, access, child, sibling, available]
        rows = [*clean[:2], *valid, clean[-1]]
        self.assertEqual(6, len(list(metrics(rows, failed_methods=set(), header_edges=True))))
        twins = [*clean[:2], route, header, access, sibling, other, text, clean[-1]]
        self.assertEqual(6, len(list(metrics(twins, failed_methods=set(), header_edges=True))))
        for sample in ([route, access], [route, access, header], [route, header, header, access],
                       [route, other, access, sibling, header, text], [route, sibling, other, header, access, text],
                       [route, sibling, header, other, text, access],
                       [route, header, active], [route, header, self.compact_access],
                       [route, other, access, sibling, available], [*valid, other], [*valid, clean[-1], other],
                       [*valid, header.replace(" 12 ", " 19 ")], [self.route, self.access],
                       [*valid, header[:-1]], [route, header, access[:-2]]):
            with self.subTest(sample=sample), self.assertRaises(ValueError):
                next(metrics([*clean[:2], *sample, clean[-1]], failed_methods=set(), header_edges=True))
        with self.assertRaises(ValueError):
            next(metrics([*rows, other], failed_methods=set(), header_edges=True))
        for old, new in ((":1 ", ":2 "), (":1 ", ":1  "), (" 12 ", " 19 "), (" 12 0 ", " 12 1 "),
                         ("1.3", "2.0"), ("104", "103"), ("104 0", "104 1"), ("104 0", "104 " + CANARY),
                         ("1 1 1 1 1", "0 1 1 1 1"), ("1 1 1 1 1", "1 0 1 1 1"),
                         ("1 1 1 1 1", "1 1 -1 1 1"), ("1 1 1 1 1", "1 1 1 -1 1"),
                         ("-1 -1 -1", "-1 0 -1"), ("-1 -1 -1", "1 0 2"), ("-1 -1 -1", "1 1 1"),
                         ("-1 -1 -1", "-1 -1"), ("-1 -1 -1", "-1 -1 -1 0")):
            bad = [line.replace(old, new) if line == header else line for line in rows]
            with self.subTest(old=old, new=new), self.assertRaises(ValueError):
                next(metrics(bad, failed_methods=set(), header_edges=True))

    def test_access_matches_every_raw_source_before_filtering(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
                 for s in ("1.3", "1.0", "2.0")]
        child = self.route.replace("node=12", "node=13").replace("singleLabel=0", "singleLabel=1")
        other, proof = (s.replace("=12 ", "=14 ").replace("reply=1 proof=0", "reply=0 proof=2")
                        for s in (self.route, self.access))
        unlabeled = self.route.replace("=12 ", "=15 ").replace("reply=1", "reply=0")
        records = [self.route, child, other, unlabeled, proof, self.access]
        result = list(metrics(records + clean, failed_methods=set()))
        self.assertEqual(6, len(result))
        self.assertIn("nodes=2293 pairs=148 issues=0", result[0])
        for extra in (self.access, proof, self.access.replace("node=12", "node=13"),
                      self.access.replace("=12 ", "=15 ").replace("reply=1", "reply=0")):
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                list(metrics(records + [extra] + clean, failed_methods=set()))
        for old, new in (("Edge=12", "Edge=14"), ("node=12", "node=13"), ("root=0", "root=1"),
                         ("=12 ", "=14 "), ("104", "105"), ("1.3", "2.0"), ("placed=0", "placed=1"),
                         ("reply=1", "reply=2"), ("proof=0", "proof=1"),
                         ("photo=0 photoOption=-1", "photo=1 photoOption=0"),
                         ("photoOption=-1", "photoOption=0"), ("text=0", "text=1"), ("text=0", "text=0 " + CANARY)):
            with self.subTest(change=new), self.assertRaises(ValueError):
                list(metrics(records[:-1] + [self.access.replace(old, new)] + clean, failed_methods=set()))
        swapped = [self.access.replace("=12 ", "=14 "), proof.replace("=14 ", "=12 ")]
        last = self.route.replace("1.3", "2.0")
        for bad in (records[:-2] + swapped + clean, records[:-2] + [self.access] + clean,
                    records + clean[:2] + [last, clean[2]], records + clean + [self.access]):
            with self.assertRaises(ValueError):
                next(metrics(bad, failed_methods=set()))

    def test_healthy_custom_owners_cannot_lose_the_entire_route_family(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
                 for s in ("1.0", "2.0", "1.3")]
        bubble = ("bubbleEdge=12 root=0 scale=1.3 observation=104 merged=-1 raw=21 scroll=-1 localCustom=1 "
                  "reply=1 proof=0 rowPx=0.0,48.0 depth=-1 cutPx=-1,-1")
        action = self.action.replace("custom=-1", "custom=12")
        for edge in (bubble, action):
            lines = clean[:2] + [edge, self.route, self.access, clean[-1]]
            self.assertEqual(6, len(list(metrics(lines, failed_methods=set()))))
            for substitute in ([], [s.replace("=12 ", "=8 ") for s in (self.route, self.access)]):
                with self.subTest(edge=edge, sibling=bool(substitute)), self.assertRaises(ValueError):
                    next(metrics(clean[:2] + [edge, *substitute, clean[-1]], failed_methods=set()))
        for edge in (bubble.replace("localCustom=1", "localCustom=0"), action.replace("custom=12", "custom=-2")):
            self.assertEqual(6, len(list(metrics(clean[:2] + [edge, clean[-1]], failed_methods=set()))))

    def test_healthy_bubbles_keep_their_own_raw_labels_before_filtering(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        clean = [f"scale={s} screens=118 nodes=2293 contrastPairs=148 issues=0 targets=0"
                 for s in ("1.0", "2.0", "1.3")]
        bubble = ("bubbleEdge=12 root=0 scale=1.3 observation=104 merged=-1 raw=21 scroll=-1 localCustom=1 "
                  "reply=1 proof=0 rowPx=0.0,48.0 depth=-1 cutPx=-1,-1")
        sibling = bubble.replace("=12 ", "=18 ").replace("reply=1 proof=0", "reply=0 proof=1")
        reply = [self.compact_route, self.compact_access]
        proof = [s.replace(" 12 ", " 18 ").replace("104 1 0", "104 0 1") for s in reply]
        merged = sibling.replace("reply=0", "reply=1")
        for other in (sibling, merged):
            lines = [*clean[:2], bubble, other, *proof, *reply, clean[-1]]
            self.assertEqual(6, len(list(metrics(lines, failed_methods=set()))))
        for left, right, records in (
            (bubble, sibling, [s.replace(" 12 ", " 18 ") for s in reply] + [s.replace(" 18 ", " 12 ") for s in proof]),
            (bubble, merged, reply + [s.replace("104 0 1", "104 1 1") for s in proof]),
            (bubble.replace("localCustom=1", "localCustom=0"), sibling, reply + proof),
        ):
            with self.subTest(records=records), self.assertRaises(ValueError):
                next(metrics([*clean[:2], left, right, *records, clean[-1]], failed_methods=set()))

    def test_photo_option_needs_an_available_route_and_either_cut_even_when_locked(self):
        key = self.route.split(" tap=")[0].replace("placed=0", "placed=1")
        route = key + " tap=1 hold=1 singleLabel=1 route=1 available=1 replyShort=1 photoShort=0 canReply=0"
        binding = (key.replace("routeEdge=", "bindingEdge=") +
                   " registered=1 header=1 current=1 photoExposed=1 replyExposed=1")
        access = key.replace("routeEdge=", "accessEdge=") + " photo=1 photoOption=1 text=0"
        uncut = route.replace("replyShort=1", "replyShort=0")
        for sample in (route, uncut.replace("photoShort=0", "photoShort=1")):
            self.assertEqual(6, len(self.summaries([sample, binding, access], total=0)))
        for sample, owner in ((uncut, binding), (route.replace("available=1", "available=0"),
                                                 binding.replace("current=1", "current=0"))):
            with self.subTest(sample=sample), self.assertRaises(ValueError):
                self.summaries([sample, owner, access], total=0)
            self.summaries([sample, owner, access.replace("photoOption=1", "photoOption=0")], total=0)

    def test_access_distinguishes_unavailable_absent_and_bound_without_permission(self):
        context = self.context.replace("custom=0", "custom=1")
        action = self.action.replace("custom=-1", "custom=12")
        rows = [self.target, context, self.window, action, self.route]
        unavailable = self.access.replace("photo=0", "photo=-1").replace("text=0", "text=-1")
        text = self.access.replace("text=0", "text=1 ")
        unbound = (text + "selection=0 owner=-1 registered=0 short=0 header=0 token=-1 visible=-1 "
                   "replyBound=0 labelBound=0 option=0 optionReply=-1")
        bound = (text + "selection=1 owner=0 registered=1 short=1 header=1 token=1 visible=1 "
                 "replyBound=1 labelBound=1 option=1 optionReply=0")
        for record in (unavailable, self.access, unbound, bound, bound.replace("optionReply=0", "optionReply=1")):
            self.assertIn(record, self.summaries(rows + [record]))
        for record in (unbound.replace("text=1", "text=0"), unbound.replace("owner=-1", "owner=1"),
                       unbound.replace("token=-1", "token=0"), unbound.replace("visible=-1", "visible=1"),
                       unbound.replace("optionReply=-1", "optionReply=0"), bound.replace("owner=0", "owner=2"),
                       bound.replace("optionReply=0", "optionReply=-1"), bound + " " + CANARY):
            with self.subTest(record=record), self.assertRaises(ValueError):
                self.summaries(rows + [record])
        for field in ("selection", "registered", "short", "header", "token", "visible", "replyBound", "labelBound"):
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.summaries(rows + [bound.replace(field + "=1", field + "=0")])

    def test_route_and_binding_together_cannot_swap_local_placement(self):
        context = self.context.replace("tap=true hold=false custom=0", "tap=false hold=false custom=1")
        action = self.action.replace("tap=8", "tap=-1").replace("custom=-1", "custom=8")
        targets = [self.target, context, self.window, action]
        cached = [s.replace("104", "55").replace("placed=true", "placed=false") for s in targets]

        def pair(step, live):
            key = f"8 root=0 scale=1.3 observation={step} reply=1 proof=0 node=8 placed={live}"
            return [f"routeEdge={key} tap=0 hold=0 singleLabel=1 route=1 available={live} "
                    f"replyShort=1 photoShort=1 canReply={1-live}",
                    f"bindingEdge={key} registered=1 header=1 current={live} photoExposed={live} replyExposed={live}",
                    f"accessEdge={key} photo=1 photoOption={live} text=0"]

        pairs = pair(104, 1) + pair(55, 0)
        result = self.summaries(pairs + cached + targets, total=2)
        self.assertCountEqual(pairs, [s for s in result if s.startswith(("routeEdge=", "bindingEdge=", "accessEdge="))])
        targets[1] = context.replace("placed=true", "placed=false")
        self.summaries(pairs + cached + targets, total=2)
        for value in ("0", "-1"):
            missing = pairs[2].replace("photo=1 photoOption=1", f"photo={value} photoOption=-1")
            with self.subTest(photo=value), self.assertRaises(ValueError):
                self.summaries(pairs[:2] + [missing] + pairs[3:] + cached + targets, total=2)
        with self.assertRaises(ValueError):
            self.summaries(cached + targets + pair(55, 1) + pair(104, 0), total=2)

    def test_gestures_sample_only_the_exact_raw_descendant(self):
        child = (self.route.split("node=")[0] + "node=19 placed=1 tap=1 hold=1 singleLabel=1 route=1 "
                 "available=0 replyShort=1 photoShort=0 canReply=0")
        binding = (child.split(" tap=")[0].replace("routeEdge=", "bindingEdge=") +
                   " registered=1 header=1 current=1 photoExposed=0 replyExposed=1")
        sibling = self.route.replace("node=12", "node=20").replace("tap=0 hold=0", "tap=1 hold=1")
        routes = [self.route, self.access, sibling, child, binding]
        tap = self.action.replace("tap=8", "tap=19")
        both = self.context.replace("hold=false", "hold=true")

        def selected(action, context=self.context, samples=routes):
            rows = self.summaries([self.target, context, self.window, action, *samples])
            return [s for s in rows if s.startswith(("routeEdge=", "bindingEdge=", "accessEdge="))]

        for action, context in ((tap, self.context), (self.action.replace("hold=-1", "hold=19"), both),
                                (tap.replace("hold=-1", "hold=19"), both)):
            with self.subTest(action=action):
                self.assertEqual([child, binding], selected(action, context))
        self.assertEqual([], selected(tap, samples=[]))
        self.assertEqual([], selected(tap.replace("tap=19", "tap=-2")))
        self.assertEqual([sibling], selected(tap.replace("tap=19", "tap=20")))
        for old, new in (("root=0", "root=1"), ("observation=104", "observation=105"), ("tap=1", "tap=0")):
            self.assertEqual([], selected(tap, samples=[s.replace(old, new) for s in routes]))
        self.assertEqual(routes, selected(tap.replace("custom=-1", "custom=12"),
                                          self.context.replace("custom=0", "custom=1")))

    def test_direct_gesture_stays_with_the_nearest_raw_custom_parent(self):
        action = self.action.replace("raw=37,21", "raw=37,12,18,21")
        sibling = [s.replace("=12 ", "=18 ") for s in (self.route, self.access)]
        rows = [self.target, self.context, self.window, action, *sibling, self.route, self.access]
        child = self.route.split("node=")[0] + "node=8 placed=1 tap=1 hold=0 singleLabel=0 route=0 " + (
            "available=-1 replyShort=-1 photoShort=-1 canReply=1")
        self.assertIn(child, self.summaries(rows + [child]))
        with self.assertRaises(ValueError):
            self.summaries([self.target, self.context, self.window, self.action, self.route, self.access, child])
        for bad in ([], [child.replace("Edge=12", "Edge=18")], [child.replace("tap=1 hold=0", "tap=0 hold=1")],
                    [child, child.replace("node=8", "node=19").replace("tap=1", "tap=0")]):
            with self.subTest(bad=bad), self.assertRaises(ValueError):
                self.summaries(rows + bad)

    def test_nested_gesture_and_reply_share_one_raw_parent_chain_per_frame(self):
        reply = self.action.replace("Edge=8", "Edge=12").replace("raw=37,21 tap=8", "raw=21 tap=-1")
        reply = reply.replace("custom=-1", "custom=12")
        tap = self.action.replace("raw=37,21", "raw=37,12,21")
        child = "routeEdge:1 12 0 1.3 104 1 0 8 1 1 0 0 0 -1 -1 -1 1"
        rows = [self.target, self.context, self.window, self.compact_route, self.compact_access, child]
        for pair in ([reply, tap], [tap, reply]):
            output = self.summaries(rows + pair, header_version=2)
            self.assertTrue(any(line.startswith("routeEdge=12 ") and " node=8 " in line for line in output))
        for path in ("37,12", "37,12,22", "37,12,21,22", "37,8,12,21", "37,37,12,21"):
            bad = tap.replace("37,12,21", path)
            with self.subTest(path=path), self.assertRaises(ValueError):
                self.summaries(rows + [reply, bad], header_version=2)
        # The same ID may move between observations or belong to an independent root.
        for other in (self.action.replace("104", "105"), self.action.replace("root=0", "root=1")):
            self.summaries(rows + [reply, tap, other], header_version=2)

    def test_intermediate_route_child_stays_with_nearest_custom_ancestor(self):
        child = "routeEdge:1 12 0 1.3 104 1 0 19 1 0 0 1 0 -1 -1 -1 1"
        rows = [self.target, self.context, self.window, self.compact_route, self.compact_access]
        rows += [s.replace(" 12 ", " 18 ") for s in (self.compact_route, self.compact_access)]
        witness = self.action.replace("37,21 tap=8", "19,12,18,21 tap=-2")
        self.summaries(rows + [child, witness], header_version=2)
        for path in ("19,18,12,21", "19,18,21", "19,21"):
            other = witness.replace("19,12,18,21", path)
            self.summaries(rows + [self.action, child, other.replace("104", "105")], header_version=2)
            for pair in ([child, other], [other, child]):
                with self.subTest(path=path, pair=pair), self.assertRaises(ValueError):
                    self.summaries(rows + pair, header_version=2)

    def test_merged_action_cannot_borrow_a_known_sibling_or_ancestor(self):
        action = self.action.replace("tap=8", "tap=-2").replace("custom=-1", "custom=12")
        witness = self.action.replace("Edge=8", "Edge=9").replace("tap=8", "tap=-2")
        sibling = witness.replace("37,21", "12,37,21")
        descendant = witness.replace("37,21", "12,8,37,21")
        context = self.context.replace("custom=0", "custom=1")
        rows = [self.target, context, self.window, self.compact_route, self.compact_access]
        for evidence in ([action, descendant], [descendant, action], [action, sibling.replace("104", "105")]):
            output = self.summaries(rows + evidence, header_version=2)
            self.assertIn(self.route, output)
        for evidence in ([action, sibling], [sibling, action], [action.replace("37,21", "12,37,21")]):
            with self.subTest(evidence=evidence), self.assertRaises(ValueError):
                self.summaries(rows + evidence, header_version=2)

    def test_matched_tap_and_hold_cannot_borrow_a_known_sibling(self):
        witness = self.action.replace("Edge=8", "Edge=9").replace("37,21 tap=8", "12,37,21 tap=9")
        for gesture in ("tap", "hold"):
            context = self.context.replace("hold=false", "hold=true")
            action = self.action.replace("hold=-1", "hold=8").replace(gesture + "=8", gesture + "=12")
            rows = [self.target, context, self.window, action]
            self.summaries(rows + [witness.replace("37,21", "8,37,21")], header_version=2)
            with self.subTest(gesture=gesture), self.assertRaises(ValueError):
                self.summaries(rows + [witness], header_version=2)

    def test_ambiguous_gesture_does_not_relax_raw_route_ancestry(self):
        action = self.action.replace("tap=8", "tap=-2")
        child = "routeEdge:1 12 0 1.3 104 1 0 8 1 1 0 0 0 -1 -1 -1 1"
        rows = [self.target, self.context, self.window, self.compact_route, self.compact_access, child]
        rows += [s.replace(" 12 ", " 18 ") for s in (self.compact_route, self.compact_access)]
        valid = action.replace("37,21", "37,12,18,21")
        output = self.summaries(rows + [valid], header_version=2)
        self.assertFalse(any(line.startswith("routeEdge=") for line in output))
        for bad in (action, action.replace("37,21", "37,18,12,21")):
            with self.subTest(action=bad), self.assertRaises(ValueError):
                self.summaries(rows + [bad], header_version=2)

    def test_ambiguous_callbacks_preserve_the_independently_resolved_hold(self):
        context = self.context.replace("hold=false custom=0", "hold=true custom=2")
        action = self.action.split(" tap=")[0] + " tap=-2 hold=19 custom=-2,-2"
        rows = [s.replace("root=0", "root=1") for s in (self.target, context, self.window, action)]
        summaries = self.summaries(rows)
        self.assertIn("action_scale=1.3 required=1 matched=1 absent=0 unresolved=3 resolved=1", summaries)
        self.assertIn(rows[-1], summaries)
        none = self.context.replace("tap=true", "tap=false")
        self.assertIn("action_scale=1.3 required=0 matched=0 absent=0 unresolved=0 resolved=0",
                      self.summaries([self.target, none, self.window]))

    def test_validate_even_unmatched_action_candidates_before_ignoring_them(self):
        self.assertEqual(6, len(self.summaries([self.action], total=0)))
        with self.assertRaises(ValueError):
            self.summaries([self.action, self.action], total=0)
        for before, after in (("root=0", "root=-1"), ("1.3", "2.0"), ("104", "0"), ("104", "119"),
                              ("Edge=8", "Edge=08"), ("raw=37,21", "raw=-1,21"), ("37,21", "37,"),
                              ("tap=8", "tap=-3"), ("tap=8", "tap=-1"), ("merged=-1", "merged=-2"),
                              ("hold=-1", "hold=" + CANARY), ("custom=-1", "custom=-1,4"),
                              (" custom=-1", ""), ("custom=-1", "custom=1 " + CANARY)):
            with self.subTest(after=after), self.assertRaises(ValueError):
                self.summaries([self.action.replace(before, after)], total=0)

    def test_edges_cover_all_journeys_and_observation_boundaries(self):
        metrics = runpy.run_path(str(SCRIPT))["journey_metrics"]
        methods = {"episodeOnePicturesAndLabels", "largeText", "doubleText"}
        target = self.target.replace("touch.dp=0,0,48,48", "touch.dp=0,0,310.0,48")
        context = (self.context.replace("host=true", "host=false").replace("hold=false custom=0", "hold=true custom=1")
                   .replace("clip.dp=0,0,48,4", "clip.dp=0,0,0,0"))
        edge = ("bubbleEdge=8 root=0 scale=1.3 observation=104 merged=-1 raw=21 scroll=-1 localCustom=1 "
                "reply=1 proof=0 rowPx=0.0,48.0 depth=-1 cutPx=-1,-1")
        route = ("routeEdge=8 root=0 scale=1.3 observation=104 reply=1 proof=0 node=8 placed=1 tap=1 hold=1 "
                 "singleLabel=1 route=1 available=1 replyShort=1 photoShort=1 canReply=0")
        binding = (route.split(" tap=")[0].replace("routeEdge=", "bindingEdge=") +
                   " registered=1 header=1 current=1 photoExposed=1 replyExposed=1")
        access = route.split(" tap=")[0].replace("routeEdge=", "accessEdge=") + " photo=1 photoOption=0 text=-1"
        lines = []
        for scale in ("1.0", "1.3", "2.0"):
            for frame in ("1", "11", "118"):
                rows = (target, context, edge, self.route, route, binding, access, self.access)
                lines.extend(s.replace("1.3", scale).replace("104", frame) for s in rows)
            lines.append(f"scale={scale} screens=118 nodes=2293 contrastPairs=148 issues=3 targets=3")
        result = list(metrics(lines, failed_methods=methods))
        for kind in ("bubbleEdge=", "routeEdge=", "bindingEdge=", "accessEdge="):
            self.assertEqual(9, sum(s.startswith(kind) for s in result))
        self.assertFalse(any(s.startswith(("routeEdge=12 ", "accessEdge=12 ")) for s in result))
        # A raw Reply may gain a merged proof action, but cannot become that action.
        extra = lines.copy()
        extra[1] = extra[1].replace("custom=1", "custom=2")
        extra[2] = extra[2].replace("proof=0", "proof=1")
        list(metrics(extra, failed_methods=methods))
        for labels in ("reply=0 proof=1", "reply=0 proof=0", "reply=1 proof=1"):
            crossed = lines.copy()
            for i in (4, 5, 6):
                crossed[i] = crossed[i].replace("reply=1 proof=0", labels)
            if labels == "reply=0 proof=0":
                del crossed[6]
            with self.subTest(labels=labels), self.assertRaises(ValueError):
                list(metrics(crossed, failed_methods=methods))
        for value in ("0", "2"):
            bad = lines.copy()
            bad[2] = bad[2].replace("localCustom=1", "localCustom=" + value)
            with self.subTest(local=value), self.assertRaises(ValueError):
                list(metrics(bad, failed_methods=methods))
        for i, line in enumerate(lines):
            if line.startswith(("bubbleEdge=", "routeEdge=8 ", "bindingEdge=", "accessEdge=")):
                with self.subTest(drop=i), self.assertRaises(ValueError):
                    list(metrics(lines[:i] + lines[i + 1:], failed_methods=methods))
        with self.assertRaises(ValueError):
            list(metrics(lines[:4] + lines[7:], failed_methods=methods))
        for frame in ("0", "119"):
            bad = edge.replace("104", frame).replace("1.3", "1.0")
            with self.subTest(frame=frame), self.assertRaises(ValueError):
                list(metrics([bad] + lines, failed_methods=methods))


class GateMetricsTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.table = self.root / "build/reports/titles/tareekh/pack-budget.md"
        self.table.parent.mkdir(parents=True)
        self.markdown = (
            "# Episode pack budgets\n\n"
            "| Episode | Ops | Interactions | JSON bytes | Pack bytes | Cold ms | Warmups | Median ms |\n"
            "| ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |\n"
            + "".join(f"| {n} | 120 | 20 | 30000 | 9000 | {n}.500 | 75 | {n}.125 |\n" for n in range(1, 7))
        )
        self.table.write_text(self.markdown)
        self.report(PACK, "")
        self.replay = self.report(REPLAY, RATE)
        self.report(PICKER, LAYOUT)
        self.report(BOOT, "Midpoint boot median 55.123456ms over 9 reads")

    def report(self, key, output, failure=""):
        module, name, method = key
        path = self.root / module / f"build/test-results/clockTest/TEST-{name}.xml"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            f'<testsuite name="{name}" tests="1" skipped="0" failures="{int(bool(failure))}" errors="0">'
            f'<testcase name="{method}" classname="{name}">{failure}</testcase>'
            f'<system-out><![CDATA[{CANARY}\n{output}\n]]></system-out>'
            f'<system-err>{CANARY}</system-err></testsuite>'
        )
        return path

    def summary(self, missing=0, args=()):
        result = subprocess.run([sys.executable, "-BI", SCRIPT, *args], cwd=self.root, capture_output=True, text=True)
        self.assertEqual("", result.stderr)
        self.assertEqual(int(bool(missing)), result.returncode)
        self.assertNotIn(CANARY, result.stdout)
        lines = result.stdout.splitlines()
        for line in lines:
            self.assertRegex(line, r"^[a-z0-9_]+=[0-9]+(?:\.[0-9]+)?$")
        values = dict(line.split("=") for line in lines)
        self.assertEqual(len(lines), len(values))
        self.assertEqual(str(missing), values["missing_required"])
        return values

    def test_six_rows_and_four_clock_units(self):
        values = self.summary()
        for n in range(1, 7):
            self.assertEqual(f"{n}.500", values[f"pack_{n}_cold_ms"])
            self.assertEqual(f"{n}.125", values[f"pack_{n}_median_ms"])
        self.assertEqual("45000.375", values["replay_inputs_per_second"])
        self.assertEqual("5.0", values["picker_60_median_ms"])
        self.assertEqual("55.123456", values["saved_boot_median_ms"])

    def test_report_measured_budget_failure_and_duration_units(self):
        failure = f'<failure message="{CANARY}">{CANARY}</failure>'
        for duration, expected in [("1.230s", 1230), ("1m 2.5s", 62500), ("120us", 0.12), ("90ns", 0.00009)]:
            with self.subTest(duration=duration):
                self.report(BOOT, f"Midpoint boot median {duration} over 9 reads", failure)
                self.assertEqual(expected, float(self.summary()["saved_boot_median_ms"]))

    def test_optional_clocks_use_only_named_records(self):
        self.report(("engine", "studio.engine.HistoryTest", "oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds"),
                    "Episode 1 history median 750 us")
        self.report(("engine", "studio.engine.LoaderTest", "aLateFirstEpisodeResumesUnderTheMedianBudget"),
                    "Episode 1 late load median 2210 us")
        self.report(("engine", "studio.engine.TareekhFirstRightTest", "firstRightSeasonFitsTheExecutionBudget"),
                    "Six episodes: 19.88 ms")
        self.report(("sim", "studio.sim.CampaignBenchTest", "fullCarriedSeasonFitsTheFourCoreBudget"),
                    "Season runs=24000 elapsedMs=80314 sampledPeakBytes=1642359")
        values = self.summary()
        self.assertEqual("750", values["history_median_us"])
        self.assertEqual("2210", values["late_load_median_us"])
        self.assertEqual("19.88", values["first_right_season_ms"])
        self.assertEqual("80314", values["campaign_elapsed_ms"])

    def test_no_mixed_or_partial_table(self):
        for bad in (self.markdown.replace("| 6 |", "| 1 |"), self.markdown.replace("6.125", CANARY),
                    self.markdown.replace("9000", "0"), self.markdown.replace("75", "27"),
                    self.markdown.replace("75", "0"), self.markdown.replace("75", "525"),
                    self.markdown + self.markdown, self.markdown.rsplit("\n", 2)[0]):
            self.table.write_text(bad)
            values = self.summary(1)
            self.assertEqual("1", values["missing_pack"])
            self.assertFalse(any(key.startswith("pack_") for key in values))

    def test_ambiguous_metrics_and_wrong_picker_median(self):
        self.report(REPLAY, RATE + "\n" + RATE)
        self.report(PICKER, LAYOUT.replace("median 5.0", "median 1.5"))
        self.report(BOOT, "Midpoint boot median NaNms over 9 reads")
        values = self.summary(3)
        for group in ("picker", "replay", "saved_boot"):
            self.assertEqual("1", values["missing_" + group])

    def test_only_exact_no_argument_method_names_and_configured_picker_sdk(self):
        picker = self.report(PICKER, LAYOUT)
        picker.write_text(picker.read_text().replace(PICKER[2], PICKER[2] + "[37]"))
        source = self.replay.read_text()
        self.replay.write_text(source.replace(REPLAY[2], REPLAY[2] + "()"))
        self.summary()
        for suffix in ("[37]", "()[1]", " extra", "2"):
            self.replay.write_text(source.replace(REPLAY[2], REPLAY[2] + suffix))
            self.assertIn("missing_replay", self.summary(1))

    def test_suppressed_or_ambiguous_clock_cannot_supply_a_measurement(self):
        data = self.replay.read_text()
        for tag, flag in (("testsuite", 'disabled="1"'), ("testcase", 'status="skipped"'),
                          ("testcase", 'result="suppressed"'), ("testcase", 'skipped="1"')):
            with self.subTest(flag=flag):
                self.replay.write_text(data.replace(f"<{tag} ", f"<{tag} {flag} "))
                self.assertEqual("1", self.summary(1)["missing_replay"])
        self.replay.write_text(data)
        self.replay.with_name("TEST-other.ReplayerTest.xml").write_text(data)
        self.assertEqual("1", self.summary(1)["missing_replay"])

    def test_malformed_skipped_wrong_method_nested_or_unsafe_xml(self):
        data = self.replay.read_text()
        for bad in (b"\xff", b"\0", data[:-4].encode(), f"<!DOCTYPE testsuite>{data}".encode(),
                    data.replace('skipped="0"', 'skipped="1"').encode(), data.replace(REPLAY[2], CANARY).encode(),
                    data.replace("</testsuite>", "<failure/></testsuite>").encode(),
                    data.replace("<system-out>", "<system-out><nested/>").encode(),
                    data.replace("</testcase>", "<error/></testcase>").encode()):
            self.replay.write_bytes(bad)
            self.assertEqual("1", self.summary(1)["missing_replay"])

    def test_no_symlinks_alternate_reports_or_cli_inputs(self):
        other = self.replay.with_suffix(".bak")
        self.replay.rename(other)
        self.replay.symlink_to(other)
        parent = self.table.parent
        parent.rename(parent.with_name("other"))
        parent.symlink_to("other", target_is_directory=True)
        values = self.summary(2)
        self.assertIn("missing_pack", values)
        self.assertIn("missing_replay", values)
        self.summary(4, [CANARY])


if __name__ == "__main__":
    unittest.main()
