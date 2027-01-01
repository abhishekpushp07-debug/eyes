"""Synthetic capture projections. All identities and digests are test data."""
from dataclasses import replace
from hashlib import sha256
import json
from pathlib import Path
import runpy
import unittest

from collect_clips import Binding, Phone, bench, collect_clips

ORDER = (13, 7, 29, 26, 44, 23, 27, 34, 39, 14, 18, 19, 17, 6, 36, 25, 35, 22, 16, 20, 37, 30, 41,
         43, 38, 15, 10, 1, 21, 8, 0, 9, 48, 4, 3, 24, 49, 28, 31, 47, 2, 5, 42, 11, 33, 12, 40, 45, 32, 46)
PLAN = dict(build='a' * 40, fixture=1, frame_count=50, seed=-1, key_frame=48, requests=ORDER)
FIXTURE = 'b' * 64
ENTRY = Phone('Entry', 'Neutral', '14', PLAN['build'], '2026-12-31', 'Floor')
EVERYDAY = replace(ENTRY, label='Everyday', tier='Reference')
DIAGNOSTICS = dict(beforePssKiB=500, openPssKiB=900, closedPssKiB=498, playAndStepSeconds=600,
                   startChargePermille=850, endChargePermille=842, startDeciC=260, peakDeciC=292,
                   coldToFilmNs=502_000_000, skipToLockNs=20_000_001)


def capture(phone=ENTRY, phone_id=1, run=11, **changes):
    data = dict(phone=phone_id, run=run, build=3, tier=phone.tier, label=phone.label, model=phone.model,
                android=phone.android, day=phone.day, revision=phone.build, fixture_sha256=FIXTURE,
                fixture=1, frame_count=50, seed=-1, key_frame=48, firstMovingNs=600_000_001,
                playbackSeconds=60, dropped=3, stepFrom=49, stepPrinted=48, stepNs=200_000_000,
                seeks=[[n, n, 150_000_000] for n in ORDER], **DIAGNOSTICS)
    data.update(changes)
    raw = json.dumps(data).encode()
    return Binding(phone, phone_id, run, sha256(raw).hexdigest()), raw


ONE = capture()
TWO = capture(EVERYDAY, 2, 22, firstMovingNs=300_000_000, stepNs=100_000_000)


def repin(raw, binding=ONE[0]):
    return replace(binding, capture_sha256=sha256(raw).hexdigest()), raw


def with_opening(pair, **changes):
    from collect_clips import Opening
    binding, raw = pair
    opening = Opening(binding.phone_id, binding.run, 3, False, 502_000_000,
                      'BEGIN_EPISODE', 512_000_000, 522_000_001)
    return replace(binding, opening=replace(opening, **changes)), raw


