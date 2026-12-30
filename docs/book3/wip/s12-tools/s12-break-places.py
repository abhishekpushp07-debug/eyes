import subprocess,re,sys
C='/home/user/eyes/script/compiler/src/main/kotlin/studio/script/compiler/'
M=[
('samePaper','check/TwoPlacesCheck.kt','samePaper(a, b) || walked','walked'),
('walked','check/TwoPlacesCheck.kt','walked(a, b, clash) || asked','asked'),
('asked','check/TwoPlacesCheck.kt','asked(a, b) || !together','!together'),
('together','check/TwoPlacesCheck.kt',' || !together(a, b)',''),
('order','check/TwoPlacesCheck.kt','if (clash.first == a.fact) Finding(a, b, clash) else Finding(b, a, clash)','Finding(b, a, clash)'),
('oncePerPair','check/TwoPlacesCheck.kt','.groupBy { setOf(it.first.stand, it.second.stand) }','.groupBy { it }'),
('waysUsed','check/TwoPlacesCheck.kt','.clashes(ways).singleOrNull()','.clashes().singleOrNull()'),
('far','check/SceneWalk.kt','if (stage.far) return','if (false) return'),
('memory','check/SceneWalk.kt','.takeIf { refs[pc] !in back }',''),
('joined','check/SceneWalk.kt','ahead.remove(pc)?.let { stage = stage.joined(it) }','ahead.remove(pc)'),
('joinedFar','check/SceneWalk.kt','far = far || other.far','far = far'),
('joinedTimed','check/SceneWalk.kt','timed = timed && other.timed','timed = timed'),
('sceneNeedsClock','check/SceneWalk.kt','if (stage.place != null && stage.timed)','if (stage.place != null)'),
('optionSpot','check/SceneWalk.kt','read(spot.copy(option = option), def.outcome)','read(spot, def.outcome)'),
('nextScene','check/PeopleLines.kt','one.inc() == other','one <= other'),
('truth','check/PeopleLines.kt','checkNotNull(book).truth(stated.fact)','checkNotNull(book).let { stated.fact.let { f -> LaneFact(f.source, f.lane, f.at, place = f.place) } }'),
('aliases','check/PeopleLines.kt','(contact.aliases + contact.name)','listOf(contact.name)'),
('settled','check/OnePlay.kt','present == Presentation.PROOF -> result == ChoiceResult.RIGHT','present == Presentation.PROOF -> true'),
('missFlags','check/OnePlay.kt','def.options[option].flags.map(Fact::Flagged) + passed','listOf(passed)'),
('commit','check/OnePlay.kt','resolve == Resolution.COMMIT -> true','resolve == Resolution.COMMIT -> false'),
]
only=sys.argv[1:]
for name,f,a,b in M:
    if only and name not in only: continue
    p=C+f; s=open(p).read()
    if s.count(a)!=1: print(name,'NOT UNIQUE',s.count(a),flush=True); continue
    open(p,'w').write(s.replace(a,b))
    try:
        r=subprocess.run("timeout 280 bash tools/book3/p.sh :script:compiler:test --tests '*TwoPlacesCheckTest' --tests '*OnePlayTest' --tests '*SceneWalkTest' -x compileTitles",shell=True,cwd='/home/user/eyes',capture_output=True,text=True).stdout
    finally: open(p,'w').write(s)
    fails=re.findall(r'(\w+Test > \w+) FAILED',r); err=re.findall(r'e: file:.*?:(\d+:\d+ .*)',r)
    print(name,'CAUGHT' if fails else 'COMPILE '+str(err[:1]) if err else 'MISSED '+r.strip()[-120:],[x.split(' > ')[1] for x in fails][:3],flush=True)
