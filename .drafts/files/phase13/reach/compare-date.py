from pathlib import Path
from json import loads
from sys import argv
a,b=map(Path,argv[1:])
for index in sorted(b.glob('*/index.json')):
    old=a/index.parent.name
    new=index.parent
    records=loads(index.read_bytes())
    records['files']=[e for e in records['files'] if e['path']!='catalog.days']
    assert loads((old/'index.json').read_bytes())==records
    files=sorted(old.rglob('*.pack'))
    assert files
    assert {f.relative_to(old) for f in files}=={f.relative_to(new) for f in new.rglob('*.pack')}
    assert all(f.read_bytes()==(new/f.relative_to(old)).read_bytes() for f in files)
    print(f'packs={len(files)} byte_for_byte_equal=true original_index_records_identical=true')
