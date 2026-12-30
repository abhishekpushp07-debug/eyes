import contextlib
import gzip
import hashlib
import io
import json
import shutil
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import endings
import people
import season_gate as gate
from season_reports import FAILED, PASSED, WAITING

BUILD = gate.reports.Build("p75", "3f9a01c2d4e5" + "0" * 52, "5b470c502aaa" + "0" * 28, 2, 4)
FOUND = {
    "seasons": 10000, "stuck": 0, "episode_mean_bytes": 8e6, "episode_bytes": 12e6, "films_small_bytes": 8e6, "films_large_bytes": 24e6,
    "cold_start_ms": 700, "open_title_ms": 900, "thermal_status": 2, "languages": 3, "strangers": 3, "panel_people": 30, "panel_ended": 20,
}
PHONE = {"cold_start_ms": 700, "open_title_ms": 900, "thermal_status": 2, "memory_mb": 200, "battery": 0}
NUMBERS = {
    "missing": {}, "endings": {}, "phone-plain": {}, "readers": {}, "strangers": {},
    "media": {"limit_episode_bytes": 12e6, "limit_films_small_bytes": 8e6, "limit_films_large_bytes": 24e6,
              "episode_bytes_1": 6e6, "films_small_bytes_1": 4e6, "films_large_bytes_1": 9e6, "episode_bytes_2": 6e6, "films_small_bytes_2": 0, "films_large_bytes_2": 0},
    "campaign": {"seasons": 10000, "stuck": 0, "ending:home": 6000, "ending:away": 3999, "ending:late": 1},
    "phone-floor": PHONE, "phone-middle": PHONE, "phone-reference": PHONE,
    "panel": {"players": 30, "ended": 20, "playing": 0},
}
# What a report has to have looked at. Only of strangers there may be more.
SEEN = {"missing": 4, "media": 4, "endings": 3, "campaign": 10000, **dict.fromkeys((*gate.PHONES, "phone-plain"), 2), "readers": 3, "strangers": 3, "panel": 30}
SHEET = "\n".join([",".join(endings.HEAD), *(f"p75,{name},{BUILD.hash[:12]},{BUILD.engine[:12]},2026-12-28,floor,0" for name in ("home", "away", "late"))])


MADE_OF = f"p75,{BUILD.hash[:12]},{BUILD.engine[:12]},2026-12-28"
# What people found out stands in sheets, and the gate reads it there.
SHEETS = {name: "\n".join([",".join(people.SHEETS[name]), *(f"{MADE_OF},{kind},0" for kind in kinds)])
          for name, kinds in {"readers": people.LANGUAGES, "strangers": endings.PHONES}.items()}


def report(name, numbers=None, faults=(), build=BUILD.hash, engine=BUILD.engine, seen=None):
    counted = {"faults": list(faults), "numbers": NUMBERS.get(name, {}) if numbers is None else numbers}
    return json.dumps({"report": name, "title": "p75", "hash": build, "engine": engine, "seen": SEEN.get(name, 9) if seen is None else seen, **counted})


def fault(kind, what):
    return {"kind": kind, "id": "cart", "episode": 2, "what": what}


def files(**changed):
    whole = {name: report(name) for name in NUMBERS}
    return {**whole, **{name.replace("_", "-"): text for name, text in changed.items()}}


