import json
import unittest

import endings
import season_gate as gate
from season_reports import FAILED, PASSED, WAITING

BUILD = "3f9a01c2d4e5" + "0" * 52
FOUND = {
    "seasons": 10000, "stuck": 0, "episode_bytes": 24e6, "episode_mean_bytes": 8e6, "season_bytes": 100e6,
    "cold_start_ms": 700, "open_title_ms": 900, "thermal_status": 2, "panel_people": 30, "panel_ended": 20,
}
PHONE = {"cold_start_ms": 700, "open_title_ms": 900, "thermal_status": 2}
NUMBERS = {
    "missing": {}, "endings": {}, "phone-plain": {},
    "media": {"episode_bytes_1": 8e6, "episode_bytes_2": 8e6},
    "campaign": {"seasons": 10000, "stuck": 0, "ending:home": 6000, "ending:away": 3999, "ending:late": 1},
    "phone-floor": PHONE, "phone-middle": PHONE, "phone-reference": PHONE,
    "panel": {"players": 30, "ended": 20, "playing": 0},
}
SHEET = "\n".join([",".join(endings.HEAD), *(f"p75,{name},{BUILD[:12]},2027-01-14,floor,0" for name in ("home", "away", "late"))])


def report(numbers, faults=(), build=BUILD, seen=9):
    return json.dumps({"title": "p75", "hash": build, "seen": seen, "faults": list(faults), "numbers": numbers})


def fault(kind, what):
    return {"kind": kind, "id": "cart", "episode": 2, "what": what}


def files(**changed):
    whole = {name: report(numbers) for name, numbers in NUMBERS.items()}
    return {**whole, **{name.replace("_", "-"): text for name, text in changed.items()}}


class SeasonGateTest(unittest.TestCase):
    def run_gate(self, sheet=SHEET, **changed):
        return gate.results(files(**changed), sheet, "p75", BUILD, FOUND)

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
        self.only("campaign", FAILED, "no robot reached late", 1, campaign=report({**NUMBERS["campaign"], "ending:late": 0}))
        self.only("media", FAILED, "episode 2 has 24000001 bytes", 1, media=report({"episode_bytes_1": 0, "episode_bytes_2": 24_000_001, "episode_bytes_3": 0, "episode_bytes_4": 0}))
        self.only("missing", FAILED, "episode 2, picture cart: placeholder", 1, missing=report({}, [fault("picture", "placeholder")]))
        self.only("media", FAILED, "clip cart: no_plain_form", 1, media=report(NUMBERS["media"], [fault("clip", "no_plain_form")]))
        self.only("phone-floor", WAITING, "not written yet", 2, phone_floor=None)

    def test_deleting_any_single_report_never_passes(self):
        for name in gate.NAMES:
            found = gate.results({key: text for key, text in files().items() if key != name}, SHEET, "p75", BUILD, FOUND)
            self.assertEqual(2, gate.code(found), name)
        self.assertEqual(2, gate.code(self.run_gate(sheet=",".join(endings.HEAD))))

    def test_a_report_of_another_build_or_one_that_saw_nothing_waits(self):
        for name in gate.NAMES:
            for stale in (report(NUMBERS[name], build="0" * 64), report(NUMBERS[name], seen=0)):
                self.assertEqual(2, gate.code(gate.results({**files(), name: stale}, SHEET, "p75", BUILD, FOUND)), name)

    def test_a_failed_and_a_waiting_claim_together_fail(self):
        self.assertEqual(1, gate.code(self.run_gate(panel=None, missing=report({}, [fault("voice", "placeholder")]))))

    def test_a_number_that_is_not_there_is_not_measured_and_waits(self):
        for name in ("phone-floor", "campaign", "panel"):
            for key in NUMBERS[name]:
                less = {other: number for other, number in NUMBERS[name].items() if other != key}
                if not key.startswith(endings.RUNS):
                    self.only(name, WAITING, f"{key} is not measured", 2, **{name.replace("-", "_"): report(less)})
        nameless = self.run_gate(campaign=report({"seasons": 10000, "stuck": 0}))
        self.assertEqual({"campaign": WAITING, "by-hand": WAITING}, {one.name: one.claim.word for one in nameless if one.claim.word != PASSED})

    def test_one_over_or_under_the_limit_fails(self):
        for key, number in PHONE.items():
            self.only("phone-reference", FAILED, f"{key} is {number + 1}", 1, phone_reference=report({**PHONE, key: number + 1}))
        for key, number in {"seasons": 9999, "stuck": 1}.items():
            self.only("campaign", FAILED, f"{key} is {number}", 1, campaign=report({**NUMBERS["campaign"], key: number}))

    def test_the_panel_has_failed_only_when_nobody_can_change_it_any_more(self):
        for (players, ended, playing), word in {
            (30, 19, 0): FAILED, (30, 19, 1): WAITING, (14, 12, 0): WAITING, (25, 14, 0): FAILED, (25, 15, 0): WAITING, (34, 20, 9): PASSED,
        }.items():
            found = self.run_gate(panel=report({"players": players, "ended": ended, "playing": playing}))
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
        self.assertEqual((FAILED, ("campaign: episode 2, season 18446744073709551615: no_ending", "campaign: no robot reached adrift")), claim[:2])

    def test_the_real_limits_have_every_number_the_gate_asks_for(self):
        found, faults = gate.season_limits.load()
        self.assertEqual(([], set()), (faults, set(FOUND) - set(found)))


if __name__ == "__main__":
    unittest.main()
