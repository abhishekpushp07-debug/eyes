import glob,re,sys
for m in sys.argv[1:]:
    n=f=0; red=[]
    for p in glob.glob(m+'/build/test-results/*/*.xml'):
        t=open(p).read(); a=dict(re.findall(r'(tests|failures|errors)="(\d+)"',t[:2000])); n+=int(a['tests']); k=int(a['failures'])+int(a['errors']); f+=k
        if k: red.append(p.split('TEST-')[1]+' '+str(k))
    print(m,n,f,red)
