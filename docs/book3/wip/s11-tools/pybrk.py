"""breaks of the season's tools in a copy: name, file, old, new, tests"""
import subprocess,pathlib,sys,re
C=pathlib.Path('/tmp/claude-0/s/504804402993/scratchpad/me/copy/tools/book3')
def go(breaks,tests):
    def run():
        red=[]
        for t in tests:
            r=subprocess.run(['python3',f'test_{t}.py'],cwd=C,capture_output=True,text=True,timeout=300)
            if r.returncode: red+=re.findall(r'^(?:FAIL|ERROR): (\w+)',r.stderr,re.M) or [f'{t} ends with {r.returncode}']
        return red
    print('clean',run(),flush=True)
    for n,f,a,b in breaks:
        p=C/f; t=p.read_text(); assert t.count(a)==1,(n,t.count(a)); p.write_text(t.replace(a,b))
        try: red=run()
        finally: p.write_text(t)
        print('RED  ' if red else 'LIVES',n,'|',', '.join(dict.fromkeys(red)),flush=True)
