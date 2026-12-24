from datetime import date, datetime
from pathlib import Path
from gzip import decompress
from hashlib import sha256
from struct import pack, unpack
import json
import sys

def raw(data):
    return json.dumps(data, separators=(',',':'), ensure_ascii=False, sort_keys=True).encode()

def verify(root):
    original=(root/'index.json').read_bytes()
    index=json.loads(original)
    assert raw(index)==original
    existing={e['path']:e for e in index['files']}
    def read_pack(key):
        payload=(root/key).read_bytes()
        assert sha256(payload).hexdigest()==existing[key]['sha256']
        assert len(payload)==existing[key]['size']
        assert payload[:4]==b'STPK'
        return json.loads(decompress(payload[5:]))
    title=read_pack('title.pack')
    def produce():
        days=[]
        for season in title['catalog']['seasons']:
            for episode in season['episodes']:
                key=f"{season['id']}/e{episode['number']:02}.pack"
                header=read_pack(key)['header']
                assert header['season']==season['id'] and header['episode']==episode['number']
                assert header['title']==title['catalog']['id']
                day=datetime.strptime(header['date'],'%d %b %Y').date()
                days.append((day-date(1970,1,1)).days)
        encoded=pack('>'+str(len(days))+'i', *days)
        assert list(unpack('>'+str(len(days))+'i', encoded))==days
        return encoded
    payload=produce()
    assert produce()==payload
    plain=[e for e in index['files'] if e['path']!='catalog.days']
    old=raw(index | {'files':plain})
    record={'path':'catalog.days','sha256':sha256(payload).hexdigest(),'size':len(payload)}
    assert len(raw(record))==107+len(str(len(payload)))
    new=raw(index | {'files':sorted(plain+[record],key=lambda e:e['path'])})
    if 'catalog.days' in existing:
        assert original==new and (root/'catalog.days').read_bytes()==payload
    print(f"episodes={len(payload)//4} days_bytes={len(payload)} index_delta={len(new)-len(old)} total_delta={len(new)+len(payload)-len(old)} reproducible=true verified_indexed_days={'catalog.days' in existing}")

paths=sorted(Path(sys.argv[1]).glob('*/index.json'))
assert paths
for p in paths: verify(p.parent)
