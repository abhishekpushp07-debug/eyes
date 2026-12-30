"""Offline known answers from JDK Random and a full-swap partial Fisher-Yates shuffle."""
from pathlib import Path
import sys
import unittest

from clip_plan import check_clip_plan, requests

video = Path(__file__).resolve().parents[2] / 'P48.06/tools/video'
sys.path[:0] = [str(video), str(video / 'tests')]
try:
    from test_video_intake import report
finally:
    del sys.path[:2]


class ClipPlanTest(unittest.TestCase):
    def setUp(self):
        self.data = report(n=500, fps=25)
        self.strip = self.data['files']['strip']
        self.strip.update(width=4, height=5)
        self.plan = dict(build='a' * 40, fixture=1, frame_count=500, seed=23, key_frame=12, requests=(
            227, 138, 125, 83, 70, 53, 34, 168, 321, 462, 334, 471, 93, 182, 57, 171, 384, 282, 366, 323,
            152, 135, 76, 350, 300, 84, 415, 329, 437, 196, 392, 108, 104, 109, 453, 247, 491, 10, 349,
            417, 433, 130, 94, 488, 420, 172, 175, 68, 290, 210))

    def test_java_draws_include_power_of_two_negative_seed_and_rejection(self):
        self.assertEqual(requests(50, -1), [
            13, 7, 29, 26, 44, 23, 27, 34, 39, 14, 18, 19, 17, 6, 36, 25, 35, 22, 16, 20, 37, 30, 41,
            43, 38, 15, 10, 1, 21, 8, 0, 9, 48, 4, 3, 24, 49, 28, 31, 47, 2, 5, 42, 11, 33, 12, 40, 45, 32, 46])
        self.assertEqual(requests(90_000, 5189)[:4], [52729, 39914, 23424, 46810])

    def test_verify_order_even_when_the_saved_list_is_the_only_input(self):
        check_clip_plan(self.data, self.plan)
        order = self.plan['requests']
        for bad in (order[::-1], order[:-1], order + (1,), (227.0,) + order[1:], requests(500, 24)):
            with self.assertRaisesRegex(ValueError, 'order'):
                check_clip_plan(self.data, dict(self.plan, requests=bad))

    def test_minimum_ordered_strip_and_partial_second(self):
        self.strip.update(width=1, height=19)
        with self.assertRaisesRegex(ValueError, 'capacity'):
            check_clip_plan(self.data, self.plan)
        self.strip.update(height=20)
        self.strip['stills'].reverse()
        with self.assertRaisesRegex(ValueError, 'strip'):
            check_clip_plan(self.data, self.plan)
        data = report(n=501, fps=25)
        plan = dict(self.plan, frame_count=501, requests=requests(501, 23))
        check_clip_plan(data, plan)
        data['files']['strip']['stills'].pop()
        with self.assertRaisesRegex(ValueError, 'strip'):
            check_clip_plan(data, plan)

    def test_common_key_and_successor(self):
        for key in (True, 13, 499):
            with self.assertRaisesRegex(ValueError, 'key frame'):
                check_clip_plan(self.data, dict(self.plan, key_frame=key))
        self.data['files']['360']['keyframes'] = list(range(0, 500, 11))
        with self.assertRaisesRegex(ValueError, 'key frame'):
            check_clip_plan(self.data, self.plan)
        check_clip_plan(self.data, dict(self.plan, key_frame=0))

    def test_bad_plan_fields(self):
        for field in self.plan:
            with self.assertRaises(ValueError):
                check_clip_plan(self.data, {key: v for key, v in self.plan.items() if key != field})
        for bad in (dict(build='a'), dict(fixture=True), dict(frame_count=501), dict(seed=1 << 63),
                    dict(frame_count=49), dict(frame_count=90_001), dict(seed=-(1 << 63) - 1)):
            with self.assertRaises(ValueError):
                check_clip_plan(self.data, self.plan | bad)
