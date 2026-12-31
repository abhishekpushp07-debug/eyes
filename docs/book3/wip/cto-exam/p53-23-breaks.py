import subprocess,re,time
R='./'  # from the root of a tree of its own on 7fc958ce6
D='apps/chat/src/main/kotlin/studio/apps/chat/info/DevicesState.kt';C='surfaces/src/main/kotlin/studio/surfaces/channel/ChannelPlugin.kt';S='apps/chat/src/main/kotlin/studio/apps/chat/ChatStrings.kt';W='app/src/main/kotlin/studio/app/book3/P53Wiring.kt'
T=[':app:testDebugUnitTest','--tests','*P53AuditTest','--tests','*P53DevicesTest','--tests','*P53ChannelTest']
B=[('h0 whole',D,None,None),
('h1 Log out in English everywhere',D,'words.text(if (app) P53Words.TAKE_BACK else P53Words.LOG_OUT)','if (app) words.text(P53Words.TAKE_BACK) else "Log out"'),
('h2 In person in English everywhere',C,'Studio.lexicon.text(P53Words.IN_PERSON)','"In person"'),
('h3 four opened messages said as one',S,'row.unread == SINGLE -> P53Words.ROW_OPENED_ONE','row.unread >= SINGLE -> P53Words.ROW_OPENED_ONE'),
('h4 the outside app is not wired',W,'override fun apps(at: PlayingTitle): List<AppPlugin> = listOf(OutsideApp(at.owner))','override fun apps(at: PlayingTitle): List<AppPlugin> = emptyList()'),
('h5 the devices tool is not wired',W,', DevicesPlugin(at.owner, at.card))',')'),
('h6 a way has no face',W,'is ContactTarget -> faces.Person(way.id, last)','is ContactTarget -> Unit')]
for name,f,a,b in B:
    s=open(R+f).read(); n=s
    if a:
        if s.count(a)!=1: print(name,'NOT APPLIED',s.count(a),flush=True); continue
        n=s.replace(a,b)
    open(R+f,'w').write(n)
    try:
        k=time.time(); p=subprocess.run(['bash','tools/book3/g.sh',*T],cwd=R,capture_output=True,text=True); o=p.stdout+p.stderr
        log=re.search(r'log (\S+)',o); l=open(R+log[1]).read() if log else o
        names=sorted(set(re.findall(r'^(\w+Test > .*?) FAILED',l,re.M)))
        print(name,'->','noticed' if names else 'NO COMPILE' if '\ne: ' in l else 'ALIVE' if p.returncode==0 else f'exit {p.returncode}',names[:5],re.findall(r'\d+ tests, \d+ failed',o),re.findall(r'\ne: .{0,160}',l)[:1],round(time.time()-k),'s',flush=True)
    finally: open(R+f,'w').write(s)
print('DONE',flush=True)
