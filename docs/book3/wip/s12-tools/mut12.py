import subprocess,re
R='/home/user/eyes-d/engine/src/main/kotlin/studio/engine/'
V,A,O='query/VisibleToolOptions.kt','query/TimelineAnswers.kt','vm/OpsPins.kt'
TL=['studio.engine.night.*','*VisibleToolOptionsTest','*ArgumentViewTest','*SceneToolTest','*CaseBoardTest','*CaseHeldTest']
TP=['*OpsPinsTest','*CarryTest','*ReplayerTest','*VmTest','*Pin*Test']
M=[(V,'        if (prompt.tool == TIMELINE) return@sequence yieldAll(lineMessages(frame))\n','',TL),
(V,'if (prompt.tool == TIMELINE) return@sequence','if (prompt.tool != "") return@sequence',TL),
(V,'prompt.tool == TIMELINE -> standsOnLine(frame, input.target, listed = true)','prompt.tool == TIMELINE -> standsOnLine(frame, input.target)',TL),
(V,'prompt.tool == TIMELINE -> standsOnLine(frame, input.target, listed = true)','prompt.tool == TIMELINE -> true',TL),
(A,'nightLine(frame, all = true).entries.map','nightLine(frame, all = false).entries.map',TL),
(O,'(op.mode == GrantMode.MANUAL && pin in world.pending.offers)','pin in world.pending.offers',TP),
(O,' || (op.mode == GrantMode.MANUAL && pin in world.pending.offers)','',TP),
(O,'if (pin in world.inventory || (','if ((',TP),
(O,'offers = world.pending.offers.removing(pin)','offers = world.pending.offers',TP),
(O,'if (offer.until != null && world.cursor.pc >= offer.until) return "The pin offer has expired"\n','',TP),
(O,'world = world.copy(context = offer.context)\n','',TP),
(O,'return receive(pin, source, op.mode)','return receive(pin, world.pending.offers[pin]?.source ?: source, op.mode)',TP),
]
for f,a,b,t in M:
    s=open(R+f).read()
    if s.count(a)!=1: print('NOT FOUND',s.count(a),a[:70],flush=True); continue
    open(R+f,'w').write(s.replace(a,b))
    try: r=subprocess.run(['bash','/tmp/claude-0/s/489738367138/scratchpad/loose-d/e.sh',':engine:test']+[x for y in t for x in ('--tests',y)],capture_output=True,text=True,cwd='/home/user/eyes-d',stdin=subprocess.DEVNULL).stdout
    finally: open(R+f,'w').write(s)
    print('SURVIVED' if 'exit 0' in r else 'caught',a.strip()[:75],'=>',b.strip()[:45],re.findall(r'> (\w+)(?:\(\))? FAILED',r)[:3],[x[-120:] for x in re.findall(r'e: file.*',r)][:1],flush=True)
