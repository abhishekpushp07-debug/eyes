# The breaks of a spec one after the other, by number: one.py <spec> 1 4 5
import sys,json,subprocess
r='/home/user/w/l/build/breaks/'; s=json.load(open(r+sys.argv[1]+'.json'))
for i in map(int,sys.argv[2:]):
    json.dump(dict(s,breaks=[s['breaks'][i]]),open(r+'_one.json','w')); f,a,c=s['breaks'][i]
    o=subprocess.run(['python3',r+'run2.py','_one'],capture_output=True,text=True).stdout.split('\n')
    red=[l[:150] for l in o if ' > ' in l]; print('red  ' if red else 'GREEN' if 'exit 0' in o[0] else '??   ',i,f,a[:50].replace('\n',' '),'|',' ; '.join(red)[:330] or o[0],flush=True)
