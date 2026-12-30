import glob,sys,re,xml.etree.ElementTree as E
for f in glob.glob('/home/user/eyes-c/surfaces/build/test-results/*/*timeline*.xml'):
    for c in E.parse(f).getroot().iter('testcase'):
        x=c.find('failure')
        if x is None: continue
        t=x.text or ''
        l=t.split('\n')
        own=[re.sub(r'.*\((.*)\)',r'\1',i) for i in l if 'studio.surfaces.timeline' in i][:4]
        print('##',c.get('name'),'|',l[0][:int(sys.argv[1]) if len(sys.argv)>1 else 220],'|',' < '.join(own))
