"""Only the conflicts of every open file, with four lines around them."""
import re,subprocess
for p in subprocess.run(['git','diff','--name-only','--diff-filter=U'],capture_output=True,text=True).stdout.split():
    s=open(p).read()
    for i,m in enumerate(re.finditer(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n',s,re.S),1):
        b='\n'.join(s[:m.start()].rstrip('\n').split('\n')[-3:]); a='\n'.join(s[m.end():].split('\n')[:3])
        print(f'##### {p.split("/")[-1]} {i}\n{b}\n--- OURS\n{m[1]}--- THEIRS\n{m[2]}---\n{a}')
