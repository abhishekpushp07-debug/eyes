"""Line-number patches with prefix checks. Ops are applied bottom-up on save()."""
class F:
    def __init__(s, name):
        s.path = f'/home/claude/phone/script/{name}.txt'
        s.L = open(s.path, encoding='utf-8').read().split('\n')
        s.ops = []
    def chk(s, n, prefix):
        assert s.L[n-1].startswith(prefix), (s.path[-8:], n, s.L[n-1][:70], prefix)
    def rep(s, n, prefix, new): s.chk(n, prefix); s.ops.append((n, 1, new))
    def ins(s, n, prefix, new): s.chk(n, prefix); s.ops.append((n, 0, new))   # insert after line n
    def dele(s, n, prefix): s.chk(n, prefix); s.ops.append((n, 1, None))
    def sub(s, n, old, new):
        assert s.L[n-1].count(old) == 1, (s.path[-8:], n, old)
        s.ops.append((n, 1, s.L[n-1].replace(old, new)))
    def save(s):
        for n, kind, new in sorted(s.ops, key=lambda x: (-x[0], x[1])):
            lines = [] if new is None else new.strip('\n').split('\n')
            if kind == 0: s.L[n:n] = lines
            else: s.L[n-1:n] = lines
        open(s.path, 'w', encoding='utf-8').write('\n'.join(s.L))
        print(s.path[-8:], 'ops', len(s.ops))
