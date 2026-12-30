import sys,glob,re,html
# why.py <root> <module>: the red tests of a module with message and first own lines
root,m=sys.argv[1:3]
for x in sorted(glob.glob(f'{root}/{m}/build/test-results/*/*.xml')):
    h=open(x,encoding='utf8').read()
    for n,c,msg,body in re.findall(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<(?:failure|error) message="([^"]*)"[^>]*>(.*?)</(?:failure|error)>',h,flags=re.S):
        print('##',c.split('.')[-1],n,'|',html.unescape(msg)[:int(sys.argv[3]) if len(sys.argv)>3 else 500])
        for l in [l.strip() for l in body.split('\n') if 'at studio.' in l][:3]: print('    ',l)
