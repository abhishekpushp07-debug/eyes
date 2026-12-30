"""Conflicts that hold nothing but imports: both sides, sorted, and only what the file really uses."""
import re, sys
for path in sys.argv[1:]:
    s = open(path).read()
    def both(m):
        lines = set((m[1] + m[2]).splitlines()) - {''}
        if not all(l.startswith('import ') for l in lines): return m[0]
        rest = re.sub(r'(?m)^import .*$', '', s)
        used = [l for l in lines if re.search(r'\b' + re.escape(re.split(r'[. ]', l)[-1]) + r'\b', rest) or l.endswith('*')]
        return ''.join(l + '\n' for l in sorted(used,key=lambda l:(l.startswith(('import java','import kotlin.')),l)))
    new = re.sub(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n', both, s, flags=re.S)
    if new != s:
        # the whole block of imports in the order ktlint wants
        block = re.search(r'(?m)(?:^import .*\n)+', new)
        new = new[:block.start()] + ''.join(sorted(set(block[0].splitlines(True)),key=lambda l:(l.startswith(('import java','import kotlin.')),l))) + new[block.end():]
        open(path, 'w').write(new)
    print(path.split('/')[-1], 'open' if '<<<<<<<' in new else 'solved')
