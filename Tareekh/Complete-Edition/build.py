"""Build an offline edition with Python 3.9+."""
import base64,json,re,sys
from pathlib import Path
root=Path(__file__).resolve().parent
def read(n):return (root/n).read_text(encoding="utf-8")
def pack(x):return json.dumps(x,ensure_ascii=False,separators=(',',':')).replace('</','<\\/')
def b64(n):
 f=root/'lite'/('cover.webp' if n=='1.png' else n)
 if hd or not f.exists():f=root/'art'/n
 return base64.b64encode(f.read_bytes()).decode()
args=[x for x in sys.argv[1:] if x!='--hd']
n=int(args[0]) if args else 15
hd='--hd' in sys.argv
cs=[json.loads(read(f'{i:02}.json')) for i in range(1,n+1)]
for i,c in enumerate(cs,1):
 assert c['n']==i and len({v['i'] for v in c['ev']})==len(c['ev'])
fonts=''.join('@font-face{font-family:%s;font-weight:%d;src:url(data:font/ttf;base64,%s)}'%(family,weight,b64(file+'.ttf')) for family,weight,file in [('ink',700,'heading'),('plain',400,'reader'),('plain',700,'reader-bold'),('press',400,'mono'),('title',700,'hindi')])
fonts+='.cover:before{background-image:url(data:image/'+('png' if hd else 'webp')+';base64,'+b64('1.png')+')}'
parts={'count':str(n),'fonts':fonts,'edition':read('edition.css'),'chapters':pack(cs),'people':pack(json.loads(read('people.json'))),'game':read('game.js'),'art':read('oldart.js')+read('lens.js')+'\n'+read('details.js'),'extra':read('extra.js')}
s=re.sub(r'@@([A-Za-z0-9.-]+)@@',lambda m:parts[m[1]] if m[1] in parts else b64(m[1]),read('player.html'))
dest=root/'Tareekh.html';dest.write_bytes(s.encode())
print('Tareekh.html',n,'chapters',len(s.encode()),'bytes')
