"""P47.19 synthetic samples as projected into P47.22. No battery or device access."""
from dataclasses import replace
import unittest

import bench_book2 as bench

FLOOR = bench.Phone('fixture', 'Neutral', '14', 'a' * 40, '2026-01-01', 'Floor')
DRIVER = 'P47.19/battery.sh'


def samples(phone=FLOOR):
    standard = bench.BatterySample('standard', phone, 'A', 100, True, True, True, 2, 12_000, 900_000)
    return standard, replace(standard, mode='lighter', run='B', screen_ms=1_800_000)


def rows(pair, standard='24.000000', lighter='12.000000'):
    return [bench.Reading(s.phone, DRIVER, s.run, s.mode + 'Drain', value, battery_pair=pair, screen_ms=s.screen_ms)
            for s, value in zip(pair, (standard, lighter), strict=True)]


class BatteryTest(unittest.TestCase):
    def test_without_a_pair_keep_rows_open_and_refuse_bare_readings(self):
        empty = bench.numbers([FLOOR], [])
        for key in ('standardDrain', 'lighterDrain'):
            self.assertIn(f'| {key} | unsettled | — | — | not yet measured |', empty)
            with self.assertRaises(ValueError):
                bench.numbers([FLOOR], [bench.Reading(FLOOR, DRIVER, 'A', key, '24.000000')])

    def test_distinct_intervals_on_one_floor_phone_remain_unscored(self):
        other = replace(FLOOR, label='other', tier='Lite')
        report = bench.numbers([FLOOR, other], reversed(rows(samples())))
        first, second, _ = report.split('\n## ')[1:]
        self.assertIn('| standardDrain | unsettled | 24.000000 | A | unscored |', first)
        self.assertIn('| lighterDrain | unsettled | 12.000000 | B | unscored |', first)
        self.assertIn('| standard | A | 100 | 12000 | 900000 |', first)
        self.assertIn('| lighter | B | 100 | 12000 | 1800000 |', first)
        self.assertIn('mAh per 30 min', first)
        self.assertNotIn('unscored', second)
        self.assertNotIn(' | pass |', report)
        self.assertNotIn(' | fail |', report)

    def test_one_field_mismatch_invalidates_the_report(self):
        pair = samples()
        records = rows(pair)
        for i, row in enumerate(records):
            for change in (dict(run='retry'), dict(screen_ms=row.screen_ms + 1), dict(screen_ms=None),
                           dict(screen_ms=float(row.screen_ms)), dict(value='23.999999'), dict(battery_pair=None),
                           dict(battery_pair=samples()), dict(battery_pair=pair[::-1]), dict(battery_pair=pair[:1])):
                with self.subTest(mode=i, change=change), self.assertRaises(ValueError):
                    bench.numbers([FLOOR], [replace(row, **change), records[1 - i]])
            for field, value in [('tier', 'Mid'), ('build', 'b' * 40), ('label', 'different'), ('day', '2026-01-02')]:
                phone = replace(FLOOR, **{field: value})
                wrong = list(pair)
                wrong[i] = replace(pair[i], phone=phone)
                changed_pair = tuple(wrong)
                changed = [replace(r, battery_pair=changed_pair) for r in records]
                with self.subTest(mode=i, field=field), self.assertRaises(ValueError):
                    bench.numbers([FLOOR], changed)

    def test_only_a_complete_floor_pair_can_share_a_report(self):
        a, b = rows(samples())
        chat = bench.Reading(FLOOR, 'bench-chat.sh', 'A', 'scrollP95Ms', '16.6')
        for bad in ([a], [b], [a, b, a], [a, b, chat], [replace(chat, battery_pair=a.battery_pair)],
                    [replace(chat, screen_ms=1)], [a, replace(b, run=a.run)]):
            with self.assertRaises(ValueError):
                bench.numbers([FLOOR], bad)
        for tier in ('Lite', 'Mid', 'Reference'):
            phone = replace(FLOOR, tier=tier)
            with self.assertRaises(ValueError):
                bench.numbers([phone], rows(samples(phone)))

    def test_independent_raw_drain_conditions_and_integer_widths(self):
        a, b = samples()
        for change in (dict(brightness=99), dict(unplugged=False), dict(saver_off=1), dict(fixed_brightness=False),
                       dict(completed_passes=2.0), dict(completed_passes=1), dict(drain_uah=True), dict(drain_uah=-1),
                       dict(drain_uah=1 << 63), dict(screen_ms=0), dict(screen_ms=True), dict(screen_ms=1 << 63),
                       dict(run='A'), dict(run='B|C'), dict(drain_uah=12_001)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                bench.numbers([FLOOR], rows((a, replace(b, **change))))
        for level in (-1, True, 1 << 31):
            with self.assertRaises(ValueError):
                bench.numbers([FLOOR], rows((replace(a, brightness=level), replace(b, brightness=level))))

    def test_exact_half_up_zero_and_largest_long(self):
        a, b = samples()
        pair = replace(a, drain_uah=1, screen_ms=3_600_000_000), replace(b, drain_uah=0)
        rendered = bench.numbers([FLOOR], rows(pair, '0.000001', '0.000000'))
        self.assertIn('| 0.000001 | A | unscored |', rendered)
        self.assertIn('| 0.000000 | B | unscored |', rendered)
        first, zero = rows(pair, "0.000001", "0.000000")
        with self.assertRaises(ValueError):
            bench.numbers([FLOOR], [first, replace(zero, screen_ms=zero.screen_ms + 1)])
        maximum = (1 << 63) - 1
        pair = replace(a, drain_uah=maximum, screen_ms=maximum), replace(b, drain_uah=maximum, screen_ms=1)
        rendered = bench.numbers([FLOOR], rows(pair, '1800.000000', f'{maximum * 1800}.000000'))
        self.assertIn('| 1800.000000 | A | unscored |', rendered)
