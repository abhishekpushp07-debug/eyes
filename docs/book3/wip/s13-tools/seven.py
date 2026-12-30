import sys,os
P='/home/user/wt/b/surfaces/src/main/kotlin/studio/surfaces/place/'; B='/tmp/claude-0/s/146179328951/scratchpad/worker-b/seven/'
br={'quarter':[(P+'PlaceSlip.kt','picture.maxHeight / HALF','picture.maxHeight / 4')],
'over':[(P+'PlaceBar.kt','if (listed) PlaceList(open) { PlaceOver(open, deeds) } else PlaceOver(open, deeds)','if (listed) PlaceList(open) {}\n            PlaceOver(open, deeds)')],
'sight':[(P+'PlaceA11y.kt','hidden > now)','hidden < 0 && hidden > now)')]}[sys.argv[2]]
os.makedirs(B,exist_ok=True)
for i,(f,a,b) in enumerate(br):
    if sys.argv[1]=='on':
        s=open(f).read(); assert s.count(a)==1,(f,a,s.count(a)); open(B+str(i),'w').write(s); open(f,'w').write(s.replace(a,b))
    else: open(f,'w').write(open(B+str(i)).read())
