import sys,glob,os,time
import xml.etree.ElementTree as T
name,since=sys.argv[1],os.path.getmtime(sys.argv[2])
mods={}
for x in glob.glob('**/build/test-results/*/TEST-*.xml',recursive=True):
    if os.path.getmtime(x)<since: continue
    m=mods.setdefault(x.split('/build/')[0],[0,0,0,[]]); r=T.parse(x).getroot()
    m[0]+=int(r.get('tests'));m[1]+=int(r.get('failures'))+int(r.get('errors'));m[2]+=int(r.get('skipped'))
    for c in r.iter('testcase'):
        for f in list(c.findall('failure'))+list(c.findall('error')):
            m[3].append(f"{r.get('name')}.{c.get('name')}: {(f.get('message') or f.get('type') or '')[:220]!r}")
for k,(t,f,s,red) in sorted(mods.items()):
    print(f"{name} | {k} | {t} tests, {f} failed, {s} skipped")
    for l in red: print("   RED",l)
if not mods: print(f"{name} | no test result written")
