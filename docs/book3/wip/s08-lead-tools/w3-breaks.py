"""breaks.py A|B|...: puts the named breaks into the tree, prints which file; `breaks.py off` takes them out by git checkout of those files (they must be committed or saved first)."""
import sys, json, shutil, os
M='/home/user/s08-w3/surfaces/src/main/kotlin/studio/surfaces/bench/'
B='/tmp/claude-0/s/927380556413/scratchpad/w3/saved/'
sets={
'A':[('WrittenSound.kt','                if (aloud) liveRegion = LiveRegionMode.Polite\n',''),
     ('Faders.kt','set(hands().stepped(kind, to))','set(hands())'),
     ('TapeBrush.kt','if (folded) row * high else FIRST','if (folded) FIRST else FIRST'),
     ('Shelves.kt','        val said = words.measure(upTo(spare - peek))\n        val moved = tools.measure(upTo(maxOf(spare - said.height, peek)))\n','        val moved = tools.measure(upTo(maxOf(spare, peek)))\n        val said = words.measure(upTo(spare - moved.height))\n')],
'B':[('WrittenSound.kt','somethingBehind(page.something)','somethingBehind(false)'),
     ('Faders.kt','        stateDescription = words.text(P62Words.LEVEL, "level" to level.toString())\n',''),
     ('Strip.kt','stateDescription = words.spokenPlace(told)','stateDescription = words.spokenPlace(START)'),
     ('Shelves.kt','answers.place(FIRST, room.maxHeight - answers.height)','answers.place(FIRST, top + least.roundToPx())')],
}
os.makedirs(B,exist_ok=True)
if sys.argv[1]=='off':
    for f in os.listdir(B): shutil.move(B+f,M+f); print('back',f)
else:
    assert not os.listdir(B)
    for f,a,b in sets[sys.argv[1]]:
        s=open(M+f).read(); assert s.count(a)==1,(f,a,s.count(a))
        if not os.path.exists(B+f): shutil.copy2(M+f,B+f)
        open(M+f,'w').write(s.replace(a,b)); print('broken',f)