class SeasonGateTest(unittest.TestCase):
    def run_gate(self, sheet=SHEET, **changed):
        return gate.results(files(**changed), sheet, BUILD, FOUND)

    def only(self, name, word, reason, code, **changed):
        """Just this claim falls, with this reason, and the gate says so."""
        found = self.run_gate(**changed)
        self.assertEqual({name: word}, {one.name: one.claim.word for one in found if one.claim.word != PASSED})
        self.assertIn(reason, " ".join(next(one for one in found if one.name == name).claim.reasons))
        self.assertEqual(code, gate.code(found))

    def test_a_season_that_is_whole_passes(self):
        found = self.run_gate()
        self.assertEqual({PASSED}, {one.claim.word for one in found})
        self.assertEqual(0, gate.code(found))

    def test_each_of_the_five_faults_is_named(self):
        self.only("campaign", FAILED, "no robot reached late", 1, campaign=report("campaign", {**NUMBERS["campaign"], "ending:late": 0}))
        self.only("media", FAILED, "episode 2 has 12000001 bytes without its films", 1, media=report("media", {**NUMBERS["media"], "episode_bytes_1": 1, "episode_bytes_2": 12_000_001}))
        self.only("media", FAILED, "episode 1 has 8000001 bytes in small films", 1, media=report("media", {**NUMBERS["media"], "films_small_bytes_1": 8_000_001}))
        self.only("missing", FAILED, "episode 2, picture cart: placeholder", 1, missing=report("missing", {}, [fault("picture", "placeholder")]))
        self.only("media", FAILED, "clip cart: no plain form", 1, media=report("media", NUMBERS["media"], [fault("clip", "no_plain_form")]))
        self.only("phone-floor", WAITING, "not written yet", 2, phone_floor=None)

    def test_deleting_any_single_report_never_passes(self):
        for name in gate.NAMES:
            found = gate.results({key: text for key, text in files().items() if key != name}, SHEET, BUILD, FOUND)
            self.assertEqual(2, gate.code(found), name)
        self.assertEqual(2, gate.code(self.run_gate(sheet=",".join(endings.HEAD))))

    def test_a_report_of_another_build_or_one_that_saw_nothing_waits(self):
        for name in gate.NAMES:
            for stale in (report(name, build="0" * 64), report(name, engine="0" * 40), report(name, seen=0)):
                self.assertEqual(2, gate.code(gate.results({**files(), name: stale}, SHEET, BUILD, FOUND)), name)

    def test_a_report_that_has_seen_only_a_part_waits(self):
        phones = dict.fromkeys((*gate.PHONES, "phone-plain"), (1, "of 2 episodes"))
        others = {"strangers": (2, "of 3 people"), "readers": (2, "of 3 languages"), "endings": (2, "of 3 endings")}
        files_of = dict.fromkeys(("missing", "media"), (3, "of 4 files"))
        for name, (seen, wanted) in {**phones, **others, **files_of}.items():
            key = name.replace("-", "_")
            self.only(name, WAITING, f"{name}: has seen {seen} {wanted}", 2, **{key: report(name, seen=seen)})
            self.assertEqual(0, gate.code(self.run_gate(**{key: report(name, seen=seen + 1)})))
            # Nobody has seen more than there is. Only people may be more than were asked for.
            more = {"strangers": PASSED, "readers": PASSED}.get(name, WAITING)
            found = {one.name: one.claim.word for one in self.run_gate(**{key: report(name, seen=seen + 2)})}
            self.assertEqual(more, found[name], name)
        less = {name: size for name, size in NUMBERS["media"].items() if name != "films_small_bytes_2"}
        self.only("media", WAITING, "of 2 episodes these have a weight in small films: 1", 2, media=report("media", less))

    def test_an_ending_that_the_robots_do_not_name_is_lost(self):
        less = {key: number for key, number in NUMBERS["campaign"].items() if key != "ending:late"}
        found = self.run_gate(sheet="\n".join(SHEET.splitlines()[:3]), campaign=report("campaign", less))
        self.assertIn("campaign: 9999 of 10000 seasons came to an ending", found[3].claim.reasons[0])
        self.assertEqual(1, gate.code(found))

    def test_nothing_to_say_is_no_pass(self):
        self.assertEqual(2, gate.code([]))

    def test_a_fault_of_the_panel_stays_a_fault(self):
        self.only("panel", FAILED, "x", 1, panel=report("panel", NUMBERS["panel"], [fault("group", "x")]))

    def test_a_failed_and_a_waiting_claim_together_fail(self):
        self.assertEqual(1, gate.code(self.run_gate(panel=None, missing=report("missing", {}, [fault("voice", "placeholder")]))))

    def test_a_number_that_is_not_there_is_not_measured_and_waits(self):
        for name in ("phone-floor", "campaign", "panel"):
            for key in NUMBERS[name]:
                less = {other: number for other, number in NUMBERS[name].items() if other != key}
                if key in ("cold_start_ms", "open_title_ms", "memory_mb"):
                    self.only(name, WAITING, f"{key} is not measured", 2, **{name.replace("-", "_"): report(name, {**NUMBERS[name], key: 0})})
                if not key.startswith(endings.RUNS):
                    self.only(name, WAITING, f"{key} is not measured", 2, **{name.replace("-", "_"): report(name, less)})
        nameless = self.run_gate(campaign=report("campaign", {"seasons": 10000, "stuck": 0}))
        self.assertEqual({"campaign": WAITING, "by-hand": WAITING}, {one.name: one.claim.word for one in nameless if one.claim.word != PASSED})

    def test_one_over_or_under_the_limit_fails(self):
        for key in gate.PHONE:
            self.only("phone-reference", FAILED, f"{key} is {PHONE[key] + 1}, at most", 1, phone_reference=report("phone-reference", {**PHONE, key: PHONE[key] + 1}))
        for key, (number, bound) in {"seasons": (9999, "at least"), "stuck": (1, "at most")}.items():
            self.only("campaign", FAILED, f"{key} is {number}, {bound}", 1, campaign=report("campaign", {**NUMBERS["campaign"], key: number}))

    def test_the_panel_has_failed_only_when_nobody_can_change_it_any_more(self):
        for (players, ended, playing), word in {
            (30, 19, 0): FAILED, (30, 19, 1): WAITING, (14, 12, 0): WAITING, (25, 14, 0): FAILED, (25, 15, 0): WAITING, (33, 22, 9): PASSED,
            (34, 20, 9): WAITING, (34, 23, 0): PASSED, (60, 20, 0): FAILED,
            (19, 20, 0): FAILED, (30, 21, 10): FAILED,
        }.items():
            found = self.run_gate(panel=report("panel", {"players": players, "ended": ended, "playing": playing}))
            self.assertEqual(word, found[-1].claim.word, (players, ended, playing))

    def test_the_counts_of_the_panel_give_the_three_answers(self):
        """SeasonReachTest makes these very reports out of 30, 30 and 14 people."""
        samples = json.loads((gate.season_limits.ROOT / "panel/src/test/resources/season-reach.json").read_text())
        found = {word: gate.reached(gate.reports.judge("panel", json.dumps(one), "p75", "abc", "e1"), FOUND).word for word, one in samples.items()}
        self.assertEqual({word: word for word in (PASSED, FAILED, WAITING)}, found)

    def test_the_report_of_the_robots_has_the_form_that_is_read(self):
        """SeasonCampaignTest writes this very sample, so the form cannot change on one side alone."""
        sample = (gate.season_limits.ROOT / "sim/src/test/resources/campaign-report.json").read_text()
        claim = gate.walked(gate.reports.judge("campaign", sample, "p75", "abc", "e1"), {"seasons": 200, "stuck": 0})
        self.assertEqual((FAILED, ("campaign: episode 2, season 18446744073709551615: no ending", "campaign: episode 2, question s1.e2:14: asked before it is shown",
                                   "campaign: the whole title, rule rules.toml: broken", "campaign: no robot reached adrift",
                                   "campaign: yellow, no robot came to s1.e2:30", "campaign: yellow, no robot gave answer 2 at s1.e1:12")), claim[:2])

    def test_a_way_that_no_robot_took_is_told_and_still_passes(self):
        numbers = {**NUMBERS["campaign"], "line:s1.e2:30": 0}
        found = {one.name: one.claim for one in self.run_gate(campaign=report("campaign", numbers))}
        self.assertEqual((PASSED, ("campaign: yellow, no robot came to s1.e2:30",)), found["campaign"][:2])

    def test_the_real_limits_have_every_number_the_gate_asks_for(self):
        found, faults = gate.season_limits.load()
        self.assertEqual(([], set(), set(FOUND)), (faults, set(FOUND) - set(found), set(gate.LIMITS)))

    def test_a_report_under_the_name_of_another_proves_nothing(self):
        for name in gate.NAMES:
            for other in gate.NAMES:
                found = gate.results({**files(), name: report(other)}, SHEET, BUILD, FOUND)
                self.assertEqual(0 if name == other else 1, gate.code(found), (name, other))


