import pathlib, shutil
from factors import *
R=pathlib.Path('/home/claude/judge/r3')
HOW='''## How to fill it

One block for each factor, in the order of the numbers, into `out/factors.md`:

```
## F037 · Mysa · 7
- Best: S1:75 "..." - why this place earns the mark
- Worst: S1:383, SPEC:228 - what is wrong there
- Costs the player: ...
- Where the cure lies: ... (the direction, and what else it touches; you write no lines for him)
- Sure: yes   (or: unsure, and what would settle it)
```

The heading line has exactly this form, with a whole number from 0 to 10 at its end: a program reads it.

**The marks.** 10: nothing to change. 9: the editor of the best studio in the world would let it stand. 8: good, and a careful reader feels it sag once. 7: it sags more than once. 6: it works only because the reader is willing. 5: half of it works. 4 or less: it has to be made anew. Between two marks take the lower one. Nobody rounds up.

- **Every factor for itself.** One fault that you hate does not spoil ten factors, and one scene that you love does not lift them. The marks differ where the work differs. A sheet full of sevens says nothing.
- **Go through the chapters.** Where a factor says "every chapter", go through all fifteen before you mark, and name the ones that fail.
- **Every mark has its lines.** `S1:148` is a line of `STAGE-1.md`, `SPEC:154` one of the workshop, `SEASON:`, `book:`, `ch1:` the others. Check a claim in the files before you write it.
- You judge the season as both pages hold it. What stands only in the workshop counts for the logic of the plan. For F120 only the page itself counts, as you met it at your first reading.
- A mark of 9 or 10 needs its proof as much as a 4 does.
- **The owner's word for this round is "be brutal".** No point for intention, for effort or for what the workshop promises. A doubt that the page leaves costs the page the point. And no invented fault: every fault has its line.
- **His second word: "Ekdum Sherlock Holmes ke level ka suspense chahiye aur Agatha Christie ke level ka."** For everything that concerns suspense, clues, suspects and the fairness of the mystery, that is the measure. A 9 says: it stands beside them.
'''
def write_sheet(j,path):
    s=['# The factor sheet · forty factors','',
       'The owner wants the season judged on 120 factors. They are the ten parts of `DNA-RULES.md`, part J, twelve factors to a part. Forty of them are yours. The weightiest are marked by more than one judge, none of whom sees the others. You do not know which those are, and you do not ask.','',HOW,'','## Your forty','']
    last=0
    for n in sheet(j):
        p=(n-1)//12
        if p+1!=last: s+=['',f'### Part {p+1} · {PARTS[p]}','']; last=p+1
        s.append(f'- **F{n:03d} · {F[n][0]}** · {F[n][1]}')
    s+=['','## After the forty blocks','','```','## The five heaviest things','<across all your factors, the heaviest first: where, what, what it costs the player, where the cure lies>','','## Gates 38 to 45','<anything broken that you met on the way, with the smallest place at which it breaks; or "none met">','','## Not to be touched','<at most seven places of which not a word should change, and why>','```','']
    path.write_text('\n'.join(s),encoding='utf-8')
write_sheet(1,R/'judge'/'FACTORS.md')
for j in (2,3,4):
    d=R/f'judge{j}'; (d/'out').mkdir(parents=True,exist_ok=True)
    write_sheet(j,d/'FACTORS.md')
print(sum(1 for _ in open(R/'judge2'/'FACTORS.md')))
