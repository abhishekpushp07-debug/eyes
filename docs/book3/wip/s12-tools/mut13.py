import subprocess,re
E='engine/src/main/kotlin/studio/engine/query/TimelineSources.kt'; L='surfaces/src/main/kotlin/studio/surfaces/timeline/'
M=[
('e',E,'it.seq >= FIRST_ARGUMENT_ROW || session.archiveFragment(frame, thread, it) != null','it.seq >= FIRST_ARGUMENT_ROW'),
('e',E,'it.seq >= FIRST_ARGUMENT_ROW || session.archiveFragment(frame, thread, it) != null','session.archiveFragment(frame, thread, it) != null'),
('s',L+'Turning.kt','for (thing in to.things) away[thing.index] -= thing.from','for (thing in to.things) away[thing.index] = 0.0'),
('s',L+'Turning.kt','val start = mix(old.after.to, new.after.to, part)','val start = new.after.to'),
('s',L+'NightTurns.kt','if (turning?.dial == dial) return\n',''),
('s',L+'NightTurns.kt','planOf(plan.turned - dial)','planOf(emptySet())'),
('s',L+'NightTurns.kt','planOf(plan.turned + dial)','planOf(setOf(dial))'),
('s',L+'NightView.kt','if (turns.turning?.mark(mark, FULL) == null) marks.touch(Touched.Empty)',''),
('s',L+'NightView.kt','        marks.again(plan)\n',''),
]
R='/home/user/eyes-d/'
for k,f,a,b in M:
    s=open(R+f).read()
    if s.count(a)!=1: print('NOT FOUND',s.count(a),a[:60],flush=True); continue
    open(R+f,'w').write(s.replace(a,b))
    cmd=['bash','/tmp/claude-0/s/489738367138/scratchpad/loose-d/e.sh',':engine:test','--tests','studio.engine.night.*'] if k=='e' else ['bash','/tmp/claude-0/s/489738367138/scratchpad/loose-d/look1.sh',':surfaces:test','--tests','*.TurningTest']
    try: r=subprocess.run(cmd,env=dict(__import__('os').environ,WORKERS='1'),capture_output=True,text=True,cwd=R,stdin=subprocess.DEVNULL).stdout
    finally: open(R+f,'w').write(s)
    print('SURVIVED' if 'exit 0' in r else 'caught',a.strip()[:60],'=>',b[:40],re.findall(r'> (\w+)(?:\(\))? FAILED',r)[:3],[x[-100:] for x in re.findall(r'e: .*',r)][:1],flush=True)
