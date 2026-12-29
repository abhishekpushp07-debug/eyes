import io
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

import season_limits as limits
from season_reports import FAILED, PASSED, WAITING, Claim

BUDGETS = "| Budget | Floor device |\n| Episode media, average | 8 MB | same |\n| Cold start | 700 ms | 400 ms |\n| Robots | 0 faults | same |\n"
FOUND = {"episode_bytes": 24e6, "episode_mean_bytes": 8e6, "season_bytes": 100e6}


def read(file):
    return BUDGETS if file == "budgets.md" else ""


def media(*sizes, word=PASSED, **others):
    numbers = {f"episode_bytes_{number}": size for number, size in enumerate(sizes, 1) if size is not None}
    return Claim(word, (), {"numbers": {**numbers, **others}})


def weigh(claim, episodes=None):
    """As many [episodes] as the report has numbers, if the test says nothing else."""
    return limits.weigh(claim, FOUND, episodes or len(claim.report["numbers"]))


class SeasonLimitsTest(unittest.TestCase):
    def one(self, **entry):
        return limits.limits({"a": entry}, read)

    def test_a_number_is_followed_to_its_place(self):
        for place, number in {"budgets.md | Episode media, average | 1": 8e6, "budgets.md | Cold start | 1": 700, "budgets.md | Cold start | 2": 400}.items():
            self.assertEqual(({"a": number}, []), self.one(**{"from": place}))

    def test_a_place_without_its_number_is_a_fault_and_not_a_zero(self):
        for place in ("budgets.md | Warm start | 1", "budgets.md | Cold start | 9", "budgets.md | Robots | 1", "other.md | Cold start | 1"):
            self.assertEqual(({}, [f"a: nothing at '{place}'"]), self.one(**{"from": place}))

    def test_a_number_of_our_own_needs_its_reason_and_only_one_owner(self):
        self.assertEqual(({"a": 0}, []), self.one(value=0, why="None."))
        self.assertEqual(["a: a number of our own needs its reason in `why`"], self.one(value=3)[1])
        for entry in ({}, {"value": 3, "from": "budgets.md | Cold start | 1"}):
            self.assertIn("either", self.one(**entry)[1][0])

    def test_a_limit_that_nothing_can_break_is_no_limit(self):
        for value in (float("nan"), float("inf"), -1, "3", True):
            self.assertEqual(({}, [f"a: {value!r} is no limit"]), self.one(value=value, why="None."))

    def test_one_byte_over_fails_with_the_number_of_the_episode(self):
        self.assertEqual(PASSED, weigh(media(24_000_000, 0, 0)).word)
        claim = weigh(media(0, 24_000_001, 0, 0))
        self.assertEqual((FAILED, 1), (claim.word, len(claim.reasons)))
        self.assertIn("episode 2 ", claim.reasons[0])

    def test_a_season_of_heavy_episodes_fails_by_its_mean(self):
        self.assertEqual(PASSED, weigh(media(8_000_000, 8_000_000)).word)
        self.assertIn("the mean of 2", weigh(media(8_000_000, 8_000_002)).reasons[0])
        self.assertEqual(PASSED, weigh(media(*[8_000_000] * 12)).word)
        self.assertEqual(1, len(weigh(media(*[8_000_000] * 13)).reasons))

    def test_an_episode_without_a_weight_waits_and_a_fault_stays_a_fault(self):
        for claim in (media(), media(None, 5), media(5, None, 5), media(other=5)):
            self.assertEqual(WAITING, weigh(claim).word)
        for claim in (media(5, word=FAILED), media(word=FAILED)):
            self.assertEqual(FAILED, weigh(claim).word)
        absent = Claim(WAITING, ("media: not written yet",))
        self.assertEqual(absent, weigh(absent, 3))

    def test_the_last_episode_left_out_waits_and_a_second_name_hides_nothing(self):
        for claim, episodes in ((media(5, 5), 3), (media(5, 5, 5), 2), (media(24_000_001, episode_bytes_01=5), 2)):
            self.assertEqual(WAITING, weigh(claim, episodes).word)
        self.assertEqual("media: of 3 episodes these have a weight: 1, 2", weigh(media(5, 5), 3).reasons[0])

    def test_the_command_ends_with_the_word_of_the_weights(self):
        with patch.object(limits.reports, "build_of", return_value=limits.reports.Build("p75", "abc", "e1", 2, 3)), redirect_stdout(io.StringIO()):
            self.assertEqual(0, limits.main([]))
            for claim, code in ((media(5, 5), 0), (media(5, 99_000_000), 1), (media(5), 2)):
                with patch.object(limits.reports, "claims", return_value={"media": claim}):
                    self.assertEqual(code, limits.main(["build/titles/p75"]))
            with patch.object(limits, "load", return_value=({}, ["a: nothing"])):
                self.assertEqual([1, 1], [limits.main([]), limits.main(["build/titles/p75"])])

    def test_the_real_file_is_in_order(self):
        found, faults = limits.load()
        self.assertEqual([], faults)
        self.assertLessEqual({"seasons", "stuck", "episode_bytes", "episode_mean_bytes", "season_bytes"}, set(found))


if __name__ == "__main__":
    unittest.main()
