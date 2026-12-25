"""A short view of one judge's factor sheet, to read before the whole. usage: python3 digest.py N [long_at_or_below=6]
For every factor: its mark, the beginning of 'Worst' and of the cure; longer for the low marks."""
import re,sys,pathlib
n=sys.argv[1]; low=int(sys.argv[2]) if len(sys.argv)>2 else 6
d={'1':'judge','2':'judge2','3':'judge3','4':'judge4'}[n]
t=pathlib.Path(f'/home/claude/judge/r2/{d}/out/factors.md').read_text(encoding='utf-8')
out=[]
for b in re.split(r'^(?=## F\d{3} )',t,flags=re.M)[1:]:
    h=re.match(r'## F(\d{3}) · (.+?) · (\d+(?:\.\d)?)\s*$',b.split('\n',1)[0])
    if not h: out.append('?? '+b[:80]); continue
    f,title,m=h.groups(); m=float(m)
    def part(k):
        x=re.search(r'^- '+k+r':\s*(.+?)(?=^- [A-Z][a-z ]+:|\Z)',b,flags=re.M|re.S)
        return re.sub(r'\s+',' ',x.group(1)).strip() if x else ''
    w,c,s=part('Worst'),part('Where the cure lies'),part('Sure')
    a,bb=(520,300) if m<=low else (170,0)
    line=f'F{f} · {title} · {m:g}\n  W: {w[:a]}'
    if bb: line+=f'\n  C: {c[:bb]}'
    if s and not s.lower().startswith('yes'): line+=f'\n  S: {s[:140]}'
    out.append(line)
print(len(out),'factors'); print('\n'.join(out))
