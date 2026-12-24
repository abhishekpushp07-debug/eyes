from pathlib import Path
from collections import Counter
import re, sys
from PIL import Image
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path('/workspace/runB/kit')
kit=root/'ui/kit/src/test/snapshots'
testkit=root/'ui/testkit/src/test/snapshots'
static,motion,matrix,types=[],[],[],[]
for path in sorted(kit.glob('kit-*.png')):
    name=path.name
    (motion if '-reduced-' in name or '-normal-' in name else static).append(path)
matrix=sorted(testkit.glob('matrix-*.png'))
types=sorted(kit.glob('type-*.png'))
for name,paths,expected in (('Type',types,6),('Matrix',matrix,4),('Gallery',static,84),('Motion',motion,10)):
    print(name, len(paths), '/', expected,'bytes',sum(p.stat().st_size for p in paths), 'max', max([p.stat().st_size for p in paths], default=0))
    for path in paths:
        with Image.open(path) as image:
            pixels=image.load()
            w,h=image.size
            dims=re.search(r'-w(\d+)dp-h(\d+)dp-',path.name)
            if not dims or image.size!=tuple(map(int,dims.groups())): print('bad dimensions',path.name,image.size)
            if path.stat().st_size>=60000: print('size',path.name,path.stat().st_size)
            if name=='Motion':
                part=h//3
                counts=[]
                for t in range(3):
                    background=pixels[0,part*t]
                    counts.append(sum(pixels[x,y]!=background for x in range(w) for y in range(part*t,part*(t+1))))
                if len(set(counts))==1 or counts[2]==0: print('motion review',path.name,counts)
            else:
                background=pixels[0,0]
                top=next((y for y in range(h) if any(pixels[x,y]!=background for x in range(w))),None)
                bottom=next((h-1-y for y in reversed(range(h)) if any(pixels[x,y]!=background for x in range(w))),None)
                if top is None or min(top,bottom)<4: print('edge review',path.name,top,bottom)
