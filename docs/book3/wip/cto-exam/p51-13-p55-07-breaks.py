# From the root of a tree of its own; it checks out the commit it speaks of.
import subprocess,re,time
R='./'
subprocess.run(['git','checkout','-q','--detach','7983e859a'],cwd=R,check=True)
I='script/cli/src/main/kotlin/studio/script/cli/IntakeReport.kt';C='script/cli/src/main/kotlin/studio/script/cli/BookCommands.kt';W='script/compiler/src/main/kotlin/studio/script/compiler/check/WaitsFor.kt'
IT=[':script:cli:test','--tests','*IntakeTest','--tests','*IntakePageTest']; WT=[':script:compiler:test','--tests','*WaitsFor*','--tests','*KnownFindings*']
B=[('i0 whole',I,None,None,IT),
('i1 the name of a new thing is printed',I,'need.strange(thing) to','need.known() to',IT),
('i2 the json gives the name of a new thing',I,'if (state != NeedState.New) put("name", name)','put("name", name)',IT),
('i3 a failure says what it had read',C,'output.appendLine("The chapters could not','output.appendLine("${it.message} The chapters could not',IT),
('i4 any folder may be read',C,'root.draftFolder(folder)','root.resolve(folder)',IT),
('i5 the questions are not on the page',I,'findings("Questions for you", intake.questions)','',IT),
('i6 a rule is called by its own words',I,'?: "rule"','?: id',IT),
('i7 what was left aside is not said',I,'aside.words()?.let {','null?.let {',IT),
('w0 whole',W,None,None,WT),
('w1 a release goes in spite of it',W,'open.map { known.held(it.problem(". ", it.forGood())) }','open.map { it.problem(". ", it.forGood()) }',WT),
('w2 two words are a reason',W,'const val A_REASON = 3','const val A_REASON = 2',WT),
('w3 nobody signs',W,'by.isNullOrBlank() -> NO_NAME','by == "-" -> NO_NAME',WT),
('w4 a draft names every place',W,'open.groupBy { it.placed.need.title }','open.groupBy { it.placed.need.ref }',WT),
('w5 two rows for one thing pass',W,'first != row && mine.none { it.rows.first() == row } -> {','first != row && mine.isEmpty() -> {',WT),
('w6 a row reaches into another season',W,'it.pack.header.season == at.season && ','',WT),
('w7 what stays text holds a release',W,'asked.filter { it.open && it.row()?.met != Met.TEXT }','asked.filter { it.open }',WT),
('w8 an unsigned row is a warning in a release',W,'if (held) Severity.ERROR else Severity.WARNING','Severity.WARNING',WT),
('w9 a row for what plays is not named',W,'still -> PLAYS\n','still -> null\n',WT)]
for name,f,a,b,t in B:
    s=open(R+f).read(); n=s
    if a:
        if s.count(a)!=1: print(name,'NOT APPLIED',s.count(a),flush=True); continue
        n=s.replace(a,b)
    open(R+f,'w').write(n)
    try:
        k=time.time(); p=subprocess.run(['bash','tools/book3/g.sh',*t],cwd=R,capture_output=True,text=True); o=p.stdout+p.stderr
        log=re.search(r'log (build/\S+)',o); l=open(R+log[1]).read() if log else o
        names=sorted(set(re.findall(r'^(\w+Test > .*?) FAILED',l,re.M)))
        print(name,'->','noticed' if names else 'NO COMPILE' if '\ne: ' in l else 'ALIVE' if p.returncode==0 else f'exit {p.returncode}',names[:4],re.findall(r'\d+ tests, \d+ failed',o),re.findall(r'\ne: .{0,160}',l)[:1],round(time.time()-k),'s',flush=True)
    finally: open(R+f,'w').write(s)
print('DONE',flush=True)
