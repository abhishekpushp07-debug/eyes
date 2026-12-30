import subprocess,sys,json,glob
import xml.etree.ElementTree as E
root='/home/user/eyes-b/'
spec=json.load(open(sys.argv[1]))
for m in spec['breaks']:
    p=root+m['file']; s=open(p).read()
    if s.count(m['from'])<1: print('??',m['name'],'not found'); continue
    open(p,'w').write(s.replace(m['from'],m['to'],1))
    [__import__('os').remove(f) for f in glob.glob(root+spec['reports'])]
    try:
        r=subprocess.run(['bash','tools/book3/p.sh',spec['task'],'--tests',spec['tests']],cwd=root,capture_output=True,text=True)
        log=r.stdout
        failed=[]
        for f in glob.glob(root+spec['reports']):
            failed+=[t.get('name') for t in E.parse(f).getroot().iter('testcase') if t.findall('failure')]
        print('SURVIVES' if r.returncode==0 else 'caught  ' if failed else 'INVALID ',m['name'],failed[:3],flush=True)
    finally:
        open(p,'w').write(s)
