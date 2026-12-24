"""Verify the integrity and consistency of aggregate observations with only Python's standard library."""
import csv
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parent
expected = {"README.md", "results.json", "verification.csv", "verify.py"}
manifest = {}
for line in (root / 'manifest.sha256').read_text(encoding='utf-8').splitlines():
    digest, name = line.split('  ',1)
    assert name in expected and name not in manifest
    assert hashlib.sha256((root / name).read_bytes()).hexdigest() == digest
    manifest[name] = digest
assert set(manifest) == expected
with (root / 'verification.csv').open(encoding='utf-8',newline='') as stream:
    table = csv.DictReader(stream)
    assert table.fieldnames == ['pocket','evidence','gap','next_check']
    rows = list(table)
assert all('in progress' not in row['evidence'] and 'under review' not in row['evidence'] for row in rows)
assert [row['pocket'] for row in rows] == [f'P{phase}.{pocket:02d}' for phase in (17,18) for pocket in range(1,26)]
assert all(len(row)==4 and all(value.strip() for value in row.values()) for row in rows)
data = json.loads((root / 'results.json').read_text(encoding='utf-8'))
assert data['basis']=='0897faba7bca9eeddd2cedf0ea7df3d28e42ef13'
assert data['failed']==data['skipped']==data['errors']==0
assert data['suites']==dict(DirectorReceiptsTest=2,PhotoReceiptTest=1,ReceiptBubbleTest=7,
    ReceiptsUiTest=1,RowLayoutsTest=2,SessionReceiptTest=2,TicksShotsTest=1,TimelineMemoryTest=1)
assert data['passed']==17
assert data['latest_passed']==12 and data['retained_passed']==5
assert sorted(data['latest_suites'])==['ReceiptBubbleTest','RowLayoutsTest','SessionReceiptTest','TicksShotsTest']
assert sum(data['suites'][t] for t in data['latest_suites'])==data['latest_passed']
assert data['replacement']==dict(superseded_fades=1,retired_fades=1,stale_glyphs=0,mixed_prefetch_rows=2,warmup_misses=0)
assert data['lifecycle']==dict(paused_fades=1,settled_on_resume=1,extra_publications=0)
assert data['session'] and data['receipt_pixels']
assert sum(data['suites'].values()) == data['passed']
assert data['suites']['TimelineMemoryTest'] == 1
heap = data['heap']
assert heap['engine_rows']==heap['shared_items']==2000
assert heap['cached_rows']==36 and heap['cached_texts']==128
assert len(heap['samples'])==5
assert max(heap['samples'])==heap['maximum']<=6000000
assert 0<sorted(heap['samples'])[2]==heap['median']
assert str(heap['maximum']) in rows[21]['evidence']
if 'receipt_pixels' in data:
    assert data['suites']['ReceiptBubbleTest']==7
    assert len(data['receipt_pixels'])==2 and all(0<n<=216 for n in data['receipt_pixels'])
    assert data['outside']==data['row_recompositions']==data['row_remeasures']==0
if data.get('session'):
    assert data['suites']['SessionReceiptTest']==2
    assert data['session']==dict(session_send=1,first_typing_frame_read=1,typing_exit=1,outgoing_recompositions=0)
prior = data['prior_evidence']
assert prior['opening']==dict(semantic_actions=24,commands=12,checkpoints=10,rows=30,direct_inputs=0,direct_routes=0,virtual_ms=147400)
assert prior['longer']==dict(commands=41,controls=33,direct_inputs=8,direct_routes=1,views=42)
assert prior['guard']==dict(events=500,accepted=12,journal=12,prefixes=12)
print('Verified 50 pocket records and',data['passed'],'unique scoped checks, including 12 in the latest run and five retained checks.')
