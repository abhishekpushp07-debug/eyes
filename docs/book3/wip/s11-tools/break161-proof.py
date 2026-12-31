import sys,re,pathlib
sys.path.insert(0,'/home/user/s11/tools/book3/shards'); import shards
from concurrent.futures import ThreadPoolExecutor
ROOT='/home/user/s11'; OUT='/tmp/claude-0/s/504804402993/scratchpad/me/b161'
P=pathlib.Path(ROOT+'/apps/chat/src/main/kotlin/studio/apps/chat/composer/LiveProof.kt')
B='System.getProperty("studio.break")'
clean=P.read_text(); t=clean
for a,b in [
 ('val open = sender.visible(state)',f'val open = if ({B} == "p1") sender.visible() else sender.visible(state)'),
 ('LaunchedEffect(presentation, sender.thread, open) {',f'LaunchedEffect(presentation, sender.thread, if ({B} == "p2") 0 else open) {{'),
 ('if (!open) return@LaunchedEffect',f'if (!open && {B} != "p3") return@LaunchedEffect'),
 ('.first { sender.visible(it) }',f'.first {{ {B} == "p9" || sender.visible(it) }}'),
 ('val asked = remember(presentation, thread, state.view)',f'val asked = remember(presentation, thread, if ({B} == "p4") 0 else state.view)'),
 ('return asked.made ?: presentation.requestedProof(thread).also { asked.made = it }',
  f'val none = remember(presentation, thread, state.view) {{ presentation.requestedProof(thread) }}\n'
  f'    return when ({B}) {{ "p5" -> presentation.requestedProof(thread); "p6" -> none; else -> asked.made ?: presentation.requestedProof(thread).also {{ asked.made = it }} }}'),
 ('if (!open || proof.thread != sender.thread) return null',f'if ((!open && {B} != "p8") || (proof.thread != sender.thread && {B} != "p7")) return null'),
]:
    assert t.count(a)==1,(a,t.count(a)); t=t.replace(a,b)
try:
    P.write_text(t); how=shards.compiled(ROOT,OUT,':apps:chat')[0]
finally: P.write_text(clean)
print('compiled',flush=True)
near=[n for n in shards.found(how,()) if re.search(r'LiveProof',n)]
def one(b):
    n,red=shards.run(how,near,f'{OUT}/{b}',f'-Dstudio.break={b}')
    return ('RED  ' if red else 'GREEN' if b=='none' else 'LIVES')+f' {b} {n} tests | '+' ; '.join(re.sub(r'\(studio\.[\w.]*\.(\w+)\).*','',x)[:90] for x in red)
with ThreadPoolExecutor(3) as pool:
    for line in pool.map(one,sys.argv[1:] or ['none']+['p%d'%i for i in range(1,10)]): print(line,flush=True)
