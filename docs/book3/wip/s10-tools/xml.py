import re,html,sys
s=open(sys.argv[1]).read()
for m in re.finditer(r'<testcase name="(\w+)".*?(?=<testcase|</testsuite>)',s,re.S):
    f=re.search(r'failure message="(.*?)" type',m.group(0),re.S)
    print(m.group(1), html.unescape(f.group(1)) if f else 'ok'); print()
