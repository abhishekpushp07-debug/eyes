import sys,glob,xml.etree.ElementTree as E
root,pat=sys.argv[1],sys.argv[2]
for f in glob.glob(f'{root}/build/test-results/*/*{pat}*.xml'):
    r=E.parse(f).getroot(); print('#',r.get('name').split('.')[-1],r.get('tests'),'tests',r.get('failures'),'failed')
    for c in r.iter('testcase'):
        for x in c.iter('failure'):
            t=x.text.split('\n'); print('##',c.get('name')); print('   ',t[0][:900]); print('\n'.join('    '+l.strip() for l in t[1:80] if 'studio.' in l)[:700])
