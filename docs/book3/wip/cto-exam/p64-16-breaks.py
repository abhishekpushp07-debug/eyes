# From the root of a tree of its own; it checks out the commit it speaks of.
import subprocess,re,time,sys
R='./'
subprocess.run(['git','checkout','-q','--detach','06078843a'],cwd=R,check=True)
C='apps/calls/src/main/kotlin/studio/apps/calls/sound/CallSound.kt';T='engine/src/main/kotlin/studio/engine/director/TimePolicy.kt';P='ui/phone/src/main/kotlin/studio/ui/phone/call/CallPlace.kt'
CT=[':apps:calls:testDebugUnitTest']; ET=[':engine:test','--tests','*Call*','--tests','*Hold*','--tests','*Countdown*','--tests','*TimePolicy*','--tests','*Director*']; UT=[':ui:phone:testDebugUnitTest','--tests','*Call*','--tests','*.call.*']
B=[('c0 whole calls',C,None,None,CT),
('c1 ours rings on while a real call is there',C,'&& !held','',CT),
('c2 held is read the wrong way round',C,'&& !held','&& held',CT),
('e0 whole engine part',T,None,None,ET),
('e1 the resting clock is given nothing',T,'val rate = if (policy == TimePolicy.Untimed) TimePolicy.Standard.rate else policy.rate','val rate = policy.rate',ET),
('e2 at least is always the whole time',T,'minOf(ms.contained() * rate, totalMs.contained() * THIRDS)','totalMs.contained() * THIRDS',ET),
('e3 it may shorten what he had',T,'copy(left = maxOf(left, minOf(ms.contained() * rate, totalMs.contained() * THIRDS)))','copy(left = minOf(ms.contained() * rate, totalMs.contained() * THIRDS))',ET),
('u0 whole ui part',P,None,None,UT),
('u1 a banner lies over the name',P,'alerts?.takeUnless { rings } ?: return','alerts ?: return',UT),
('u2 the call does not come back after his errand',P,'back || before.call','before.call',UT)]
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
        print(name,'->','noticed' if names else 'NO COMPILE' if '\ne: ' in l else 'ALIVE' if p.returncode==0 else f'exit {p.returncode}',names[:5],re.findall(r'\d+ tests, \d+ failed',o),re.findall(r'\ne: .{0,160}',l)[:1],round(time.time()-k),'s',flush=True)
    finally: open(R+f,'w').write(s)
print('DONE',flush=True)
