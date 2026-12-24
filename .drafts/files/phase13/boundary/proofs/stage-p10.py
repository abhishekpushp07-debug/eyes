#!/usr/bin/env python3
"""Prepare a local source snapshot. No clone, index, refs, build, credentials or network."""
from pathlib import Path
from hashlib import sha256
import csv, io, os, re, subprocess, tempfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
B = HERE.parents[2]
CANON, REVIEW = B/'canonical', B/'review'
BASE = '4b2d5cce01cb55127941808233bb1438f4b9c9c5'
PATCH = B/'handoff/save-4b2d5cc.patch'
EXPECTED = 'c8a0025a864090cd1e6de62e2305ad8736ec65e046a8741c09cb3a356f2e4684'
REPORT = 'docs/book1/phase-10-report.md'
FUZZ = 'sim/src/test/kotlin/studio/sim/SaveFuzzTest.kt'
# Exact first owning pocket per file, shared touches and check dependencies are described separately.
OWNER = {
 2:'Director.kt DirectorSnapshot.kt RestorePlayback.kt Signals.kt SaveFile.kt SaveSerializers.kt SavedJournal.kt ViewState.kt Input.kt Journal.kt Attempts.kt Replay.kt SeasonState.kt World.kt SaveFileTest.kt StructureHashTest.kt Diff.kt LoweringPack.kt model.api EpisodePack.kt PackCodec.kt StructureHash.kt PackCodecTest.kt',
 3:'SaveCodec.kt SaveCodecTest.kt kernel.api Problem.kt',
 4:'AtomicStore.kt FileSpace.kt AtomicStoreTest.kt',
 5:'CrashConsistencyTest.kt FaultyFileSpace.kt',
 6:'platform/build.gradle.kts AndroidFileSpaceTest.kt AndroidFileSpace.kt FilesContract.kt AndroidFileSpaceRoboTest.kt',
 7:'Autosave.kt Navigation.kt SessionSave.kt SessionState.kt TitleSession.kt SessionActor.kt AutosaveTest.kt',
 8:'Loader.kt Restore.kt LoaderTest.kt',
 9:'Intent.kt UpdatePolicy.kt UpdatePolicyTest.kt',
 10:'Migrator.kt MigratorTest.kt',
 11:'ViewStateTest.kt',
 12:'Settings.kt SettingsStore.kt SettingsStoreTest.kt',
 13:'TitleIsolationTest.kt SessionLeaseTest.kt',
 14:'SlotOps.kt SlotOpsTest.kt',
 15:'Compaction.kt ReplayCodes.kt CompactionTest.kt',
 16:'History.kt HistoryTest.kt HistoryReplayTest.kt Execution.kt Replayer.kt Vm.kt',
 17:'modules.toml ADR-0013-cli-save-inspection.md README.md script/cli/build.gradle.kts Args.kt Commands.kt Main.kt SaveDump.kt SaveDumpTest.kt',
 18:'app/src/main/AndroidManifest.xml SaveBackupAgent.kt backup_rules.xml data_extraction_rules.xml',
 19:'SaveHealth.kt SaveHealthTest.kt',
 23:'CatalogLoader.kt CatalogLoaderTest.kt',
 24:'SaveLoadLoopTest.kt engine.api engine-api.md',
 25:'app/src/debug/AndroidManifest.xml KillTestActivity.kt kill-test.sh phase-10-report.md',
 116:'SaveFuzzTest.kt',
}
BY_FILE = {k:n for n,names in OWNER.items() for k in names.split()}
EXISTING = {1:'docs/decisions/ADR-0004-save-policy.md',20:'docs/decisions/ADR-0005-save-integrity.md',
 21:'engine/src/main/kotlin/studio/engine/session/PackSource.kt platform/src/main/kotlin/studio/platform/AssetPackSource.kt platform/src/main/kotlin/studio/platform/PackIndex.kt platform/src/test/kotlin/studio/platform/AssetPackSourceRoboTest.kt',
 22:'engine/src/main/kotlin/studio/engine/session/PackCache.kt engine/src/test/kotlin/studio/engine/PackCacheTest.kt'}
