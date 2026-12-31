import sys
P='surfaces/src/main/kotlin/studio/surfaces/paper/PaperDesk.kt'
C='ui/phone/src/main/kotlin/studio/ui/phone/paper/TypedCut.kt'
H='surfaces/src/main/kotlin/studio/surfaces/paper/HabitRows.kt'
T='start.takeIf { proof.isEmpty() }'
B={'told':(P,T,'start'),
 'never':(P,T,'null'),
 'height':(C,'.heightIn(min = maxOf(paper.height(trait), beside.height(trait)))','.heightIn(TALL.dp, TALL.dp)'),
 'bare':(H,'row.says(lex, listOf(row.first, row.second).filter { it.shown(row.id) == null })','row.says(lex)'),
 'beside':(C,'maxOf(paper.height(trait), beside.height(trait))','paper.height(trait)')}
back=sys.argv[1]=='back'
for n in sys.argv[2:]:
    f,a,b=B[n]; s=open(f).read()
    if back: a,b=b,a
    assert s.count(a)==1 or back,(n,s.count(a))
    if back: # only the changed place
        import subprocess; continue
    open(f,'w').write(s.replace(a,b))
