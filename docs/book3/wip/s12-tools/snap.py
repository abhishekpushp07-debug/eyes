import sys
from PIL import Image
D='/home/user/eyes-c/surfaces/src/test/snapshots/'; O='/tmp/claude-0/s/489738367138/scratchpad/pictures/'
ims=[Image.open(D+n+'.png').convert('RGB') for n in sys.argv[2:]]
h=max(i.height for i in ims); w=sum(i.width for i in ims)+20*(len(ims)-1)
s=Image.new('RGB',(w,h),(120,120,120)); x=0
for i in ims: s.paste(i,(x,0)); x+=i.width+20
s.save(O+sys.argv[1]+'.png'); print(s.size)