# Check classes followed by the required assertions and any additional closure evidence.
CHECK = {
 1:('', 'Review one-page policy, three cases and one restart sentence. File ADR-0004 carries ID 0011. Resolve P09.25 explicitly.'),
 2:('SaveFileTest StructureHashTest PackCodecTest DiffTest', 'Round trip, no story sentences, wording versus structural hashes. Rebuild compiler and runtime together.'),
 3:('SaveCodecTest','Reject every flipped byte and strict prefix. Best route and 300-input stress case under 65536 bytes. Stress repeats the 36-input vector.'),
 4:('AtomicStoreTest','Normal load, corrupt primary, both corrupt, interrupted rotation.'),
 5:('CrashConsistencyTest','All operation boundaries on 30 writes recover only N or N−1. Record case count.'),
 6:('AndroidFileSpaceRoboTest','Shared file contract. Compile Android tests. DEV AndroidFileSpaceTest on a real phone.'),
 7:('AutosaveTest','50 in 1 s, ≤3 writes, final 50, reveal spacing ≥2 s, awaited flush ≤500 ms. Also test abrupt death between acceptance and IO.'),
 8:('LoaderTest','Fresh, late and episode-end reopen. Record median <40000 μs.'),
 9:('UpdatePolicyTest','Four revisions, replay or carry restart, completed rewards retained, one notice.'),
 10:('MigratorTest','0→1 rename. Refuse version 99 without replacing any bytes.'),
 11:('ViewStateTest','Mark 40 of 45, unread 5, preserve journal and hash.'),
 12:('SettingsStoreTest','Missing defaults, update across two stores, corrupt reset.'),
 13:('TitleIsolationTest SessionLeaseTest','Two titles, zero crossed paths, deleting one preserves other, reject duplicate writers until IO drains.'),
 14:('SlotOpsTest','Restart retains carry, confirmed reset removes both generations, debug transfer restores reveal.'),
 15:('CompactionTest','One completed result with positive play time, no active journal, smaller file.'),
 16:('HistoryTest HistoryReplayTest','Rising sequence across episodes. Fresh episode history median <10000 μs. Record regressions too.'),
 17:('SaveDumpTest','12 fields, corrupt exits 1. Check CLI engine dependency, ADR-0013 and graph together.'),
 18:('',':app:lint has zero backup-related warnings. Inspect merged manifest. DEV disposable backup, clear, restore and verify.'),
 19:('SaveHealthTest','Failures 1/5/30/60/60 s. Recover with all inputs and clear warning.'),
 20:('','Review checksum threat, integrity decision and trigger for revisiting. File ADR-0005 carries ID 0012.'),
 21:('AssetPackSourceRoboTest','Regression only. Two installed titles, first episode and newer local pack win.'),
 22:('PackCacheTest','Regression only. Decode once, prefetch after 90%, trim to current pack.'),
 23:('CatalogLoaderTest','Progress across two titles, unreadable save still listed. No episode decode.'),
 24:('SaveLoadLoopTest','Two mini episodes. 200 matching reopens normally and 200 with every tenth write failing. Both final hashes match control.'),
 25:('','Fresh clone gate with private inputs. DEV tools/device/kill-test.sh 20/20. Replace historical report with integrated measurements and DEV list.'),
}
MODULE = {'PackCodecTest':'script/model','DiffTest':'script/cli','SaveDumpTest':'script/cli',
          'SettingsStoreTest':'platform','AndroidFileSpaceRoboTest':'platform','AssetPackSourceRoboTest':'platform','SaveFuzzTest':'sim'}

def require(ok, message):
    if not ok: raise SystemExit(message)

