"""Extract a machine-readable, non-spoiler test receipt from the named test suites only."""
import argparse
import csv
from pathlib import Path
import re
import xml.etree.ElementTree as ET

fields=('tests','failures','errors','skipped')
def parse_test(path):
    node=ET.parse(path).getroot()
    return [node.attrib['name'].split('.')[-1],*[int(node.attrib[k]) for k in fields],node.attrib['time']]

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('root',type=Path)
parser.add_argument('dest',type=Path)
args=parser.parse_args()
args.dest.mkdir(parents=True,exist_ok=True)
suites={
    'media':{'NativeImageBudgetTest','ImageMemoryTest','PackImageRetentionTest','PackImageDecodeTest','PackSourceImageTest','SizingTest','PackFetcherTest','WebpBoundsTest'},
    'apps/files':{'TypedPageTest','TypedPageSemanticsTest','TypedPageReplacementTest','TypedPageShotsTest'},
    'apps/chat':{'DocumentReplacementTest','ForwardReplacementTest','LoopRuntimeReplacementTest','LoopClipTest','LoopMetadataTest','ForwardCardTest','DocCardTest','MediaReplacementTest','AlbumShotsTest','DocCardShotsTest','ForwardCardShotsTest','LocationCardShotsTest','MediaGridShotsTest','MediaShotsTest','PhotoBubbleShotsTest','PhotoViewerShotsTest','PrivateArtPlaceholderDeckTest','RideCardShotsTest','TranscriptShotsTest','VoiceBubbleShotsTest'},
}
rows=[]
for module in ('media','apps/files','apps/chat'):
    d=args.root/module/'build/test-results/testDebugUnitTest'
    for path in sorted(d.glob('TEST-studio.*.xml')):
        result=parse_test(path)
        if result[0] not in suites[module]:
            continue
        rows.append([module,*result])
        if result[0]=='NativeImageBudgetTest':
            text=ET.parse(path).getroot().findtext('system-out','')
            match=re.search(r'actions=(\d+) hits=(\d+) budget=(\d+) peak=(\d+) retained=(\d+) opens=(\d+) closes=(\d+)',text)
            if match:
                (args.dest/'image.tsv').write_text('actions\thits\tcache_budget_bytes\tpeak_cache_bytes\tretained_bytes\tstreams_opened\tstreams_closed\n'+'\t'.join(match.groups())+'\n')
    seen=[row[1] for row in rows if row[0]==module]
    if sorted(seen)!=sorted(suites[module]):
        raise SystemExit(f'Missing or duplicate focused receipt in {module}')
    shots=d/'roborazzi' 
    print(module,sum(row[2] for row in rows if row[0]==module),'tests',len(list(shots.rglob('*.json'))),'comparison reports')
with (args.dest/'receipts.tsv').open('w',encoding='utf-8',newline='') as out:
    w=csv.writer(out,delimiter='\t')
    w.writerow(['module','suite',*fields,'seconds'])
    w.writerows(rows)
if any(row[2] <= 0 or any(row[3:6]) for row in rows):
    raise SystemExit('Unresolved test results in receipts.tsv')
