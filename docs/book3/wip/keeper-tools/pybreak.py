import subprocess,sys,pathlib,re
R=pathlib.Path('/tmp/claude-0/s/504804402993/scratchpad/brk')
H,M='tools/book3/handoff.py','docs/book3/marks.csv'
B=[
('m1 back misspelt',M,'back,,no','bakc,,no'),
('m2 blocked missing',M,'blocked,,no,a decision\n',''),
('m3 built twice, second says ground yes',M,'open,,no','built,,yes,nobody\nopen,,no'),
('m4 built needs nothing written',M,'built,,no,the CTO\'s yes','built,,no,'),
('m5 waiting stands before done',M,'done,,yes,\n','waiting,,no,a pocket before it\ndone,,yes,\n'),
('m6 a new mark parked',M,'open,,no','parked,,no,a day off\nopen,,no'),
('m7 pending-live says DEV',M,'pending-live,LIVE','pending-live,DEV'),
('p1 own list again, all ten the same',H,None,None),
('p2 open is no longer not begun',H,'        elif mark == OPEN:\n            marks[key] = FREE\n',''),
('p3 "not begun" may be written as a mark',H,' or mark == FREE:',':'),
('p4 two rows: the second wins',H,'        elif key in marks:\n            faults.append(f"{key}: has two rows")\n',''),
('p5 back needs no reason at the end',H,'("built", "back", "blocked", FREE)','("built", "blocked", FREE)'),
('p6 a mark nobody knows is counted as built',H,'            faults.append(f"{key}: \'{mark}\' is no mark")','            marks[key] = "built"'),
('p7 only the first two kinds are asked',H,"    return [kind for kind in ordered if not re.search","    return [kind for kind in list(ordered)[:2] if not re.search"),
('p8 a row beside its order is not told',H,'            faults.append(f"{key}: has a row and no order")','            pass'),
('p9 a phase is counted by its first digit',H,'key.startswith(f"P{phase}.")','key.startswith(f"P{phase}"[:2])'),
]
def run():
    r=subprocess.run([sys.executable,'test_handoff.py'],cwd=R/'tools/book3',capture_output=True,text=True)
    red=re.findall(r'^(?:FAIL|ERROR): (\w+)',r.stderr,re.M)
    return r.returncode,red or r.stderr.strip().split('\n')[-1:][0][:100] if r.returncode else []
print('clean',run())
for name,f,a,b in B:
    p=R/f; t=p.read_text()
    if a is None:
        i=t.index('with (ROOT / "docs/book3/marks.csv")'); j=t.index('MARKS = tuple')
        import csv
        N={('not begun' if x['mark']=='open' else x['mark']):x['needs'] for x in csv.DictReader(open(R/M))}
        n=t[:i]+f'NEEDS = {N!r}\n'+t[j:]
    else:
        assert t.count(a)==1,(name,t.count(a)); n=t.replace(a,b)
    p.write_text(n)
    try: c,red=run()
    finally: p.write_text(t)
    print('RED  ' if c else 'LIVES',name,'|',red if isinstance(red,str) else ', '.join(x[:60] for x in red[:3]))
print('clean',run())

# The two halves disagree: handoff.py keeps a list of its own, and then the file learns a mark, or changes one.
h=(R/H).read_text(); m=(R/M).read_text()
import csv
N={('not begun' if x['mark']=='open' else x['mark']):x['needs'] for x in csv.DictReader(open(R/M))}
i=h.index('with (ROOT / "docs/book3/marks.csv")'); j=h.index('MARKS = tuple')
(R/H).write_text(h[:i]+f'NEEDS = {N!r}\n'+h[j:])
for name,a,b in [('p10 own list, the file learns parked','open,,no','parked,,no,a day off\nopen,,no'),('p11 own list, the file loses blocked','blocked,,no,a decision\n','')]:
    (R/M).write_text(m.replace(a,b)); c,red=run(); print('RED  ' if c else 'LIVES',name,'|',red)
(R/H).write_text(h); (R/M).write_text(m); print('clean',run())
