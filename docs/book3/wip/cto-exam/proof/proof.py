#!/usr/bin/env python3
"""The examiner's proof, unattended: each patch alone, then each break. It never pushes, never commits and works only in /home/user/examiner.

  python3 proof.py                      waits for the keeper's Android run, then goes on where proof.tsv ends, until --until (00:30)
  python3 proof.py --now P75.14         only this pocket, at once; still waits while others build
  rm heads.json                         a new night on the newest heads; without this it goes on with the old ones
  touch /home/user/examiner-out/STOP    stops after the step that runs and leaves the tree clean

One line of proof.tsv for each step, on the disk before the next one begins. A step that has its line is not run again.
The log of a step: proof-logs/<number>.log.  Limits: no step begins after --until; one step has 25 minutes, then it is ended and said so."""
import argparse, datetime, fcntl, glob, json, os, re, shutil, signal, subprocess, sys, time
import xml.etree.ElementTree as ET
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from plan import *

ROOT, TABLE, LOGS, STOP = '/home/user/examiner', f'{OUT}/proof.tsv', f'{OUT}/proof-logs', f'{OUT}/STOP'
DONE_BY_KEEPER, LOCKS = '/tmp/round17-android.done', ('/tmp/book3-gradle.lock', '/tmp/book3-pure-0.lock')
PURE = (':kernel', ':script', ':engine', ':sim', ':testkit', ':desk', ':panel', 'build-logic')
HEAD = ('time', 'step', 'pocket', 'what', 'on', 'module', 'classes', 'result', 'as expected', 'tests', 'failed', 'which and why', 'seconds', 'log')
FOREIGN = {'gradle-wrapper.jar', 'Parts', 'r17.sh', 'older_save.py', 'android.py', 'shards.py', 'walk161.sh', 'known.py', 'breaks.py'}
now = lambda: datetime.datetime.now(datetime.timezone.utc)
# Only the module that is broken on purpose may have a warning. Asked for only when a break did not compile because of one.
RELAX = f'{OUT}/proof/relax.init.gradle'


def git(*words, check=True):
    return subprocess.run(['git', *words], cwd=ROOT, text=True, capture_output=True, check=check).stdout.strip()


def clean():
    git('checkout', '-q', '--', '.')
    for line in git('status', '--porcelain').splitlines():
        if not line.startswith('?? '):
            sys.exit(f'the tree is not clean and I do not know why: {line}')
        path = os.path.join(ROOT, line[3:].strip('"'))
        # Only what one of my patches has put there: every new file of theirs has this in its name.
        if not re.search(r'Examiner\w*Test\.kt$', path):
            sys.exit(f'a file that is not mine: {path}')
        os.remove(path)


def held(path):
    with open(path, 'a') as file:
        try:
            fcntl.flock(file, fcntl.LOCK_EX | fcntl.LOCK_NB)
            return False
        except BlockingIOError:
            return True


def others():
    """What other worktrees run at this moment. Daemons do not count: they stay."""
    for one in glob.glob('/proc/[0-9]*'):
        try:
            call = open(f'{one}/cmdline').read().split('\0')
            # A word of its own: a shell that only names such a file in its text does nothing.
            if (word := next((os.path.basename(word) for word in call if os.path.basename(word) in FOREIGN), None)) and not os.readlink(f'{one}/cwd').startswith(ROOT):
                return f'{word} in {os.readlink(f"{one}/cwd")}'
        except OSError:
            continue
    return next((f'{path} is held' for path in LOCKS if held(path)), None)


def memory():
    return int(re.search(r'MemAvailable: +(\d+)', open('/proc/meminfo').read())[1]) // 1024


def say(text):
    print(f'{now():%H:%M:%S} {text}', flush=True)


