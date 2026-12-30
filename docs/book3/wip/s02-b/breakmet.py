import subprocess,os,shutil
R='$S/b/'; T=R+'t18/engine/src/main/kotlin/studio/engine/phone/'
cases=[
 ('his own lines name him','Met.kt','reader(row, lies) != who && ',''),
 ('what just arrived counts as seen','Phones.kt','frame.view.names(who.id, phones, hand.since)','frame.view.names(who.id, phones, frame.view.revealed.inc())'),
 ('a phone never held counts','Met.kt','?.takeIf { it.id in held }',''),
 ('anybody in the group counts','Met.kt','thread.kind != ThreadKind.GROUP && who in thread.members','who in thread.members'),
 ('a nameless chat counts','Met.kt','thread.kind !in NAMELESS &&','true &&'),
 ('himself is a stranger','Phones.kt','it.kind == ContactKind.ME || met()','met()'),
]
for name,f,a,b in cases:
    s=open(T+f).read(); assert s.count(a)==1,(name,s.count(a))
    d=R+'brk/out'; shutil.rmtree(d,ignore_errors=True); os.makedirs(d); src=R+'brk/'+f; open(src,'w').write(s.replace(a,b))
    e=dict(os.environ,BRK=d)
    c=subprocess.run(['bash',R+'k1b.sh','engine','main',src],env=e,capture_output=True,text=True).stdout
    o=subprocess.run(['bash',R+'jub.sh','engine','studio.engine.OwnerMetTest'],env=e,cwd=R+'t18',capture_output=True,text=True).stdout
    print('==',name,c.strip()[:300]); print('\n'.join(l[:170] for l in o.split('\n') if l.startswith(('OK','Tests run','java.lang')) or l[:2] in('1)','2)','3)','4)')),flush=True)
