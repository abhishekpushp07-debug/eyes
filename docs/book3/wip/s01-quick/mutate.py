#!/usr/bin/env python3
"""Breaks the compiler on purpose and says which break no test noticed. Each round carries one break for every test class.
   mutate.py <checkout> <list.txt>     list: '== TestClass' heads, under them 'file :: old => new', one break a line."""
import os, re, subprocess, sys, pathlib, itertools
root, listed = pathlib.Path(sys.argv[1]), sys.argv[2]
qc = str(pathlib.Path(__file__).resolve().with_name('qc.sh'))
base = 'script/compiler/src/main/kotlin/studio/script/compiler/'
streams, cls = {}, None
for row in open(listed).read().splitlines():
    if row.startswith('== '): cls = row[3:].strip(); streams[cls] = []
    elif row.strip() and not row.startswith('#'): streams[cls].append(row)
def run(extra): return subprocess.run(['bash', qc, str(root), *streams], capture_output=True, text=True, env={**os.environ, 'FAST': '1', 'LINES_MAX': '4000', **extra}).stdout
first = run({}); print('before:', re.findall(r'^OK \(.*|^Tests run.*', first, re.M) or first[-600:], flush=True)
if not re.search(r'^OK \(', first, re.M): sys.exit(1)
for round_ in itertools.zip_longest(*streams.values()):
    kept, put = {}, {}
    for cls, row in zip(streams, round_):
        if row is None: continue
        name, change = row.split(' :: ', 1); old, new = change.split(' => ', 1) if ' => ' in change else (change.removesuffix(' =>'), '')
        path = root / base / name; text = path.read_text()
        if text.count(old) != 1: print('??', text.count(old), row, flush=True); continue
        kept.setdefault(path, text); path.write_text(text.replace(old, new)); put[cls] = row
    try: out = run({'SAMETEST': '1'})
    finally:
        for path, text in kept.items(): path.write_text(text)
    if 'main ok' not in out:
        print('NOT BUILT', re.findall(r'[\w/.]+: error: .*', out)[:3], '|', ' || '.join(put.values()), flush=True); continue
    for cls, row in put.items():
        hits = re.findall(r'^\d+\) (\w+)\([\w.]*\b' + cls.split('.')[-1] + r'\)', out, re.M)
        print(('red    ' + ','.join(hits[:3])) if hits else 'GREEN  <<<<', '·', row, flush=True)
