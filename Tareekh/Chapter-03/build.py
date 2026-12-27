"""Python 3.9 or later. Offline, standard library only."""
import base64, json, re
from pathlib import Path
base=Path(__file__).resolve().parent
a=base/'assets'
s=(a/'player.html').read_text(encoding='utf8')
def asset(m):
 name=m[1]
 if name in ('chapter','people','previous'):
  d=json.loads((a/(name+'.json')).read_text(encoding='utf8'))
  if name=='chapter':
   ids=[i['i'] for i in d['ev']]
   assert len(ids)==len(set(ids)) and d['n']==3
  return json.dumps(d,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
 if name=='clip': return 'data:video/mp4;base64,'+base64.b64encode((a/'opening.mp4').read_bytes()).decode()
 return base64.b64encode((a/name).read_bytes()).decode()
dest=base/'Tareekh-Chapter-03.html'
dest.write_bytes(re.sub('@@([A-Za-z0-9.-]+)@@',asset,s).encode('utf8'))
print(dest.name,dest.stat().st_size,'bytes')
