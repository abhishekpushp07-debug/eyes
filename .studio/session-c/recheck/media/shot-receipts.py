"""Cross-check retained goldens, individual Roborazzi results and JUnit suites without exporting any pixels."""
import collections
import csv
from hashlib import sha256
import json
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

root=Path(sys.argv[1])
dest=Path(sys.argv[2])
stage=Path(__file__).parent/'shots'
suites={
    'art':('P19.03','PrivateArtPlaceholderDeckTest'),
    'photo':('P19.04','PhotoBubbleShotsTest'),
    'viewer':('P19.05','PhotoViewerShotsTest'),
    'album':('P19.06','AlbumShotsTest'),
    'page':('P19.06','AlbumShotsTest'),
    'voice':('P19.09','VoiceBubbleShotsTest'),
    'transcript':('P19.11','TranscriptShotsTest'),
    'forward':('P19.12','ForwardCardShotsTest'),
    'doc':('P19.13','DocCardShotsTest'),
    'typed':('P19.14','TypedPageShotsTest'),
    'location':('P19.15','LocationCardShotsTest'),
    'ride':('P19.16','RideCardShotsTest'),
    'grid':('P19.19','MediaGridShotsTest'),
    'media':('P19.24','MediaShotsTest'),
}
results=[]
totals=collections.Counter()
for module in ('apps/chat','apps/files'):
    xml=root/module/'build/test-results/testDebugUnitTest'
    inputs=(stage/module/'src/test/snapshots')
    expected={p.name:p for p in inputs.glob('*.png')}
    seen=set()
    for path in sorted((xml/'roborazzi').glob('*.json')):
        d=json.loads(path.read_text(encoding='utf-8'))
        key=Path(d['golden_file_path']).name
        if key not in expected:
            continue
        if key in seen:
            raise SystemExit('Duplicate report '+key)
        seen.add(key)
        pocket,suite=suites[key.split('-')[0]]
        proof=list(xml.glob('TEST-*.'+suite+'.xml'))
        if len(proof)!=1: raise SystemExit('Missing JUnit '+suite)
        result=ET.parse(proof[0]).getroot().attrib
        if int(result['tests'])<1 or any(int(result[s]) for s in ('skipped','failures','errors')):
            raise SystemExit('Unverified JUnit '+suite)
        encoded=expected[key].read_bytes()
        if (root/module/'src/test/snapshots'/key).read_bytes()!=encoded:
            raise SystemExit('Source image changed')
        results.append([pocket,module,suite,key,d['type'],sha256(encoded).hexdigest()])
        totals[pocket,module,suite,d['type']]+=1
    if seen!=expected.keys():
        raise SystemExit(f'Expected {len(expected)} reports from {module}, found {len(seen)}')
if len(results)!=49 or len(totals)!=13 or any(r[4]!='unchanged' for r in results):
    raise SystemExit('One or more comparisons did not match')
dest.mkdir(exist_ok=True,parents=True)
for filename,header,rows in [
 ('frames.tsv',['pocket','module','suite','fixture','result','reference_sha256'],sorted(results)),
 ('shots.tsv',['pocket','module','suite','result','frames'],[*[(*k,v) for k,v in sorted(totals.items())]])]:
    with (dest/filename).open('w',newline='',encoding='utf-8') as f:
        writer=csv.writer(f,delimiter='\t');writer.writerow(header);writer.writerows(rows)
print('verified',len(results),'unchanged synthetic frames across',len(totals),'test suites')
