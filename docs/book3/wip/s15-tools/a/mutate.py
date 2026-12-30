"""mutate.py <gradle args> -- file::old::new ...   seeds one fault at a time, runs the tests, restores the file."""
import subprocess, sys, re, signal, os
signal.signal(signal.SIGTERM, lambda *a: sys.exit('stopped'))
os.environ.update(WORKERS='2', BOOK3_LOCK='/tmp/book3-pure-0.lock')
root='/home/user/eyes-a/'
i=sys.argv.index('--'); args=sys.argv[1:i]
for spec in sys.argv[i+1:]:
    f,old,new=spec.split('@@')
    text=open(root+f).read()
    if text.count(old)!=1: print('NOT ONCE',text.count(old),old); continue
    try:
        open(root+f,'w').write(text.replace(old,new))
        r=subprocess.run(['bash','tools/book3/p.sh',*args],cwd=root,capture_output=True,text=True,timeout=1500)
        red=sorted(set(re.findall(r'(\w+ > \w+) FAILED',r.stdout+r.stderr)))
        comp='e: file' in r.stdout
        print(('CAUGHT' if red else 'DID NOT COMPILE' if comp else 'SURVIVED' if r.returncode==0 else 'RED?'),'|',old[:60],'->',new[:60],'|',red[:4], flush=True)
    finally:
        open(root+f,'w').write(text)
