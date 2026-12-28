"""Build an offline edition with Python 3.9+."""
import base64,json,re,sys
from pathlib import Path
folder=Path(__file__).resolve().parent
root=folder/'assets'
def read(n):return (root/n).read_text(encoding="utf-8")
def pack(x):return json.dumps(x,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
def b64(n):return base64.b64encode((root/n).read_bytes()).decode()
n=int(sys.argv[1]) if len(sys.argv)>1 else 4
cs=[json.loads(read(f'{i:02}.json')) for i in range(1,n+1)]
for i,c in enumerate(cs,1):
 assert c['n']==i and len({v['i'] for v in c['ev']})==len(c['ev'])
fonts=''.join('@font-face{font-family:%s;font-weight:%d;src:url(data:font/ttf;base64,%s)}'%(family,weight,b64(file+'.ttf')) for family,weight,file in [('ink',700,'heading'),('plain',400,'reader'),('plain',700,'reader-bold'),('press',400,'mono'),('title',700,'hindi')])
fonts+='.cover:before{background-image:url(data:image/png;base64,'+b64('cover.png')+')}'
parts={'count':str(n),'fonts':fonts,'edition':read('edition.css'),'chapters':pack(cs),'people':pack(json.loads(read('people.json'))),'game':read('game.js'),'art':read('oldart.js')+read('lens.js'),'extra':read('extra.js')}
s=re.sub(r'@@([A-Za-z0-9.-]+)@@',lambda m:parts[m[1]] if m[1] in parts else b64(m[1]),read('player.html'))
dest=folder/'Tareekh-Chapter-04.html';dest.write_bytes(s.encode())
print('Tareekh-Chapter-04.html',len(s.encode()),'bytes')
