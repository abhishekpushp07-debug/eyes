from pathlib import Path
import hashlib, os, subprocess as sp, tempfile, time, shutil
from xml.etree import ElementTree as ET
from collections import Counter
import json
here=Path(__file__).resolve().parent
run=here.parents[1]
kit=run/'kit'
os.chdir(kit)
src=Path('ui/testkit/src/main/kotlin/studio/ui/testkit/PressFrame.kt')
overlay=here/'press-frame'/src
tests=['studio.ui.kit.BasicsShotsTest.playControl','studio.ui.kit.ButtonsShotsTest.buttonsAtRestPressedAndDisabled','studio.ui.kit.ButtonsShotsTest.longerChoicesGrowWithoutClipping']
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def snap():
 return {p.name:sha(p) for p in Path('ui/kit/src/test/snapshots').glob('*.png')}
def wrappers():
 active=[]
 for proc in Path('/proc').glob('[0-9]*/cmdline'):
  try:
   if (proc.parent/'comm').read_text().strip()=='java' and b'gradle-wrapper.jar' in proc.read_bytes():
    active.append((proc.parent/'cwd').resolve())
  except FileNotFoundError:pass
 return active
while True:
 procs=wrappers()
 anon=int(next(x for x in Path('/sys/fs/cgroup/memory.stat').read_text().splitlines() if x.startswith('anon ')).split()[1])
 if kit not in procs and len(procs)<=3 and anon<13_400_000_000:break
 time.sleep(8)
assert sha(src)=='0026149a68c24207ec97d5b9364c8411847052fcee759891a528c26da716f621'
assert not sp.check_output(['git','ls-files',str(src)])
assert sha(overlay).startswith('6c071d7d33c0f52d')
trial=Path(tempfile.mkdtemp(dir=here,prefix='press-check-'))
print('Starting isolated helper trial',trial.name,flush=True)
(here/'press-check-path').write_text(str(trial)+'\n')
dirs=[Path('ui/kit/build/'+name+'/testDebugUnitTest') for name in ('test-results','reports/tests','outputs/roborazzi')]
old=trial/'prior-source.kt'
before=snap()
archives=[]
try:
 for i,p in enumerate(dirs):
  if p.is_dir():
   dest=trial/f'prior-{i}'
   p.rename(dest)
   archives.append((dest,p))
 src.rename(old)
 shutil.copyfile(overlay,src)
 cmd=[str(run/'run12'),'press-verified','-Pkotlin.compiler.execution.strategy=in-process',
      '-Dorg.gradle.jvmargs=-Xmx2700m -Dfile.encoding=UTF-8 -XX:TieredStopAtLevel=1 -XX:ReservedCodeCacheSize=384m -XX:ActiveProcessorCount=2',
      ':ui:kit:testDebugUnitTest']
 for t in tests:cmd+=['--tests',t]
 with (trial/'run.log').open('w') as log:
  result=sp.run(cmd,stdout=log,stderr=sp.STDOUT)
finally:
 if old.is_file():
  if src.exists() and sha(src)!=sha(overlay):
   raise RuntimeError('Concurrent source change. Original preserved in trial.')
  os.replace(old,src)
 for i,p in enumerate(dirs):
  if p.is_dir():p.rename(trial/f'focused-{i}')
 for dest,p in archives:dest.rename(p)
assert sha(src)=='0026149a68c24207ec97d5b9364c8411847052fcee759891a528c26da716f621'
assert before==snap()
print('Original kit source, test reports and',len(before),'snapshots preserved.',flush=True)
if result.returncode:raise SystemExit(result.returncode)
out=trial/'focused-0'
actual=[]
for path in out.glob('TEST-*.xml'):
 doc=ET.parse(path).getroot()
 assert not any(int(doc.get(attr,'0')) for attr in ['skipped','failures','errors'])
 for case in doc.iter('testcase'):actual.append(case.get('classname')+'.'+case.get('name'))
assert sorted(actual)==sorted(tests),actual
results=[json.loads(path.read_text()) for path in (out/'roborazzi').glob('*.json')]
assert len(results)==7
print('Focused tests',len(actual),'Roborazzi',Counter(row['type'] for row in results))
assert all(row['type']=='unchanged' for row in results)
