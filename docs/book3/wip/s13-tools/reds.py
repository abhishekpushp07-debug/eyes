# The failed tests out of the result files: python3 reds.py <tree> <seconds since 1970, from `date +%s` before the run>
import glob,sys,os,time,xml.etree.ElementTree as E
root,since=sys.argv[1],float(sys.argv[2])
for x in glob.glob(root+'/**/build/test-results/*/*.xml',recursive=True):
    if os.path.getmtime(x)<since: continue
    for c in E.parse(x).getroot().iter('testcase'):
        for f in c.findall('failure')+c.findall('error'): print(c.get('classname').split('.')[-1],c.get('name'),'|',(f.get('message') or f.text or '')[:300].replace('\n',' '))
