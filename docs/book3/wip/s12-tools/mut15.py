import subprocess,re
R='/home/user/eyes-d/'; Q=R+'engine/src/main/kotlin/studio/engine/query/'; W=R+'script/model/src/main/kotlin/studio/script/model/words/CallWords.kt'
M=[(Q+'Timelines.kt','if (sent.by == view.raw.player || senderName','if (senderName'),
(Q+'Timelines.kt','val lane = if (his) nameless(kept.sent) else null','val lane: Lane? = null'),
(Q+'Timelines.kt','val lane = if (his) nameless(kept.sent) else null','val lane = kept.sent?.let { nameless(it) }'),
(Q+'Timelines.kt',' ${members.indexOf(sent.by)}"',' ${members.size * 0}"'),
(Q+'Timelines.kt','name = ANONYMOUS)','name = view.raw.cast.threads.find { it.id == sent.thread }?.title)'),
(Q+'Timelines.kt','laid.mapNotNull { it.first }).distinctBy','own.map { it.first }).distinctBy'),
(Q+'TimelineSources.kt','if (all || source in frame.viewState.player.rowPins) row(source) else null','row(source).takeIf { all || source in frame.viewState.player.rowPins }'),
(Q+'TimelineSources.kt','        calls.getOrPut(file) {','        run {'),
(Q+'TimelineSources.kt','call?.let { CallWords.line(it, words) } ?: ',''),
(W,'row.cells.filter { it != BLANK }','row.cells'),
(W,'ways[written]?.let { words.text(it) } ?: written','written')]
for f,a,b in M:
    s=open(f).read()
    if s.count(a)!=1: print('NOT FOUND',a[:60]); continue
    open(f,'w').write(s.replace(a,b))
    try: o=subprocess.run(['bash','/tmp/claude-0/s/489738367138/scratchpad/loose-d/e.sh',':engine:test','--tests','studio.engine.night.*'],cwd=R,capture_output=True,text=True,stdin=subprocess.DEVNULL,env={**__import__('os').environ,'WORKERS':'1','N':'30'}).stdout
    finally: open(f,'w').write(s)
    fails=re.findall(r'> (\w+) FAILED',o)
    print('COMPILE '+o[:300] if 'e: ' in o else 'caught' if fails else 'SURVIVED '+o[-120:].strip(),'|',a[:50],'=>',b[:50],fails,flush=True)