class CaptureTest(unittest.TestCase):
    def test_without_opening_keep_failures_and_withhold_only_the_unverified_time(self):
        report = collect_clips(PLAN, 3, FIXTURE, ONE, TWO)
        self.assertIn('| firstFrameMs | 600 | 601 | 11 | fail |', report)
        self.assertIn('| coldToFilmMs | — | 502 | 22 | unscored |', report)
        self.assertNotIn('| skipToLockMs |', report)
        self.assertEqual(2, report.count('Skip time withheld'))

    def test_skip_evidence_is_per_launch_and_checks_nanoseconds_before_rounding(self):
        report = collect_clips(PLAN, 3, FIXTURE, with_opening(ONE), TWO)
        self.assertIn('| skipToLockMs | — | 21 | 11 | unscored |', report)
        self.assertNotIn('| skipToLockMs | — | 21 | 22 | unscored |', report)
        for changes in (dict(phone=2), dict(phone=True), dict(run=12), dict(run=11.0), dict(build=4),
                        dict(replay=True), dict(replay=0), dict(exit='RETURN_TO_TITLE'), dict(exit=None),
                        dict(skipAtNs=None), dict(exitAtNs=None), dict(lockAtNs=None),
                        dict(skipAtNs=501_999_999, lockAtNs=522_000_000), dict(exitAtNs=501_999_999),
                        dict(exitAtNs=522_000_002), dict(exitAtNs=512_000_000.0), dict(lockAtNs=522_000_002),
                        dict(lockAtNs=1 << 63)):
            with self.subTest(changes=changes), self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, with_opening(ONE, **changes), with_opening(TWO))
        with self.assertRaises(ValueError):
            collect_clips(PLAN, 3, FIXTURE, with_opening(ONE), with_opening(capture(EVERYDAY, 2, 22,
                                                                                  skipToLockNs=20_000_002)))

    def test_diagnostics_cannot_mask_missing_playback_or_follow_a_retry(self):
        # Inspect the staged records at the boundary used by the pinned collector.
        from unittest.mock import patch
        from collect_clips import checked

        with patch.dict(checked, check_clip_inputs=lambda *args, **kw: kw):
            staged = collect_clips(PLAN, 3, FIXTURE, with_opening(capture(dropped=4)),
                                   with_opening(capture(EVERYDAY, 2, 22, dropped=0)))
            retry = collect_clips(PLAN, 3, FIXTURE, capture(run=12, dropped=4), TWO)['playback_traces'][0]
        render = checked['bench']['numbers']
        traces = staged['playback_traces']
        rows = staged['readings']

        def report(batch, saved):
            return render([ENTRY, EVERYDAY], iter(batch), clip_plan=PLAN, playback_traces=iter(saved))

        text = report(rows[::-1], traces[::-1])
        self.assertIn('| droppedPerMin | 3 | 4 | 11 | fail |', text)
        self.assertIn('| droppedPerMin | 3 | 0 | 22 | pass |', text)
        self.assertEqual(12, text.count(' | unscored |'))
        for phone in (ENTRY, EVERYDAY):
            for key in ('firstFrameMs', 'droppedPerMin'):
                subset = [r for r in rows if (r.phone, r.key) != (phone, key)]
                with self.subTest(phone=phone.label, key=key), self.assertRaises(ValueError):
                    report(subset, traces)
        one, two = traces
        for other in (replace(one, diagnostics=two.diagnostics), replace(one, diagnostics=retry.diagnostics),
                      replace(one, first_moving_ns=600_000_002)):
            with self.subTest(run=other.run), self.assertRaises(ValueError):
                report(rows, [other, two])

    def test_same_miss_count_retains_which_seek_failed_on_each_run(self):
        a, b = (json.loads(raw)['seeks'] for _, raw in (ONE, TWO))
        a[0] = [13, 0, 912_345_678]
        a[-1][1] = None
        b[0][1] = None
        b[-1][1] = -(1 << 31)
        first = capture(seeks=a)
        second = capture(replace(EVERYDAY, tier='Mid'), 2, 22, seeks=b, stepPrinted=None)
        report = collect_clips(PLAN, 3, FIXTURE, first, second)
        entry, everyday, _ = report.split('\n## ')[1:]
        for section, run, budget, start, end in (
                (entry, 11, '300', 'printed 0', 'unreadable print'),
                (everyday, 22, 'unsettled', 'unreadable print', 'printed -2147483648')):
            self.assertIn(f'| wrongSeeksOf50 | 0 | 2 | {run} | fail |', section)
            self.assertIn(f'| seekMs | {budget} | — | — | not yet measured |', section)
            self.assertEqual([f'- Seek 1 of 50 in run {run} requested 13, {start}. Timing withheld.',
                              f'- Seek 50 of 50 in run {run} requested 46, {end}. Timing withheld.'],
                             [s for s in section.splitlines() if s.startswith('- Seek ')])
        self.assertNotIn('Step back', entry)
        self.assertIn('Step back in run 22 from frame 49 expected 48, unreadable print.', everyday)
        self.assertNotIn('913', report)
        self.assertNotIn('912345678', report)
        a[0][1] = None
        changed = capture(seeks=a)
        self.assertNotEqual(report, collect_clips(PLAN, 3, FIXTURE, changed, second))
        with self.assertRaisesRegex(ValueError, 'digest'):
            collect_clips(PLAN, 3, FIXTURE, (first[0], changed[1]), second)
        with self.assertRaisesRegex(ValueError, '50 raw'):
            collect_clips(PLAN, 3, FIXTURE, capture(seeks=a[:-1]), second)

    def test_failed_steps_preserve_prints_without_a_time_or_score_on_any_tier(self):
        for tier, budget in (('Lite', 'unsettled'), ('Floor', '200'), ('Mid', 'unsettled'), ('Reference', '100')):
            for end in (None, 0, 47, 49, -(1 << 31), (1 << 31) - 1):
                with self.subTest(tier=tier, end=end):
                    bad = capture(replace(ENTRY, tier=tier), stepPrinted=end, stepNs=987_654_321)
                    report = collect_clips(PLAN, 3, FIXTURE, bad, TWO)
                    first, second, _ = report.split('\n## ')[1:]
                    result = 'unreadable print' if end is None else f'printed {end}'
                    note = f'Step back in run 11 from frame 49 expected 48, {result}. Timing withheld.'
                    self.assertIn(note, first.splitlines())
                    self.assertEqual(1, report.count('Step back'))
                    self.assertIn(f'| stepBackMs | {budget} | — | — | not yet measured |', first)
                    self.assertNotIn('988', report)
                    self.assertNotIn('987654321', report)
                    self.assertIn('| stepBackMs | 100 | 100 | 22 | pass |', second)
                    self.assertEqual(5, second.count(' | pass |'))

    def test_two_distinct_misses_keep_their_own_runs_and_require_valid_raw_data(self):
        wrong = capture(stepPrinted=47)
        unreadable = capture(EVERYDAY, 2, 22, stepPrinted=None, firstMovingNs=300_000_000)
        report = collect_clips(PLAN, 3, FIXTURE, wrong, unreadable)
        self.assertEqual(2, report.count('Timing withheld.'))
        self.assertIn('run 11 from frame 49 expected 48, printed 47.', report)
        self.assertIn('run 22 from frame 49 expected 48, unreadable print.', report)
        self.assertEqual((1, 7), (report.count(' | fail |'), report.count(' | pass |')))
        with self.assertRaisesRegex(ValueError, 'digest'):
            collect_clips(PLAN, 3, FIXTURE, (wrong[0], capture(stepPrinted=None)[1]), TWO)
        for bad in (dict(stepPrinted=1 << 31), dict(stepPrinted=False), dict(stepPrinted=47.0),
                    dict(stepPrinted=None, stepNs=0), dict(stepPrinted=47, stepFrom=48)):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, capture(**bad), TWO)

    def test_signed_diagnostics_belong_to_their_phone_and_never_score(self):
        other = capture(EVERYDAY, 2, 22, beforePssKiB=(1 << 63) - 1, openPssKiB=1, closedPssKiB=(1 << 63) - 1,
                        startChargePermille=1000, endChargePermille=0, startDeciC=-(1 << 31), peakDeciC=(1 << 31) - 1,
                        coldToFilmNs=(1 << 63) - 2, skipToLockNs=1, stepPrinted=None)
        end = (1 << 63) - 1
        other = with_opening(other, skipAtNs=end - 1, exitAtNs=end, lockAtNs=end)
        first, second, _ = collect_clips(PLAN, 3, FIXTURE, with_opening(ONE), other).split('\n## ')[1:]
        keys = ('openDeltaKiB', 'closedDeltaKiB', 'chargeDropPermille', 'peakRiseDeciC', 'coldToFilmMs', 'skipToLockMs')
        for section, run, values in ((first, 11, (400, -2, 8, 32, 502, 21)),
                                     (second, 22, (2 - (1 << 63), 0, 1000, 4294967295, 9223372036855, 1))):
            expected = [f'| {k} | — | {v} | {run} | unscored |' for k, v in zip(keys, values, strict=True)]
            self.assertEqual(expected, [line for line in section.splitlines() if 'unscored' in line])
        self.assertIn('| stepBackMs | 100 | — | — | not yet measured |', second)

    def test_projection_and_any_unpinned_diagnostic_change_are_refused(self):
        data = json.loads(ONE[1])
        for field in DIAGNOSTICS:
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, 'digest'):
                raw = json.dumps(data | {field: data[field] + 1}).encode()
                collect_clips(PLAN, 3, FIXTURE, (ONE[0], raw), TWO)
        projection = json.dumps({k: v for k, v in data.items() if k not in DIAGNOSTICS}).encode()
        with self.assertRaisesRegex(ValueError, 'complete'):
            collect_clips(PLAN, 3, FIXTURE, repin(projection), TWO)

    def test_pinned_diagnostics_must_satisfy_run_bounds_even_without_timing_targets(self):
        mid = replace(EVERYDAY, tier='Mid')
        for field, value in dict(beforePssKiB=0, openPssKiB=1 << 63, closedPssKiB=-1, playAndStepSeconds=599,
                                 startChargePermille=1001, endChargePermille=851, startDeciC=-(1 << 31) - 1,
                                 peakDeciC=1 << 31, coldToFilmNs=0, skipToLockNs=1 << 63).items():
            for bad in (value, float(DIAGNOSTICS[field]), False):
                with self.subTest(field=field, bad=bad), self.assertRaises(ValueError):
                    collect_clips(PLAN, 3, FIXTURE, ONE, capture(mid, 2, 22, **{field: bad}))
        for bad in (dict(peakDeciC=259), dict(endChargePermille=-1), dict(playAndStepSeconds=601)):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, ONE, capture(mid, 2, 22, **bad))

    def test_relabelled_playback_cannot_erase_both_failures(self):
        retry = capture(run=12, firstMovingNs=600_000_000, stepNs=200_000_001)
        for pair, failed in ((ONE, '| firstFrameMs | 600 | 601 | 11 | fail |'),
                             (retry, '| stepBackMs | 200 | 201 | 12 | fail |')):
            report = collect_clips(PLAN, 3, FIXTURE, pair, TWO)
            self.assertIn(failed, report)
            self.assertEqual((1, 9), (report.count(' | fail |'), report.count(' | pass |')))
        mixed = ONE[1].replace(b'600000001', b'600000000')
        for raw in (mixed, retry[1], TWO[1], ONE[1] + b' '):
            with self.assertRaisesRegex(ValueError, 'digest'):
                collect_clips(PLAN, 3, FIXTURE, (ONE[0], raw), TWO)

    def test_even_rehashed_capture_cannot_reassign_an_identity(self):
        for key, change in dict(phone=7, run=12, build=2, tier='Mid', model='Other', android='15', label='Other',
                                day='2026-12-30', revision='f' * 40, fixture=2, fixture_sha256='f' * 64,
                                frame_count=51, seed=(1 << 48) - 1, key_frame=47).items():
            raw = json.dumps(dict(json.loads(ONE[1]), **{key: change})).encode()
            with self.subTest(key=key), self.assertRaisesRegex(ValueError, key):
                collect_clips(PLAN, 3, FIXTURE, repin(raw), TWO)
        for bad in (capture(EVERYDAY, 1, 22), capture(EVERYDAY, 2, 11), capture(EVERYDAY, True, 22),
                    capture(EVERYDAY, 2, 1 << 31), capture(EVERYDAY, 2, 0), capture(ENTRY, 2, 22)):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, ONE, bad)

    def test_unreadable_frames_and_overruns_survive_projection(self):
        seeks = json.loads(ONE[1])['seeks']
        seeks[-1][1] = None
        seeks[1][1] = 0
        bad = capture(seeks=seeks, stepPrinted=None, dropped=4)
        report = collect_clips(PLAN, 3, FIXTURE, bad, TWO)
        self.assertIn('| wrongSeeksOf50 | 0 | 2 | 11 | fail |', report)
        self.assertIn('| droppedPerMin | 3 | 4 | 11 | fail |', report)
        self.assertIn('| seekMs | 300 | — | — | not yet measured |', report)
        self.assertIn('| stepBackMs | 200 | — | — | not yet measured |', report)
        self.assertIn('| seekMs | 150 | 150 | 22 | pass |', report)
        self.assertEqual(3, report.count(' | fail |'))

    def test_unscored_tiers_still_validate_raw_times_order_and_counts(self):
        lite = capture(replace(ENTRY, tier='Lite'))
        mid = capture(replace(EVERYDAY, tier='Mid'), 2, 22)
        report = collect_clips(PLAN, 3, FIXTURE, with_opening(lite), with_opening(mid))
        self.assertEqual(4, report.count(' | pass |'))
        self.assertEqual(18, report.count(' | unscored |'))
        for key, value in (('firstFrameMs', 601), ('seekMs', 150), ('stepBackMs', 200)):
            for run in (11, 22):
                self.assertIn(f'| {key} | unsettled | {value} | {run} | unscored |', report)
        seeks = json.loads(lite[1])['seeks']
        missed = seeks[:-1] + [[46, None, 1]]
        report = collect_clips(PLAN, 3, FIXTURE, capture(lite[0].phone, seeks=missed, stepPrinted=None), mid)
        self.assertIn('| wrongSeeksOf50 | 0 | 1 | 11 | fail |', report)
        for key in ('seekMs', 'stepBackMs'):
            self.assertIn(f'| {key} | unsettled | — | — | not yet measured |', report)
        for changes in (dict(firstMovingNs=0), dict(stepNs=1 << 63), dict(stepFrom=48), dict(stepPrinted=False),
                        dict(playbackSeconds=59), dict(dropped=False), dict(seeks=seeks[:-1]),
                        dict(seeks=seeks[::-1]), dict(seeks=seeks[:-1] + [[46, None, 0]])):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, capture(lite[0].phone, **changes), mid)
        with self.assertRaisesRegex(ValueError, 'seeded requests'):
            collect_clips(dict(PLAN, requests=ORDER[::-1]), 3, FIXTURE, lite, mid)

    def test_reject_ambiguous_bytes_shapes_and_weak_aliases(self):
        for raw in (b'\xff', b'[]', b'{}', b'{"run": 1, ' + ONE[1][1:], b'{"x": 2, ' + ONE[1][1:],
                    ONE[1].replace(b'"phone": 1', b'"phone": true'), ONE[1].replace(b'600000001', b'NaN')):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, repin(raw), TWO)
        for build, fixture in ((True, FIXTURE), (1 << 31, FIXTURE), (3, 'x' * 64), (3, 'f' * 64)):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, build, fixture, ONE, TWO)


