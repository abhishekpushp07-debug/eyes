"""Synthetic step 26 inputs only. Known order from the P48.24 JDK Random fixture."""
from collections.abc import Sequence
from dataclasses import replace
from itertools import product
from pathlib import Path
import re
import sys
import unittest
from unittest.mock import Mock, patch

from clip_inputs import bench, check_clip_inputs, requests

ORDER = (13, 7, 29, 26, 44, 23, 27, 34, 39, 14, 18, 19, 17, 6, 36, 25, 35, 22, 16, 20, 37, 30, 41,
         43, 38, 15, 10, 1, 21, 8, 0, 9, 48, 4, 3, 24, 49, 28, 31, 47, 2, 5, 42, 11, 33, 12, 40, 45, 32, 46)
PLAN = dict(build='a' * 40, fixture=1, frame_count=50, seed=-1, key_frame=48, requests=ORDER)
SEEKS = tuple(zip(ORDER, ORDER))


def accuracy(label, tier):
    phone = bench['Phone'](label, 'Neutral', '14', PLAN['build'], '2026-01-01', tier)
    return bench['Reading'](phone, bench['CLIP_DRIVER'], label, 'wrongSeeksOf50', '0', attempts=50,
                            frame_count=50, fixture=1, seed=-1)


ENTRY = accuracy('Entry', 'Lite'), 48, SEEKS
EVERYDAY = accuracy('Everyday', 'Mid'), 48, SEEKS
STRICT = replace(ENTRY[0].phone, label='Strict', tier='Floor')
PROBES = (b'{"label":"Strict","model":"Neutral","android":"14","date":"2026-01-01",'
          b'"revision":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","tier":"floor",'
          b'"lockMs":901,"touchFrames":1,"decodeMs":30,"loadMs":80,'
          b'"runs":{"lockMs":"L1","touchFrames":"T1","decodeMs":"D1","loadMs":"S1"}}')
PROBE_DIGEST = '322640aea1a7a0c8559cdfb90b2a36da7a8e1f936ba4e59ca33327b8e7eda0c6'


def pinned_fixtures():
    device = Path(__file__).resolve().parents[2] / 'P47.22/tools/device'
    with patch.object(sys, 'path', [str(device), str(device / 'tests'), *sys.path]):
        import test_collect_clips
    return test_collect_clips


def battery(standard='A', lighter='B', phone=STRICT):
    first = bench['BatterySample']('standard', phone, standard, 100, True, True, True, 2, 12000, 900000)
    pair = first, replace(first, mode='lighter', run=lighter, screen_ms=1800000)
    return [bench['Reading'](phone, bench['BATTERY_DRIVER'], s.run, s.mode + 'Drain', value,
                             battery_pair=pair, screen_ms=s.screen_ms)
            for s, value in zip(pair, ('24.000000', '12.000000'), strict=True)]


def stress(record, run_id, digest=None):
    phone = record[0].phone
    run = bench['StressRun'](phone, run_id, phone.tier == 'Lite')
    rows = []
    for key, driver in bench['claims']().items():
        if driver != bench['STRESS_DRIVER']:
            continue
        scored = key == 'stressChatP95Ms' and phone.tier in ('Lite', 'Floor')
        end = bench['StressEnd'](run, key, 1234, (0, 8, 1, 5), _block=digest)
        rows.append(bench['StressSummary'](run, key, 100, 1, 16_600_001, 17_000_000, 1234,
                                           False if scored else None, '16.600001' if scored else None, end))
    return rows


