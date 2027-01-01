"""Exercise actual Kotlin summaries with the P47.22 paired collector and its pinned clip fixtures."""
from dataclasses import replace
from hashlib import sha256
from pathlib import Path
import sys
import unittest

from collect_clips import bench, collect_clips
from stress_inputs import read_stress
from test_collect_clips import ENTRY, EVERYDAY, FIXTURE, PLAN, capture, with_opening


def saved(phone, tier, run):
    return bench['StressRun'](replace(phone, tier=tier), run, tier == 'Lite')


LITE = saved(ENTRY, 'Lite', 'L1')
REF = saved(EVERYDAY, 'Reference', 'R2')
FIRST = saved(ENTRY, 'Floor', 'F1')
SECOND = saved(EVERYDAY, 'Floor', 'F2')
MID = saved(EVERYDAY, 'Mid', 'M2')

# Saved separately from the five incoming blocks. Keep this order for the Kotlin export.
PINS = {
    LITE: '9020c62de39c125f9e01433e4c69d0887a43134a4c848ef47f6d64629520e5bc',
    REF: 'c6e6407cb3d5820b00dbbfdef87054a971a60acac5d06d005fb690a80ba07a09',
    FIRST: '7f8206a50ea906b15d7e28fdbe3741e95d563a2d9f86207ddc73970a033fae74',
    SECOND: '14f2cfab62c2eacd39377a79d96511d8cd9d5ef37cb706ba1ff8ce397944b43c',
    MID: 'e9e61c44958961f50187ce998c0196108e8515e494c15e692f80028cc1a736a0',
}