STRICT = replace(ENTRY, label='Strict')


def battery(phone=STRICT, standard='A', lighter='B'):
    first = bench['BatterySample']('standard', phone, standard, 100, True, True, True, 2, 12000, 900000)
    pair = first, replace(first, mode='lighter', run=lighter, screen_ms=1800000)
    return [bench['Reading'](phone, bench['BATTERY_DRIVER'], s.run, s.mode + 'Drain', value,
                             battery_pair=pair, screen_ms=s.screen_ms)
            for s, value in zip(pair, ('24.000000', '12.000000'), strict=True)]


def stress(phone, run_id, *, passing_chat=False):
    source = bench['StressRun'](phone, run_id, phone.tier == 'Lite')
    rows = []
    for key, driver in bench['claims']().items():
        if driver == bench['STRESS_DRIVER']:
            scored = key == 'stressChatP95Ms' and phone.tier != 'Mid'
            end = bench['StressEnd'](source, key, 1234)
            ns, ms = (16_599_999, '16.599999') if scored and passing_chat else (16_600_001, '16.600001')
            rows.append(bench['StressSummary'](source, key, 100, 1, ns, 17_000_000, 1234,
                                               passing_chat if scored else None, ms if scored else None, end))
    return rows


class CombinedCaptureTest(unittest.TestCase):
    def test_interrupted_battery_keeps_the_original_error_before_stress_or_render(self):
        from unittest.mock import Mock, patch

        pair = battery()
        render = Mock(wraps=bench['numbers'])
        later = Mock(return_value=stress(STRICT, 'S'))

        def interrupted():
            yield from pair[:count]
            raise error

        def summaries():
            yield from later()

        with patch.dict(bench, numbers=render):
            for count in (0, 1, 2):
                error = TypeError('battery capture interrupted')
                with self.subTest(rows=count):
                    with self.assertRaises(TypeError) as caught:
                        collect_clips(PLAN, 3, FIXTURE, ONE, TWO, strict_phone=STRICT,
                                      battery_readings=interrupted(), stress_summaries=summaries())
                    self.assertIs(error, caught.exception)
                    later.assert_not_called()
                    render.assert_not_called()
            report = collect_clips(PLAN, 3, FIXTURE, ONE, TWO, strict_phone=STRICT,
                                   battery_readings=iter(pair), stress_summaries=summaries())
            self.assertIn('| firstFrameMs | 600 | 601 | 11 | fail |', report)
            self.assertIn('| lighterDrain | unsettled | 12.000000 | B | unscored |', report)
            later.assert_called_once()
            render.assert_called_once()

    def saved_stress(self):
        reader = Path(__file__).resolve().parents[4] / 'P47.16/verification/stress_inputs.py'
        raw = (b'Entry\tNeutral\t14\taaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\t2026-12-31\tFloor\tF1\tfalse\n'
               b'stressAudioMs 20 300 16600006 9223372036854775807 305 null null stressAudioMs 305 6,80,7,18\n'
               b'stressSceneMs 20 300 16600005 9223372036854775807 304 null null stressSceneMs 304 6,80,7,18\n'
               b'stressPapersMs 20 300 16600004 9223372036854775807 303 null null stressPapersMs 303 '
               b'256,288,256,125829121\n'
               b'stressSearchMs 20 300 16600003 9223372036854775807 302 null null stressSearchMs 302 null\n'
               b'stressBoardMs 20 300 16600002 9223372036854775807 301 null null stressBoardMs 301 0,0,0,0\n'
               b'stressChatP95Ms 20 300 16600001 9223372036854775807 300 false 16.600001 stressChatP95Ms 300 6,80,7,18')
        pin = '69c9ee2d2b4647c276e7f004db82acf7d3430e37f4031f113ece3c86b207b984'
        source = bench['StressRun'](ENTRY, 'F1', False)
        return runpy.run_path(str(reader))['read_stress'], source, pin, raw

    def test_pinned_stress_timings_survive_a_coordinated_score_change(self):
        read, source, pin, raw = self.saved_stress()
        *rest, chat = read(source, pin, raw)
        plan = dict(PLAN, expected_stress={source: pin})

        def report(row):
            return collect_clips(plan, 3, FIXTURE, ONE, TWO, stress_summaries=(*rest, row))

        text = report(replace(chat, end=replace(chat.end)))
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | F1 | fail |', text)
        self.assertIn('| 303 | 256 | 288 | 256 | 125829121 |', text)
        passed = replace(chat, p95_ns=16_600_000, within_budget=True, report_ms='16.600000')
        rebuilt = type(chat)(source, chat.key, 20, 300, 16_600_000, chat.p99_ns, 300, True, '16.600000', chat.end)
        fresh = type(chat.end)(source, chat.key, 300, chat.end.charges)
        for bad in (passed, rebuilt, replace(passed, end=fresh), replace(chat, frame_count=21),
                    replace(chat, p50_ns=301), replace(chat, p99_ns=chat.p99_ns - 1)):
            with self.subTest(row=bad), self.assertRaises(ValueError):
                report(bad)

    def test_whole_capture_cannot_replace_the_failure_or_change_the_saved_plan_during_collection(self):
        read, source, pin, raw = self.saved_stress()
        other = (raw.replace(b'16600001 ', b'16600000 ').replace(b'false 16.600001', b'true 16.600000')
                 .replace(b'16600004 ', b'16600003 '))
        alternate = 'ca7e5d1acb1a3af17c6548073e2eb24ea0759f770906db42233b8c87e95eab73'
        a = read(source, pin, raw)
        b = read(source, alternate, other)
        saved = {source: pin}

        def report(rows, expected=saved):
            plan = dict(PLAN, expected_stress=expected)
            return collect_clips(plan, 3, FIXTURE, ONE, TWO, stress_summaries=rows)

        self.assertIn('| 16.600001 | F1 | fail |', report(a))
        self.assertIn('| 16.600000 | F1 | pass |', report(reversed(b), {source: alternate}))
        for rows in (b, (), stress(ENTRY, 'F1')):
            with self.subTest(count=len(rows)), self.assertRaises(ValueError):
                report(rows)

        def switched():
            saved[source] = alternate
            yield from b

        with self.assertRaises(ValueError):
            report(switched())
        self.assertEqual(saved[source], alternate)
        with self.assertRaises(ValueError):
            collect_clips(PLAN, 3, FIXTURE, ONE, TWO, stress_summaries=b)

    def test_a_copied_stress_route_keeps_its_original_run_across_builds_and_days(self):
        old = stress(ENTRY, 'F1', passing_chat=True)
        previous = collect_clips(PLAN, 3, FIXTURE, ONE, capture(replace(ENTRY, label='Everyday'), 2, 22),
                                 stress_summaries=old)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.599999 | F1 | pass |', previous)
        for changes in (dict(build='c' * 40), dict(day='2026-12-30'), dict(build='c' * 40, day='2026-12-30')):
            entry = replace(ENTRY, **changes)
            everyday = replace(entry, label='Everyday')
            current = stress(entry, 'F1') + stress(everyday, 'F2')

            def report(rows):
                return collect_clips(dict(PLAN, build=entry.build), 3, FIXTURE, capture(entry),
                                     capture(everyday, 2, 22), stress_summaries=reversed(rows))

            self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | F1 | fail |', report(current))
            for i, stale in enumerate(old):
                row = current[i]
                end = replace(stale.end, run=row.run, charges=(1, 3, 2, 4))
                other = replace(current[(i + 1) % len(old)].end, key=row.key)
                cases = (stale, replace(stale, run=row.run, end=end), replace(stale, run=row.run, end=row.end),
                         replace(row, end=end), replace(row, end=other))
                for n, bad in enumerate(cases):
                    with self.subTest(plan=changes, key=bad.key, case=n), self.assertRaises(ValueError):
                        report(current[:i] + [bad] + current[i + 1:])

    def test_two_pinned_clips_with_floor_pair_and_three_stress_runs(self):
        lite, mid = replace(ENTRY, tier='Lite'), replace(EVERYDAY, tier='Mid')
        a = with_opening(capture(lite, stepPrinted=None))
        b = with_opening(capture(mid, 2, 22, dropped=4))
        summaries = stress(lite, 'S1') + stress(mid, 'S2') + stress(STRICT, 'S3')
        report = collect_clips(PLAN, 3, FIXTURE, a, b, strict_phone=STRICT, battery_readings=reversed(battery()),
                               stress_summaries=reversed(summaries))
        entry, everyday, strict, _ = report.split('\n## ')[1:]
        for section, run in ((entry, 'S1'), (everyday, 'S2'), (strict, 'S3')):
            self.assertEqual(6, section.count(f'| {run} | 100 | 1 | 16600001 | 17000000 | 1234 |'))
        self.assertIn('Step back in run 11 from frame 49 expected 48, unreadable print.', entry)
        self.assertIn('| droppedPerMin | 3 | 4 | 22 | fail |', everyday)
        self.assertIn('| skipToLockMs | — | 21 | 11 | unscored |', entry)
        self.assertIn('| skipToLockMs | — | 21 | 22 | unscored |', everyday)
        self.assertNotIn('| skipToLockMs |', strict)
        self.assertIn('| wrongSeeksOf50 | 0 | — | — | not yet measured |', strict)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | S3 | fail |', strict)
        self.assertIn('| standardDrain | unsettled | 24.000000 | A | unscored |', strict)
        self.assertIn('| lighterDrain | unsettled | 12.000000 | B | unscored |', strict)
        self.assertEqual(1, report.count('Battery observations'))

    def test_runs_cannot_cross_the_clip_battery_and_stress_boundaries(self):
        for reused in ('11', '22', 'S1', 'S3'):
            for pair in (battery(standard=reused), battery(lighter=reused)):
                with self.assertRaisesRegex(ValueError, 'reused run ID'):
                    collect_clips(PLAN, 3, FIXTURE, TWO, ONE, strict_phone=STRICT, battery_readings=iter(pair),
                                  stress_summaries=stress(ENTRY, 'S1') + stress(STRICT, 'S3'))
        for run in ('11', '22'):
            with self.assertRaisesRegex(ValueError, 'reused run ID'):
                collect_clips(PLAN, 3, FIXTURE, ONE, TWO, stress_summaries=stress(ENTRY, run))

    def test_both_pins_and_the_common_plan_are_still_required(self):
        evidence = dict(strict_phone=STRICT, battery_readings=battery(), stress_summaries=stress(STRICT, 'S'))
        for a, b in (((ONE[0], ONE[1] + b' '), TWO), (ONE, (TWO[0], TWO[1] + b' '))):
            with self.assertRaisesRegex(ValueError, 'digest'):
                collect_clips(PLAN, 3, FIXTURE, a, b, **evidence)
        with self.assertRaisesRegex(ValueError, 'seeded requests'):
            collect_clips(dict(PLAN, requests=ORDER[::-1]), 3, FIXTURE, ONE, TWO, **evidence)
        with self.assertRaisesRegex(ValueError, 'fixture_sha256'):
            collect_clips(PLAN, 3, 'c' * 64, ONE, TWO, **evidence)

    def test_supplements_cannot_inject_a_reading_or_supply_partial_evidence(self):
        injected = bench['Reading'](ENTRY, 'bench-chat.sh', 'chat', 'scrollP95Ms', '16.6')
        pair = battery()
        for rows in (None, [None], [*pair, injected], pair[:1], [pair[0], battery()[1]], battery(phone=EVERYDAY)):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, ONE, TWO, strict_phone=STRICT, battery_readings=rows)
        for summaries in (None, stress(ENTRY, 'S')[:-1], stress(ENTRY, 'S') + stress(STRICT, 'S')):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, ONE, TWO, strict_phone=STRICT, stress_summaries=summaries)

    def test_floor_can_be_a_clip_phone_and_strict_must_be_explicit_and_on_this_build(self):
        report = collect_clips(PLAN, 3, FIXTURE, ONE, TWO, battery_readings=battery(ENTRY))
        self.assertIn('| standardDrain | unsettled | 24.000000 | A | unscored |', report.split('\n## ')[1])
        self.assertNotIn('## Strict', report)
        for phone in (None, replace(STRICT, tier='Mid'), replace(STRICT, build='c' * 40), ENTRY):
            with self.assertRaises(ValueError):
                collect_clips(PLAN, 3, FIXTURE, ONE, TWO, strict_phone=phone, battery_readings=battery(phone or STRICT))