class Table:
    def __init__(self):
        rows = [line.rstrip('\n').split('\t') for line in open(TABLE)] if os.path.exists(TABLE) else []
        self.seen = {tuple(row[2:7]): row[7] for row in rows[1:] if row[7] != 'not tested'}
        self.number = max([int(row[1]) for row in rows[1:]] or [0])
        if not rows:
            self.write(HEAD)

    def write(self, cells):
        with open(TABLE, 'a') as file:
            file.write('\t'.join(re.sub(r'\s+', ' ', str(cell)) for cell in cells) + '\n')
            file.flush()
            os.fsync(file.fileno())


class Run:
    def __init__(self, table, until):
        self.table, self.until, self.at, self.rest = table, until, None, []

    def over(self):
        if os.path.exists(STOP):
            return 'STOP lies there'
        return f'it is {now():%H:%M}' if now() >= self.until else None

    def on(self, ref):
        commit = git('rev-parse', '--short=9', ref)
        if self.at != commit:
            clean()
            git('checkout', '-q', '--detach', commit)
            self.at = commit
        return commit

    def step(self, pocket, what, ref, module, classes, change, expected):
        """[change] alters the tree and gives a word when it cannot. Returns the result, or None when it did not run."""
        commit = git('rev-parse', '--short=9', ref)
        key = (pocket, what, commit, module, ' '.join(classes))
        if key in self.table.seen:
            return self.table.seen[key]
        waited = 0
        while (why := others()) or memory() < 2500:
            # Something that hangs since an hour while the computer has nothing to do holds nobody up.
            if self.over() or (waited > 60 and os.getloadavg()[2] < 0.7 and 'held' not in (why or 'held')):
                break
            if waited % 10 == 0:
                say(f'waits: {why or "too little memory"}')
            waited += 1
            time.sleep(60)
        if self.over():
            self.rest.append(key)
            return None
        self.table.number += 1
        log = f'{LOGS}/{self.table.number:03}.log'
        begun = time.time()
        self.on(ref)
        try:
            result, tests, failed, why = (trouble, 0, 0, '') if (trouble := change()) else self.test(module, classes, log)
        finally:
            clean()
        fits = '' if expected == TOLD else 'yes' if result == expected else 'NO'
        self.table.write([f'{now():%H:%M:%S}', self.table.number, *key, result, fits, tests, failed, why, round(time.time() - begun), os.path.basename(log)])
        self.table.seen[key] = result
        say(f'{self.table.number} {pocket} {what[:60]} on {commit}: {result} {fits} ({tests} tests, {failed} failed)')
        return result

    def test(self, module, classes, log):
        if module == 'python':
            done = subprocess.run([sys.executable, os.path.basename(classes[0])], cwd=f'{ROOT}/{os.path.dirname(classes[0])}', text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=600)
            open(log, 'w').write(done.stdout)
            ran, bad = re.search(r'Ran (\d+) test', done.stdout), re.findall(r'^(?:FAIL|ERROR): (\S+)', done.stdout, re.M)
            last = re.findall(r'^\w*(?:Error|Exception).*', done.stdout, re.M)
            return ('green' if done.returncode == 0 else 'red') if ran else 'not tested', ran[1] if ran else 0, len(bad), ' · '.join(bad) + ' · ' + (last or [''])[0][:200]
        result = self.gradle(module, classes, log)
        if result[0] == 'not tested' and 'memory' in result[3]:
            time.sleep(90)
            result = self.gradle(module, classes, log)
        if result[0] == 'does not compile' and 'warnings found and -Werror' in open(log).read() and module != 'build-logic':
            result = self.gradle(module, classes, log, relax=True)
        return result

    def gradle(self, module, classes, log, relax=False):
        inside = module == 'build-logic'
        task = 'test' if module.startswith(PURE) else 'testDebugUnitTest'
        where = 'build-logic/convention' if inside else module[1:].replace(':', '/')
        found = f'{ROOT}/{where}/build/test-results/{task}'
        shutil.rmtree(found, ignore_errors=True)
        alone = any(one.startswith('GalleryViewTest.') for one in classes)
        script = 'quiet.sh' if alone else 'p.sh' if module.startswith(PURE) else 'g.sh'
        call = ['bash', f'tools/book3/{script}', *(['-p', 'build-logic'] if inside else []), *(['-I', RELAX] if relax else []),
                ':convention:test' if inside else f'{module}:{task}', *(word for one in classes for word in ('--tests', f'*{one}'))]
        touched = {':' + path.split('/src/')[0].replace('/', ':') for path in git('status', '--porcelain').replace('?? ', ' M ').split() if '/src/' in path}
        env = {**os.environ, **({'BROKEN_MODULES': ' '.join(touched)} if relax else {})}
        with open(log, 'w') as file:
            process = subprocess.Popen(call, cwd=ROOT, env=env, stdout=file, stderr=subprocess.STDOUT, start_new_session=True)
            try:
                code = process.wait(1500)
            except BaseException as trouble:
                os.killpg(process.pid, signal.SIGTERM)  # my own build and nobody else's
                process.wait()
                if not isinstance(trouble, subprocess.TimeoutExpired):
                    raise
                return 'not tested', 0, 0, 'it took longer than 25 minutes'
        said = open(log).read()
        # g.sh prints little and names the whole log.
        if (whole := re.search(r'log (\S+\.log)', said)) and os.path.exists(f'{ROOT}/{whole[1]}'):
            shutil.copy(f'{ROOT}/{whole[1]}', log)
            said += open(log).read()
        tests, bad, told = 0, [], ''
        for path in glob.glob(f'{found}/*.xml'):
            told = told or ' '.join(re.findall(r'(?:2,000 photos: |PROBE ).*', open(path).read()))
            for case in ET.parse(path).getroot().iter('testcase'):
                tests += 1
                if (fault := case.find('failure')) is not None:
                    bad.append(f"{case.get('classname').split('.')[-1]}.{case.get('name')}: {(fault.get('message') or fault.text or '')[:220]}")
        if 'want of memory' in said:
            return 'not tested', 0, 0, 'the kernel ended the build for want of memory'
        if tests and not bad and code == 0:
            return 'green', tests, 0, told
        if bad:
            return 'red', tests, len(bad), ' ¦ '.join(bad[:4]) + ' ' + told
        if fault := re.search(r'^e: .*', said, re.M):
            return 'does not compile', 0, 0, fault[0].replace(f'file://{ROOT}/', '')[:300]
        if 'warnings found and -Werror' in said:
            return 'does not compile', 0, 0, 'only a warning'
        first = re.search(r'^(?:FAILURE|\* What went wrong).*\n.*\n?.*', said, re.M)
        return 'not tested', tests, 0, f"exit {code}: {first[0] if first else said[-250:]}"[:300]