def compiled(place, release=False, ops=("one", "two"), poster=b"3"):
    """A title of two episodes as the compiler writes it: a release says so in every pack, and so each pack has another digest."""
    mark = {"release": release, "contentHash": str(release)}
    packs = {"title.pack": {**mark, "manifest": "p75"}, **{f"s1/e0{at}.pack": {"header": {**mark, "episode": at}, "ops": op} for at, op in enumerate(ops, 1)}}
    files = {**{path: b"STPK\x01" + gzip.compress(json.dumps(pack).encode()) for path, pack in packs.items()}, "s1/poster": poster}
    for path, data in files.items():
        (place / path).parent.mkdir(parents=True, exist_ok=True)
        (place / path).write_bytes(data)
    listed = [{"path": path, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()} for path, data in files.items()]
    (place / "index.json").write_text(json.dumps({"title": "p75", "files": listed}))


class TheCommandTest(unittest.TestCase):
    """The same, with files. Nothing that lies there, however damaged, ends in 0 or in a stack trace."""

    main = staticmethod(gate.main)

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.place, self.shipped, self.sheet = (Path(folder.name) / name for name in ("titles/p75", "releaseTitles/p75", "endings.csv"))
        self.sheets = [self.sheet, *(self.place / f"{name}.csv" for name in SHEETS)]
        compiled(self.place)
        compiled(self.shipped, release=True)
        self.build = gate.reports.build_of(self.place)
        self.reports = {self.place / f"{name}.json": text for name, text in files().items() if name not in SHEETS}
        for file, text in {**dict(zip(self.sheets, (SHEET, *SHEETS.values()))), **self.reports}.items():
            for old, new in zip(BUILD[1:3], self.build[1:3]):
                text = text.replace(old, new).replace(old[:12], new[:12])
            file.write_text(text)
        for one in (patch.object(gate.reports, "FOLDER", self.place), patch.object(endings, "SHEET", self.sheet), patch.object(people, "BOOK", self.place)):
            one.start()
            self.addCleanup(one.stop)

    def ends(self, *args):
        with contextlib.redirect_stdout(io.StringIO()) as said, contextlib.redirect_stderr(said):
            code = self.main(args or [str(self.place)])
        return code, said.getvalue()

    def test_only_a_whole_season_ends_with_0(self):
        self.assertEqual(0, self.ends()[0])
        for file in [*self.sheets, *self.reports]:
            text = file.read_bytes()
            for damaged in (b"", text[:-9], text.replace(b"p75", b"p\xff5"), b"\xef\xbb\xbf" + text[:40]):
                file.write_bytes(damaged)
                self.assertEqual(1, self.ends()[0], (file.name, damaged))
            file.unlink()
            self.assertEqual(1 if file in self.sheets else 2, self.ends()[0], file.name)
            file.write_bytes(text)
        self.assertEqual(0, self.ends()[0])

    def test_the_packs_for_the_players_have_to_tell_what_was_played(self):
        for change, reason in (({"ops": ("one", "too")}, "s1/e02.pack does not tell"), ({"poster": b"4"}, "s1/poster does not tell"),
                               ({"ops": ("one", "two", "three")}, "s1/e03.pack does not tell")):
            compiled(self.shipped, release=True, **change)
            code, said = self.ends()
            self.assertEqual((2, 1), (code, said.count("does not tell")))
            self.assertIn(f"release: {reason}", said)
            shutil.rmtree(self.shipped)
            compiled(self.shipped, release=True)
            self.assertEqual(0, self.ends()[0])
        shutil.rmtree(self.shipped)
        code, said = self.ends()
        self.assertEqual(2, code)
        self.assertIn("release: p75: its index.json is not there", said)

    def test_a_title_whose_packs_are_gone_is_no_pass_and_says_why(self):
        (self.place / "s1/e02.pack").unlink()
        with self.assertRaisesRegex(SystemExit, "s1/e02.pack is not the file that index.json names"):
            self.ends()

    def test_a_limit_that_nobody_has_set_is_named(self):
        less = {name: limit for name, limit in FOUND.items() if name != "strangers"}
        with patch.object(gate.season_limits, "load", return_value=(less, [])):
            self.assertEqual((1, "strangers: docs/book3/season.toml has no such limit\n"), self.ends())

    def test_a_fault_of_the_limits_makes_every_claim_worthless(self):
        with patch.object(gate.season_limits, "load", return_value=(FOUND, ["a: nothing at 'b'"])):
            self.assertEqual((1, "a: nothing at 'b'\n"), self.ends())

    def test_a_folder_that_is_not_there_neither_passes_nor_waits(self):
        self.assertEqual(64, self.ends(str(self.place / "nobody"))[0])


class TheWordsTest(unittest.TestCase):
    def test_the_command_says_a_word_for_each_claim_and_the_reason_beneath(self):
        found = gate.results(files(panel=None), SHEET, BUILD, FOUND)
        with tempfile.TemporaryDirectory() as folder, patch.object(gate, "load", return_value=(found, [])), contextlib.redirect_stdout(io.StringIO()) as said:
            self.assertEqual(2, gate.main([folder]))
        lines = said.getvalue().splitlines()
        self.assertEqual([[one.claim.word, one.name] for one in found], [line.split()[:2] for line in lines if line[0] != " "])
        self.assertEqual("  panel: not written yet, its owner writes it", lines[-1])


if __name__ == "__main__":
    unittest.main()
