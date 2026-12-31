#!/usr/bin/env python3
"""The tests of one module in parts that run side by side. Gradle only compiles, so nobody waits for its lock while tests run.

  tools/book3/shards/shards.py <folder outside the tree> :surfaces                       the whole module, in your worktree
  shards.py <folder outside the tree> :app PlaceWalk PlaceDoor        only classes whose name holds one of these words
  shards.py <folder outside the tree> :engine,:sim,:surfaces,:app     several modules whole, compiled in one go: the run before a JOIN

Same class path, arguments and folder as Gradle gives. The computer has three slots for all crews' parts together (15 GB hold no more beside
Gradle). Every class runs once, and a class that did not report turns the run red. Do not build the same tree meanwhile. Tests that measure
time (tools/book3/quiet.sh) say nothing here: measure them alone. Pictures are compared and never recorded.
A module that runs whole leaves its results where Gradle leaves them, so that ledgerCheck finds them in the same tree. A Gradle test of the
same module takes them away again: run it before.
"""
import fcntl, fnmatch, json, os, re, shutil, subprocess, sys, tempfile, time
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager

SLOTS = 3
WORTH = 60
PURE = (':script', ':engine', ':sim', ':kernel')
here = os.path.dirname(os.path.abspath(__file__))


def compiled(root, out, *modules):
    """Compiles [modules] and says how the tests of each are started. Holds the lock of the computer only for that long."""
    os.makedirs(out, exist_ok=True)
    gradle = 'p.sh' if all(module.startswith(PURE) for module in modules) else 'g.sh'
    done = subprocess.run(['bash', f'tools/book3/{gradle}', '-I', f'{here}/cp.init.gradle', '--no-configuration-cache', *(f'{module}:printTestCp' for module in modules)],
                          cwd=root, env={**os.environ, 'CP_OUT': out}, text=True, capture_output=True)
    if done.returncode:
        sys.exit(done.stdout[-3000:])
    return [json.load(open(f'{out}/{module[1:].replace(":", ".")}.json')) for module in modules]


@contextmanager
def slot():
    files = [open(f'/tmp/book3-test-slot-{number}', 'w') for number in range(SLOTS)]
    try:
        while True:
            for file in files:
                try:
                    fcntl.flock(file, fcntl.LOCK_EX | fcntl.LOCK_NB)
                    yield
                    return
                except BlockingIOError:
                    continue
            time.sleep(1)
    finally:
        for file in files:
            file.close()


def starter(how):
    """The folder with our own small main, compiled anew for each run. It costs a second."""
    folder = tempfile.mkdtemp(prefix='parts-')
    subprocess.run([how['java'] + 'c', '-cp', ':'.join(how['cp']), '-d', folder, f'{here}/Parts.java'], check=True, capture_output=True)
    return folder


def results(how):
    """The folder for the results of a whole module, empty: what an older run left there proves nothing any more."""
    folder = f'{how["dir"]}/build/test-results/{how["task"]}'
    shutil.rmtree(folder, ignore_errors=True)
    return f'-Dparts.results={folder}'


def run(how, classes, home, *more):
    """(tests, [failed]) of [classes] in a Java of their own. A Java that died or hung has one failure that says so."""
    os.makedirs(home, exist_ok=True)
    call = [how['java'], *how['args'], *more, f'-Djava.io.tmpdir={home}', '-cp', ':'.join([starter(how), *how['cp']]), 'Parts', *classes]
    with slot():
        try:
            said = subprocess.run(call, cwd=how['dir'], text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=int(os.environ.get('WAIT', 1500))).stdout
        except subprocess.TimeoutExpired:
            said = ''
    with open(f'{home}/log.txt', 'w') as log:
        log.write(said)
    good, bad = re.search(r'^OK \((\d+) tests?\)', said, re.M), re.search(r'^Tests run: (\d+),  Failures: \d+', said, re.M)
    if good:
        return int(good[1]), []
    red = [' | '.join(found) for found in re.findall(r'^\d+\) (.*)\n(.{0,300})', said, re.M)]
    return (int(bad[1]), red) if bad and red else (0, [f'no end, read {home}/log.txt'])


def found(how, words):
    """The test classes that Gradle runs too: what a module leaves out of its ordinary run stays out."""
    names, without = [], [one.replace('/', '.').removesuffix('.class').replace('**.', '*') for one in how['without']]
    for top in how['classes']:
        for folder, _, files in os.walk(top):
            for file in files:
                name = os.path.relpath(os.path.join(folder, file), top)[:-6].replace('/', '.')
                if file.endswith('Test.class') and '$' not in file and (not words or any(word in name for word in words)) \
                        and not any(fnmatch.fnmatch(name, one) for one in without):
                    names.append(name)
    return names


def split(names, seconds):
    """As many parts as it is worth to start a Java for, each about as long as the others."""
    total = sum(seconds.get(name, 1) for name in names)
    parts = [[] for _ in range(min(SLOTS, len(names), 1 + int(total // WORTH)))]
    weight = [0.0] * len(parts)
    for name in sorted(names, key=lambda one: (-seconds.get(one, 1), one)):
        least = weight.index(min(weight))
        parts[least].append(name)
        weight[least] += seconds.get(name, 1)
    return parts


def main(out, modules, *words):
    out, modules = os.path.abspath(out), modules.split(',')
    root = subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip()
    # What each class took in the first whole run. It only spreads them evenly, and a new class counts one second.
    seconds = json.load(open(f'{here}/seconds.json'))
    hows = dict(zip(modules, compiled(root, out, *modules)))
    names = {module: found(how, words) for module, how in hows.items()}
    parts = [(module, number, part) for module in modules for number, part in enumerate(split(names[module], seconds))]
    if not parts:
        sys.exit('No test class has such a name.')
    kept = {module: () if words else (results(how),) for module, how in hows.items()}
    begun = time.time()
    # The longest first, so that nobody waits for one long part at the end.
    parts.sort(key=lambda one: -sum(seconds.get(name, 1) for name in one[2]))
    with ThreadPoolExecutor(SLOTS) as pool:
        results = list(pool.map(lambda one: (one[0], *run(hows[one[0]], one[2], f'{out}/{one[0][1:].replace(":", ".")}-{one[1]}', *kept[one[0]])), parts))
    red = [f'{module} {line}' for module, _, failed in results for line in failed]
    for module in modules:
        count = sum(done for name, done, _ in results if name == module)
        print(f'{module}: {count} tests in {len(names[module])} classes, {sum(line.startswith(module + " ") for line in red)} failed')
    print(f'{sum(done for _, done, _ in results)} tests, {len(red)} failed, {time.time() - begun:.0f} s')
    print('\n'.join(red))
    return 1 if red else 0


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))
