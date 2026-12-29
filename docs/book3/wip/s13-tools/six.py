import sys,os
P='/home/user/wt/b/surfaces/src/main/kotlin/studio/surfaces/place/'; B='/tmp/claude-0/s/146179328951/scratchpad/worker-b/six/'
A=P+'PlaceA11y.kt'
br={'a':[(A,'if (state.at.showing == Showing.ROOM) around(state.at.stand, words) else outside(state.at, words)','around(state.at.stand, words) + outside(state.at.copy(showing = Showing.PLAN), words)'),
(A,'Side.RIGHT to P68Words.RIGHT','Side.RIGHT to P68Words.LEFT'),
(A,'open.touch(listOf(row.id))','open.change(state.copy(thing = row.id))'),
(A,'?.isTouchExplorationEnabled == true','?.isTouchExplorationEnabled == null'),
(A,'look.heading + degrees','look.heading - degrees')],
'b':[(P+'PlaceBar.kt','quiet = listed','quiet = false'),(P+'PlaceSlip.kt','picture.maxHeight / HALF','picture.maxHeight / 4')]}[sys.argv[2]]
os.makedirs(B,exist_ok=True)
fs=sorted({b[0] for b in br})
if sys.argv[1]=='on':
    for i,f in enumerate(fs): open(B+str(i),'w').write(open(f).read())
    for f,a,b in br:
        s=open(f).read(); assert s.count(a)==1,(f,a,s.count(a)); open(f,'w').write(s.replace(a,b))
else:
    for i,f in enumerate(fs): open(f,'w').write(open(B+str(i)).read())
