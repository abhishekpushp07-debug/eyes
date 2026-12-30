import io
import unittest
from contextlib import redirect_stdout
from unittest.mock import patch

import season_limits as limits
from season_reports import FAILED, PASSED, WAITING, Claim

BUDGETS = "| Budget | Floor device |\n| Episode media, average | 8 MB | same |\n| Cold start | 700 ms | 400 ms |\n| Robots | 0 faults | same |\n"
FOUND = {"episode_mean_bytes": 8e6, "episode_bytes": 12_000_000, "films_small_bytes": 8_000_000, "films_large_bytes": 24_000_000}
ALLOWED = {f"limit_{share}": FOUND[share] for share in limits.SHARES}


def read(file):
    return BUDGETS if file == "budgets.md" else ""


def media(*sizes, word=PASSED, films=0, **others):
    """Every episode has [films] in both sizes. One with the size None has no weight at all."""
    shares = (("episode_bytes", lambda size: size), ("films_small_bytes", lambda size: films), ("films_large_bytes", lambda size: films))
    numbers = {f"{share}_{number}": of(size) for number, size in enumerate(sizes, 1) if size is not None for share, of in shares}
    return Claim(word, (), {"numbers": {**ALLOWED, **numbers, **others}})


def weigh(claim, episodes=None):
    """As many [episodes] as the report has weights without films, if the test says nothing else."""
    return limits.weigh(claim, FOUND, episodes or sum(name.startswith("episode_bytes") for name in claim.report["numbers"]))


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
        self.assertEqual(PASSED, weigh(media(12_000_000, 5, 5)).word)
        claim = weigh(media(5, 12_000_001, 5, 5))
        self.assertEqual((FAILED, ("media: episode 2 has 12000001 bytes without its films, at most 12000000",)), claim[:2])

    def test_one_byte_of_film_too_much_fails_in_each_size(self):
        for share, most, words in (("films_small_bytes", 8_000_000, "in small films"), ("films_large_bytes", 24_000_000, "in large films")):
            self.assertEqual(PASSED, weigh(media(5, 5, **{f"{share}_2": most})).word)
            claim = weigh(media(5, 5, **{f"{share}_2": most + 1}))
            self.assertEqual((FAILED, (f"media: episode 2 has {most + 1} bytes {words}, at most {most}",)), claim[:2])

    def test_films_do_not_count_into_the_rest_nor_into_the_mean(self):
        claim = weigh(media(8_000_000, 8_000_000, films=6_000_000))
        self.assertEqual((PASSED, ("media: yellow, the mean of 2 episodes has 8000000 of 8000000 bytes without its films",)), claim[:2])

    def test_a_film_without_a_weight_waits_and_no_film_is_a_weight(self):
        self.assertEqual((PASSED, ()), weigh(media(5, 5))[:2])
        for share, words in (("films_small_bytes", "in small films"), ("films_large_bytes", "in large films")):
            claim = media(5, 5)
            del claim.report["numbers"][f"{share}_2"]
            self.assertEqual((WAITING, (f"media: of 2 episodes these have a weight {words}: 1",)), weigh(claim)[:2])

    def test_from_four_fifths_on_it_is_yellow_and_passes(self):
        self.assertEqual((PASSED, ()), weigh(media(9_599_999, 5, films_small_bytes_2=6_399_999, films_large_bytes_2=19_199_999))[:2])
        claim = weigh(media(9_600_000, 5, films_small_bytes_2=6_400_000, films_large_bytes_2=19_200_000))
        self.assertEqual((PASSED, ("media: yellow, episode 1 has 9600000 of 12000000 bytes without its films",
                                   "media: yellow, episode 2 has 6400000 of 8000000 bytes in small films",
                                   "media: yellow, episode 2 has 19200000 of 24000000 bytes in large films")), claim[:2])
        both = weigh(media(12_000_001, 9_600_000, 5, 5))
        self.assertEqual((FAILED, ["episode 1 has", "yellow, episode 2"]), (both.word, [" ".join(reason.split()[1:4]) for reason in both.reasons]))

    def test_a_limit_is_read_from_the_report_and_nobody_raises_it_alone(self):
        for share in limits.SHARES:
            claim = weigh(media(5, **{f"limit_{share}": FOUND[share] * 2}))
            self.assertEqual(FAILED, claim.word)
            self.assertIn(f"season.toml {FOUND[share]}", claim.reasons[0])
            silent = media(5)
            del silent.report["numbers"][f"limit_{share}"]
            self.assertEqual((WAITING, 1), (weigh(silent).word, len(weigh(silent).reasons)))

    def test_a_season_of_heavy_episodes_fails_by_its_mean(self):
        for count in (2, 12, 19):
            self.assertEqual(PASSED, weigh(media(*[8_000_000] * count)).word)
            claim = weigh(media(*[8_000_000] * (count - 1), 8_000_000 + 2 * count))
            self.assertEqual((FAILED, (f"media: the mean of {count} episodes has 8000002 bytes without its films, at most 8000000",)), claim[:2])

    def test_an_episode_without_a_weight_waits_and_a_fault_stays_a_fault(self):
        for claim in (media(), media(None, 5), media(5, None, 5), media(other=5)):
            self.assertEqual(WAITING, weigh(claim, 1).word)
        for claim in (media(5, word=FAILED), media(word=FAILED)):
            self.assertEqual(FAILED, weigh(claim, 1).word)
        absent = Claim(WAITING, ("media: not written yet",))
        self.assertEqual(absent, weigh(absent, 3))

    def test_the_last_episode_left_out_waits_and_a_second_name_hides_nothing(self):
        for claim, episodes in ((media(5, 5), 3), (media(5, 5, 5), 2), (media(12_000_001, episode_bytes_01=5), 2)):
            self.assertEqual(WAITING, weigh(claim, episodes).word)
        self.assertEqual("media: of 3 episodes these have a weight without its films: 1, 2", weigh(media(5, 5), 3).reasons[0])

    def test_no_episode_weighs_nothing(self):
        self.assertEqual((WAITING, ("media: of 2 episodes these have a weight without its films: 1",)), weigh(media(5, 0))[:2])

    def test_the_command_says_every_limit_then_the_word_and_ends_with_it(self):
        def ends(*argv, claim=None, found=({"stuck": 0, "episode_bytes": 12_000_000}, [])):
            build = limits.reports.Build("p75", "abc", "e1", 2, 3)
            reports = patch.multiple(limits.reports, build_of=lambda _: build, claims=lambda _: {"media": claim})
            with patch.object(limits, "load", return_value=found), reports, redirect_stdout(io.StringIO()) as said:
                return limits.main(list(argv)), said.getvalue()

        self.assertEqual((0, "stuck: 0\nepisode_bytes: 12000000\n"), ends())
        waits = "waiting\n" + "".join(f"  media: of 2 episodes these have a weight {words}: 1\n" for words in limits.SHARES.values())
        for claim, code, word in ((media(5, 5), 0, "passed\n"), (media(5), 2, waits),
                                  (media(5, 12_000_001), 1, "failed\n  media: episode 2 has 12000001 bytes without its films, at most 12000000\n")):
            ended, said = ends("build/titles/p75", claim=claim, found=(FOUND, []))
            table = "episode_mean_bytes: 8000000\nepisode_bytes: 12000000\nfilms_small_bytes: 8000000\nfilms_large_bytes: 24000000\n"
            self.assertEqual((code, table + word), (ended, said))
        for argv in ((), ("build/titles/p75",)):
            self.assertEqual((1, "a: nothing\n"), ends(*argv, found=({}, ["a: nothing"])))

    def test_the_real_file_is_in_order(self):
        found, faults = limits.load()
        self.assertEqual([], faults)
        self.assertLessEqual({"seasons", "stuck", "episode_mean_bytes", *limits.SHARES}, set(found))
        self.assertEqual([12e6, 8e6, 24e6], [found[share] for share in limits.SHARES], "decision 92")


if __name__ == "__main__":
    unittest.main()