class PairedStressTest(unittest.TestCase):
    def report(self, left, right):
        plan = dict(PLAN, expected_stress={left: PINS[left], right: PINS[right]})
        rows = [row for run in (right, left) for row in read_stress(run, *blocks[run])]
        text = collect_clips(plan, 3, FIXTURE, with_opening(capture(left.phone)),
                             with_opening(capture(right.phone, 2, 22)), stress_summaries=iter(rows))
        entry, everyday, _ = text.split('\n## ')[1:]
        for source, section in ((left, entry), (right, everyday)):
            self.assertTrue(section.startswith(source.phone.label + ' · '))
            self.assertEqual(12, section.count('| stress'))
            for row in rows:
                if row.run is not source:
                    continue
                self.assertIs(source, row.end.run)
                self.assertEqual(PINS[source], row.end._block)
                values = row.end.charges or ('—',) * 4
                detail = (row.key, source.run, 20, row.p50_ns, row.p95_ns, (1 << 63) - 1, row.end_pss_bytes, *values)
                self.assertIn('| ' + ' | '.join(map(str, detail)) + ' |', section)
                if row.key != 'stressChatP95Ms' or source is MID:
                    self.assertIn(f'| {row.key} | unsettled | — | — | not yet measured |', section)
        return entry, everyday

    def test_both_phones_keep_one_ns_failures_and_unscored_board_memory(self):
        entry, everyday = self.report(LITE, REF)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | L1 | fail |', entry)
        self.assertIn('| stressChatP95Ms | 8.3 | 8.300001 | R2 | fail |', everyday)
        for text, run, base, p95 in ((entry, 'L1', 100, 16600002), (everyday, 'R2', 200, 8300002)):
            self.assertIn(f'| stressBoardMs | {run} | 20 | {base} | {p95} | 9223372036854775807 | '
                          f'{base+1} | 0 | 0 | 0 | 0 |', text)
            self.assertIn(f'| {base+2} | — | — | — | — |', text)

    def test_closed_papers_export_the_pre_refund_peak_and_distinct_final_pss(self):
        for source, mib, pss in ((LITE, 60, 103), (REF, 400, 203), (FIRST, 120, 303),
                                 (SECOND, 120, 403), (MID, 240, 503)):
            with self.subTest(run=source.run):
                row, = (r for r in read_stress(source, *blocks[source]) if r.key == 'stressPapersMs')
                self.assertEqual((0, 0, 0, mib * 1024 * 1024 + 1), row.end.charges)
                self.assertEqual(pss, row.end_pss_bytes)
                self.assertIsNone(row.within_budget)

    def test_same_tier_mean_would_hide_one_failure(self):
        entry, everyday = self.report(FIRST, SECOND)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | F1 | fail |', entry)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.599999 | F2 | pass |', everyday)

    def test_same_run_cannot_mix_routes_from_separately_pinned_blocks(self):
        _, raw = blocks[FIRST]
        other = (raw.replace(b'16600001 ', b'16600000 ').replace(b'false 16.600001', b'true 16.600000')
                 .replace(b'16600004 ', b'16600003 '))
        alternate = '61f160216897af09b48b7dc2ec5d9c8da5264fb0e5344baf239eaac8ea0e69b2'
        a = read_stress(FIRST, PINS[FIRST], raw)
        b = read_stress(FIRST, alternate, other)

        def report(rows, digest=PINS[FIRST]):
            plan = dict(PLAN, expected_stress={FIRST: digest})
            return collect_clips(plan, 3, FIXTURE, capture(), capture(EVERYDAY, 2, 22), stress_summaries=rows)

        self.assertIn('| 16.600001 | F1 | fail |', report(a))
        self.assertIn('| 16.600000 | F1 | pass |', report(reversed(b), alternate))
        for i, row in enumerate(b):
            with self.subTest(route=row.key), self.assertRaises(ValueError):
                report(a[:i] + (row,) + a[i + 1:])
        self.assertEqual(report(a), report(read_stress(FIRST, *blocks[FIRST])))

    def test_only_the_saved_digest_can_identify_a_block(self):
        class Alias(str):
            pass

        pin, raw = blocks[FIRST]
        alternate = raw.replace(b'16600001 ', b'16600000 ').replace(b'false 16.600001', b'true 16.600000')
        for value, data in ((pin, alternate), (pin.upper(), raw), (pin.encode(), raw), (Alias(pin), raw)):
            with self.assertRaises(ValueError):
                read_stress(FIRST, value, data)

    def test_identical_chat_time_has_no_mid_score(self):
        entry, everyday = self.report(LITE, MID)
        self.assertIn('| stressChatP95Ms | 16.6 | 16.600001 | L1 | fail |', entry)
        self.assertIn('| stressChatP95Ms | M2 | 20 | 500 | 16600001 |', everyday)
        self.assertNotIn('16.600001 | M2', everyday)

    def test_cannot_swap_same_tier_bytes_or_relabel_a_capture(self):
        pin, raw = blocks[FIRST]
        for bad in (blocks[SECOND][1], raw + b' ', raw.replace(b'false 16.600001', b'true 16.600000')):
            with self.assertRaises(ValueError):
                read_stress(FIRST, pin, bad)
        for change in (dict(phone=SECOND.phone), dict(phone=LITE.phone), dict(run='F2'), dict(lighter=True)):
            with self.assertRaises(ValueError):
                read_stress(replace(FIRST, **change), pin, raw)

    def test_original_phone_includes_model_system_build_and_day(self):
        pin, raw = blocks[FIRST]
        for field, value in [('model', 'Other'), ('android', '15'), ('day', '2026-12-30'), ('build', 'c' * 40)]:
            phone = replace(FIRST.phone, **{field: value})
            with self.assertRaises(ValueError):
                read_stress(replace(FIRST, phone=phone), pin, raw)

    def test_partial_or_inconsistent_captures_do_not_become_open_or_passing_rows(self):
        raw = blocks[FIRST][1]
        for bad in (raw.split(b'\n')[0], raw.rsplit(b'\n', 1)[0], raw.replace(b'false', b'true'),
                    raw.replace(b'null null', b'false null'), raw.replace(b'false', b'unknown'),
                    raw.replace(b'stressBoardMs 301', b'stressBoardMs 302')):
            self.assertNotEqual(raw, bad)
            with self.assertRaises(ValueError):
                digest = sha256(bad).hexdigest()
                rows = read_stress(FIRST, digest, bad)
                plan = dict(PLAN, expected_stress={FIRST: digest})
                collect_clips(plan, 3, FIXTURE, capture(), capture(EVERYDAY, 2, 22), stress_summaries=rows)


if __name__ == '__main__':
    data = Path(sys.argv.pop(1)).read_bytes().split(b'\n\n')
    if data.pop() != b'':
        raise ValueError('Incomplete synthetic fixture')
    blocks = {source: (PINS[source], raw) for source, raw in zip(PINS, data, strict=True)}
    unittest.main()
