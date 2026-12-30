"""Offline checks only. No Android process or inherited benchmark module is started."""
import ast
from dataclasses import replace
from pathlib import Path
import os
import subprocess
import tomllib
import unittest

from bench_book2 import BUDGETS, DRIVERS, OTHER, TIERS, Phone, Reading, claims, numbers, plan

ROOT = Path(__file__).resolve().parents[3]
REF = Path(os.environ['BOOK1_REF'])
FLOOR = Phone('budget', 'Test A', '14', 'a' * 40, '2026-02-03', 'Floor')
SAMPLE = Reading(FLOOR, 'bench-chat.sh', 'R01', 'scrollP95Ms', '16.6')
CLIP = Reading(FLOOR, 'P48.24/bench-clips.sh', 'A', 'firstFrameMs', '300', frame_count=50, fixture=1, seed=0)


class BenchPlanTest(unittest.TestCase):
    def test_preserve_book_one_order_and_targets(self):
        tree = ast.parse((REF / 'tools/device/bench_all.py').read_text())
        original = {s.targets[0].id: ast.literal_eval(s.value) for s in tree.body if isinstance(s, ast.Assign)
                    and s.targets[0].id in ('DRIVERS', 'ROWS')}
        self.assertEqual([name + '.sh' for name in original['DRIVERS']], [d for d, _ in DRIVERS[:8]])
        tables = tomllib.loads((REF / 'docs/book1/slice.toml').read_text())['budgets']
        for tier in ('Floor', 'Reference'):
            limits = tables[tier.lower()]['maximum']
            observed = {k: BUDGETS[k][TIERS.index(tier)] for k in original['ROWS']}
            self.assertEqual({k: observed[k] for k in observed if observed[k]}, {k: str(v) for k, v in limits.items()})

    def test_book_two_order_and_cooldowns(self):
        expected = ('27.24 28.24 31.24 32.23 33.24 34.23 35.24 36.24 37.24 38.24 40.24 42.24 43.24 45.24 47.07 '
                    '47.16 47.19 48.24')
        self.assertEqual(expected.split(), [name[1:6] for name, _ in DRIVERS[8:]])
        self.assertEqual((59, 32), (len(claims()), len(OTHER)))
        steps = [x for x in plan() if x.startswith('cool down ') or x[:2].isdigit()]
        self.assertEqual([f'{i:02} {d}' for i, (d, _) in enumerate(DRIVERS, 1)], steps[::2])
        self.assertEqual(['cool down 60 s or longer until baseline'] * 25, steps[1::2])

    def test_no_missing_duplicate_or_unknown_claim(self):
        for bad in (DRIVERS[1:], DRIVERS + (('new', 'coldMs'),), DRIVERS + (('new', 'bogus'),),
                    DRIVERS + (('new', ''),), DRIVERS + DRIVERS[:1]):
            with self.assertRaises(ValueError):
                claims(bad)

    def test_no_default_collection_or_extra_arguments(self):
        script = ROOT / 'tools/device/bench-all.sh'
        for args in ([], ['floor'], ['--live'], ['--dry-run', 'floor'], ['--template', 'x']):
            run = subprocess.run(['bash', script, *args], capture_output=True, text=True)
            self.assertNotEqual(0, run.returncode)
            self.assertEqual('', run.stdout)
            self.assertTrue(run.stderr.startswith('usage:'))

    def test_keep_three_phones_separate_and_do_not_round_a_miss(self):
        lite = replace(FLOOR, label='entry', tier='Lite')
        mid = replace(FLOOR, label='ordinary', tier='Mid')
        readings = [SAMPLE, Reading(lite, 'P47.16/bench-stress.sh', 'R02', 'stressChatP95Ms', '16.600000000000000001')]
        report = numbers([lite, mid, FLOOR], readings)
        entry, ordinary, budget, other = report.split('\n## ')[1:]
        self.assertIn('| 16.600000000000000001 | R02 | fail |', entry)
        self.assertIn('| 16.6 | R01 | pass |', budget)
        self.assertNotIn('R01', entry + ordinary + other)
        self.assertNotIn('R02', budget + ordinary + other)
        self.assertEqual(len(BUDGETS), ordinary.count('not yet measured'))
        self.assertEqual(len(OTHER), other.count('not yet measured'))
        for tier in TIERS:
            phone = replace(FLOOR, tier=tier)
            for value in ('0', '-0', '0.000000'):
                with self.assertRaises(ValueError):
                    numbers([phone], [replace(readings[1], phone=phone, value=value)])
            if tier == 'Mid':
                with self.assertRaises(ValueError):
                    numbers([phone], [replace(readings[1], phone=phone, value='1')])
                continue
            edge = '8.300000' if tier == 'Reference' else '16.600000'
            for value, status in ((edge, 'pass'), (edge[:-1] + '1', 'fail')):
                row = replace(readings[1], phone=phone, value=value)
                self.assertIn(f'| {value} | R02 | {status} |', numbers([phone], [row]))

    def test_strict_limit_and_signed_startup_delta(self):
        for value, expected in (('40', 'fail'), ('39.999', 'pass'), ('-1', 'pass')):
            reading = Reading(FLOOR, 'P45.24/bench-services.sh', 'S', 'servicesDeltaMs', value)
            self.assertIn(f'| {value} | S | {expected} |', numbers([FLOOR], [reading]))

    def test_jank_is_a_percentage_even_when_over_budget(self):
        reading = replace(SAMPLE, key='jankPercent')
        for value in ('-0.000000000000000001', '100.000000000000000001'):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(reading, value=value)])
        for value, status in [('0', 'pass'), ('1', 'pass'), ('1.000000000000000001', 'fail'), ('100', 'fail')]:
            report = numbers([FLOOR], [replace(reading, value=value)])
            self.assertIn(f'| jankPercent | 1 | {value} | R01 | {status} |', report)

    def test_fifty_seeks_and_store_connection(self):
        seeks = replace(CLIP, key='wrongSeeksOf50', value='0', attempts=50)
        store = Reading(FLOOR, 'P45.24/bench-services.sh', 'B', 'storeDrops', '1')
        report = numbers([FLOOR], [seeks, store])
        self.assertIn('| wrongSeeksOf50 | 0 | 0 | A | pass |', report)
        self.assertIn('| storeDrops | 0 | 1 | B | fail |', report)
        for bad in [replace(seeks, attempts=x) for x in (None, 49, 51)] + [replace(seeks, value='51')]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [bad])

    def test_refuse_misattribution_invalid_numbers_and_unsettled_targets(self):
        other = replace(FLOOR, label='other')
        invalid = [replace(SAMPLE, value=x) for x in ('', 'NaN', 'Inf', '-1', '0', '1e3', '2|3', '4\n')]
        invalid += [replace(SAMPLE, run=''), replace(SAMPLE, key='notARow'), replace(SAMPLE, driver='cold-start.sh'),
                    replace(SAMPLE, phone=replace(FLOOR, build='b' * 40)),
                    Reading(FLOOR, 'bench-picker.sh', 'B', 'touchFrames', '0.5'),
                    Reading(FLOOR, 'P47.19/battery.sh', 'C', 'lighterDrain', '1')]
        for readings in [[x] for x in invalid] + [[SAMPLE, SAMPLE], [SAMPLE, replace(SAMPLE, phone=other)],
                                                 [SAMPLE, Reading(FLOOR, 'cold-start.sh', 'R01', 'coldMs', '1')]]:
            with self.assertRaises(ValueError):
                numbers([FLOOR, other], readings)
        for bad in (FLOOR, replace(other, day='2026-02-30'), replace(other, model='X|Y'),
                    replace(other, build=''), replace(other, tier='unknown')):
            with self.assertRaises(ValueError):
                numbers([FLOOR, bad], [])

    def test_pair_requires_two_live_on_reference_and_strict_memory(self):
        ref = replace(FLOOR, tier='Reference')
        reading = Reading(ref, 'P37.24/bench-objects.sh', 'O', 'pairMb', '110', object_route='two-live')
        for value, status in [('109.999999', 'pass'), ('110', 'fail'), ('110.001', 'fail')]:
            report = numbers([ref], [replace(reading, value=value)])
            self.assertIn(f'| pairMb | <110 | {value} | O | {status} |', report)
        for tier in ('Lite', 'Floor', 'Mid'):
            other = replace(ref, tier=tier)
            with self.assertRaises(ValueError):
                numbers([other], [replace(reading, phone=other)])
        for route in (None, 'stills', 'preloaded-live'):
            with self.assertRaises(ValueError):
                numbers([ref], [replace(reading, object_route=route)])

    def test_switch_requires_live_preload_and_never_lite(self):
        switch = Reading(FLOOR, 'P37.24/bench-objects.sh', 'O', 'objectSwitchMs', '120', object_route='preloaded-live')
        for tier in ('Reference', 'Mid', 'Floor'):
            phone = replace(FLOOR, tier=tier)
            report = numbers([phone], [replace(switch, phone=phone)])
            self.assertIn('| 120 | O | pass |', report)
        lite = replace(FLOOR, tier='Lite')
        for bad in (replace(switch, phone=lite), replace(switch, object_route=None),
                    replace(switch, object_route='two-live'), replace(switch, value='0'),
                    replace(SAMPLE, object_route='preloaded-live')):
            with self.assertRaises(ValueError):
                numbers([bad.phone], [bad])

    def test_seek_time_needs_same_run_phone_and_correct_frames(self):
        seeks = replace(CLIP, key='wrongSeeksOf50', value='0', attempts=50)
        timing = replace(CLIP, key='seekMs')
        other = replace(FLOOR, label='other')
        for pair in ([timing, seeks], [seeks, timing]):
            self.assertIn('| seekMs | 300 | 300 | A | pass |', numbers([FLOOR], pair))
        for proof in (replace(seeks, run='B'), replace(seeks, value='1'), replace(seeks, phone=other)):
            for pair in ([timing, proof], [proof, timing]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR, other], pair)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [timing])
        for name in ('firstFrameMs', 'seekMs', 'stepBackMs'):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [seeks, replace(timing, key=name, value='0')])

    def test_step_back_needs_the_printed_key_frame_from_one_frame_later(self):
        step = replace(CLIP, run='T', key='stepBackMs', value='200', frame_count=90_000)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [step])
        valid = replace(step, key_frame=0, step_from=1, step_printed=0)
        for bad in [replace(valid, step_from=x) for x in (0, 2, True, 1.0, None)] + [
            replace(valid, key_frame=None), replace(valid, step_printed=None), replace(valid, step_printed=1),
            replace(valid, key_frame=False), replace(valid, step_printed=False), replace(valid, key='firstFrameMs'),
            replace(valid, key_frame=-1, step_from=0, step_printed=-1),
            replace(valid, key_frame=89_999, step_from=90_000, step_printed=89_999),
        ]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [bad])
        self.assertIn('| stepBackMs | 200 | 200 | T | pass |', numbers([FLOOR], [valid]))
        edge = replace(valid, key_frame=89_998, step_from=89_999, step_printed=89_998, value='200.0001')
        self.assertIn('| stepBackMs | 200 | 200.0001 | T | fail |', numbers([FLOOR], [edge]))

    def test_dropped_frames_need_one_minute_of_playback(self):
        drops = replace(CLIP, run='T', key='droppedPerMin', value='3')
        with self.assertRaises(ValueError):
            numbers([FLOOR], [drops])
        for seconds in (0, 59, 61, 60.0, True):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(drops, playback_seconds=seconds)])
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(SAMPLE, playback_seconds=60)])
        for tier in TIERS:
            phone = replace(FLOOR, tier=tier)
            for value, status in [('0', 'pass'), ('3', 'pass'), ('4', 'fail')]:
                row = replace(drops, phone=phone, playback_seconds=60, value=value)
                self.assertIn(f'| droppedPerMin | 3 | {value} | T | {status} |', numbers([phone], [row]))

    def test_clip_observations_use_the_same_bounded_fixture(self):
        step = replace(CLIP, run='T', key='stepBackMs', value='200', key_frame=48, step_from=49, step_printed=48)
        self.assertIn('| stepBackMs | 200 | 200 | T | pass |', numbers([FLOOR], [step]))
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(step, key_frame=49, step_from=50, step_printed=49)])
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(SAMPLE, frame_count=50)])
        other = replace(FLOOR, label='other', tier='Reference')
        first = replace(CLIP, phone=other, run='R', frame_count=51)
        for mismatch in (first, replace(first, phone=FLOOR, run='T')):
            for pair in ([step, mismatch], [mismatch, step]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR, other], pair)
        self.assertIn('| firstFrameMs | 300 | 300 | R | pass |',
                      numbers([FLOOR, other], [step, replace(first, frame_count=50)]))

    def test_clip_comparison_requires_the_same_build_and_key_frame(self):
        entry = replace(CLIP, run='T', key='stepBackMs', value='150', key_frame=0, step_from=1, step_printed=0)
        phone = replace(FLOOR, label='other', tier='Reference')
        second = replace(entry, phone=phone, run='R')
        report = numbers([FLOOR, phone], [entry, second])
        self.assertIn('| stepBackMs | 200 | 150 | T | pass |', report)
        self.assertIn('| stepBackMs | 100 | 150 | R | fail |', report)
        older = replace(phone, build='b' * 40)
        wrong_build = replace(CLIP, phone=older, run='R', key='droppedPerMin', value='0', playback_seconds=60)
        for other in (wrong_build, replace(second, key_frame=1, step_from=2, step_printed=1)):
            for pair in ([entry, other], [other, entry]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR, other.phone], pair)
        self.assertIn('| scrollP95Ms | 8.3 | 16.6 | R01 | fail |',
                      numbers([FLOOR, older], [entry, replace(SAMPLE, phone=older)]))

    def test_each_clip_row_needs_a_frame_count_and_its_own_tier_limit(self):
        for tier in TIERS:
            phone = replace(FLOOR, tier=tier)
            first = replace(CLIP, phone=phone, run='R', value='1')
            proof = replace(first, key='wrongSeeksOf50', value='0', attempts=50)
            step = replace(first, key='stepBackMs', key_frame=0, step_from=1, step_printed=0)
            drops = replace(first, key='droppedPerMin', playback_seconds=60)
            times = {'Floor': (600, 300, 200), 'Reference': (300, 150, 100)}
            limits = (*times.get(tier, (None, None, None)), 3, 0)
            for row, limit in zip((first, replace(first, key='seekMs'), step, drops, proof), limits):
                support = [proof] if row.key == 'seekMs' else []
                if limit is None:
                    with self.assertRaises(ValueError):
                        numbers([phone], [row, *support])
                    continue
                edge = replace(row, value=str(limit))
                self.assertIn(f'| {row.key} | {limit} | {limit} | R | pass |', numbers([phone], [edge, *support]))
                for count in (None, 49, 90_001, 50.0, True):
                    with self.assertRaises(ValueError):
                        numbers([phone], [replace(edge, frame_count=count), *support])
                for bad in (replace(edge, fixture=None), replace(edge, seed=None)):
                    with self.assertRaises(ValueError):
                        numbers([phone], [bad, *support])

    def test_clip_fixture_and_seed_must_match_within_run_and_across_phones(self):
        proof = replace(CLIP, key='wrongSeeksOf50', value='0', attempts=50)
        phone = replace(FLOOR, label='other', tier='Reference')
        for row in (replace(CLIP, key='seekMs'), replace(CLIP, run='B'), replace(CLIP, phone=phone, run='C')):
            for other in (replace(row, fixture=2), replace(row, seed=1), replace(row, seed=1 << 48)):
                for pair in ([proof, other], [other, proof]):
                    with self.assertRaises(ValueError):
                        numbers([FLOOR, phone], pair)
            self.assertIn(f'| 300 | {row.run} | pass |', numbers([FLOOR, phone], [proof, row]))

    def test_clip_alias_and_signed_seed_bounds_are_exclusive_to_clips(self):
        for fixture in (1, 2_147_483_647):
            for seed in (-(1 << 63), -1, 0, (1 << 63) - 1):
                row = replace(CLIP, fixture=fixture, seed=seed)
                self.assertIn('| 300 | A | pass |', numbers([FLOOR], [row]))
        invalid = [replace(CLIP, fixture=x) for x in (True, 1.0, '1', -1, 0, 1 << 31)]
        invalid += [replace(CLIP, seed=x) for x in (False, 0.0, '0', -(1 << 63) - 1, 1 << 63)]
        for bad in [*invalid, replace(SAMPLE, fixture=1), replace(SAMPLE, seed=0)]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [bad])