def git(where,*args,data=None):
    # Sanitize repository overrides and prohibit writes to any shared Git index.
    env = {k:v for k,v in os.environ.items() if not k.startswith('GIT_')}
    env.update(GIT_OPTIONAL_LOCKS='0',GIT_TERMINAL_PROMPT='0',GIT_CEILING_DIRECTORIES=str(HERE))
    return subprocess.run(['git','--no-optional-locks',*args],cwd=where,input=data,
                          stdout=subprocess.PIPE,env=env,check=True).stdout

def read_patches():
    patch = PATCH.read_bytes()
    require(sha256(patch).hexdigest()==EXPECTED, 'Recovery patch changed. Review before use.')
    pieces={}
    for piece in re.split(rb'(?m)(?=^diff --git a/)',patch):
        if not piece: continue
        m=re.match(rb'diff --git a/([\w./-]+) b/\1\n',piece)
        require(m, 'Invalid patch header.')
        path=m[1].decode('ascii')
        name=path if path in BY_FILE else Path(path).name
        require(name in BY_FILE and path not in pieces and not path.startswith('/') and '..' not in Path(path).parts,
                'Unreviewed file in recovery patch.')
        require(path.split('/')[0] in {'app','docs','engine','platform','kernel','script','testkit','tools','sim'}
                and not set(Path(path).parts).intersection({'titles','builders','golden','build','fixtures','.git'})
                and path.endswith(('.kt','.kts','.api','.md','.xml','.toml','.sh')), 'Disallowed path.')
        source = REVIEW/path
        require(source.resolve()==source and source.is_file(), 'Missing or redirected recovery source.')
        pieces[path]=(BY_FILE[name],piece)
    require(len(pieces)==len(BY_FILE)==94,'Expected 94 reviewed files.')
    return pieces

def public_base(name):
    # Non-materialized paths must be restored independently for a real build.
    path=Path(name)
    if set(path.parts).intersection({'titles','builders','golden','fixtures','resources','book1','.git'}):return False
    if name.startswith('docs/'):
        return name in {'docs/architecture/modules.toml','docs/engine-api.md','docs/decisions/README.md','docs/ledger.csv','docs/AGENTS.md',EXISTING[1],EXISTING[20]}
    if name.startswith('config/'): return True
    return name.endswith(('.kt','.kts','.properties','.toml','.api','.xml','.pro','.java','.jar','.bat','.yml','.yaml','.sh')) or name in {'AGENTS.md','gradlew','.gitignore','.editorconfig','.gitattributes'}

def snapshot(head,tree):
    tree.mkdir()
    entries=[]
    for row in git(CANON,'ls-tree','-rz',head).split(b'\0'):
        if not row:continue
        mode,kind,oid,name=row.replace(b'\t',b' ',1).split(b' ',3)
        path=name.decode()
        if not public_base(path): continue
        require(mode in (b'100644',b'100755') and kind==b'blob' and (tree/path).resolve().is_relative_to(tree),'Unsupported base file.')
        entries.append((path,mode,oid))
    blobs=io.BytesIO(git(CANON,'cat-file','--batch',data=b''.join(oid+b'\n' for _,_,oid in entries)))
    for path,mode,oid in entries:
        actual,kind,size=blobs.readline().split()
        require((actual,kind)==(oid,b'blob'),'Invalid canonical object.')
        data=blobs.read(int(size))
        require(len(data)==int(size) and blobs.read(1)==b'\n','Truncated canonical object.')
        file=tree/path
        file.parent.mkdir(parents=True,exist_ok=True)
        file.write_bytes(data)
        if mode==b'100755':file.chmod(0o700)
    return len(entries)

def write_csv(path,rows):
    with path.open('x',encoding='utf-8',newline='') as f:
        out=csv.DictWriter(f,fieldnames=list(rows[0]))
        out.writeheader()
        out.writerows(rows)

