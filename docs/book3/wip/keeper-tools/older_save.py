#!/usr/bin/env python3
"""Walks the app on the emulator and says when each thing stood on the screen. Used by hand, step by step:
   older_save.py words | wait "a|b" SECONDS | tap "text" | stacks NAME | save NAME | apk FILE | open | kill | clear | log NAME"""
import re, subprocess, sys, time, os
A = '/opt/android-sdk/platform-tools/adb'
P = 'app.placeholder.studio'
HERE = os.path.dirname(os.path.abspath(__file__)) + '/walk'
os.makedirs(HERE, exist_ok=True)


def sh(cmd, limit=120):
    try:
        return subprocess.run([A, 'shell', cmd], text=True, capture_output=True, timeout=limit).stdout
    except subprocess.TimeoutExpired:
        return ''


def say(*a):
    print(time.strftime('%H:%M:%S', time.gmtime()), *a, flush=True)


def tree():
    """The tree of this moment, or '' when the screen never came to rest. Never an old one."""
    out = sh('rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml 2>&1; cat /sdcard/ui.xml 2>/dev/null')
    if '<hierarchy' not in out:
        return '', out.strip()[:120]
    return out[out.index('<?xml') if '<?xml' in out else 0:], ''


def words(xml):
    seen = []
    for w in re.findall(r'(?:text|content-desc)="([^"]+)"', xml):
        if w not in seen:
            seen.append(w)
    return seen


def look():
    xml, why = tree()
    return xml, (f'NO TREE ({why})' if not xml else ' | '.join(words(xml))[:900])


def wait(pattern, limit):
    begun = time.time(); last = None
    while time.time() - begun < limit:
        xml, seen = look()
        if seen != last:
            say(f'+{time.time() - begun:.0f}s', seen[:420]); last = seen
        if xml and any(re.search(pattern, w) for w in words(xml)):
            say(f'SEEN "{pattern}" after {time.time() - begun:.0f} s'); return True
        time.sleep(1)
    say(f'NEVER "{pattern}" in {limit} s'); return False


def tap(text):
    xml, _ = tree()
    for node in re.findall(r'<node [^>]*>', xml):
        if re.search(r'(?:text|content-desc)="' + text, node):
            a = [int(n) for n in re.findall(r'\d+', re.search(r'bounds="([^"]*)"', node)[1])]
            x, y = (a[0] + a[2]) // 2, (a[1] + a[3]) // 2
            sh(f'input tap {x} {y}'); say(f'tapped "{text}" at {x},{y}'); return True
    say(f'nothing says "{text}"'); return False


def pid():
    return sh(f'pidof {P}').strip()


def main(argv):
    what, rest = argv[0], argv[1:]
    if what == 'words':
        say(look()[1])
    elif what == 'wait':
        return 0 if wait(rest[0], int(rest[1])) else 1
    elif what == 'tap':
        return 0 if tap(rest[0]) else 1
    elif what == 'open':
        say(sh(f'am start -W -n {P}/studio.app.StudioActivity', 300).strip().replace('\n', ' | '))
    elif what == 'kill':
        sh(f'am force-stop {P}'); say('killed; pid now:', repr(pid()))
    elif what == 'home':
        sh('input keyevent 3'); say('home')
    elif what == 'apk':
        begun = time.time()
        out = subprocess.run([A, 'install', '-r', rest[0]], text=True, capture_output=True).stdout.strip()
        say('install', os.path.basename(rest[0]), out.split('\n')[-1], f'{time.time() - begun:.0f} s')
    elif what == 'clear':
        say('clear', sh(f'pm clear {P}').strip())
    elif what == 'save':
        folder = f'{HERE}/{rest[0]}'; os.makedirs(folder, exist_ok=True)
        with open(f'{folder}/files.tar', 'wb') as f:
            subprocess.run([A, 'exec-out', 'run-as', P, 'tar', 'cf', '-', 'files'], stdout=f)
        subprocess.run(['tar', 'xf', 'files.tar'], cwd=folder)
        say(subprocess.run(['find', '.', '-type', 'f', '-size', '-2000k', '-printf', '%p %s %TT\n'], cwd=folder, text=True, capture_output=True).stdout)
    elif what == 'stacks':
        p = pid(); say('pid', p)
        print(sh(f'top -b -n 1 -H -p {p} | head -25'))
        sh(f'run-as {P} kill -3 {p}'); time.sleep(8)
        subprocess.run([A, 'root'], capture_output=True); time.sleep(3)
        name = sh('ls -t /data/anr | head -1').strip()
        with open(f'{HERE}/{rest[0]}.stacks', 'w') as f:
            f.write(sh(f'cat /data/anr/{name}'))
        say('stacks', name, os.path.getsize(f'{HERE}/{rest[0]}.stacks'))
    elif what == 'log':
        with open(f'{HERE}/{rest[0]}.logcat', 'w') as f:
            f.write(subprocess.run([A, 'logcat', '-d', '-v', 'time'], text=True, capture_output=True, errors='replace').stdout)
        log = open(f'{HERE}/{rest[0]}.logcat').read()
        say('fatal', log.count('FATAL EXCEPTION'), 'anr', log.count('ANR in ' + P))
    elif what == 'logclear':
        subprocess.run([A, 'logcat', '-c'])
    else:
        print(__doc__); return 2
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
