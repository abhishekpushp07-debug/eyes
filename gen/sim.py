"""Walk one episode with a fixed set of answers and report the flags and the blocks a player would see."""
import re, sys
def holds(cond, S):
    return all((nm in S) == (sg != '-') for sg, nm in re.findall(r'([+\-]?)([A-Z0-9_]+)', cond))
def walk(path, S, picks):
    on, seen, prompt, opts, words = True, [], None, [], 0
    def settle():
        nonlocal prompt, opts, words
        if prompt is None: return
        idx = next((i for k, i in picks if k in prompt), 0)
        idx = min(idx, len(opts) - 1)
        o = opts[idx]
        for f in re.findall(r'\{([A-Z0-9_]+)\}', o): S.add(f)
        words += len(o.split())
        prompt, opts = None, []
    for ln in open(path, encoding='utf-8'):
        s = ln.rstrip('\n')
        if s.startswith('- [') and prompt is not None and on:
            opts.append(s); continue
        settle()
        if not s or s.startswith('#'): continue
        if s.startswith('% IF '):
            on = holds(s[5:].split('|')[0].strip(), S)
            if on: seen.append(s[5:].split('|')[1].strip())
            continue
        if s.startswith('% END'): on = True; continue
        if not on: continue
        if s.startswith('? '): prompt, opts = s, []
        words += len(s.split())
    settle()
    return seen, words
if __name__ == '__main__':
    pass
