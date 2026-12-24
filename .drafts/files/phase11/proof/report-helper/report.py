#!/usr/bin/env python3
"""Read the private campaign evidence and print only checked figures and fixed prose."""
import argparse
from decimal import Decimal, ROUND_HALF_UP
import json
import math
from pathlib import Path
import re
from xml.etree import ElementTree

RUN = Path('/workspace/runB')
ROOT = RUN / 'canonical'
DEFAULT = ROOT / 'build/reports/sim/tareekh/index.json'
RANGES = {4: (3450, 3950), 5: (2000, 2850), 6: (2750, 3350)}
STOPS = ('ENDED', 'FAULTED', 'SOFT_LOCK', 'BUDGET')
COVERAGE = (('ops', 'totalOps'), ('branchSides', 'possibleBranchSides'), ('options', 'totalOptions'))


def require(condition, reason):
    if not condition:
        raise ValueError(reason)


def checked(data, runs):
    require(data['seed'] == 1 and data['runs'] == runs, 'Expected seed 1 and requested run count')
    require(data['successful'] is True and data['ruleFailures'] == data['invariantFailures'] == 0,
            'Campaign failed or recorded a violation')
    require(re.fullmatch('[0-9a-f]{64}', data['summaryHash']), 'Expected the full campaign SHA-256')
    rows = data['episodes']
    require([r['episode'] for r in rows] == list(range(1, 7)), 'Expected six ordered episodes')
    for r in rows:
        numeric = (*STOPS, 'ops', 'totalOps', 'branchSides', 'possibleBranchSides', 'options',
                   'totalOptions', 'carries', 'deadLineCount', 'rareLineCount', 'minimumWords', 'maximumWords')
        require(all(type(r[key]) is int and r[key] >= 0 for key in numeric), 'Bad count')
        require(sum(r[name] for name in STOPS) == runs == r['ENDED'], 'Incomplete episode')
        require(all(r[hit] <= r[total] for hit, total in COVERAGE), 'Coverage above denominator')
        require(0 < r['carries'] <= runs, 'Impossible carry count')
        require(r['minimumWords'] <= r['medianWords'] <= r['maximumWords'], 'Bad word range')
        for kind in ('minimum', 'median', 'maximum'):
            require(math.isclose(r[kind + 'Words'] / 200, r[kind + 'Minutes']), 'Bad reading time')
        missing = 0
        for span in r['unreachableLines']:
            lo, hi = map(int, span.split('-'))
            require(hi >= lo >= 1, 'Bad source range')
            missing += hi - lo + 1
        require(missing == r['deadLineCount'] + r['rareLineCount'], 'Unclassified source lines')
    ep5 = rows[4]
    require(any(f'(exactly one) passed for {runs} endings' in rule for rule in ep5['endingRules']),
            'Episode 5 exactly-one check absent or failed')
    counts, = ep5['endingCounts']
    require(len(counts) == 3 and all(type(n) is int and n >= 0 for n in counts) and sum(counts) == runs,
            'Episode 5 ending counts do not account for every season')
    return rows, counts


def number(value):
    return f'{value:,.1f}'.removesuffix('.0')


def minutes(words):
    return str((Decimal(str(words)) / 200).quantize(Decimal('0.01'), rounding=ROUND_HALF_UP))


def table(headers, rows):
    return '\n'.join('| ' + ' | '.join(map(str, row)) + ' |' for row in
                     [headers, ['---'] + ['---:'] * (len(headers) - 1), *rows])


