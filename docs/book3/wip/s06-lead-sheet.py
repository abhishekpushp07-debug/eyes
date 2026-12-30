import sys
from pathlib import Path
from PIL import Image
out, *names = sys.argv[1:]
ims=[Image.open(n).convert('RGB') for n in names]
h=max(i.height for i in ims); w=sum(i.width+8 for i in ims)
s=Image.new('RGB',(w,h),(200,40,120)); x=0
for i in ims: s.paste(i,(x,0)); x+=i.width+8
s.save(out)
