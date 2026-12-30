import re,glob,sys,html
for f in glob.glob(f'/home/user/eyes/{sys.argv[1]}/build/test-results/test/TEST-*{sys.argv[2]}.xml'):
    s=open(f).read()
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"',s): print('##',m[1],html.unescape(m[2])[:9000],'\n')