class ClipInputsTest(unittest.TestCase):
    def test_nested_failure_inside_a_declared_sequence_cannot_end_a_valid_prefix(self):
        class Indexed:
            def __len__(self):
                return declared

            def __getitem__(self, index):
                return blocks[index][0]

        class DefaultIterator(Indexed, Sequence):
            pass

        class Unreadable:
            def __getitem__(self, field):
                raise error

        expected = check_clip_inputs(PLAN, ENTRY, EVERYDAY)
        prefixes = dict(readings=[ENTRY[0], EVERYDAY[0]], playback_traces=[], stress_summaries=[])
        for (name, prefix), kind in product(prefixes.items(), (Indexed, DefaultIterator)):
            blocks = [(row,) for row in prefix]
            declared = len(blocks)
            source = {name: kind()}
            self.assertEqual(expected, check_clip_inputs(PLAN, ENTRY, EVERYDAY, **source))
            blocks.append(Unreadable())
            declared += 1
            with patch.dict(bench, numbers=Mock()):
                for error in (IndexError('missing field'), StopIteration('missing field')):
                    with self.subTest(source=name, error=error, kind=kind):
                        with self.assertRaises(type(error)) as caught:
                            check_clip_inputs(PLAN, ENTRY, EVERYDAY, **source)
                        self.assertIs(error, caught.exception)
                blocks[-1] = (ENTRY[0],)
                declared -= 1
                with self.subTest(source=name, kind=kind, extra=True), self.assertRaisesRegex(ValueError, name):
                    check_clip_inputs(PLAN, ENTRY, EVERYDAY, **source)
                with self.subTest(source=name, kind=kind, render=False):
                    bench['numbers'].assert_not_called()

    def test_only_omission_supplies_default_readings_before_opening_playback(self):
        class Playback:
            def __iter__(self):
                raise AssertionError('opened playback after missing readings')

        for readings, message in ((None, 'Need iterable readings'), (iter(()), 'exactly once')):
            with self.subTest(message=message), self.assertRaisesRegex(ValueError, message):
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, readings=readings, playback_traces=Playback())

    def test_sized_capture_cannot_drop_or_add_optional_evidence(self):
        sample = pinned_fixtures()

        class Batch:
            def __init__(self, rows, count):
                self.rows = iter(rows)
                self.count = count

            def __len__(self):
                return self.count

            def __iter__(self):
                if self.rows is None:
                    raise AssertionError('capture reopened')
                rows, self.rows, self.count = self.rows, None, 0
                return rows

        def report(**evidence):
            return sample.collect_clips(PLAN, 3, sample.FIXTURE, sample.ONE, sample.TWO,
                                        strict_phone=sample.STRICT, **evidence)

        for name, rows in (('battery_readings', sample.battery()),
                           ('stress_summaries', sample.stress(sample.ENTRY, 'S'))):
            count = len(rows)
            expected = report(**{name: rows})
            self.assertNotEqual(report(), expected)
            self.assertEqual(report(**{name: Batch(rows, count)}), expected)
            for actual, declared in (([], count), (rows, count + 1), (rows, count - 1)):
                with self.subTest(source=name, actual=len(actual), declared=declared):
                    with self.assertRaisesRegex(ValueError, name):
                        report(**{name: Batch(actual, declared)})

    def test_interrupted_capture_keeps_its_error_and_never_renders_a_prefix(self):
        row = ENTRY[0]
        drops = replace(row, key='droppedPerMin', attempts=None, playback_seconds=60)
        play = bench['PlaybackTrace'](row.phone, row.run, 1, 50, -1, 48, 1, 60, 0)
        inputs = dict(readings=[drops, EVERYDAY[0], row], playback_traces=[play], stress_summaries=stress(ENTRY, 'S'))
        expected = check_clip_inputs(PLAN, ENTRY, EVERYDAY, **inputs)
        render = Mock(wraps=bench['numbers'])
        opened = []

        class Capture:
            def __init__(self, name):
                self.name = name

            def __iter__(self):
                opened.append(self.name)
                if self.name == failed and at_open:
                    raise error
                return self.rows()

            def rows(self):
                yield from inputs[self.name]
                if self.name == failed:
                    raise error

        with patch.dict(bench, numbers=render):
            for failed, at_open, kind in product(inputs, (True, False), (TypeError, OSError)):
                error = kind('interrupted capture')
                opened.clear()
                with self.subTest(source=failed, opening=at_open, kind=kind):
                    with self.assertRaises(kind) as caught:
                        check_clip_inputs(PLAN, ENTRY, EVERYDAY, **{name: Capture(name) for name in inputs})
                    self.assertIs(error, caught.exception)
                    self.assertEqual(list(inputs)[:list(inputs).index(failed) + 1], opened)
                    render.assert_not_called()
            failed = None
            opened.clear()
            report = check_clip_inputs(PLAN, ENTRY, EVERYDAY, **{name: Capture(name) for name in inputs})
            self.assertEqual(expected, report)
            self.assertEqual(list(inputs), opened)
            render.assert_called_once()

    def test_non_iterable_evidence_names_its_source(self):
        for name in ('readings', 'playback_traces', 'stress_summaries'):
            with self.subTest(source=name), self.assertRaisesRegex(ValueError, f'^Need iterable {name}$') as caught:
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, **{name: 1})
            self.assertIsInstance(caught.exception.__cause__, TypeError)

    def test_snapshot_the_saved_plan_before_any_staged_iterator_can_replace_a_capture(self):
        rows = stress(ENTRY, 'S1', digest='b' * 64)
        source = rows[0].run
        for name in ('readings', 'playback_traces', 'stress_summaries'):
            saved = {source: 'a' * 64}
            plan = dict(PLAN, expected_stress=saved)
            evidence = dict(readings=[ENTRY[0], EVERYDAY[0]], playback_traces=(), stress_summaries=rows)

            def switch(values):
                saved[source] = 'b' * 64
                yield from values

            evidence[name] = switch(evidence[name])
            with self.subTest(iterator=name), self.assertRaises(ValueError):
                check_clip_inputs(plan, ENTRY, EVERYDAY, **evidence)
            self.assertEqual('b' * 64, saved[source])

        plan = dict(PLAN, requests=list(ORDER), expected_stress={source: 'b' * 64})

        def clear():
            plan['requests'].clear()
            plan.clear()
            yield from rows

        text = check_clip_inputs(plan, ENTRY, EVERYDAY, stress_summaries=clear())
        self.assertIn('| 16.600001 | S1 | fail |', text)

    def test_pinned_report_uses_the_collectors_own_types(self):
        root = Path(__file__).resolve().parents[1]
        sample = pinned_fixtures()
        phone = sample.STRICT
        pair = sample.battery(phone)
        evidence = dict(strict_phone=phone, battery_readings=pair, stress_summaries=sample.stress(phone, 'S'))

        def report(**changes):
            return sample.collect_clips(PLAN, 3, sample.FIXTURE, sample.ONE, sample.TWO, **(evidence | changes))

        text = report()
        self.assertIn('| firstFrameMs | 600 | 601 | 11 | fail |', text)
        self.assertIn('| standardDrain | unsettled | 24.000000 | A | unscored |', text)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | S | fail |', text)
        for mixed in (dict(strict_phone=bench['Phone'](**vars(phone))), dict(battery_readings=battery(phone=phone)),
                      dict(stress_summaries=stress(pair, 'S'))):
            with self.assertRaises(ValueError):
                report(**mixed)

        for guide in (root / 'README.md', root / 'docs/book2/devices.md'):
            content = guide.read_text()
            for name in ('collect_clips.bench', 'clip_inputs.bench', 'battery_readings', 'stress_summaries'):
                self.assertTrue(name in content, f'Missing {name} in {guide.name}')
            self.assertNotIn('still covers clips only', content)

    def test_pinned_report_matches_the_guide_on_failed_withheld_and_absent_timings(self):
        sample = pinned_fixtures()
        seeks = [[n, n, 150_000_001] for n in ORDER]
        second = sample.with_opening(sample.capture(sample.EVERYDAY, 2, 22, seeks=seeks, stepPrinted=None,
                                                    firstMovingNs=300_000_000))
        first = sample.capture(seeks=seeks[:-1] + [[ORDER[-1], None, 150_000_001]], stepNs=200_000_001)
        report = sample.collect_clips(PLAN, 3, sample.FIXTURE, first, second, strict_phone=sample.STRICT,
                                      stress_summaries=sample.stress(sample.ENTRY, 'S1'))
        entry, everyday, strict, _ = report.split('\n## ')[1:]
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | S1 | fail |', entry)
        self.assertIn('| stepBackMs | 200 | 201 | 11 | fail |', entry)
        self.assertIn('| seekMs | 150 | 151 | 22 | fail |', everyday)
        self.assertNotIn('| skipToLockMs |', entry)
        self.assertIn('| seekMs | 300 | — | — | not yet measured |', strict)
        self.assertNotIn('withheld', strict)

        guide = (Path(__file__).resolve().parents[1] / 'docs/book2/devices.md').read_text()
        excerpts = re.findall(r'```text\n(.*?)\n```', guide.partition('## How to read a paired report')[2], re.S)
        self.assertEqual(2, len(excerpts))
        selected = ('| seekMs |', '| stepBackMs |', '| wrongSeeksOf50 |', '| skipToLockMs |',
                    'Skip time withheld', 'Step back in run', '- Seek ')
        for section, excerpt in zip((entry, everyday), excerpts, strict=True):
            title, *lines = section.splitlines()
            actual = [title] + [line for line in lines if line.startswith(selected)]
            self.assertEqual(actual, excerpt.splitlines())

    def test_pinned_report_requires_all_attempts_before_either_phone_can_be_reported(self):
        sample = pinned_fixtures()
        for side, phone, alias, run in ((0, sample.ENTRY, 1, 11), (1, sample.EVERYDAY, 2, 22)):
            pair = [sample.ONE, sample.TWO]
            pair[side] = sample.capture(phone, alias, run, seeks=[[n, n, 1] for n in ORDER[:-1]])
            with self.subTest(label=phone.label), self.assertRaisesRegex(ValueError, '50 raw seek'):
                sample.collect_clips(PLAN, 3, sample.FIXTURE, *pair)

    def test_staged_report_keeps_the_original_floor_probes_with_both_clip_results(self):
        captures = {STRICT: (PROBE_DIGEST, PROBES)}

        def rows():
            captures.clear()
            yield from (ENTRY[0], EVERYDAY[0])

        report = check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT,
                                   readings=rows(), observations=captures)
        entry, everyday, strict, _ = report.split('\n## ')[1:]
        self.assertIn('| wrongSeeksOf50 | 0 | 0 | Entry | pass |', entry)
        self.assertIn('| wrongSeeksOf50 | 0 | 0 | Everyday | pass |', everyday)
        self.assertIn('| lockMs | 900 | 901 | L1 | fail |', strict)
        self.assertIn('| touchFrames | 1 | 1 | T1 | pass |', strict)
        self.assertIn('| decodeMs | 30 | 30 | D1 | pass |', strict)
        self.assertIn('| loadMs | 80 | 80 | S1 | pass |', strict)

    def test_staged_probes_reject_changed_bytes_incomplete_captures_and_shared_runs(self):
        incomplete = '81ff6fc64cec6e2bb9f8580f4836597085c7a84c2b9bbc50d04ede8b0f897924'
        for saved, raw, problem in (
            (PROBE_DIGEST, PROBES.replace(b'901', b'450'), 'digest'),
            (incomplete, PROBES.replace(b'"loadMs":80,', b''), 'all observations'),
        ):
            with self.subTest(problem=problem), self.assertRaisesRegex(ValueError, problem):
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, observations={STRICT: (saved, raw)})
        with self.assertRaisesRegex(ValueError, 'reused run ID'):
            check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, observations={STRICT: (PROBE_DIGEST, PROBES)},
                              readings=[ENTRY[0], EVERYDAY[0], *battery(standard='L1')])

    def test_one_report_keeps_the_floor_pair_and_stress_on_strict_only(self):
        pair = battery()
        rows = [pair[1], EVERYDAY[0], pair[0], ENTRY[0]]
        summaries = stress(pair, 'S3') + stress(EVERYDAY, 'S2') + stress(ENTRY, 'S1')
        report = check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, readings=iter(rows),
                                   stress_summaries=reversed(summaries))
        entry, everyday, strict, _ = report.split('\n## ')[1:]
        for section, label, run in ((entry, 'Entry', 'S1'), (everyday, 'Everyday', 'S2')):
            self.assertIn(f'| wrongSeeksOf50 | 0 | 0 | {label} | pass |', section)
            self.assertIn(f'Stress observations for run {run} ', section)
            self.assertNotIn('Battery observations', section)
            self.assertNotIn('| unscored |', section)
        self.assertTrue(strict.startswith('Strict · Neutral · Floor'))
        self.assertIn('| wrongSeeksOf50 | 0 | — | — | not yet measured |', strict)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | S3 | fail |', strict)
        self.assertIn('| standardDrain | unsettled | 24.000000 | A | unscored |', strict)
        self.assertIn('| lighterDrain | unsettled | 12.000000 | B | unscored |', strict)
        self.assertIn('| standard | A | 100 | 12000 | 900000 |', strict)
        self.assertIn('| lighter | B | 100 | 12000 | 1800000 |', strict)

    def test_strict_battery_cannot_reuse_clip_or_stress_ids_or_change_phones(self):
        summaries = stress(ENTRY, 'S1') + stress(battery(), 'S3')
        for run in ('Entry', 'Everyday', 'S1', 'S3'):
            for pair in (battery(standard=run), battery(lighter=run)):
                with self.assertRaisesRegex(ValueError, 'reused run ID'):
                    check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, stress_summaries=summaries,
                                      readings=[*pair, ENTRY[0], EVERYDAY[0]])
        for bad in (battery()[:1], battery(phone=replace(STRICT, label='Other')), [battery()[0], battery()[1]]):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, readings=[ENTRY[0], EVERYDAY[0], *bad])

    def test_strict_is_explicit_distinct_on_the_same_build_and_never_a_third_clip_phone(self):
        rows = [ENTRY[0], EVERYDAY[0]]
        with self.assertRaises(ValueError):
            check_clip_inputs(PLAN, ENTRY, EVERYDAY, readings=rows + battery())
        for phone in (False, ENTRY[0].phone, replace(STRICT, label='Everyday'), replace(STRICT, build='b' * 40)):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=phone)
        drops = replace(ENTRY[0], phone=STRICT, run='T', key='droppedPerMin', attempts=None, playback_seconds=60)
        playback = bench['PlaybackTrace'](STRICT, 'T', 1, 50, -1, 48, 1, 60, 0)
        with self.assertRaises(ValueError):
            check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=STRICT, readings=rows + [drops],
                              playback_traces=[playback])

    def test_alarm_role_does_not_imply_floor(self):
        phone = replace(STRICT, tier='Mid')
        report = check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=phone)
        self.assertIn('## Strict · Neutral · Mid', report)
        self.assertNotIn('Battery observations', report)
        with self.assertRaises(ValueError):
            check_clip_inputs(PLAN, ENTRY, EVERYDAY, strict_phone=phone,
                              readings=[ENTRY[0], EVERYDAY[0], *battery(phone=phone)])

    def test_checked_report_preserves_failed_and_unscored_stress_with_clip_misses(self):
        rows = stress(ENTRY, 'S1') + stress(EVERYDAY, 'S2')
        missed = replace(ENTRY[0], value='1')
        entry = missed, 48, ((ORDER[0], None),) + SEEKS[1:]
        report = check_clip_inputs(PLAN, entry, EVERYDAY, readings=iter([EVERYDAY[0], missed]),
                                   stress_summaries=reversed(rows))
        self.assertIn('| wrongSeeksOf50 | 0 | 1 | Entry | fail |', report)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | S1 | fail |', report)
        self.assertIn('| stressChatP95Ms | unsettled | — | — | not yet measured |', report)
        for run in ('S1', 'S2'):
            self.assertEqual(6, report.count(f'| {run} | 100 | 1 | 16600001 | 17000000 | 1234 | 0 | 8 | 1 | 5 |'))

    def test_checked_report_rejects_partial_stress_and_reused_clip_run_ids(self):
        rows = stress(ENTRY, 'S1')
        for bad in (None, rows[:-1], stress(ENTRY, ENTRY[0].run), stress(ENTRY, EVERYDAY[0].run),
                    rows + stress(EVERYDAY, 'S1'), rows + [rows[0]]):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, EVERYDAY, stress_summaries=bad)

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

    def test_verify_order_and_all_seed_bits_before_scoring(self):
        alias = (1 << 48) - 1
        self.assertEqual(list(ORDER), requests(50, alias))
        numbers = Mock(wraps=bench['numbers'])
        with patch.dict(bench, numbers=numbers):
            with self.assertRaisesRegex(ValueError, 'seeded requests'):
                check_clip_inputs(dict(PLAN, requests=ORDER[::-1]), (*ENTRY[:2], SEEKS[::-1]),
                                  (*EVERYDAY[:2], SEEKS[::-1]))
            with self.assertRaisesRegex(ValueError, 'seed does not match'):
                check_clip_inputs(PLAN, ENTRY, (replace(EVERYDAY[0], seed=alias), 48, SEEKS))
            with self.assertRaisesRegex(ValueError, 'out of order'):
                check_clip_inputs(PLAN, ENTRY, (*EVERYDAY[:2], SEEKS[::-1]))
            numbers.assert_not_called()
            check_clip_inputs(PLAN, ENTRY, EVERYDAY)
            numbers.assert_called_once()

    def test_later_playback_cannot_erase_a_missed_print_on_either_phone(self):
        for phone in (0, 1):
            for nested in (False, True):
                records = [ENTRY, EVERYDAY]
                pairs = [list(pair) for pair in SEEKS]
                pairs[0][1] = None
                records[phone] = (*records[phone][:2], pairs)

                def playback():
                    if nested:
                        pairs[0][1] = ORDER[0]
                    else:
                        pairs[0] = SEEKS[0]
                    yield from ()

                with self.subTest(phone=phone, nested=nested), self.assertRaisesRegex(ValueError, 'Raw misses'):
                    check_clip_inputs(PLAN, *records, playback_traces=playback())
                self.assertEqual(ORDER[0], pairs[0][1])
                self.assertIn('| wrongSeeksOf50 | 0 | 0 |', check_clip_inputs(PLAN, *records))

    def test_later_iterators_cannot_repair_or_invalidate_original_miss_durations(self):
        routes = ('readings', 'playback_traces', 'stress_summaries')
        for side, index, route, nested, ns in product((0, 1), (0, 24, 49), routes, (False, True), (0, 1)):
            records = [ENTRY, EVERYDAY]
            row, key, _ = records[side]
            pairs = list(SEEKS)
            pairs[index] = (ORDER[index], -1)
            events = [[r, p, 1] for r, p in pairs]
            events[index][2] = ns
            trace = bench['SeekTrace'](row.phone, row.run, 1, 50, -1, key, events)
            records[side] = replace(row, value='1', seek_trace=trace), key, pairs
            evidence = dict(readings=[r[0] for r in reversed(records)], playback_traces=(), stress_summaries=())

            def delayed(values):
                if nested:
                    events[index][2] = 1 - ns
                else:
                    events[index] = (*pairs[index], 1 - ns)
                yield from values

            evidence[route] = delayed(evidence[route])
            with self.subTest(side=side, index=index, route=route, nested=nested, ns=ns):
                if ns == 0:
                    with self.assertRaisesRegex(ValueError, 'positive signed Long'):
                        check_clip_inputs(PLAN, *records, **evidence)
                else:
                    report = check_clip_inputs(PLAN, *records, **evidence)
                    self.assertIn(f'| wrongSeeksOf50 | 0 | 1 | {row.run} | fail |', report)
                    note = f'Seek {index + 1} of 50 in run {row.run} requested {ORDER[index]}, printed -1.'
                    self.assertIn(note + ' Timing withheld.', report)
                    self.assertEqual(2, report.count('| seekMs | unsettled | — | — | not yet measured |'))
                self.assertEqual(1 - ns, events[index][2])

    def test_trace_snapshot_requires_original_readings_and_preserves_original_miss(self):
        row, key, _ = ENTRY
        pairs = ((13, None),) + SEEKS[1:]
        events = [[r, p, 7] for r, p in pairs]
        trace = bench['SeekTrace'](row.phone, row.run, 1, 50, -1, key, events)
        miss = replace(row, value='1', seek_trace=trace)
        entry = miss, key, pairs
        for rows in ([replace(miss), EVERYDAY[0]], [miss, miss, EVERYDAY[0]], [miss, replace(EVERYDAY[0])]):
            with self.assertRaisesRegex(ValueError, 'exactly once'):
                check_clip_inputs(PLAN, entry, EVERYDAY, readings=rows)

        def playback():
            events[0][1] = 13
            events[-1] = [ORDER[-1], None, 8]
            yield from ()

        report = check_clip_inputs(PLAN, entry, EVERYDAY, playback_traces=playback(), strict_phone=STRICT)
        self.assertIn('Seek 1 of 50 in run Entry requested 13, unreadable print. Timing withheld.', report)
        self.assertNotIn('Seek 50 of 50', report)
        self.assertEqual([13, 13, 7], events[0])
        self.assertIs(events, miss.seek_trace.seeks)

    def test_seek_time_binds_when_yielded_before_the_next_callback(self):
        routes = ('readings', 'playback_traces', 'stress_summaries')
        for side, route, ns, declared in product((0, 1), routes, (300_000_000, 300_000_001), ('300', '301')):
            records = [ENTRY, EVERYDAY]
            row, key, pairs = records[side]
            row = replace(row, phone=replace(row.phone, tier='Floor'))
            records[side] = row, key, pairs
            events = [[n, n, 1] for n in ORDER]
            events[-1][2] = ns
            trace = bench['SeekTrace'](row.phone, row.run, 1, 50, -1, key, events)
            timing = replace(row, key='seekMs', attempts=None, value=declared, seek_trace=trace)

            def delayed(name):
                if name == 'readings':
                    yield timing
                if name == route:
                    events[-1][2] = 600_000_001 - ns
                if name == 'readings':
                    yield from (record[0] for record in reversed(records))

            evidence = {name: delayed(name) for name in routes}
            with self.subTest(side=side, route=route, ns=ns, declared=declared):
                if (ns == 300_000_000) != (declared == '300'):
                    with self.assertRaisesRegex(ValueError, 'slowest time'):
                        check_clip_inputs(PLAN, *records, **evidence)
                else:
                    report = check_clip_inputs(PLAN, *records, **evidence)
                    verdict = 'pass' if declared == '300' else 'fail'
                    self.assertIn(f'| seekMs | 300 | {declared} | {row.run} | {verdict} |', report)
                self.assertNotEqual(ns, events[-1][2])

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

    def test_same_count_cannot_substitute_a_different_missed_frame_or_print(self):
        for record, other in ((ENTRY, EVERYDAY), (EVERYDAY, ENTRY)):
            row, key, _ = record
            pairs = ((13, 0),) + SEEKS[1:]
            events = tuple((r, p, 1) for r, p in pairs)
            trace = bench['SeekTrace'](row.phone, row.run, 1, 50, -1, key, events)
            miss = replace(row, value='1', seek_trace=trace)
            report = check_clip_inputs(PLAN, (miss, key, pairs), other)
            self.assertIn(f'Seek 1 of 50 in run {row.run} requested 13, printed 0.', report)
            numbers = Mock(wraps=bench['numbers'])
            with patch.dict(bench, numbers=numbers):
                for bad in (((13, None),) + SEEKS[1:], ((13, 1),) + SEEKS[1:], SEEKS[:-1] + ((46, 0),)):
                    with self.assertRaisesRegex(ValueError, 'disagrees with the checked pair'):
                        check_clip_inputs(PLAN, other, (miss, key, bad))
                for raw in (None, events[:-1], (None,) + events[1:], ((13, 0),) + events[1:],
                            ((13, False, 1),) + events[1:], ((13.0, 0, 1),) + events[1:]):
                    invalid = replace(miss, seek_trace=replace(trace, seeks=raw))
                    with self.assertRaises(ValueError):
                        check_clip_inputs(PLAN, (invalid, key, pairs), other)
                numbers.assert_not_called()

    def test_hidden_or_malformed_miss_count_never_reaches_scoring(self):
        unreadable = ((ORDER[0], None),) + SEEKS[1:]
        numbers = Mock(wraps=bench['numbers'])
        with patch.dict(bench, numbers=numbers):
            for count in ('0', '1e0', '01', '1.5', '1.' + '0' * 19, 'NaN', 'sNaN', 'inf', '51', '', None, 1):
                with self.subTest(count=count), self.assertRaises(ValueError):
                    check_clip_inputs(PLAN, ENTRY, (replace(EVERYDAY[0], value=count), 48, unreadable))
            numbers.assert_not_called()
            check_clip_inputs(PLAN, ENTRY, (replace(EVERYDAY[0], value='1.0'), 48, unreadable))
            numbers.assert_called_once()

    def test_reuse_phone_run_and_numeric_checks_even_without_timing_targets(self):
        for seed in (-(1 << 63), 0, (1 << 63) - 1):
            order = requests(50, seed)
            seeks = tuple(zip(order, order))
            a, b = [(replace(row, seed=seed), key, seeks) for row, key, _ in (ENTRY, EVERYDAY)]
            check_clip_inputs(dict(PLAN, seed=seed, requests=order), a, b)
        for bad in (dict(phone=ENTRY[0].phone), dict(run=ENTRY[0].run), dict(seed=True),
                    dict(frame_count=49), dict(attempts=49), dict(fixture=0)):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, (replace(EVERYDAY[0], **bad), 48, SEEKS))
        for key in (False, -1, 47, 49):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, ENTRY, (EVERYDAY[0], key, SEEKS))

    def test_issue_the_checked_pair_even_when_the_last_seek_is_unreadable(self):
        last = SEEKS[:-1] + ((ORDER[-1], None),)
        missed = replace(ENTRY[0], value='1')
        entry = missed, 48, last
        report = check_clip_inputs(PLAN, entry, EVERYDAY)
        self.assertIn('| wrongSeeksOf50 | 0 | 1 | Entry | fail |', report)
        self.assertIn('| wrongSeeksOf50 | 0 | 0 | Everyday | pass |', report)
        self.assertEqual(2, report.count('| seekMs | unsettled | — | — | not yet measured |'))
        other = EVERYDAY[0]
        for rows in ([], [missed], [other], [missed, missed, other], [ENTRY[0], other],
                     [replace(missed), other], [missed, replace(other, run='new')]):
            with self.subTest(rows=len(rows)), self.assertRaises(ValueError):
                check_clip_inputs(PLAN, entry, EVERYDAY, readings=rows)

    def test_render_one_snapshot_with_the_saved_plan_and_run(self):
        row = replace(ENTRY[0], phone=replace(ENTRY[0].phone, tier='Floor'))
        entry = row, 48, SEEKS
        common = row.phone, row.run, 1, 50, -1, 48
        play = bench['PlaybackTrace'](*common, 600_000_001, 60, 3)
        first = replace(row, key='firstFrameMs', attempts=None, value='601')
        step = replace(first, key='stepBackMs', value='200', key_frame=48, step_from=49, step_printed=48,
                       step_trace=bench['StepTrace'](*common, 49, 48, 200_000_000))
        events = tuple((n, n, 300_000_000) for n in ORDER)
        seek = replace(first, key='seekMs', value='300', seek_trace=bench['SeekTrace'](*common, events))
        pair = [EVERYDAY[0], row]
        report = check_clip_inputs(PLAN, entry, EVERYDAY, readings=iter([first, step, *pair, seek]),
                                   playback_traces=iter([play]))
        self.assertIn('| firstFrameMs | 600 | 601 | Entry | fail |', report)
        self.assertIn('| stepBackMs | 200 | 200 | Entry | pass |', report)
        self.assertIn('| seekMs | 300 | 300 | Entry | pass |', report)
        for bad in (replace(step, run='new', step_trace=replace(step.step_trace, run='new')),
                    replace(step, key_frame=47, step_from=48, step_printed=47,
                            step_trace=replace(step.step_trace, key_frame=47, step_from=48, step_printed=47)),
                    replace(seek, seek_trace=replace(seek.seek_trace, seeks=events[::-1]))):
            with self.assertRaises(ValueError):
                check_clip_inputs(PLAN, entry, EVERYDAY, readings=[*pair, bad])
