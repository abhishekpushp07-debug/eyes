"""Offline checks only. No Android process or inherited benchmark module is started."""
import ast
from dataclasses import replace
from hashlib import sha256
import json
from pathlib import Path
import os
import subprocess
import tomllib
import unittest
from unittest.mock import patch

from bench_book2 import BUDGETS, DRIVERS, OTHER, TIERS, Phone, PlaybackTrace, Reading, SeekTrace, StepTrace
from bench_book2 import STRESS_DRIVER, StressEnd, StressRun, StressSummary, claims, numbers, plan

ROOT = Path(__file__).resolve().parents[3]
REF = Path(os.environ['BOOK1_REF'])
FLOOR = Phone('budget', 'Test A', '14', 'a' * 40, '2026-02-03', 'Floor')
SAMPLE = Reading(FLOOR, 'bench-chat.sh', 'R01', 'scrollP95Ms', '16.6')
CLIP = Reading(FLOOR, 'P48.24/bench-clips.sh', 'A', 'firstFrameMs', '300', frame_count=50, fixture=1, seed=0)
ORDER = tuple((7 + 9 * i) % 50 for i in range(50))
PLAN = dict(build=FLOOR.build, fixture=1, frame_count=50, seed=0, key_frame=48, requests=ORDER)
SEEKS = tuple((n, n, 300_000_000) for n in ORDER)
TRACE = SeekTrace(FLOOR, 'A', 1, 50, 0, 48, SEEKS)
TIMING = replace(CLIP, key='seekMs', seek_trace=TRACE)
PROOF = replace(CLIP, key='wrongSeeksOf50', value='0', attempts=50)


def playback(row, ns=300_000_000, dropped=3):
    return PlaybackTrace(row.phone, row.run, row.fixture, row.frame_count, row.seed, 48, ns, 60, dropped)


def with_step(row, ns):
    trace = StepTrace(row.phone, row.run, row.fixture, row.frame_count, row.seed,
                      row.key_frame, row.step_from, row.step_printed, ns)
    return replace(row, step_trace=trace)


STEP = with_step(replace(CLIP, key='stepBackMs', value='200', key_frame=48, step_from=49, step_printed=48),
                 200_000_000)


STRESS = ('stressChatP95Ms', 'stressBoardMs', 'stressSearchMs', 'stressPapersMs', 'stressSceneMs', 'stressAudioMs')


def stress(phone=FLOOR, run_id='R02', lighter=True, delta=0, charges=(288, 545, 320, 352), digest=None):
    source = StressRun(phone, run_id, lighter)
    rows = []
    for index, key in enumerate(STRESS):
        end = StressEnd(source, key, 100, None if index == 1 else charges, _block=digest)
        scored = index == 0 and phone.tier != 'Mid'
        ns = (8_300_000 if phone.tier == 'Reference' else 16_600_000) + delta + index
        value = '%d.%06d' % divmod(ns, 1_000_000) if scored else None
        rows.append(StressSummary(source, key, 100, 1, ns, ns + 1, 100, delta <= 0 if scored else None, value, end))
    return rows


def observation(phone=FLOOR):
    values = dict(lockMs=900, touchFrames=1)
    if phone.tier == 'Floor':
        values.update(decodeMs=30, loadMs=81)
    return json.dumps(dict(label=phone.label, model=phone.model, android=phone.android, date=phone.day,
                           tier=phone.tier.lower(), revision=phone.build, **values,
                           runs={k: f'{phone.label}-{k}' for k in values})).encode()


