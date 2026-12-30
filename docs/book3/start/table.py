#!/usr/bin/env python3
"""The table of all crews from their pushed ledgers.  table.py [--write]   (git fetch first; --write puts it into RESTART.md)"""
import csv,io,re,subprocess,sys
from collections import Counter
P={"s01":"51 + 55","s02":"52","s03":"53 + 61","s04":"54 + 56","s05":"57 + 60","s06":"58 + 66","s07":"59","s08":"62","s09":"63","s10":"64","s11":"65 + 75","s12":"67 + 74","s13":"68 + 69","s14":"70 + 71","s15":"72 + 73"}
def git(*a): return subprocess.run(["git",*a],capture_output=True,text=True).stdout
t=Counter(); rows=[]
for c,p in P.items():
    n=50 if '+' in p else 25
    m=Counter(r["status"] for r in csv.DictReader(io.StringIO(git("show",f"origin/book3/{c}:docs/book3/ledger/{c}.csv"))) if r.get("id") and int(r["id"][1:3]) in map(int,p.split(' + ')) and re.fullmatch(r"P\d\d\.(0[1-9]|1\d|2[0-5])",r["id"]))
    m["built"]+=m["back"]  # rejected by the CTO: written, not accepted
    w=sum(v for k,v in m.items() if k.startswith("pending") or k=="blocked")
    o=n-m["done"]-m["built"]-w
    t.update(d=m["done"],b=m["built"],w=w,o=o)
    h=git("log","-1","--format=%h",f"origin/book3/{c}").strip()
    rows.append(f"| {c.upper()} | {p} | {h} | {m['done']} | {m['built']} | {w} | {o} |")
j=git("log","-1","--format=%h","origin/book3/joined").strip()
rows.append(f"| all | 25 phases, 625 pockets | `book3/joined` {j} | {t['d']} | {t['b']} | {t['w']} | {t['o']} |")
if "--write" not in sys.argv: print("\n".join(rows)); sys.exit()
f=git("rev-parse","--show-toplevel").strip()+"/docs/book3/RESTART.md"; s=open(f,encoding="utf-8").read()
a=s.index("| S01 |"); b=s.index("\n\n",a); open(f,"w",encoding="utf-8").write(s[:a]+"\n".join(rows)+s[b:])
