import subprocess,sys,os
R='/home/user/eyes/'; B=R+'script/compiler/src/main/kotlin/studio/script/compiler/book/'
T=['BookWordsTest','ClockHeardTest','TimelineBookTest','TimelineStepTest','BookPapersTest','CallRecordBookTest']
M=[
('thread kind ignored','BookNames.kt','it.id == thread && it.kind == ThreadKind.UNKNOWN_NUMBER','it.id == thread && false'),
('contact kind ignored','BookNames.kt','it.id == sender && it.kind == ContactKind.UNKNOWN_NUMBER','it.id == sender && false'),
('who may be the one','TimelineReader.kt','val shown = by == null || lane.value != by.value || !names.hides(found.target, by)','val shown = true'),
('who refused for everybody','TimelineReader.kt','lane.value != by.value || !names.hides(found.target, by)','lane.value != by.value'),
('who refused for others too','TimelineReader.kt','by == null || lane.value != by.value || ','by == null || '),
('no who needed','TimelineReader.kt','        if (names.hides(found.target, by)) return row.say("source", "Nobody knows whose number this is. $TELLS_OF")\n',''),
('morning at 0','TimelineReader.kt','const val MORNING = 360','const val MORNING = 0'),
('morning at 361','TimelineReader.kt','const val MORNING = 360','const val MORNING = 361'),
('morning at 359','TimelineReader.kt','const val MORNING = 360','const val MORNING = 359'),
('meant is the same day','TimelineReader.kt','const val A_DAY = 1_440L','const val A_DAY = 0L'),
('files are heard','BookSources.kt','return found.target is Target.Pin','return true'),
('a clue is not heard','BookSources.kt','return found.target is Target.Pin','return false'),
('branch without its first','BookSources.kt','line in it.firstItem..it.lastItem','line in it.firstItem.inc()..it.lastItem'),
('branch without its last','BookSources.kt','line in it.firstItem..it.lastItem','line in it.firstItem..<it.lastItem'),
('branch from the start','BookSources.kt','line in it.firstItem..it.lastItem','line in 0..it.lastItem'),
('branch to the end','BookSources.kt','line in it.firstItem..it.lastItem','line >= it.firstItem'),
('a clue does not travel','TimelineBook.kt','if (now || told is Target.Pin) this','if (now) this'),
('same episode too','TimelineBook.kt','order.drop(order.indexOf(clock.told.origin).inc())','order.drop(order.indexOf(clock.told.origin))'),
('nothing refused','TimelineBook.kt','clocks.filterNot { it.heard }','clocks.filter { false }'),
('all refused','TimelineBook.kt','clocks.filterNot { it.heard }','clocks'),
]
only=sys.argv[1:]
for n,f,a,b in M:
    if only and not any(o in n for o in only): continue
    p=B+f; s=open(p).read()
    if s.count(a)!=1: print('?? ',n,s.count(a)); continue
    open(p,'w').write(s.replace(a,b))
    try:
        cmd=['bash','tools/book3/p.sh',':script:compiler:test']+sum([['--tests','*'+t] for t in T],[])
        r=subprocess.run(cmd,cwd=R,capture_output=True,text=True,env={**os.environ,'WORKERS':'1'})
        o=r.stdout+r.stderr; last=o.strip().split('\n')[-1]
        fails=[l.split('>')[1].split()[0] for l in o.split('\n') if 'FAILED' in l and 'Test >' in l]
        kind='caught' if fails else ('COMPILE' if 'e: file' in o else ('SURVIVED' if r.returncode==0 else 'NOT RUN '+last))
        print(kind.ljust(9),n,fails[:3],flush=True)
    finally: open(p,'w').write(s)