def pin(raw):
    return sha256(raw).hexdigest(), raw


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

    def test_each_metric_belongs_to_its_reviewed_driver(self):
        # Keep the reviewed assignments independent of changes to the live schedule.
        reviewed = {
            'cold-start.sh': 'coldMs lockMs decodeMs loadMs',
            'bench-chat.sh': 'scrollP95Ms jankPercent',
            'bench-picker.sh': 'touchFrames',
            'bench-search.sh': 'typingMs',
            'bench-compare.sh': 'comparePeakBytes',
            'bench-effects.sh': 'effectsFrameMs',
            'bench-3d.sh': 'viewerLoadMs',
            'meminfo.sh': 'chatPssMb viewerPssMb returnMb',
            'P27.24/bench-recorder.sh': 'recorderLate recorderCaptionChanges recorderGrowthMb',
            'P28.24/bench-calls.sh': 'callFrames callLate ringChanges callAudioMs',
            'P31.24/bench-papers.sh': 'paperLate sharpMs firstPageMs',
            'P32.23/bench-forensics.sh': 'loupeLate loupeChanges',
            'P33.24/bench-stream.sh': 'streamLate streamChatChanges',
            'P34.23/bench-case.sh': 'caseLate caseGrowthMb',
            'P35.24/bench-season.sh': 'seasonThreadMs seasonHistoryMb',
            'P36.24/bench-art.sh': 'previewFrames pictureMs sceneFrameMs',
            'P37.24/bench-objects.sh': 'pairMb objectSwitchMs',
            'P38.24/bench-audio.sh': 'warmVoiceMs',
            'P40.24/GuidanceBenchmark': 'guidanceDeltaMs',
            'P42.24/bench-language.sh': 'languageMs',
            'P43.24/bench-delivery.sh': 'verify12MbMs deliveredOpenMs',
            'P45.24/bench-services.sh': 'servicesDeltaMs storeDrops',
            'P47.07/profiles.sh': 'profileColdMs profileFirstOpenMs',
            'P47.16/bench-stress.sh':
                'stressChatP95Ms stressBoardMs stressSearchMs stressPapersMs stressSceneMs stressAudioMs',
            'P47.19/battery.sh': 'standardDrain lighterDrain',
            'P48.24/bench-clips.sh': 'firstFrameMs seekMs stepBackMs droppedPerMin wrongSeeksOf50',
        }
        expected = {(key, driver) for driver, keys in reviewed.items() for key in keys.split()}
        self.assertEqual(expected, set(claims().items()))

    def test_no_missing_duplicate_or_unknown_claim(self):
        for bad in (DRIVERS[1:], DRIVERS + (('new', 'coldMs'),), DRIVERS + (('new', 'bogus'),),
                    DRIVERS + (('new', ''),), DRIVERS + DRIVERS[:1]):
            with self.assertRaises(ValueError):
                claims(bad)

    def test_dry_plan_and_report_refuse_a_single_changed_owner(self):
        # Keep all 59 keys and 26 drivers, the signed seed and the original timing and accuracy captures.
        changed = tuple((name, keys.replace(' seekMs ', ' ') + (' seekMs' if name == 'bench-chat.sh' else ''))
                        for name, keys in DRIVERS)
        expected = numbers([FLOOR], [TIMING, PROOF], clip_plan=PLAN)
        self.assertIn('| seekMs | 300 | 300 | A | pass |', expected)
        with self.subTest(route='explicit'), self.assertRaisesRegex(ValueError, 'owner'):
            claims(changed)
        with patch('bench_book2.DRIVERS', changed):
            with self.subTest(route='preview'), self.assertRaisesRegex(ValueError, 'owner'):
                next(plan())
            with self.subTest(route='report'), self.assertRaisesRegex(ValueError, 'owner'):
                numbers([FLOOR], [TIMING, PROOF], clip_plan=PLAN)
        self.assertEqual(expected, numbers([FLOOR], [TIMING, PROOF], clip_plan=PLAN))

    def test_dry_plan_prints_the_validated_owners_after_each_header(self):
        expected = list(plan())
        owners = {}
        for line in expected:
            if line[:2].isdigit():
                source = line.split()[1]
            elif line.startswith('  ') and ' / ' in line:
                key = line.split()[0]
                self.assertNotIn(key, owners)
                owners[key] = source
        self.assertEqual(claims(), owners)
        self.assertEqual('bench-chat.sh', owners['scrollP95Ms'])
        self.assertEqual('P47.16/bench-stress.sh', owners['stressChatP95Ms'])
        self.assertEqual('P47.19/battery.sh', owners['standardDrain'])
        self.assertEqual('P48.24/bench-clips.sh', owners['seekMs'])
        for count in (1, 2):
            changed = [list(row) for row in DRIVERS]
            with self.subTest(headers=count), patch('bench_book2.DRIVERS', changed):
                output = plan()
                prefix = [next(output) for _ in range(count)]
                changed[1][1] += ' seekMs'
                changed[-1][1] = changed[-1][1].replace(' seekMs ', ' ')
                self.assertEqual(expected, prefix + list(output))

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
        rows = stress(lite, delta=1)
        sample = replace(SAMPLE, value='16.600000000000000001')
        report = numbers([lite, mid, FLOOR], [sample], stress_summaries=reversed(rows))
        entry, ordinary, budget, other = report.split('\n## ')[1:]
        self.assertIn('| 16.600001 | R02 | fail |', entry)
        self.assertIn('| 16.600000000000000001 | R01 | fail |', budget)
        self.assertNotIn('R01', entry + ordinary + other)
        self.assertNotIn('R02', budget + ordinary + other)
        self.assertEqual(len(BUDGETS), ordinary.count('not yet measured'))
        self.assertEqual(len(OTHER), other.count('not yet measured'))

    def test_two_failed_chat_runs_cannot_supply_one_passing_pair(self):
        first = SAMPLE, replace(SAMPLE, key='jankPercent', value='2')
        second = replace(SAMPLE, run='R02', value='17'), replace(first[1], run='R02', value='1')
        for capture in (first, second):
            self.assertEqual(1, numbers([FLOOR], capture).count('| fail |'))
        for rows in ((first[0], second[1]), (second[1], first[0])):
            with self.subTest(first=rows[0].key), self.assertRaises(ValueError):
                numbers([FLOOR], iter(rows))

    def test_memory_readings_share_one_run_per_phone(self):
        ref = replace(FLOOR, label='ref', tier='Reference')
        rows = [Reading(FLOOR, 'meminfo.sh', 'M1', key, value)
                for key, value in [('chatPssMb', '180'), ('viewerPssMb', '260'), ('returnMb', '10')]]
        other = [replace(row, phone=ref, run='M2') for row in rows]
        report = numbers([FLOOR, ref], [*other, SAMPLE, *reversed(rows)])
        self.assertEqual(3, report.count('| M1 | pass |'))
        self.assertEqual(3, report.count('| M2 | pass |'))
        for i, row in enumerate(rows):
            with self.subTest(retry=row.key), self.assertRaises(ValueError):
                numbers([FLOOR], [*rows[:i], replace(row, run='M3'), *rows[i+1:]])

    def test_separate_probe_ids_even_when_scheduled_with_cold_start(self):
        raw = observation()
        cold = Reading(FLOOR, 'cold-start.sh', 'C', 'coldMs', '700')
        report = numbers([FLOOR], [cold], observations={FLOOR: pin(raw)})
        self.assertIn('| coldMs | 700 | 700 | C | pass |', report)
        self.assertIn('| loadMs | 80 | 81 | budget-loadMs | fail |', report)
        ids = (b'budget-lockMs', b'budget-decodeMs', b'budget-loadMs')
        for i, run in enumerate(ids):
            with self.subTest(cold=run), self.assertRaisesRegex(ValueError, 'reused run ID'):
                numbers([FLOOR], [replace(cold, run=run.decode())], observations={FLOOR: pin(raw)})
            for other in ids[:i]:
                with self.subTest(probes=(run, other)), self.assertRaisesRegex(ValueError, 'reused run ID'):
                    numbers([FLOOR], [], observations={FLOOR: pin(raw.replace(run, other))})

    def test_naked_probe_cannot_pass(self):
        # A 450 ms title-ready time could hide a 901 ms visible lock.
        for key, value in [('lockMs', '450'), ('decodeMs', '30'), ('loadMs', '80'), ('touchFrames', '1')]:
            with self.subTest(key=key), self.assertRaises(ValueError):
                numbers([FLOOR], [Reading(FLOOR, claims()[key], 'R1', key, value)])

    def test_observations_keep_exact_timing_and_tier_scope(self):
        ref = replace(FLOOR, label='ref', tier='Reference')
        raw = observation().replace(b'900', b'900.000000000000000001')
        captures = {FLOOR: pin(raw), ref: pin(observation(ref).replace(b'900', b'500'))}

        def phones():
            captures.clear()
            yield from (FLOOR, ref)

        report = numbers(phones(), [SAMPLE], observations=captures)
        floor_table, reference = report.split('## ref')
        self.assertIn('| lockMs | 900 | 900.000000000000000001 | budget-lockMs | fail |', floor_table)
        self.assertIn('| decodeMs | 30 | 30 | budget-decodeMs | pass |', floor_table)
        self.assertIn('| loadMs | 80 | 81 | budget-loadMs | fail |', floor_table)
        self.assertIn('| touchFrames | 1 | 1 | budget-touchFrames | pass |', floor_table)
        self.assertIn('| lockMs | 500 | 500 | ref-lockMs | pass |', reference)
        self.assertIn('| decodeMs | unsettled | — | — | not yet measured |', reference)

    def test_observations_reject_wrong_identity_or_changed_bytes_and_reused_runs(self):
        raw = observation()
        saved, _ = pin(raw)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [], observations={FLOOR: (saved, raw.replace(b'900', b'899'))})
        for field, value in dict(label='other', day='2026-02-04', tier='Mid', model='Other',
                                 android='15', build='b' * 40).items():
            phone = replace(FLOOR, **{field: value})
            with self.subTest(field=field), self.assertRaises(ValueError):
                numbers([phone], [], observations={phone: pin(raw)})
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(SAMPLE, run='budget-lockMs')], observations={FLOOR: pin(raw)})

    def test_observation_object_needs_complete_distinct_measurements(self):
        raw = observation()
        for old, new in [(b'"lockMs": 900', b'"readyMs": 450'), (b'900', b'901, "lockMs": 450'),
                         (b'900', b'true'), (b'900', b'"450"'), (b'900', b'NaN'), (b'900', b'1e1000000'),
                         (b'"loadMs": 81, ', b''), (b'"touchFrames": 1', b'"touchFrames": 0.5'),
                         (b'"budget-lockMs"', b'"R1", "lockMs": "R2"'), (b'budget-touchFrames', b'budget-lockMs')]:
            with self.subTest(change=new), self.assertRaises(ValueError):
                numbers([FLOOR], [], observations={FLOOR: pin(raw.replace(old, new))})

    def test_stress_score_needs_complete_evidence_even_for_a_pass(self):
        for tier in TIERS:
            phone = replace(FLOOR, tier=tier)
            for key in STRESS:
                for value in ('0', '-0', '0.000000', '1', '16.600000'):
                    with self.assertRaises(ValueError):
                        numbers([phone], [Reading(phone, STRESS_DRIVER, 'R02', key, value)])
            for delta in (-1, 0, 1):
                rows = stress(phone, lighter=tier == 'Lite', delta=delta)
                text = numbers([phone], [], stress_summaries=iter(rows))
                self.assertIn('run R02 (' + ('lighter' if tier == 'Lite' else 'standard') + ')', text)
                self.assertEqual(int(tier != 'Mid'), text.count(' | pass |') + text.count(' | fail |'))
                if tier != 'Mid':
                    expected = 'pass' if delta <= 0 else 'fail'
                    self.assertIn(f'| {rows[0].report_ms} | R02 | {expected} |', text)
                for row in rows:
                    if row.report_ms is None:
                        self.assertIn(f'| {row.key} | unsettled | — | — | not yet measured |', text)
                    self.assertIn(f'| {row.key} | R02 | 100 | 1 | {row.p95_ns} | {row.p99_ns} | 100 |', text)
                self.assertEqual(5, text.count('| 288 | 545 | 320 | 352 |'))
                self.assertIn('| 100 | — | — | — | — |', text)

    def test_stress_rejects_equal_sized_substitutions_and_retries(self):
        rows = stress()
        changed = stress(replace(FLOOR, tier='Mid'))
        retry = stress()
        for i, row in enumerate(rows):
            rest = rows[:i] + rows[i + 1:]
            for batch in (rest, rows + [row], rest + [changed[i]], rest + [retry[i]]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [], stress_summaries=batch)
            for stale in [changed[i], retry[i], *rest]:
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [], stress_summaries=rest + [replace(row, end=stale.end)])
            with self.assertRaises(ValueError):
                numbers([FLOOR], [], stress_summaries=rest + [replace(row, end_pss_bytes=288)])

    def test_stress_keeps_one_block_per_phone_even_when_values_match(self):
        original = stress(delta=1)

        def tagged(row, digest):
            end = StressEnd(row.run, row.key, row.end_pss_bytes, row.end.charges, _block=digest)
            return StressSummary(row.run, row.key, row.frame_count, row.p50_ns, row.p95_ns, row.p99_ns,
                                 row.end_pss_bytes, row.within_budget, row.report_ms, end)

        saved = {original[0].run: 'a' * 64}

        def report(rows, pins=saved):
            return numbers([FLOOR], [], clip_plan=dict(expected_stress=pins), stress_summaries=rows)

        pinned = [tagged(row, 'a' * 64) for row in original]
        legacy = numbers([FLOOR], [], stress_summaries=original)
        self.assertEqual(legacy, report(replace(row, end=replace(row.end)) for row in reversed(pinned)))
        chat, *rest = pinned
        other = tagged(chat, 'b' * 64)
        for bad in (other, original[0], replace(chat, end=other.end), replace(other, end=chat.end),
                    replace(other, end=replace(other.end, _block='a' * 64))):
            with self.assertRaises(ValueError):
                report([bad, *rest])
        for digest in ('', 'A' * 64, 'a' * 63, ['b']):
            with self.assertRaises(ValueError):
                report(tagged(row, digest) for row in original)

    def test_check_the_whole_saved_set_before_computing_a_score(self):
        digest = 'a' * 64
        rows = stress(run_id='F1', delta=1, digest=digest)
        source = rows[0].run
        pins = {source: digest}

        def report(batch, expected):
            return numbers([FLOOR], [], clip_plan=dict(expected_stress=expected), stress_summaries=batch)

        saved = report(rows, pins)

        def changed():
            pins.clear()
            yield from rows

        self.assertEqual(saved, report(changed(), pins))
        self.assertFalse(pins)
        pins[source] = digest
        with patch('bench_book2.Decimal', side_effect=AssertionError('scored before checking the saved set')):
            for expected in (None, [], {}, {'F1': digest}, {replace(source): digest}, {source: 'b' * 64},
                             {source: None}, {source: digest.upper()}, {source: [digest]},
                             {**pins, replace(source, run='F2'): 'b' * 64}):
                with self.subTest(expected=expected), self.assertRaises(ValueError):
                    report(rows, expected)
            for batch in ((), rows[:-1], stress()):
                with self.assertRaises(ValueError):
                    report(batch, pins)
            with self.assertRaises(ValueError):
                numbers([FLOOR], [], stress_summaries=rows)

    def test_stress_never_accepts_a_mismatched_score_or_impossible_sample(self):
        rows = stress(delta=1)
        chat, board, *rest = rows
        for changes in (dict(report_ms='16.600000'), dict(within_budget=True), dict(within_budget=0),
                        dict(frame_count=1), dict(frame_count=True), dict(frame_count=1 << 31),
                        dict(p50_ns=0), dict(p95_ns=16_600_000), dict(p99_ns=1 << 63), dict(p99_ns=1),
                        dict(end_pss_bytes=0, end=replace(chat.end, pss_bytes=0))):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [], stress_summaries=[replace(chat, **changes), board, *rest])
        for bad in (replace(board, report_ms='16.600002'), replace(board, within_budget=False)):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [], stress_summaries=[chat, bad, *rest])

    def test_stress_charge_peaks_have_independent_windows(self):
        for charges in ((0, 0, 0, 0), (0, (1 << 63) - 1, 1, 1)):
            text = numbers([FLOOR], [], stress_summaries=stress(charges=charges))
            self.assertIn('| 100 | ' + ' | '.join(map(str, charges)) + ' |', text)
        for bad in ((0,), (0, 0, False, 0), (1, 0, 1, 1), (2, 2, 1, 2), (1, 1, 1, 0),
                    (-1, 0, 0, 0), (0, 0, 0, 1 << 63)):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [], stress_summaries=stress(charges=bad))

    def test_stress_paper_peak_survives_close_with_a_visible_picture(self):
        peak = 120 * 1024 * 1024 + 1
        rows = stress(charges=(256, 288, 256, peak))
        paper, = (row for row in rows if row.key == 'stressPapersMs')
        others = [row for row in rows if row is not paper]
        original = replace(paper, end=replace(paper.end))
        text = numbers([FLOOR], [], stress_summaries=[original, *others])
        self.assertIn(f'| 100 | 256 | 288 | 256 | {peak} |', text)
        for charges in ((256, 288, 256, peak - 8), (256, 288, 256, peak - 1), None):
            copied = replace(paper.end, charges=charges)
            fresh = StressEnd(paper.run, paper.key, paper.end_pss_bytes, charges)
            for end in (copied, fresh):
                with self.subTest(charges=charges, copied=end is copied), self.assertRaises(ValueError):
                    numbers([FLOOR], [], stress_summaries=[replace(paper, end=end), *others])

    def test_stress_requires_a_distinct_run_and_valid_mode_per_phone(self):
        lite = replace(FLOOR, tier='Lite', label='Entry')
        for batch in (stress(lite, lighter=False), stress(lite, lighter=1), stress(run_id='R01'),
                      stress() + stress(lite), stress() + stress(run_id='R03'), stress(run_id='x|y')):
            with self.assertRaises(ValueError):
                numbers([FLOOR, lite], [SAMPLE], stress_summaries=batch)
        text = numbers([FLOOR, lite], [SAMPLE], stress_summaries=stress() + stress(lite, 'R03', delta=1))
        self.assertIn('| 16.600000 | R02 | pass |', text)
        self.assertIn('| 16.600001 | R03 | fail |', text)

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
        seeks, timing = PROOF, TIMING
        other = replace(FLOOR, label='other')
        for pair in ([timing, seeks], [seeks, timing]):
            self.assertIn('| seekMs | 300 | 300 | A | pass |', numbers([FLOOR], pair, clip_plan=PLAN))
        for proof in (replace(seeks, run='B'), replace(seeks, value='1'), replace(seeks, phone=other)):
            for pair in ([timing, proof], [proof, timing]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR, other], pair, clip_plan=PLAN)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [timing], clip_plan=PLAN)
        for name in ('firstFrameMs', 'seekMs', 'stepBackMs'):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [seeks, replace(CLIP, key=name, value='0')], clip_plan=PLAN)

    def test_trace_is_bound_to_phone_run_and_independent_saved_plan(self):
        for changes in (dict(phone=replace(FLOOR, label='other')), dict(run='B'), dict(fixture=True),
                        dict(frame_count=51), dict(seed=1 << 48), dict(key_frame=47), dict(key_frame=49)):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(TIMING, seek_trace=replace(TRACE, **changes)), PROOF], clip_plan=PLAN)
        for key, value in dict(build='b' * 40, fixture=True, frame_count=51, seed=False,
                               key_frame=47, requests=ORDER[::-1]).items():
            for bad in ({**PLAN, key: value}, {k: v for k, v in PLAN.items() if k != key}):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [TIMING, PROOF], clip_plan=bad)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [TIMING, PROOF])
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(TIMING, seek_trace=None), PROOF], clip_plan=PLAN)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(PROOF, seek_trace=TRACE)], clip_plan=PLAN)
        step = with_step(replace(STEP, key_frame=47, step_from=48, step_printed=47), 200_000_000)
        for batch in ([step, TIMING, PROOF], [PROOF, TIMING, step]):
            with self.assertRaises(ValueError):
                numbers([FLOOR], batch, clip_plan=PLAN)

    def test_direct_report_binds_seed_and_order_before_any_input_iterator(self):
        for field in ('seed', 'requests'):
            for route in ('phones', 'playback_traces', 'stress_summaries', 'readings'):
                for valid in (False, True):
                    saved = dict(PLAN, requests=list(ORDER))
                    evidence = dict(phones=[FLOOR], readings=[TIMING, PROOF], playback_traces=(), stress_summaries=())

                    def change():
                        if field == 'seed':
                            saved['seed'] ^= 1 << 48  # Same low bits can produce the same request order.
                        else:
                            saved['requests'].reverse()

                    def delayed(values):
                        change()
                        yield from values

                    if not valid:
                        change()
                    evidence[route] = delayed(evidence[route])
                    with self.subTest(field=field, route=route, valid=valid):
                        if valid:
                            report = numbers(clip_plan=saved, **evidence)
                            self.assertIn('| seekMs | 300 | 300 | A | pass |', report)
                        else:
                            reason = 'seed' if field == 'seed' else 'ordered request'
                            with self.assertRaisesRegex(ValueError, reason):
                                numbers(clip_plan=saved, **evidence)
                        self.assertEqual(not valid, saved['seed'] == 0 and tuple(saved['requests']) == ORDER)

    def test_incomplete_reordered_wrong_or_unreadable_seek_withholds_only_time(self):
        miss = replace(PROOF, value='1')
        self.assertIn('| wrongSeeksOf50 | 0 | 1 | A | fail |', numbers([FLOOR], [miss]))
        bad_events = [(7, None, 1), (7, 6, 1), (7, 7.0, 1), (7.0, 7, 1), (7, 7), None]
        bad_events += [(7, 7, ns) for ns in (None, True, 0, -1, 1.0, 1 << 63)]
        for events in [SEEKS[:-1], SEEKS + SEEKS[:1], SEEKS[::-1], *((e,) + SEEKS[1:] for e in bad_events)]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [PROOF, replace(TIMING, seek_trace=replace(TRACE, seeks=events))], clip_plan=PLAN)
        for order in (ORDER[:1] * 50, ORDER[:-1] + (50,), (False,) + ORDER[1:]):
            trace = replace(TRACE, seeks=tuple((n, n, 1) for n in order))
            with self.assertRaises(ValueError):
                row = replace(TIMING, value='1', seek_trace=trace)
                numbers([FLOOR], [PROOF, row], clip_plan=dict(PLAN, requests=order))

    def test_failed_seek_evidence_is_optional_but_must_match_the_run_plan_and_count(self):
        events = ((7, None, 1),) + SEEKS[1:]
        trace = replace(TRACE, seeks=events)
        miss = replace(PROOF, value='1')
        self.assertNotIn('- Seek ', numbers([FLOOR], [CLIP, miss], playback_traces=[playback(CLIP)]))
        proof = replace(miss, seek_trace=trace)
        report = numbers([FLOOR], [proof], clip_plan=PLAN)
        self.assertIn('- Seek 1 of 50 in run A requested 7, unreadable print. Timing withheld.', report)
        self.assertNotIn('Step back', report)
        for changes in (dict(phone=replace(FLOOR, label='other')), dict(run='B'), dict(fixture=True),
                        dict(seed=1), dict(key_frame=47), dict(frame_count=51), dict(seeks=SEEKS),
                        dict(seeks=events[:-1]), dict(seeks=events[::-1])):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(proof, seek_trace=replace(trace, **changes))], clip_plan=PLAN)
        for event in ((7, 1 << 31, 1), (7, False, 1), (7, 0.0, 1), (7, None, 0), (7, 1, 1 << 63)):
            with self.assertRaises(ValueError):
                bad = replace(trace, seeks=(event,) + SEEKS[1:])
                numbers([FLOOR], [replace(proof, seek_trace=bad)], clip_plan=PLAN)
        for batch in ([proof, TIMING], [TIMING, proof], [replace(proof, value='2')]):
            with self.assertRaises(ValueError):
                numbers([FLOOR], batch, clip_plan=PLAN)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [proof])

    def test_slowest_seek_rounded_up_in_integer_nanoseconds(self):
        for ns, value, status in [(1, '1', 'pass'), (300_000_001, '301', 'fail'),
                                  ((1 << 63) - 1, '9223372036855', 'fail')]:
            seeks = tuple((n, n, ns if i == 23 else 1) for i, n in enumerate(ORDER))
            timing = replace(TIMING, seek_trace=replace(TRACE, seeks=seeks))
            with self.assertRaises(ValueError):
                numbers([FLOOR], [PROOF, timing], clip_plan=PLAN)
            report = numbers([FLOOR], [PROOF, replace(timing, value=value)], clip_plan=PLAN)
            self.assertIn(f'| seekMs | 300 | {value} | A | {status} |', report)

    def test_an_absent_step_has_no_miss_and_a_missed_step_cannot_also_score(self):
        saved = playback(CLIP)
        for batch in ([CLIP], [CLIP, STEP]):
            self.assertNotIn('Step back', numbers([FLOOR], batch, playback_traces=[saved]))
        miss = replace(STEP.step_trace, step_printed=None)
        failed = replace(saved, missed_step=miss)
        self.assertIn('unreadable print', numbers([FLOOR], [CLIP], playback_traces=[failed]))
        for batch in ([CLIP, STEP], [STEP, CLIP]):
            with self.assertRaises(ValueError):
                numbers([FLOOR], batch, playback_traces=[failed])
        for change in (dict(run='B'), dict(phone=replace(FLOOR, label='other')), dict(seed=1), dict(key_frame=47),
                       dict(fixture=2), dict(frame_count=51), dict(step_from=0), dict(step_printed=48),
                       dict(step_printed=True), dict(step_ns=0), dict(step_ns=1 << 63)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                numbers([FLOOR], [CLIP], playback_traces=[replace(saved, missed_step=replace(miss, **change))])

    def test_step_back_needs_the_printed_key_frame_from_one_frame_later(self):
        step = replace(CLIP, run='T', key='stepBackMs', value='200', frame_count=90_000)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [step])
        valid = with_step(replace(step, key_frame=0, step_from=1, step_printed=0), 200_000_000)
        for bad in [replace(valid, step_from=x) for x in (0, 2, True, 1.0, None)] + [
            replace(valid, key_frame=None), replace(valid, step_printed=None), replace(valid, step_printed=1),
            replace(valid, key_frame=False), replace(valid, step_printed=False), replace(valid, key='firstFrameMs'),
            replace(valid, key_frame=-1, step_from=0, step_printed=-1),
            replace(valid, key_frame=89_999, step_from=90_000, step_printed=89_999),
        ]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [with_step(bad, 200_000_000)])
        self.assertIn('| stepBackMs | 200 | 200 | T | pass |', numbers([FLOOR], [valid]))
        edge = replace(valid, key_frame=89_998, step_from=89_999, step_printed=89_998, value='201')
        self.assertIn('| stepBackMs | 200 | 201 | T | fail |', numbers([FLOOR], [with_step(edge, 200_000_001)]))

    def test_step_time_rounds_up_before_comparing_each_budget(self):
        for tier, budget in (('Reference', 100), ('Floor', 200)):
            phone = replace(FLOOR, tier=tier)
            row = replace(STEP, phone=phone, value=str(budget))
            for ns, ms, status in [(1, 1, 'pass'), (budget * 1_000_000, budget, 'pass'),
                                   (budget * 1_000_000 + 1, budget + 1, 'fail'),
                                   ((1 << 63) - 1, 9_223_372_036_855, 'fail')]:
                sample = with_step(replace(row, value=str(ms)), ns)
                self.assertIn(f'| stepBackMs | {budget} | {ms} | A | {status} |', numbers([phone], [sample]))
                for wrong in (str(ms - 1), str(ms + 1), f'{ms}.0001'):
                    with self.assertRaises(ValueError):
                        numbers([phone], [replace(sample, value=wrong)])

    def test_step_time_needs_raw_positive_long_exclusive_to_step(self):
        for ns in (None, 0, -1, 200_000_000.0, '200000000'):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [with_step(STEP, ns)])
        for bad in (with_step(replace(STEP, value='1'), True),
                    with_step(replace(STEP, value='9223372036855'), 1 << 63),
                    replace(STEP, step_trace=None), replace(STEP, step_trace=TRACE),
                    replace(CLIP, step_trace=STEP.step_trace), replace(SAMPLE, step_trace=STEP.step_trace)):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [bad])

    def test_step_trace_binds_run_phone_fixture_and_predecessor(self):
        for rows in ([STEP, TIMING, PROOF], [PROOF, TIMING, STEP]):
            self.assertIn('| stepBackMs | 200 | 200 | A | pass |', numbers([FLOOR], rows, clip_plan=PLAN))
        other = with_step(replace(STEP, run='B'), 199_999_999)
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(STEP, step_trace=other.step_trace)])
        for change in (dict(phone=replace(FLOOR, label='other')), dict(fixture=2), dict(fixture=True),
                       dict(frame_count=51), dict(seed=1 << 48), dict(seed=False), dict(key_frame=47),
                       dict(step_from=48), dict(step_from=49.0), dict(step_printed=47), dict(step_printed=48.0)):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(STEP, step_trace=replace(STEP.step_trace, **change))])
        for plan in (dict(PLAN, build='b' * 40), dict(PLAN, seed=1 << 48), dict(PLAN, key_frame=47), {}):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [STEP], clip_plan=plan)

    def test_dropped_frames_need_one_minute_of_playback(self):
        drops = replace(CLIP, run='T', key='droppedPerMin', value='3')
        with self.assertRaises(ValueError):
            numbers([FLOOR], [drops], playback_traces=[playback(drops)])
        for seconds in (0, 59, 61, 60.0, True):
            with self.assertRaises(ValueError):
                numbers([FLOOR], [replace(drops, playback_seconds=seconds)], playback_traces=[playback(drops)])
        with self.assertRaises(ValueError):
            numbers([FLOOR], [replace(SAMPLE, playback_seconds=60)])
        for tier in TIERS:
            phone = replace(FLOOR, tier=tier)
            for value, status in [('0', 'pass'), ('3', 'pass'), ('4', 'fail')]:
                row = replace(drops, phone=phone, playback_seconds=60, value=value)
                report = numbers([phone], [row], playback_traces=[playback(row, dropped=int(value))])
                self.assertIn(f'| droppedPerMin | 3 | {value} | T | {status} |', report)

    def test_playback_cannot_combine_two_failing_runs_into_a_pass(self):
        late = replace(CLIP, run='1', value='601')
        fast = replace(CLIP, run='2', value='600')
        smooth = replace(late, key='droppedPerMin', playback_seconds=60, value='3')
        choppy = replace(smooth, run='2', value='4')
        one = playback(late, 600_000_001, 3)
        two = playback(fast, 600_000_000, 4)
        for first, drops, trace in ((late, smooth, one), (fast, choppy, two)):
            for rows in ([first, drops], [drops, first]):
                report = numbers([FLOOR], rows, playback_traces=[trace], clip_plan=PLAN)
                self.assertIn(f'| firstFrameMs | 600 | {first.value} | {trace.run} | '
                              f'{"fail" if trace == one else "pass"} |', report)
                self.assertIn(f'| droppedPerMin | 3 | {drops.value} | {trace.run} | '
                              f'{"pass" if trace == one else "fail"} |', report)
        for pair in ([fast, smooth], [replace(fast, run='1'), smooth], [fast, replace(smooth, run='2')]):
            for traces in ([], [one], [two], [one, two], [two, one]):
                for rows in (pair, pair[::-1]):
                    with self.assertRaises(ValueError):
                        numbers([FLOOR], rows, playback_traces=traces)

    def test_clip_rows_cannot_hide_two_failures_by_splitting_one_phone_across_runs(self):
        late = replace(CLIP, value='601')
        fast = replace(CLIP, run='B', value='600')
        slow = with_step(replace(STEP, run='B', value='201'), 200_000_001)
        one, two = playback(late, 600_000_001), playback(fast, 600_000_000)
        for first, step, trace in ((late, STEP, one), (fast, slow, two)):
            report = numbers([FLOOR], [first, step], clip_plan=PLAN, playback_traces=[trace])
            self.assertEqual(1, report.count(' | fail |'))
        for rows, traces in (([fast, STEP], [two]), ([fast, PROOF], [two]),
                             ([slow, TIMING, PROOF], []), ([slow, PROOF], [])):
            for order in (rows, rows[::-1]):
                with self.subTest(keys=[r.key for r in order]), self.assertRaises(ValueError):
                    numbers([FLOOR], order, clip_plan=PLAN, playback_traces=traces)

    def test_raw_playback_identity_and_plan_must_agree_for_either_metric(self):
        saved = playback(CLIP)
        drops = replace(CLIP, key='droppedPerMin', playback_seconds=60, value='3')
        for row in (CLIP, drops):
            for change in (dict(phone=replace(FLOOR, day='2026-02-04')), dict(run='B'), dict(fixture=True),
                           dict(frame_count=51), dict(seed=False), dict(seed=1 << 48), dict(key_frame=49)):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [row], playback_traces=[replace(saved, **change)])
            for plan in (dict(PLAN, key_frame=47), dict(PLAN, fixture=2), dict(PLAN, seed=False), {}):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [row], playback_traces=[saved], clip_plan=plan)
            for traces in (None, [], [None], [TRACE], [saved, saved]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], [row], playback_traces=traces)
            for rows in ([row, STEP], [STEP, row]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR], rows, playback_traces=[replace(saved, key_frame=47)])
        with self.assertRaises(ValueError):
            numbers([FLOOR], [SAMPLE], playback_traces=[saved])

    def test_raw_playback_keeps_both_measurements_even_for_a_single_row(self):
        drops = replace(CLIP, key='droppedPerMin', playback_seconds=60, value='3')
        for field, bad in (('first_moving_ns', (None, True, 300_000_000.0, 0, -1, 1 << 63)),
                           ('playback_seconds', (None, True, 60.0, 59, 61)),
                           ('dropped', (None, True, 3.0, -1, 1 << 31))):
            for value in bad:
                trace = replace(playback(CLIP), **{field: value})
                for row in (CLIP, drops):
                    with self.assertRaises(ValueError):
                        numbers([FLOOR], [row], playback_traces=[trace])
        for ns, ms in ((1, '1'), ((1 << 63) - 1, '9223372036855')):
            rows = [replace(CLIP, value=ms), replace(drops, value='2147483647')]
            report = numbers([FLOOR], rows, playback_traces=[playback(CLIP, ns, (1 << 31) - 1)])
            self.assertIn(f'| firstFrameMs | 600 | {ms} | A |', report)
            self.assertIn('| droppedPerMin | 3 | 2147483647 | A | fail |', report)

    def test_playback_preserves_two_phones_and_reference_rounding(self):
        other = replace(FLOOR, label='other', tier='Reference')
        late = replace(CLIP, phone=other, run='B', value='301')
        traces = [playback(late, 300_000_001), playback(CLIP)]
        report = numbers([FLOOR, other], [CLIP, late], playback_traces=traces, clip_plan=PLAN)
        self.assertIn('| firstFrameMs | 600 | 300 | A | pass |', report)
        self.assertIn('| firstFrameMs | 300 | 301 | B | fail |', report)
        with self.assertRaises(ValueError):
            numbers([FLOOR, other], [CLIP, replace(late, value='300')], playback_traces=traces)

    def test_clip_observations_use_the_same_bounded_fixture(self):
        step = with_step(replace(STEP, run='T'), 200_000_000)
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
                    numbers([FLOOR, other], pair, playback_traces=[playback(mismatch)])
        correct = replace(first, frame_count=50)
        self.assertIn('| firstFrameMs | 300 | 300 | R | pass |',
                      numbers([FLOOR, other], [step, correct], playback_traces=[playback(correct)]))

    def test_clip_comparison_requires_the_same_build_and_key_frame(self):
        entry = with_step(replace(STEP, run='T', value='150', key_frame=0, step_from=1, step_printed=0), 150_000_000)
        phone = replace(FLOOR, label='other', tier='Reference')
        second = with_step(replace(entry, phone=phone, run='R'), 150_000_000)
        report = numbers([FLOOR, phone], [entry, second])
        self.assertIn('| stepBackMs | 200 | 150 | T | pass |', report)
        self.assertIn('| stepBackMs | 100 | 150 | R | fail |', report)
        older = replace(phone, build='b' * 40)
        wrong_build = replace(CLIP, phone=older, run='R', key='droppedPerMin', value='0', playback_seconds=60)
        for other in (wrong_build, with_step(replace(second, key_frame=1, step_from=2, step_printed=1), 150_000_000)):
            traces = [replace(playback(other, dropped=0), key_frame=0)] if other == wrong_build else []
            for pair in ([entry, other], [other, entry]):
                with self.assertRaises(ValueError):
                    numbers([FLOOR, other.phone], pair, playback_traces=traces)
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
                args = {}
                if row.key in ('firstFrameMs', 'droppedPerMin'):
                    args['playback_traces'] = [playback(row, (limit or 1) * 1_000_000)]
                if support:
                    events = tuple((n, n, (limit or 1) * 1_000_000) for n in ORDER)
                    row = replace(row, seek_trace=replace(TRACE, phone=phone, run='R', seeks=events))
                    args['clip_plan'] = PLAN
                if row.key == 'stepBackMs':
                    row = with_step(row, (limit or 1) * 1_000_000)
                if limit is None:
                    with self.assertRaises(ValueError):
                        numbers([phone], [row, *support], **args)
                    continue
                edge = replace(row, value=str(limit))
                report = numbers([phone], [edge, *support], **args)
                self.assertIn(f'| {row.key} | {limit} | {limit} | R | pass |', report)
                for count in (None, 49, 90_001, 50.0, True):
                    with self.assertRaises(ValueError):
                        numbers([phone], [replace(edge, frame_count=count), *support], **args)
                for bad in (replace(edge, fixture=None), replace(edge, seed=None)):
                    with self.assertRaises(ValueError):
                        numbers([phone], [bad, *support], **args)

    def test_clip_fixture_and_seed_must_match_within_run_and_across_phones(self):
        proof = replace(CLIP, key='wrongSeeksOf50', value='0', attempts=50)
        phone = replace(FLOOR, label='other', tier='Reference')
        for row in (TIMING, CLIP, replace(CLIP, phone=phone, run='C')):
            for other in (replace(row, fixture=2), replace(row, seed=1), replace(row, seed=1 << 48)):
                traces = [playback(other)] if row.key == 'firstFrameMs' else []
                for pair in ([proof, other], [other, proof]):
                    with self.assertRaises(ValueError):
                        numbers([FLOOR, phone], pair, clip_plan=PLAN, playback_traces=traces)
            traces = [playback(row)] if row.key == 'firstFrameMs' else []
            report = numbers([FLOOR, phone], [proof, row], clip_plan=PLAN, playback_traces=traces)
            self.assertIn(f'| 300 | {row.run} | pass |', report)

    def test_clip_alias_and_signed_seed_bounds_are_exclusive_to_clips(self):
        for fixture in (1, 2_147_483_647):
            for seed in (-(1 << 63), -1, 0, (1 << 63) - 1):
                row = replace(CLIP, fixture=fixture, seed=seed)
                self.assertIn('| 300 | A | pass |', numbers([FLOOR], [row], playback_traces=[playback(row)]))
        invalid = [replace(CLIP, fixture=x) for x in (True, 1.0, '1', -1, 0, 1 << 31)]
        invalid += [replace(CLIP, seed=x) for x in (False, 0.0, '0', -(1 << 63) - 1, 1 << 63)]
        for bad in [*invalid, replace(SAMPLE, fixture=1), replace(SAMPLE, seed=0)]:
            with self.assertRaises(ValueError):
                numbers([FLOOR], [bad], playback_traces=[playback(bad)] if bad in invalid else [])
