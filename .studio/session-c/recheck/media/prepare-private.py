"""Stage only existing synthetic comparison inputs in a clean private directory."""
import argparse
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile

p=argparse.ArgumentParser(description=__doc__)
p.add_argument('handoff', type=Path)
p.add_argument('stage', type=Path)
args=p.parse_args()
args.stage.mkdir(parents=True,exist_ok=False)
with ZipFile(args.handoff) as z:
    checksums={line.split(None,1)[1]:line.split()[0] for line in z.read('SHA256SUMS').decode().splitlines()}
    staged={'kt':0,'png':0}
    mini=args.stage.parent/'mini'
    mini.mkdir(exist_ok=False)
    for asset in ('img/e1/corners-44.webp','img/e1/corners-52.webp','audio/voice/e1/tone.ogg','audio/voice/e1/tone.peaks.json'):
        source='mini-media/titles/_fixtures/mini/assets/'+asset
        payload=z.read(source)
        if sha256(payload).hexdigest()!=checksums[source]:
            raise SystemExit('Mini asset changed')
        out=mini/asset
        out.parent.mkdir(parents=True,exist_ok=True)
        with out.open('xb') as target:
            target.write(payload)

    for source in z.namelist():
        dest=None
        for prefix, suffix in [('media-shots/P08/', '.kt'), ('media-shots/recorded/', '.png')]:
            if source.startswith(prefix) and source.endswith(suffix):
                dest=Path(source[len(prefix):])
                break
        if dest is None:
            continue
        if not (str(dest).startswith(('apps/chat/src/test/', 'apps/files/src/test/')) and '..' not in dest.parts):
            raise SystemExit('Invalid source location')
        raw=z.read(source)
        if sha256(raw).hexdigest()!=checksums[source]:
            raise SystemExit('Input differs from packaged checksums')
        out=args.stage/dest
        out.parent.mkdir(parents=True,exist_ok=True)
        with out.open('xb') as target:
            target.write(raw)
        staged[dest.suffix[1:]]+=1
    if staged != {'kt':14,'png':49}:
        raise SystemExit('Unexpected synthetic matrix size')
import csv
with (Path(__file__).parent/'evidence/synthetic-inputs.tsv').open() as stream:
    inventory=list(csv.DictReader(stream,delimiter='\t'))
    if len(inventory) != 67:
        raise SystemExit('Unexpected fingerprint count')
    for row in inventory:
        entry=args.stage.parent/row['source']/row['path']
        if sha256(entry.read_bytes()).hexdigest()!=row['sha256']:
            raise SystemExit('Synthetic fixture differs from the reviewed comparison set')
print('Synthetic comparison inputs verified', staged)
