"""Round 3: the short sheet on which each judge marks BOTH pages, from the pages alone (CTO-REVIEW, 'For round 3', part 6).
Only factors of parts 1, 2, 4, 8, 9 that can be asked of any story. G-numbers are the numbers of the 120 they come from."""
import pathlib
R=pathlib.Path('/home/claude/judge/r3')
PARTN={1:'Suspense',2:'Logic and honesty',4:'People',8:'Flow',9:'Last moments'}
G={ # number: (part, name, question)
1:(1,'One question','Is there one question that carries the whole story, and can a reader say it in his own words from the first part to the last minute?'),
2:(1,'A question for every part','Has every part a question of its own, short enough to say in one breath, that really drives what happens in it?'),
3:(1,'Every answer opens a larger question','Does every answer cost something and open a larger question, so that one wants to know more and go deeper, part after part? Go through all the parts.'),
4:(1,'Every part truly answers something','Does every part truly answer something, or does one only postpone?'),
5:(1,'Open questions, counted','At every point, are there at most four large questions in the reader\'s head, with the smaller ones hidden inside them?'),
6:(1,'Always three under suspicion','At the end of every part, are at least three suspicions alive, the truth among them from the first third on, never the loudest name and never one that nobody mentions?'),
7:(1,'The turn comes through what one has seen','Do the reversals come out of things the reader has himself been shown or has done, and not from somebody simply telling him?'),
8:(1,'A turn nobody can foresee','Name the great turns. For each: what does every reader expect, what does a clever reader expect, and is the turn beyond both, with earlier moments that now mean something else?'),
9:(1,'The reader knows first','Does the reader see a danger or a truth before the people do, and does he then have to watch them go on as if nothing were the matter?'),
10:(1,'The danger changes','Does the danger grow by kind (a life, a name, a trust, what somebody believes about himself) and not only by size?'),
11:(1,'The other side moves too','In every part, does the other side do something of its own, for its own reason, that makes sense when one learns of it later?'),
12:(1,'A clock that hurts','In every part something presses. Does one see it come closer, with too little time for two good things?'),
13:(2,'Three clues for every great truth','Take every great truth. Has it three clues that do not depend on each other, of different kinds, in different parts?'),
14:(2,'A clue is seen, and found again','Is every clue seen before it is needed, in a place where one can find it again? Name each one that is not.'),
15:(2,'Nothing opens too early','Is any truth given away, in what the reader sees, before the part that pays it?'),
18:(2,'A plan without luck','Left alone, would the plan of the guilty succeed without luck and without the author\'s help? Where does luck carry it?'),
19:(2,'The day of the guilty','Hour by hour: can each of the guilty be where he or she has to be, in every part?'),
20:(2,'Nobody is a fool','At every turn: why do they not simply call, ask, leave, or go to the police? Is anybody blind or careless only because the plot needs it? And does chance ever help the heroes?'),
21:(2,'Who knows what, since when','Does anybody say or do something that he cannot know yet?'),
22:(2,'Days, hours, ages, distances','Do the days, the hours, the ages, the years since each event and the ways from place to place agree, everywhere?'),
23:(2,'The reason is true','For each of the guilty: is the reason clear, strong and human, so that a decent person says: in that place, I might have? Why this victim, why now, why in this way?'),
24:(2,'A wrong suspicion has its truth too','When a wrong suspect is cleared, does one learn something true about that person instead, and does it matter?'),
37:(4,'The people we follow','Of each of them: a want, a fear, a contradiction, a habit, something he or she is good at. Does one love them although they did what they did?'),
40:(4,'The one on the other side','Does one feel for him or her before, during and after the truth? Are the care real and the deed unforgivable at the same time, and can one feel both?'),
44:(4,'The others','Has each of the smaller people one line of engine and one moment of grace? Is any of them a stock figure? Which could one not tell apart?'),
45:(4,'First love, then danger','Before each danger, is there a minute in which this person is funny, clumsy, generous or good at something?'),
46:(4,'Change','Are the leads other people at the end, and can one name the step at which each of them changed?'),
47:(4,'Guilt and dignity','Violence, death and the guilt of the living: are they treated with truth and dignity, never used for shock, never preached about? Does the story leave the judgment to the reader?'),
48:(4,'Whom one will miss','When it is over, whom and what will one miss? Will people in their twenties love these people?'),
85:(8,'From one part to the next','Does every part begin because of the one before?'),
86:(8,'Inside a part: therefore, but','Inside each part, are the scenes joined by "therefore" and "but", and never by "and then"?'),
87:(8,'No two neighbours alike','Lay the parts side by side: do two neighbours have the same shape, the same curve, the same kind of rescue?'),
88:(8,'The rise and fall of the whole','Are the rise, the false summit, the lowest point and the climax in the right places? Does the middle sag?'),
89:(8,'Breath and laughter','After two tight scenes a breath, after the worst moment something small and warm, a laugh that comes out of a person: is it so?'),
91:(8,'Nothing is idle','What could go without being missed: scenes, objects, people, rules? The more you find, the lower the mark.'),
92:(8,'It is understood as it happens','Who does what to whom, because of what: does one understand it when it happens, from this page alone? Go through all the parts.'),
93:(8,'Threads are closed','Is every thread that is opened closed? Do clues from long ago come back before they are needed?'),
96:(8,'Where one would stop','Where would one put it down and not take it up again? Name the places in order of danger.'),
97:(9,'The line one tells a friend','Has each part one line that one tells a friend the next day, and would the friend, who knows nothing, want it?'),
98:(9,'The last moments','Is each last moment a picture or a line that bends something earlier in its part?'),
99:(9,'No two alike, no cheat','Are never two last moments of one kind in a row? Is none a mere interruption, and is none taken back by the next part?'),
100:(9,'The next part tonight','At the end of each part: would one go on to the next tonight, and why? Go through them one by one.'),
101:(9,'Beginnings','Does the first half minute of every part pull?'),
102:(9,'The first three parts','Do the first three parts hold somebody who has a hundred other things to do?'),
103:(9,'The greatest blow','Is the greatest blow of the story prepared, placed and followed as it deserves?'),
106:(9,'The last hour','The last hour: is it clear what waits, what is at stake, and what is chosen? Does it press?'),
108:(9,'After the end','What stays when it is over? Does one want to go through it again, and does the second time give something new?'),
}
VITALG=[3,20,48,92,100]
def deal():
    D={1:[],2:[],3:[],4:[]}
    for p in (1,2,4,8,9):
        rest=[n for n in G if G[n][0]==p and n not in VITALG]
        for i,n in enumerate(rest):
            for j in ((1,2) if i%2==0 else (3,4)): D[j].append(n)
    for j in D: D[j]=sorted(D[j]+VITALG)
    return D
