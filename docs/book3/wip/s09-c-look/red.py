import glob,re,html,sys,os
now=float(sys.argv[2]) if len(sys.argv)>2 else 0
n=bad=skip=0
for f in glob.glob(f'{sys.argv[1]}/build/test-results/testDebugUnitTest/TEST-*.xml'):
    if os.path.getmtime(f)<now: continue
    s=open(f).read(); n+=s.count('<testcase '); skip+=s.count('<skipped')
    for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<failure message="([^"]{0,900})[^>]*>(.*?)</failure>',s,re.S):
        bad+=1; print('FAIL',m[2].split('.')[-1],m[1],'|',html.unescape(m[3])[:700].replace('\n',' '))
        print('\n'.join('  '+x for x in re.findall(r'at studio\.[^\n]+',m[4])[:3]))
print(n,'tests,',bad,'failed,',skip,'skipped')
