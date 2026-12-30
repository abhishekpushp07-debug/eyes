import subprocess,re,sys
C='/home/user/eyes/surfaces/src/main/kotlin/studio/surfaces/timeline/'
M=[
('newestGoes','Holding.kt','(things + thing).takeLast(PAIR)','(things + thing).take(PAIR)'),
('inkOfSecond','FactPeek.kt','if (view.plan.parts(abreast)) Studio.colors.pin else high','high'),
('nightStaysUp','FactPeek.kt','view.axis?.let { glide.to(it.footed(NOTHING)) }','Unit'),
('noRoom','FactPeek.kt','it.footed(foot).seeing(last.from)','it.footed(foot)'),
('tallest','FactPeek.kt','.heightIn(max = tallest)',''),
('useLane','FactPeek.kt','            view.use(thing.fact.lane)\n',''),
('ringMiddle','HeldRing.kt','inside.sideOf(thing).lean','Side.MIDDLE.lean'),
('beadAll','FactPeek.kt','bead(thing in holding.things)','bead(true)'),
('nextDay','NightSentences.kt','if (fact.at.date == fact.shown.date) real else','if (true) real else'),
('said','FactPeek.kt','(listOf(words) + time + listOfNotNull(place, paper))','(listOf(words) + time + listOfNotNull(place))'),
]
only=sys.argv[1:]
for name,f,a,b in M:
    if only and name not in only: continue
    p=C+f; s=open(p).read()
    if s.count(a)!=1: print(name,'NOT UNIQUE',s.count(a),flush=True); continue
    open(p,'w').write(s.replace(a,b))
    try:
        r=subprocess.run("timeout 500 bash tools/book3/g.sh :surfaces:testDebugUnitTest --tests 'studio.surfaces.timeline.*' -x compileTitles",shell=True,cwd='/home/user/eyes',capture_output=True,text=True).stdout
    finally: open(p,'w').write(s)
    fails=re.findall(r'(\w+Test > \w+) FAILED',r); err=re.findall(r'e: file:.*?:(\d+:\d+ .*)',r)
    print(name,'CAUGHT' if fails else 'COMPILE '+str(err[:1]) if err else 'MISSED '+r.strip()[-120:],[x.split(' > ')[1] for x in fails][:4],flush=True)
