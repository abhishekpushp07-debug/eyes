import sys,glob,re
import xml.etree.ElementTree as E
for f in glob.glob('/home/user/eyes-b/script/compiler/build/test-results/test/*%s*.xml'%sys.argv[1]):
    r=E.parse(f).getroot(); print(r.get('name'),r.get('tests'),'tests',r.get('failures'),'failed',r.get('time'))
    for t in r.iter('testcase'):
        for x in t.findall('failure'): print(' ',t.get('name'),x.get('message')[:int(sys.argv[2]) if len(sys.argv)>2 else 900])
