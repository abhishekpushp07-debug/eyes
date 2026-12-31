"""Breaks for S15: P72.07 (13), P72.12 (7), P72.13 (4), base b6bca539f of book3/s15. TREE=<clean worktree of S15> python3 s15-breaks.py [07a 07b ...]
Only 07a ran, 30 December: 933 tests, GREEN, so nobody notices it (InHand.sends without `pc in named`). Stopped in the middle it leaves its break in the code: git status after every run."""
import subprocess,glob,re,html,json,os,sys
R=os.environ.get('TREE','/home/user/w0')+'/'; os.chdir(R)
Q='engine/src/main/kotlin/studio/engine/query/'; S='engine/src/main/kotlin/studio/engine/session/'; C='engine/src/main/kotlin/studio/engine/casefile/'; K='script/compiler/src/main/kotlin/studio/script/compiler/check/Pictures.kt'
B=[
('07a a picture that a line names later is not counted as brought',Q+'InHand.kt','(picture in body.assets || pc in named)','(picture in body.assets)'),
('07b the gallery does not count as a page',Q+'InHand.kt',' || lies(picture) ||\n',' ||\n'),
('07c a locked album is open',Q+'InHand.kt','album?.let { Door.Album(it) in shut } != true','album != null.toString()'),
('07d a forgotten picture still lies there',Q+'InHand.kt','.any { it.shelf != PhotoTable.Shelf.Gone }','.any()'),
('07e other papers are free too',Q+'OpenCase.kt','papers.toSet() == laid.toSet() && ',''),
('07f every message on the table is free',Q+'OpenCase.kt','?.let { it != words(laid) } == true',' != null'),
('07g the last table shows a message he may not see',Q+'OpenCase.kt','laid(thread, seq)?.takeIf(::shows) ?:','laid(thread, seq) ?:'),
('07h a thing of an older save falls off the table',S+'LaidThings.kt','table == null || table in asked','table in asked'),
('07i a changed table is free although it is an answer',Q+'CaseBoard.kt','(!holds && case.isReworded(table.papers))','case.isReworded(table.papers)'),
('07j the card of a clue does not show its picture',K,' || shown.pins[ref]?.card == asset',''),
('07k the check forgets that the phone forgets',K,'table?.shelf(it, now) != PhotoTable.Shelf.Gone','table?.shelf(it, now) != null || true'),
('07l a film of an old chat is gone',K,'it.episode == episode || !isPicture(it)','it.episode == episode'),
('07m a clue card is a page for what stands about it',K,'sent.filter { op(it) is Op.Say }','sent'),
('12a what he brought along counts as done there',S+'FlagsNow.kt','flags - held)\n\n    /** What','flags)\n\n    /** What'),
('12b nobody has to have lost a name',S+'FlagsNow.kt','(lost && (before + this)','((before + this)'),
('12c this evening itself may not leave the flag',S+'FlagsNow.kt','(before + this).none','before.none'),
('12d answers that do not fit say nothing at all',S+'FlagsNow.kt','left ?: offered.takeIf { renamed }.orEmpty()','left.orEmpty()'),
('12e a flag that is gone makes him forget',S+'FlagsNow.kt','old.flags.filter { it in known }','old.flags'),
('12f another number of hints makes him forget',S+'FlagsNow.kt','attempts.map { it.copy(hints = NO_HINTS) }','attempts.toList()'),
('12g his own edition is doubted too',S+'History.kt','val lost = !his && ','val lost = '),
('13a a paper stands there twice',C+'CaseFiles.kt','        .distinctBy { it.paper.id }\n',''),
('13b the script says on which evening it came',C+'CaseFiles.kt','        .sortedBy { received(it.paper.id) != it.evening.number }\n',''),
('13c a paper he never had is his',C+'CaseFiles.kt','        .filter { !isOver(it.evening) || received(it.paper.id) != null }\n',''),
('13d the last evening that holds a paper is its first',C+'Chapters.kt','carries.indexOfFirst { pin in it','carries.indexOfLast { pin in it'),
]
def near(f):
    if 'check/' in f: return ":script:compiler:test --tests '*Picture*' --tests '*FairPlay*' --tests '*PhotoBinding*' :sim:test --tests '*Proof*' --tests '*PictureInHand*'"
    if 'casefile' in f or 'FlagsNow' in f or 'History' in f: return ":engine:test --tests '*.casefile.*' --tests '*History*' --tests '*Season*' --tests '*Update*'"
    return ":engine:test --tests '*.query.*' --tests '*Laid*' --tests '*Table*' :sim:test --tests '*Proof*' --tests '*PictureInHand*'"
def run(t):
    for d in ('engine','sim','script/compiler'): subprocess.run(f'rm -rf {d}/build/test-results',shell=True)
    o=subprocess.run(f'bash tools/book3/p.sh --continue {t}',shell=True,capture_output=True,text=True).stdout.strip().split('\n')[-1]
    red=[];n=0
    for f in glob.glob('*/build/test-results/test/*.xml')+glob.glob('script/*/build/test-results/test/*.xml'):
        x=open(f,errors='replace').read(); n+=x.count('<testcase ')
        for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*?>\s*<failure',x): red.append(m[2].split('.')[-1]+'.'+html.unescape(m[1])[:70])
    err=''
    if n==0: err=subprocess.run("grep -hE '^e: ' $(ls -t build/book3-logs/*.log | head -1) | head -2 | cut -c1-240",shell=True,capture_output=True,text=True).stdout
    return n,red,err,o[:90]
if __name__=='__main__':
    want=sys.argv[1:]; out={}
    print('clean',[run(t) for t in sorted({near(b[1]) for b in B})] if not want else '',flush=True)
    for name,f,a,b in B:
        if want and name.split()[0] not in want: continue
        s=open(f).read()
        if s.count(a)!=1: print(name,'| PATTERN',s.count(a),flush=True); continue
        open(f,'w').write(s.replace(a,b))
        try: n,red,err,o=run(near(f))
        finally: open(f,'w').write(s)
        print(name,'|',n,'tests |','NOTICED '+str(len(red))+' '+red[0] if red else ('DOES NOT COMPILE '+err if n==0 else '*** GREEN'),flush=True)
