from pathlib import Path
import shutil,re,sys
probe=Path(__file__).resolve().parent
tree=sys.argv[1]
root=probe/tree
base=probe.parents[3]/tree
dest=probe.parent.parent/('24' if tree=='canonical' else '24-combined')
def api(s):
 return set(re.findall('^public .*?class studio/engine/([^ ]+) ',s.read_text(),re.M))
orig=api(base/'engine/api/engine.api')
reduced=api(root/'engine/api/engine.api')
names=set(x.replace('/','.') for x in reduced)
assert not reduced-orig,(reduced-orig)
assert names==set(re.findall(r'^\| `studio.engine.([^`]+)`', (root/'docs/engine-api.md').read_text(),re.M))
print(tree,len(orig),'to',len(reduced),sorted(orig-reduced))
for path in list(root.rglob('*.kt'))+[root/'docs/engine-api.md',root/'engine/api/engine.api']:
 rel=path.relative_to(root)
 if path.read_bytes()==(base/rel).read_bytes(): continue
 out=dest/rel
 out.parent.mkdir(parents=True,exist_ok=True)
 shutil.copy2(path,out)
 print(rel)
