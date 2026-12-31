"""freeze.py <args> <out dir>: copies what lies in my tree, so that the next compile does not change it under a running test."""
import sys, os, shutil
src, out = sys.argv[1:3]
os.makedirs(out, exist_ok=True)
lines = open(src).read().split('\n')
i = lines.index('"-cp"') + 1
new = []
for n, p in enumerate(lines[i].strip('"').split(':')):
    if p.startswith('/home/user/w/y/') and os.path.exists(p):
        to = os.path.join(out, 'cp', f'{n:03d}-' + os.path.basename(p))
        if os.path.exists(to): shutil.rmtree(to) if os.path.isdir(to) else os.remove(to)
        os.makedirs(os.path.dirname(to), exist_ok=True)
        shutil.copytree(p, to) if os.path.isdir(p) else shutil.copy2(p, to)
        p = to
    new.append(p)
lines[i] = '"' + ':'.join(new) + '"'
name = os.path.join(out, os.path.basename(src))
open(name, 'w').write('\n'.join(lines))
shutil.copy2(src + '.dir', name + '.dir')
print(name, len(new))
