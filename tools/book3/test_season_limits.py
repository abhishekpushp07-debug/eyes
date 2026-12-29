import unittest

import season_limits as limits
from season_reports import FAILED, PASSED, WAITING, Claim

BUDGETS = "| Budget | Floor device |\n| Episode media, average | 8 MB | same |\n| Cold start | 700 ms | 400 ms |\n| Robots | 0 faults | same |\n"
FOUND = {"episode_bytes": 24e6, "episode_mean_bytes": 8e6, "season_bytes": 100e6}


def read(file):
    return BUDGETS if file == "budgets.md" else ""


def media(*sizes, word=PASSED, **others):
    numbers = {f"episode_bytes_{number}": size for number, size in enumerate(sizes, 1) if size is not None}
    return Claim(word, (), {"numbers": {**numbers, **others}})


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

    def test_one_byte_over_fails_with_the_number_of_the_episode(self):
        self.assertEqual(PASSED, limits.weigh(media(24_000_000, 0, 0), FOUND).word)
        claim = limits.weigh(media(0, 24_000_001, 0, 0), FOUND)
        self.assertEqual((FAILED, 1), (claim.word, len(claim.reasons)))
        self.assertIn("episode 2 ", claim.reasons[0])

    def test_a_season_of_heavy_episodes_fails_by_its_mean(self):
        self.assertEqual(PASSED, limits.weigh(media(8_000_000, 8_000_000), FOUND).word)
        self.assertIn("the mean of 2", limits.weigh(media(8_000_000, 8_000_002), FOUND).reasons[0])
        self.assertEqual(PASSED, limits.weigh(media(*[8_000_000] * 12), FOUND).word)
        self.assertEqual(1, len(limits.weigh(media(*[8_000_000] * 13), FOUND).reasons))

    def test_an_episode_without_a_weight_waits_and_a_fault_stays_a_fault(self):
        for claim in (media(), media(None, 5), media(5, None, 5), media(other=5)):
            self.assertEqual(WAITING, limits.weigh(claim, FOUND).word)
        for claim in (media(5, word=FAILED), media(word=FAILED)):
            self.assertEqual(FAILED, limits.weigh(claim, FOUND).word)
        absent = Claim(WAITING, ("media: not written yet",))
        self.assertEqual(absent, limits.weigh(absent, FOUND))

    def test_the_real_file_is_in_order(self):
        found, faults = limits.load()
        self.assertEqual([], faults)
        self.assertLessEqual({"seasons", "stuck", "episode_bytes", "episode_mean_bytes", "season_bytes"}, set(found))


if __name__ == "__main__":
    unittest.main()
