"""Tiny edit helpers for the script files: insert a block after or before an exact line."""
import os
D = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'script')

def _rw(name, fn):
    p = os.path.join(D, name)
    s = open(p, encoding='utf-8').read()
    s2 = fn(s)
    assert s2 != s, ('no change', name)
    open(p, 'w', encoding='utf-8').write(s2)

def after(name, anchor, block):
    def fn(s):
        assert s.count(anchor) == 1, (name, anchor[:50], s.count(anchor))
        return s.replace(anchor, anchor + '\n' + block.strip('\n'))
    _rw(name, fn)

def before(name, anchor, block):
    def fn(s):
        assert s.count(anchor) == 1, (name, anchor[:50], s.count(anchor))
        return s.replace(anchor, block.strip('\n') + '\n\n' + anchor)
    _rw(name, fn)

def swap(name, old, new):
    def fn(s):
        assert s.count(old) == 1, (name, old[:50], s.count(old))
        return s.replace(old, new)
    _rw(name, fn)
