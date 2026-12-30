import re,html,sys,glob
for t in sys.argv[1].split(','):
    for f in glob.glob(f'/home/user/eyes-b/engine/build/test-results/test/TEST-*.{t}.xml'):
        s=html.unescape(open(f).read())
        for m in re.finditer(r'<testcase name="(\w+)[^>]*>\s*<failure message="(.{0,1500}?)" type',s,re.S):
            rest=s[m.end():m.end()+6000]; print('--',m[1],':',m[2][:900],re.findall(t+r'.kt:\d+',rest)[:2])
        if len(sys.argv)>2: print(s[s.index('<system-out>'):][:int(sys.argv[2])])