HOW='''# The two pages side by side

NQ questions that can be asked of any story told in parts. You mark **both** pages on each of them, from the two pages alone: nothing else is open yet, and nothing else counts here.

## How to fill it

One block for each question, in the order of the numbers, into `out/compare.md`:

```
## G020 · one 6 · two 8
- one: one:231, one:340 - what earns and what costs the mark there
- two: two:88 - the same for the other page
```

The heading line has exactly this form, with two whole numbers from 0 to 10: a program reads it. `one:231` is line 231 of `one/STAGE-1.md`, `two:88` line 88 of `two/STAGE-1.md`.

**The marks.** 10: nothing to change. 9: the editor of the best studio in the world would let it stand. 8: good, and a careful reader feels it sag once. 7: it sags more than once. 6: it works only because the reader is willing. 5: half of it works. 4 or less: it has to be made anew. Between two marks take the lower one. Nobody rounds up.

- **The same hardness for both.** The owner's word for this round is "be brutal", and it holds for both pages alike. Neither gets a point for being the one your brief is about, and neither for being the stranger. Neither gets a point for what it promises.
- **Each against the measure, not against the other.** Mark the first, then the second. Then look at the two numbers side by side and ask: is this what I mean? If the weaker one stands higher, one of the two marks is wrong.
- **Go through the parts.** Where a question says "every part", go through all the parts of each page before you mark, and name the ones that fail.
- **Every mark has its line**, also a 9. No invented fault.
- The two stories are of different length and kind. That is no merit and no fault. A page with more parts has more places at which to fail and more at which to shine; mark what stands.
'''
def write(j,path):
    N=len(deal()[j]); s=[HOW.replace('NQ questions',f'{N} questions'),'',f'## Your {N}','']
    last=0
    for n in deal()[j]:
        p=G[n][0]
        if p!=last: s+=['',f'### {PARTN[p]}','']; last=p
        s.append(f'- **G{n:03d} · {G[n][1]}** · {G[n][2]}')
    s+=['',f'## After the {N} blocks','','```','## The two, in five sentences','<what each of these two pages is best at, what each is worst at, and which of the two you would rather be shown the next part of tonight, and why>','```','']
    path.write_text('\n'.join(s),encoding='utf-8')
if __name__=='__main__':
    D=deal()
    for j,d in ((1,'judge'),(2,'judge2'),(3,'judge3'),(4,'judge4')):
        write(j,R/d/'COMPARE.md')
    print({j:len(D[j]) for j in D}); 
    from collections import Counter
    c=Counter(n for j in D for n in D[j]); print(sorted(Counter(c.values()).items()), len(G))
