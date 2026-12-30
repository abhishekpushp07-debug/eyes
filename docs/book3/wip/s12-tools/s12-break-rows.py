import subprocess,re
p='/home/user/eyes/engine/src/main/kotlin/studio/engine/files/RowPins.kt'
M=[('anyPaper','.all { (id, asked)','.any { (id, asked)'),
('noSet','rows.toSet().filter','rows.filter'),
('letGoAll','holding(kept.removingAll(changed))','holding(kept.removingAll(kept))'),
('countAll','changed.drop(LAST)','rows.toSet().drop(LAST)'),
('noShow','|| !shows(files, changed)',''),
('orderLost','kept.addingAll(changed)).viewState','kept.addingAll(0, changed)).viewState'),
]
for name,a,b in M:
    s=open(p).read()
    if s.count(a)!=1: print(name,'NOT UNIQUE',s.count(a)); continue
    open(p,'w').write(s.replace(a,b))
    try: r=subprocess.run("timeout 280 bash tools/book3/p.sh :engine:test --tests '*RowPinsTest' -x compileTitles",shell=True,cwd='/home/user/eyes',capture_output=True,text=True).stdout
    finally: open(p,'w').write(s)
    f=re.findall(r'Test > (\w+) FAILED',r); e=re.findall(r'e: file:.*?:(\d+:\d+ .*)',r)
    print(name,'CAUGHT' if f else 'COMPILE '+str(e[:1]) if e else 'MISSED '+r.strip()[-110:],f[:3],flush=True)
