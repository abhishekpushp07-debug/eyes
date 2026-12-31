import sys,os,json,re
sys.path.insert(0,'/home/user/keeper/tools/book3/shards'); import shards
from concurrent.futures import ThreadPoolExecutor
S='/tmp/claude-0/s/504804402993/scratchpad'; out=S+'/b161'
how=shards.compiled('/home/user/keeper',out,':apps:chat')[0]; print('compiled',flush=True)
names=shards.found(how,())
import subprocess
near=[n for n in names if re.search(r'KeptBottom|LiveProof|ReplyAfterContinue|Composer|Proof|LiveSending|SessionControls|Tray|LiveConversation|Director|Bottom|Reply|Choice|Playback',n)]
print(len(names),'classes,',len(near),'near',flush=True)
def one(b):
    n,red=shards.run(how,near,f'{out}/{b}',f'-Dstudio.break={b}'); return b,n,red
todo=sys.argv[1:] or ['none']+['s%d'%i for i in range(1,11)]+['p%d'%i for i in range(1,9)]
print(one(todo[0]),flush=True)
with ThreadPoolExecutor(int(os.environ.get('SIDE','2'))) as pool:
    for b,n,red in pool.map(one,todo[1:]): print('RED  ' if red else 'LIVES',b,n,'tests |',' ; '.join(re.sub(r'\(studio\.[\w.]*\.(\w+)\).*',r' \1',x)[:110] for x in red[:4]),len(red),flush=True)
