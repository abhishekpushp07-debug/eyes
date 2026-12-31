"""One batch after the other: queue.txt names them in order, and may be changed at any time. A step with a line is never run twice, so a batch may be named again."""
import os, subprocess, sys, time
here = os.path.dirname(os.path.abspath(__file__)); os.chdir(here)
done = []
while True:
    names = [line.strip() for line in open('queue.txt') if line.strip() and not line.startswith('#')]
    name = next((one for one in names if one not in done), None)
    if name is None:
        time.sleep(15); continue
    print(f'== {name}', flush=True)
    word = name.split('+')
    subprocess.run([sys.executable, f'{word[0]}.py'], env={**os.environ, **({'TURN': '1'} if len(word) > 1 else {})})
    done.append(name)
