#!/usr/bin/env python3
"""Lighter copies of the pictures for the web page (cache/…); the originals stay as they are. Run before build.cjs."""
import pathlib
from PIL import Image
ROOT=pathlib.Path(__file__).resolve().parent.parent; n=a=b=0
for f in [*ROOT.glob('art/*.webp'),*ROOT.glob('art_en/*.webp'),*ROOT.glob('chapters/*/art/*.webp')]:
    c=ROOT/'cache'/f.relative_to(ROOT)
    if c.exists() and c.stat().st_mtime>=f.stat().st_mtime: continue
    c.parent.mkdir(parents=True,exist_ok=True); im=Image.open(f); im=im.convert('RGBA' if 'A' in im.getbands() else 'RGB')
    if im.width>1440: im=im.resize((1440,round(im.height*1440/im.width)),Image.LANCZOS)
    im.save(c,quality=78,method=5)
    if c.stat().st_size>f.stat().st_size*.92: c.write_bytes(f.read_bytes())
    n+=1; a+=f.stat().st_size; b+=c.stat().st_size
print(n,'pictures',round(a/1e6,1),'→',round(b/1e6,1),'MB')
