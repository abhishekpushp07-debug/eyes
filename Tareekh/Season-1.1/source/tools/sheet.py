#!/usr/bin/env python3
"""python3 tools/sheet.py 04 [390x844-hi] [--from 0 --count 12]  →  review/cNN/sheet-<size>-<k>.jpg, 12 screens on each"""
import pathlib, sys
from PIL import Image, ImageDraw
ROOT = pathlib.Path(__file__).resolve().parent.parent; NN = str(int(sys.argv[1])).zfill(2); base = ROOT/f'review/c{NN}/shots'
sets = [sys.argv[2]] if len(sys.argv) > 2 else sorted(x.name for x in base.iterdir() if x.is_dir())
for s in sets:
    files = sorted((base/s).glob('*.jpg')); wide = int(s.split('x')[0]) > int(s.split('x')[1].split('-')[0]); cols,per,w = (3,9,520) if wide else (6,12,300)
    for k in range(0,len(files),per):
        ims = [(f.stem,Image.open(f).convert('RGB')) for f in files[k:k+per]]; h = max(int(i.height*w/i.width) for _,i in ims); rows = -(-len(ims)//cols)
        out = Image.new('RGB',(cols*(w+10)+10,rows*(h+34)+10),'#222'); d = ImageDraw.Draw(out)
        for i,(n,im) in enumerate(ims): x,y = 10+(i%cols)*(w+10),10+(i//cols)*(h+34); out.paste(im.resize((w,int(im.height*w/im.width))),(x,y+22)); d.text((x,y+4),n,fill='white')
        p = ROOT/f'review/c{NN}/sheet-{s}-{k//per+1}.jpg'; out.save(p,quality=82); print(p.relative_to(ROOT))
