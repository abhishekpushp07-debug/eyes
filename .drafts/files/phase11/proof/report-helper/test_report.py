from copy import deepcopy
import unittest

from report import minutes, render


class ComparatorChecks(unittest.TestCase):
    def setUp(self):
        self.data = dict(seed=1, runs=4000, successful=True, invariantFailures=0, ruleFailures=0,
                         summaryHash='ab' * 32, episodes=[])
        for ep in range(1, 7):
            self.data['episodes'].append(dict(
                episode=ep, ENDED=4000, FAULTED=0, SOFT_LOCK=0, BUDGET=0,
                ops=50, totalOps=56, branchSides=2, possibleBranchSides=4, options=4,
                totalOptions=7, carries=21, deadLineCount=1, rareLineCount=3,
                minimumWords=100, medianWords=150, maximumWords=200, minimumMinutes=.5,
                medianMinutes=.75, maximumMinutes=1., unreachableLines=['2-4','7-7'],
                dominantChoices=['EXCLUDED'], endingRules=[], endingCounts=[]))
        self.data['episodes'][4].update(endingRules=['Rule 1 (exactly one) passed for 4000 endings'],
                                        endingCounts=[[1, 2000, 1999]])

    def test_renders_only_totals_in_the_expected_order(self):
        text = render(self.data, 4000)
        for phrase in ('24,000', '300/336', '1, 2,000, 1,999', '3,450–3,950',
                       '2,000–2,850', '2,750–3,350', 'ab'*32):
            self.assertIn(phrase, text)
        self.assertNotIn('EXCLUDED', text)

    def test_half_minutes_match_writer_rounding(self):
        self.assertEqual(minutes(259), '1.30')
        self.assertEqual(minutes(297), '1.49')
        self.assertEqual(minutes(93), '0.47')

    def test_rejects_stale_partial_or_inconsistent_data(self):
        for bad in (dict(seed=2),dict(runs=400),dict(successful=False),dict(summaryHash='abcd'),
                    dict(ruleFailures=1),dict(invariantFailures=1)):
            with self.assertRaises(ValueError):
                render({**self.data, **bad}, 4000)
        for bad in (dict(episode=2),dict(ENDED=3999),dict(FAULTED=1),dict(deadLineCount=2),
                    dict(endingCounts=[[1,2,3]]),dict(endingRules=[]),dict(totalOps=1),
                    dict(maximumWords=199),dict(minimumMinutes=1)):
            modified = deepcopy(self.data)
            modified['episodes'][4].update(bad)
            with self.assertRaises(ValueError):
                render(modified, 4000)