def render(data, runs):
    rows, outcomes = checked(data, runs)
    total = {key: sum(r[key] for r in rows) for key in (*STOPS, 'ops', 'totalOps', 'branchSides',
             'possibleBranchSides', 'options', 'totalOptions', 'deadLineCount', 'rareLineCount')}
    records = [*rows, total]
    plays = len(rows) * runs
    result = [
        '## Campaign results',
        f'{runs:,} seasons at seed 1 produced {plays:,} completed episode plays. '
        f'The simulator recorded {data["invariantFailures"]} invariant violations and '
        f'{data["ruleFailures"]} failed rules.',
        table(['Episode', 'Runs', 'Ended', 'Faults', 'Soft locks', 'Input limit'],
              [[r.get('episode', 'Total'), number(sum(r[key] for key in STOPS)),
                *(number(r[key]) for key in STOPS)] for r in records]),
        f'Every episode 5 run ended with exactly one of three flags. In rule order the counts were '
        + ', '.join(number(n) for n in outcomes) + '.',
        '## Coverage and carries',
        table(['Episode', 'Ops', 'Branch sides', 'Options', 'Distinct carries', 'Dead lines', 'Rare lines'],
              [[r.get('episode', 'Total'), *(f"{r[hit]:,}/{r[total]:,}" for hit, total in COVERAGE),
                number(r['carries']) if 'carries' in r else '—', r['deadLineCount'], r['rareLineCount']]
               for r in records]),
        'Coverage counts each instruction, branch side and option once per episode. '
        'Dead lines have no possible path under the flag checks. Rare lines remained possible '
        'and went unseen throughout the campaign.',
        '## Reading time',
        table(['Episode', 'Fewest words', 'Median words', 'Most words', 'Draft range', 'Minutes (min / median / max)'],
              [[r['episode'], *(number(r[kind + 'Words']) for kind in ('minimum', 'median', 'maximum')),
                '–'.join(number(x) for x in RANGES[r['episode']]) if r['episode'] in RANGES else '—',
                ' / '.join(minutes(r[kind + 'Words']) for kind in ('minimum', 'median', 'maximum'))]
               for r in rows]),
        'At 200 words per minute, the measured routes include delivered messages, system items, '
        'narration, prompts and the labels and outcomes of selected options. Choices and retries '
        'can move a route outside the draft estimates. Those estimates are for comparison only.',
        f'**Summary hash for {runs:,} seasons**',
        '`' + data['summaryHash'] + '`',
        'SHA-256 covers the last world hash of each season in seed order, separated by a single LF with no trailing LF.',
    ]
    return '\n\n'.join(result)


def evidence(directory):
    def verified(name):
        paths = list(directory.rglob(f'TEST-studio.sim.{name}.xml'))
        require(len(paths) == 1, f'Expected one {name} XML result')
        suite = ElementTree.parse(paths[0]).getroot()
        require(int(suite.get('tests', '0')) > 0 and all(suite.get(key, '0') == '0'
                for key in ('failures', 'errors', 'skipped')), f'{name} did not pass')
        return suite.findtext('system-out', default='')

    bench = verified('CampaignBenchTest')
    speeds = re.findall(r'Episode (\d+) runs=4000 perWorkerSecond=(\d+)', bench)
    require([int(ep) for ep, _ in speeds] == list(range(1, 7)), 'Missing benchmark rates')
    timing = re.search(r'Season runs=24000 elapsedMs=(\d+) sampledPeakBytes=(\d+)', bench)
    require(timing, 'Missing full campaign timing')
    ms, peak = map(int, timing.groups())
    require(0 < ms < 90000, 'Campaign missed the 90 second target')
    golden = (ROOT / 'sim/expected-hash.txt').read_text().strip()
    require(re.fullmatch('[0-9a-f]{64}', golden) and 'Campaign hash for 400 seasons ' + golden
            in verified('CrossJvmTest'), '400-season cross-JVM digest mismatch')
    mini = verified('MiniExhaustiveGateTest')
    figures = []
    for metric in ('ops', 'branch sides', 'options', 'default events'):
        match = re.search(rf'Mini {metric} 100% \((\d+)/(\d+)\)', mini)
        require(match and match[1] == match[2] and int(match[1]) > 0, 'Missing exhaustive mini coverage')
        figures.append(f'{match[1]}/{match[2]} {metric}')
    rates = ', '.join(n for _, n in speeds)
    return '\n\n'.join([
        '## Independent checks',
        f'The four-worker benchmark completed 24,000 episode plays in {ms / 1000:.3f} seconds. '
        f'The 90-second budget left {(90000 - ms) / 1000:.3f} seconds of headroom. '
        f'Peak sampled heap was {peak / (1024 ** 2):.1f} MiB. '
        f'Episodes 1 through 6 reached {rates} runs per worker-second, respectively.',
        'Exhaustive mini coverage reached 100% across all four measures (' + ', '.join(figures) + ').',
        'The 400-season determinism test matched the committed digest.',
        '`' + golden + '`',
    ])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('report', nargs='?', type=Path, default=DEFAULT)
    parser.add_argument('--evidence', type=Path, help='Directory containing three independent Gradle XML results')
    parser.add_argument('--runs', type=int, default=4000, help='Require this many complete seasons (default 4000)')
    args = parser.parse_args()
    try:
        text = render(json.loads(args.report.read_text()), args.runs)
        if args.evidence:
            text += '\n\n' + evidence(args.evidence)
        print(text)
    except (OSError, KeyError, ValueError, TypeError, ElementTree.ParseError) as error:
        parser.error(str(error))
