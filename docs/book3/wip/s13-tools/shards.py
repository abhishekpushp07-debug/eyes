#!/usr/bin/env python3
"""The tests of one module in parts that run side by side. Gradle only compiles, so nobody waits for its lock while tests run.

  shards.py <folder outside the tree> :surfaces                       the whole module, in your worktree
  shards.py <folder outside the tree> :app PlaceWalk Pin:Place        only classes whose name holds one of these words

Same class path, arguments and folder as Gradle gives. The computer has three slots for all crews' parts together (15 GB hold no more beside
Gradle). Every class runs once, and a class that did not report turns the run red. Do not build the same tree meanwhile. Tests that measure
time (tools/book3/quiet.sh) say nothing here: measure them alone. Pictures are compared and never recorded.
"""
import fcntl, json, os, re, subprocess, sys, time
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager

SLOTS = 3
PURE = (':script', ':engine', ':sim', ':kernel')
here = os.path.dirname(os.path.abspath(__file__))


def compiled(root, out, module):
    """Compiles [module] and says how its tests are started. Holds the lock of the computer only for that long."""
    os.makedirs(out, exist_ok=True)
    gradle = 'p.sh' if module.startswith(PURE) else 'g.sh'
    done = subprocess.run(['bash', f'tools/book3/{gradle}', '-I', f'{here}/cp.init.gradle', '--no-configuration-cache', f'{module}:printTestCp'],
                          cwd=root, env={**os.environ, 'CP_OUT': out}, text=True, capture_output=True)
    if done.returncode:
        sys.exit(done.stdout[-3000:])
    return json.load(open(f'{out}/{module[1:].replace(":", ".")}.json'))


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


def run(how, classes, home, *more):
    """(tests, [failed]) of [classes] in a Java of their own. A Java that died or hung has one failure that says so."""
    os.makedirs(home, exist_ok=True)
    call = [how['java'], *how['args'], *more, f'-Djava.io.tmpdir={home}', '-cp', ':'.join(how['cp']), 'org.junit.runner.JUnitCore', *classes]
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
    names = []
    for top in how['classes']:
        for folder, _, files in os.walk(top):
            for file in files:
                name = os.path.relpath(os.path.join(folder, file), top)[:-6].replace('/', '.')
                if file.endswith('Test.class') and '$' not in file and (not words or any(word in name for word in words)):
                    names.append(name)
    return names


def main(out, module, *words):
    out = os.path.abspath(out)
    root = subprocess.check_output(['git', 'rev-parse', '--show-toplevel'], text=True).strip()
    how = compiled(root, out, module)
    # What each class took in the first whole run. It only spreads them evenly, and a new class counts one second.
    seconds = json.load(open(f'{here}/seconds.json'))
    classes = sorted(found(how, words), key=lambda name: (-seconds.get(name, 1), name))
    parts = [[] for _ in range(min(SLOTS, len(classes)))]
    if not parts:
        sys.exit('No test class has such a name.')
    weight = [0.0] * len(parts)
    for name in classes:
        least = weight.index(min(weight))
        parts[least].append(name)
        weight[least] += seconds.get(name, 1)
    begun = time.time()
    with ThreadPoolExecutor(len(parts)) as pool:
        results = list(pool.map(lambda one: run(how, one[1], f'{out}/part-{one[0]}'), enumerate(parts)))
    red = [line for _, failed in results for line in failed]
    print(f'{module}: {sum(count for count, _ in results)} tests in {len(classes)} classes, {len(red)} failed, {len(parts)} parts, {time.time() - begun:.0f} s')
    print('\n'.join(red))
    return 1 if red else 0


if __name__ == '__main__':
    sys.exit(main(*sys.argv[1:]))
