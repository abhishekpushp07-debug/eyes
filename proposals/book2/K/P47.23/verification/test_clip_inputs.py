"""Synthetic step 26 inputs only. The order stands in for a saved P48.24 list."""
from dataclasses import replace
from pathlib import Path
import re
import unittest

from clip_inputs import bench, check_clip_inputs

ORDER = tuple((7 + 9 * i) % 50 for i in range(50))
PLAN = dict(build='a' * 40, fixture=1, frame_count=50, seed=-1, key_frame=48, requests=ORDER)
SEEKS = tuple(zip(ORDER, ORDER))


def accuracy(label, tier):
    phone = bench['Phone'](label, 'Neutral', '14', PLAN['build'], '2026-01-01', tier)
    return bench['Reading'](phone, bench['CLIP_DRIVER'], label, 'wrongSeeksOf50', '0', attempts=50,
                            frame_count=50, fixture=1, seed=-1)


ENTRY = accuracy('Entry', 'Lite'), 48, SEEKS
EVERYDAY = accuracy('Everyday', 'Mid'), 48, SEEKS


class ClipInputsTest(unittest.TestCase):
    def test_guide_lists_each_input_and_preserves_failures(self):
        guide = (Path(__file__).resolve().parents[1] / 'docs/book2/devices.md').read_text()
        section = guide.split('## What to keep for step 26')[1]
        self.assertEqual(list(PLAN), re.findall(r'^\| `(\w+)` \|', section, re.M))
        for rule in ('signed 64-bit', '50 distinct', 'by position', 'withhold the seek time', 'unscored'):
            self.assertIn(rule, section)

    def test_each_input_matches_the_saved_plan_even_when_both_phones_agree(self):
        check_clip_inputs(PLAN, ENTRY, EVERYDAY)
        for field, change in dict(build='b' * 40, fixture=2, frame_count=51, seed=(1 << 48) - 1,
                                  key_frame=47, requests=ORDER[::-1]).items():
            with self.subTest(field=field), self.assertRaises(ValueError):
                check_clip_inputs({**PLAN, field: change}, ENTRY, EVERYDAY)
            with self.assertRaises(ValueError):
                check_clip_inputs({k: v for k, v in PLAN.items() if k != field}, ENTRY, EVERYDAY)

    def test_compare_raw_order_on_each_phone_without_sorting(self):
        for bad in (SEEKS[::-1], SEEKS[:-1], SEEKS + SEEKS[:1], SEEKS[:1] * 50, ((7.0, 7),) + SEEKS[1:]):
            for a, b in ((bad, SEEKS), (SEEKS, bad), (bad, bad)):
                with self.assertRaises(ValueError):
                    check_clip_inputs(PLAN, (*ENTRY[:2], a), (*EVERYDAY[:2], b))
        for invalid in (ORDER[:1] * 50, (50,) + ORDER[1:], (False,) + ORDER[1:]):
            pairs = tuple(zip(invalid, invalid))
            with self.assertRaises(ValueError):
                check_clip_inputs(dict(PLAN, requests=invalid), (*ENTRY[:2], pairs), (*EVERYDAY[:2], pairs))

    def test_keep_missed_and_unreadable_frames(self):
        misses = ((ORDER[0], None), (ORDER[1], ORDER[0])) + SEEKS[2:]
        with self.assertRaises(ValueError):
            check_clip_inputs(PLAN, (*ENTRY[:2], misses), EVERYDAY)
        check_clip_inputs(PLAN, (replace(ENTRY[0], value='2'), 48, misses), EVERYDAY)
        for bad in (False, 7.0, -(1 << 31) - 1, 1 << 31):
            with self.assertRaises(ValueError):
                invalid = ((ORDER[0], bad),) + SEEKS[1:]
                check_clip_inputs(PLAN, (replace(ENTRY[0], value='1'), 48, invalid), EVERYDAY)

    def test_reuse_phone_run_and_numeric_checks_even_without_timing_targets(self):
        for seed in (-(1 << 63), 0, (1 << 63) - 1):
            a, b = [(replace(row, seed=seed), key, seeks) for row, key, seeks in (ENTRY, EVERYDAY)]
            check_clip_inputs(dict(PLAN, seed=seed), a, b)
        for bad in (dict(phone=ENTRY[0].phone), dict(run=ENTRY[0].run), dict(seed=True),
                    dict(frame_count=49), dict(attempts=49), dict(fixture=0)):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, (replace(EVERYDAY[0], **bad), 48, SEEKS))
        for key in (False, -1, 47, 49):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, (EVERYDAY[0], key, SEEKS))