def stage(head,area,pieces):
    tree=area/'source'
    count=snapshot(head,tree)
    git(CANON,'merge-base','--is-ancestor',BASE,head)
    changed=set(git(CANON,'diff','--name-only',BASE,head,'--',*pieces.keys()).decode().splitlines())
    require(not changed, 'Manual merge required for changed canonical files: '+', '.join(sorted(changed)))
    selected=b''.join(p for name,(_,p) in pieces.items() if name not in (REPORT,FUZZ))
    separate=pieces[FUZZ][1]
    withheld=pieces[REPORT][1]
    def apply(directory,buf):
        git(directory,'apply','--check','--whitespace=error-all','-',data=buf)
        git(directory,'apply','--whitespace=error-all','-',data=buf)
    apply(tree,selected)
    with tempfile.TemporaryDirectory(dir=area) as extra:
        extra=Path(extra)
        apply(extra,separate+withheld)
        inventory=[]
        for name,(owner,_) in sorted(pieces.items(),key=lambda pair:pair[1][0]):
            held=name in (FUZZ,REPORT)
            f=(extra if held else tree)/name
            require(f.is_file() and f.read_bytes()==(REVIEW/name).read_bytes(),'Review differs from pinned patch: '+name)
            require((f.stat().st_mode & 0o111 != 0)==(name=='tools/device/kill-test.sh'),'Unexpected executable mode.')
            line={'pocket':'P11.16' if owner==116 else f'P10.{owner:02d}','path':name,
                  'treatment':('separate after P10.24' if name==FUZZ else 'historical report, replace after rerun' if name==REPORT else 'public candidate'),
                  'sha256':sha256(f.read_bytes()).hexdigest()}
            inventory.append(line)
    for pocket,paths in EXISTING.items():
        for name in paths.split():
            f=tree/name
            require(f.is_file(),'Expected pre-existing public file: '+name)
            inventory.append({'pocket':f'P10.{pocket:02d}','path':name,'treatment':'existing on branch','sha256':sha256(f.read_bytes()).hexdigest()})
    write_csv(area/'inventory.csv',sorted(inventory,key=lambda r:(r['pocket'],r['path'])))
    (area/'public-p10.patch').write_bytes(selected)
    (area/'after-p10-11.16.patch').write_bytes(separate)
    subprocess.run(['bash','-n','tools/device/kill-test.sh'],cwd=tree,check=True)
    return count,tree,inventory

def suite(path):
    xml=ET.parse(path).getroot()
    cnt=[int(xml.attrib[k]) for k in ('tests','failures','errors','skipped')]
    return cnt,xml.findtext('system-out') or ''

def check_evidence(name,phase,run,folder):
    counts,out=suite(folder)
    total,fail,error,skip=counts
    passed=total-fail-error-skip
    summary=f'{name} {passed}/{total} ({run})'
    # Extract only strictly typed measurements. No test names, raw stdout or failure messages.
    patterns={
        'SaveCodecTest':(r'Episode (\d+) inputs (\d+)B. Stress (\d+) inputs (\d+)B.',r'Mutations and truncations per category: (\d+)'),
        'CrashConsistencyTest':(r'(\d+) crash and I/O failure cases across (\d+) saves',),
        'AutosaveTest':(r'Autosave writes for (\d+) inputs: (\d+)',),
        'LoaderTest':(r'Episode 1 late load median (\d+) us',),
        'CompactionTest':(r'Mini compaction (\d+) to (\d+) bytes',),
        'HistoryTest':(r'Episode 1 history median (\d+) us',),
        'SaveLoadLoopTest':(r'Matched (\d+)/(\d+) reopens, failures enabled false, (\d+) writes',
                            r'Matched (\d+)/(\d+) reopens, failures enabled true, (\d+) writes'),
        'SaveFuzzTest':(r'Twin seeds (\d+), mini (\d+)/(\d+), first episode (\d+)/(\d+)',),
    }
    labels={
        'SaveCodecTest':('best {} inputs {} bytes, stress {} inputs {} bytes','{} mutations and {} truncations'),
        'CrashConsistencyTest':('{} interruptions across {} saves',),
        'AutosaveTest':('{} inputs, {} writes',),
        'LoaderTest':('median {} μs',),
        'CompactionTest':('{} to {} bytes',),
        'HistoryTest':('median {} μs',),
        'SaveLoadLoopTest':('{}/{} ordinary reopens, {} writes','{}/{} faulted reopens, {} attempts'),
        'SaveFuzzTest':('{} twin seeds, mini {}/{}, first episode {}/{}',),
    }
    for pat,label in zip(patterns.get(name,()),labels.get(name,())):
        match=re.search(pat,out)
        if match:
            nums=match.groups()
            if label.startswith('{} mutations'):nums=nums*2
            summary+=', '+label.format(*nums)
    return summary,{'pocket':phase,'suite':name,'context':run,'tests':total,'failures':fail,'errors':error,'skips':skip,
                    'evidence':str(folder.relative_to(B)),'sha256':sha256(folder.read_bytes()).hexdigest()}

