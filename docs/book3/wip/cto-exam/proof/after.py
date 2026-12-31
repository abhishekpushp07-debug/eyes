"""Small runs after the night: python3 after.py <group>. Same machine as proof.py, table after.tsv."""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import proof
from plan import *
proof.TABLE, proof.LOGS = f'{OUT}/after.tsv', f'{OUT}/after-logs'
os.makedirs(proof.LOGS, exist_ok=True)

def patch(path):
    def change():
        import subprocess
        done = subprocess.run(['git', 'apply', '--recount', path], cwd=proof.ROOT, text=True, capture_output=True)
        return f'does not apply' if done.returncode else None
    return change

def runner():
    import datetime, fcntl
    lock = open(f'{OUT}/proof/lock', 'w'); fcntl.flock(lock, fcntl.LOCK_EX)  # one batch after the other
    run = proof.Run(proof.Table(), proof.now() + datetime.timedelta(hours=1, minutes=50)); run.lock = lock
    return run

def others():
    """By day: only the keeper and a walk on the emulator have the right of way. The rest queues at the locks of g.sh and p.sh."""
    import glob, os
    for one in glob.glob('/proc/[0-9]*'):
        try:
            call = [os.path.basename(word) for word in open(f'{one}/cmdline').read().split('\0')]
            where = os.readlink(f'{one}/cwd')
        except OSError:
            continue
        word = next((word for word in call if word in proof.FOREIGN), None)
        # A pure run may stand beside one Android build of somebody else.
        if word and not where.startswith(proof.ROOT) and (word in ('older_save.py', 'walk161.sh') or '/keeper' in where and not run_is_pure[0] and 'TURN' not in os.environ):
            return f'{word} in {where}'
proof.others = others
run_is_pure = [False]
plain_step = proof.Run.step


def step(self, pocket, what, ref, module, classes, change, expected):
    run_is_pure[0] = module.startswith((*proof.PURE, 'python'))
    return plain_step(self, pocket, what, ref, module, classes, change, expected)


proof.Run.step = step


def breaks(run, pocket, ref, module, classes, *many, clean=True):
    """CLEAN first, then each break (name, [(file, right, wrong)]) with the same classes. A place that is not there once is said."""
    if clean and run.step('CLEAN', f'before {pocket}', ref, module, classes, lambda: None, GREEN) != 'green':
        return
    for name, edits in many:
        run.step(pocket, f'BREAK {name}', ref, module, classes, lambda: proof.broken(pocket, name, edits), RED)
