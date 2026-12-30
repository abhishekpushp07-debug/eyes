"""break.py <file of rules>: breaks one rule after another in the check worktree and says which tests fall.
A rule is five lines: name / file / old / new / gradle arguments. Blank line between rules."""
import subprocess,sys,re
C='/tmp/claude-0/s/740346111633/scratchpad/check/'
rules=[b.split('\n') for b in open(sys.argv[1]).read().strip().split('\n\n')]
for name,f,old,new,args in rules:
    s=open(C+f).read()
    if s.count(old)!=1: print('?',name,'found',s.count(old),flush=True); continue
    open(C+f,'w').write(s.replace(old,new))
    try:
        o=subprocess.run(['bash','/tmp/claude-0/s/740346111633/scratchpad/run-two.sh','--continue',*re.findall(r"'[^']*'|\S+",args.replace("'",''))],cwd=C,capture_output=True,text=True).stdout
        red=[l.split(':',1)[-1][:110] for l in o.split('\n') if ' FAILED' in l and '> Task' not in l]
        e=[l[:200] for l in o.split('\n') if re.search(r'\be: ',l)]
        n=re.search(r'tests run now: .*',o)
        print('CAUGHT' if red else 'DOES NOT BUILD' if e else 'SLIPPED THROUGH',name,'|',n and n[0],'|',(red or e)[:3],flush=True)
    finally: open(C+f,'w').write(s)