def proof(area,tree,inventory,head,count,pieces):
    ledger={r['id']:r for r in csv.DictReader((tree/'docs/ledger.csv').open())}
    deps={}
    with (B/'dependencies.csv').open() as f:
        for row in csv.DictReader(f):
            deps.setdefault(row['waiting_pocket'],[]).append(row['needed_pocket'])
    old=B/'fresh-10-JOAD/eyes'
    require(git(old,'rev-parse','HEAD').strip().decode()=='eda1ce05867a2f75c543fa508de5d786364d1c4b','Saved gate tree moved.')
    early=B/'phase10/evidence'
    eng=old/'engine/build/test-results/test'
    gate=[suite(path)[0] for path in eng.glob('TEST-*.xml')]
    require(gate,'Missing earlier fresh gate XML.')
    gate_totals=[sum(col) for col in zip(*gate)]
    gate_exit=int((B/'logs/fresh-10.rc').read_text().split()[0])
    lint=ET.parse(early/'P10.17-18/lint-results-debug.xml').getroot()
    issues=lint.findall('issue')
    backup=sum('backup' in x.attrib.get('id','').lower() or 'backup' in x.attrib.get('message','').lower() for x in issues)
    evidence=[]; checks=[]
    def add(phase,name,context,path):
        msg,row=check_evidence(name,phase,context,path)
        evidence.append(row)
        return msg
    def run_of(module,cls):
        task='testDebugUnitTest' if module=='platform' else 'test'
        return f":{module.replace('/',':')}:{task} --tests '*.{cls}'"
    for n,(classes,contract) in CHECK.items():
        phase=f'P10.{n:02d}'
        direct=deps[phase]
        unfulfilled=[d for d in direct if ledger[d]['status']!='done']
        observations=[]; commands=[]
        for cls in classes.split():
            module=MODULE.get(cls,'engine')
            commands.append(run_of(module,cls))
            xml=f'TEST-studio.{module.replace("/",".")}.{cls}.xml'
            first=list(early.glob('P*/'+xml))
            if first and (module!='engine' or cls in ('HistoryTest','LoaderTest')):
                observations.append(add(phase,cls,'early',first[0]))
            if (eng/xml).exists():
                observations.append(add(phase,cls,'fresh-10',eng/xml))
            elif cls=='AssetPackSourceRoboTest':
                match=re.search(r'AssetPackSourceRoboTest=(\d+/\d+)',ledger[phase]['checks'])
                if match:observations.append(f'{cls} {match[1]} (branch ledger)')
        if n in (1,20):
            md=(tree/EXISTING[n]).read_text()
            observations.append(f'branch proposal, {len(md.split())} words')
            if n==1:
                data_rows=len([line for line in md.splitlines() if line.startswith('|')][2:])
                sentences=sum(line.startswith('> ') and line.endswith('.') for line in md.splitlines())
                observations.append(f'{data_rows} policy rows, {sentences} notice line')
        if n==6:commands.append(':platform:assembleDebugAndroidTest')
        if n==18:
            commands.append(':app:lint')
            observations.append(f'early debug lint XML, {backup} backup issues among {len(issues)} total')
        if n==25:
            commands.extend([':app:assembleDebug','gate'])
            observations.append(f'fresh-10 engine tests {gate_totals[0]}, failed {gate_totals[1]}, errors {gate_totals[2]}, skipped {gate_totals[3]}, gate exit {gate_exit}')
        if n in (6,18,25):observations.append('device unverified')
        if n==7:observations.append('pre-IO kill recovery unverified')
        if n==23:observations.append('requires P10.15 compaction')
        combined={}
        for command in commands:
            task,_,selector=command.partition(' ')
            combined.setdefault(task,[])
            if selector:combined[task].append(selector)
        commands=[' '.join([k,*v]) for k,v in combined.items()]
        own=[r['path'] for r in inventory if r['pocket']==phase and not r['path']==REPORT]
        checks.append({'pocket':phase,'branch_status':ledger[phase]['status'],'prerequisites':' '.join(direct),
                       'open_direct':' '.join(unfulfilled) or 'none','required':contract,'historical_only':' / '.join(observations) or 'no evidence',
                       'integration_check':' '.join(commands) or 'manual document review',
                       'public_file_owners':' '.join(own)})
    additional=[]
    for cls,module,phase in [('EngineApiTest','engine','P11.24'),('SaveFuzzTest','sim','P11.16')]:
        xml=REVIEW/module/'build/test-results/test'/f'TEST-studio.{module}.{cls}.xml'
        additional.append(add(phase,cls,'review-11',xml))
    additional.append(add('P09.25','TareekhE1VirtualPlayTest','fresh-10',eng/'TEST-studio.engine.TareekhE1VirtualPlayTest.xml'))
    write_csv(area/'checks.csv',checks)
    write_csv(area/'evidence.csv',evidence)
    rows=['| Pocket | Ledger | Open direct prerequisites | Historic checks only | Required follow-up |',
          '| --- | --- | --- | --- | --- |']
    rows.extend('| {pocket} | {branch_status} | {open_direct} | {historical_only} | {required} |'.format(**c) for c in checks)
    match=sum((old/f).is_file() and (old/f).read_bytes()==(REVIEW/f).read_bytes() for f in pieces)
    types=sum(line.startswith('| `studio.') for line in (tree/'docs/engine-api.md').read_text().splitlines())
    blocked=sum(r['branch_status']=='blocked' for r in checks)
    done=sum(r['branch_status']=='done' for r in checks)
    external=sorted({d for c in checks for d in c['open_direct'].split() if d.startswith('P') and not d.startswith('P10.')})
    affected=sorted(k for k,v in deps.items() if not k.startswith('P10.') and any(d.startswith('P10.') and ledger[d]['status']!='done' for d in v))
    summary=f"""# Save implementation recovery review

Canonical base `{head}`. Reviewed code base `{BASE}`. Pinned private patch SHA-256 `{EXPECTED}`.

The branch records {blocked} blocked and {done} done in P10. Open direct dependencies outside P10 include {', '.join(external) or 'none'}. Later pockets directly waiting on blocked P10 work include {', '.join(affected) or 'none'}. This inspection updates no ledger entry and runs no build.

## Candidate and evidence boundary

- `source` contains {count} files selected from committed public source plus the P10 recovery changes. This is a disposable source snapshot without Git metadata, title inputs, private test fixtures or generated outputs. Use a proper isolated private clone with restored local inputs for tests.
- `public-p10.patch` contains 92 reviewed P10 paths. Two files are deliberately separate. `after-p10-11.16.patch` contains only the real save fuzz test for P11.16. The historical P10 report is held back because its figures predate integration. Replace it after measurement.
- All 94 recovered paths match the pinned patch and the recovered review tree byte for byte. {match}/94 also match the earlier fresh-10 trial files. Earlier test results are historical evidence only. No integrated P10 test was run on this base here.
- `inventory.csv` assigns each path to its first relevant pocket and records SHA-256. The final actor, session state, view, codec, restore code, API dumps and API descriptions span several pockets. File ownership is for review. These are not individually buildable commits. Split shared files by changes and regenerate API inventories per integration step.
- `checks.csv` contains mandatory checks and executable Gradle arguments. `evidence.csv` maps counts to local XML and hashes. No raw stdout, user input, story lines, secrets or private paths belong in public evidence.

## Adjacent evidence

{'. '.join(additional)}.

The separate P10.07 candidate in phase10/durability needs review and a real InputDurabilityTest run. It has not been overlaid or counted here. The installed app must receive the saved configuration and progress sources after integration.

## Order of work

1. Resolve P10.01 explicitly. Its blocker permits the integration owner to review the save prerequisite independently of pacing. Record any decision to decouple it. Otherwise wait for P09.25. Keep its failed timing checks and thresholds untouched. Neither a successful apply nor a draft automatically changes the dependency.
2. Restore the versioned slot, structure hash, integrity checks, atomic writes and crash tests. Review the existing policy and integrity ADRs under their historical filenames. Recheck the CLI, graph and ADR-0013 together. Preserve both P10.21 and P10.22.
3. Resolve the acceptance boundary in P10.07. The recovered actor publishes an accepted action before its asynchronous save has completed. The persisted count advances only after IO succeeds. The burst, reopen and kill tests cover flushed checkpoints. A kill between a visible action and its write remains a gap. Prove the new boundary with crash injections, delayed writes and disk failures, then repeat P10.08–19 and P10.23–24 as applicable.
4. Rebuild compiler, model, kernel and engine together. Recheck `:kernel:apiCheck :script:model:apiCheck :engine:apiCheck` and `:engine:test --tests '*.EngineApiTest'`. Preserve the provisional API. This recovery has {types} inventory entries. Correct the existing API guide’s ADR reference to the decision indexed as ADR-0015 before publishing. P11.24 still needs the 60-type contract resolved. No freeze.
5. Recheck all targets in `checks.csv` with the restored inputs. Preserve Android backup settings and launcher declarations during the host merge. Merge the app log code and save problem codes, auto-send intent, CLI engine edge and UI graph edges. Rebuild and recheck the final API dumps. Later run P11.16 from its own patch.
6. Retain the earlier gate failure and independently run the integrated fresh-clone gate. Replace the phase report using those results. Leave device requirements unverified until an actual device run. Avoid destructive backup trials on a player installation.

## Local-only material

Keep this directory, historical patches, XML, logs, local inputs, raw or compiled title data, route transcripts, private expectations, book files, signing material, APKs and build outputs private. After review, stage only explicitly named public source paths and new measured public documentation from a proper integration checkout. Do not push recovery history. Never use a wholesale folder copy as the outgoing diff.

## Per-pocket audit

Early denotes saved targeted runs under phase10/evidence. Fresh-10 denotes the earlier eda1ce0 trial, which stopped after a failed engine timing check. Review-11 contains the rebased API and fuzz checks only. A passing archived suite is not credit for the new base.

"""
    (area/'audit.md').write_text(summary+'\n'.join(rows)+'\n',encoding='utf-8')

def main():
    os.umask(0o077)
    require(not any((p/'.git').exists() for p in (HERE,*HERE.parents)),'Run outside a checkout.')
    require(git(REVIEW,'rev-parse','HEAD').strip().decode()==BASE,'Recovered tree moved.')
    head=git(CANON,'rev-parse','HEAD').strip().decode()
    pieces=read_patches()
    area=Path(tempfile.mkdtemp(prefix='p10-',dir=HERE))
    count,tree,inventory=stage(head,area,pieces)
    proof(area,tree,inventory,head,count,pieces)
    require(git(CANON,'rev-parse','HEAD').strip().decode()==head,'Canonical moved during audit. Prepare again.')
    (area/'BASE').write_text(head+'\n')
    print(area)

if __name__=='__main__':main()