def patch_file(name):
    return next(path for path in sorted(glob.glob(f'{OUT}/P*.patch') + glob.glob(f'{OUT}/T-*.patch')) if re.match(rf'{re.escape(name)}\b', os.path.basename(path)))


def apply(name):
    done = subprocess.run(['git', 'apply', patch_file(name)], cwd=ROOT, text=True, capture_output=True)
    return 'does not apply' if done.returncode else None


def broken(pocket, name, edits):
    if name.startswith('PATCH+') and (trouble := apply(pocket)):
        return trouble
    for path, right, wrong in edits:
        text = open(f'{ROOT}/{path}').read()
        if text.count(right) != 1:
            return 'has no place'
        open(f'{ROOT}/{path}', 'w').write(text.replace(right, wrong))


def exists(ref, module, one):
    return bool(git('ls-tree', '-r', '--name-only', ref, 'build-logic/convention/src/test' if module == 'build-logic' else f"{module[1:].replace(':', '/')}/src/test").split(f'/{one.split(".")[0]}.kt')[1:])


def main():
    signal.signal(signal.SIGTERM, lambda *_: sys.exit('ended from outside; the tree is put back'))
    words = argparse.ArgumentParser()
    words.add_argument('--now', action='store_true')
    words.add_argument('--until', default='00:30')
    words.add_argument('pockets', nargs='*')
    asked = words.parse_args()
    # Two of me would break each other's tree.
    mine = open(f'{OUT}/proof/lock', 'w')
    try:
        fcntl.flock(mine, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except BlockingIOError:
        sys.exit('it runs already')
    hour, minute = map(int, asked.until.split(':'))
    until = now().replace(hour=hour, minute=minute, second=0)
    until += datetime.timedelta(days=until <= now())
    if git('status', '--porcelain', '--untracked-files=no'):
        sys.exit('the tree is not clean, nothing ran')
    os.makedirs(LOGS, exist_ok=True)
    run = Run(Table(), until)
    git('fetch', '-q', 'origin', check=False)
    # The branches may move on while it runs, and the second part has to go on where the first one stood.
    heads, kept = {ref: git('rev-parse', ref) for ref in (JOINED, S11, S15, BASE)}, f'{OUT}/proof/heads.json'
    if not asked.now:
        if os.path.exists(kept):
            heads = json.load(open(kept))
        else:
            json.dump(heads, open(kept, 'w'))
    quiet = None
    while not asked.now and not os.path.exists(DONE_BY_KEEPER):
        if run.over():
            sys.exit('nothing ran: ' + run.over())
        quiet = None if (why := others()) else quiet or time.time()
        if quiet and time.time() - quiet > 900 and now().hour * 60 + now().minute not in range(12 * 60, 20 * 60 + 45):
            break
        time.sleep(30)
    say(f'begins, until {until:%H:%M}; ' + ', '.join(f'{ref[-6:]} {commit[:9]}' for ref, commit in heads.items()))
    patches = [one for one in PATCHES if not asked.pockets or one[0] in asked.pockets]
    for ref in (JOINED, S11, S15):
        for heavy in (False, True):
            here = [one for one in patches if one[1] == ref and (not one[2].startswith((*PURE, 'python'))) == heavy]
            for module in dict.fromkeys(one[2] for one in here):
                files = [c for one in here if one[2] == module for c in one[3]]
                before = files if module == 'python' else [c for c in files if exists(heads[ref], module, c)]
                if before:
                    run.step('CLEAN', 'without any patch', heads[ref], module, before, lambda: None, GREEN)
                for name, _, _, classes in (one for one in here if one[2] == module):
                    result = run.step(name, 'PATCH ' + os.path.basename(patch_file(name))[:-6], heads[ref], module, classes, lambda: apply(name), RED)
                    if result == 'does not apply':
                        run.step(name, 'PATCH where it was written', heads[BASE], module, classes, lambda: apply(name), RED)
    ref = heads[JOINED]
    breaks = [one for one in BREAKS if not asked.pockets or one[0] in asked.pockets]
    for module in dict.fromkeys(one[1] for one in breaks):
        here = [one for one in breaks if one[1] == module]
        run.step('CLEAN', 'without any break', ref, module, list(dict.fromkeys(c for one in here for c in one[2] if '.' not in c)), lambda: None, GREEN)
        for pocket, _, classes, name, edits, expected in here:
            run.step(pocket, name if name.startswith(('ALONE', 'ADDED')) else f'BREAK {name}', ref, module, classes, lambda: broken(pocket, name, edits), expected)
    clean()
    with open(f'{OUT}/proof-did-not-run.tsv', 'w') as file:
        file.writelines('\t'.join(('did not run', *key)) + '\n' for key in run.rest)
    say(f'ends: {run.over() or "through the whole list"}; {len(run.rest)} steps did not run' + (', they stand in proof-did-not-run.tsv' if run.rest else ''))


if __name__ == '__main__':
    main()
