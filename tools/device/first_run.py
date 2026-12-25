"""Record launch timing and fault counts only. Never persist player text, UI XML or device logs."""
from pathlib import Path
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    proc = subprocess.run(['adb', *args], capture_output=True, timeout=120)
    if proc.returncode:
        raise RuntimeError('ADB operation failed')
    return proc.stdout.decode(errors='replace').strip()


def cold(report):
    required = (r'^Status:\s+ok$', r'^LaunchState:\s+COLD$')
    if not all(re.search(field, report, re.M) for field in required):
        raise ValueError('Cold launch not confirmed')
    total, = re.findall(r'^TotalTime:\s+([1-9][0-9]*)$', report, re.M)
    return int(total)


def center(response, app, label):
    start, end = response.find('<hierarchy'), response.rfind('</hierarchy>')
    if start < 0 or end < 0:
        return None
    tree = ET.fromstring(response[start:end+len('</hierarchy>')])
    matches = [node for node in tree.iter('node') if node.get('package') == app and
               label in (node.get('text'), node.get('content-desc')) and node.get('enabled') == 'true']
    if not matches:
        return None
    if len(matches) != 1:
        raise ValueError('Ambiguous checkpoint')
    x, y, right, bottom = map(int, re.findall(r'-?\d+', matches[0].attrib['bounds']))
    if x < 0 or y < 0 or right <= x or bottom <= y:
        return None
    return str((x+right)//2), str((y+bottom)//2)


def opening(app, steps):
    if len(steps) < 2 or not steps[-1].startswith('notification='):
        raise ValueError('Supply at least one tap followed by the notification selector')
    for index, step in enumerate(steps):
        key, _, label = step.partition('=')
        if not label or key != ('notification' if index == len(steps)-1 else 'tap'):
            raise ValueError('Expected tap labels then a notification')
        until = time.monotonic() + 60
        while time.monotonic() < until:
            xy = center(adb('exec-out', 'uiautomator', 'dump', '/dev/tty'), app, label)
            if xy:
                if key == 'tap':
                    adb('shell', 'input', 'tap', *xy)
                break
            time.sleep(.25)
        else:
            raise TimeoutError(f'Opening step {index+1} unavailable')


def first_run(apk, app, steps):
    if not re.fullmatch(r'[A-Za-z]\w*(?:\.[A-Za-z]\w*)+', app, re.ASCII):
        raise ValueError('Invalid package')
    if adb('get-state') != 'device' or adb('shell','getprop','ro.kernel.qemu') == '1':
        sys.exit('Select a physical phone')
    result = adb('install', '-r', str(apk))
    if not result.endswith('Success'):
        sys.exit('APK installation failed')
    records = []
    for index in range(10):
        start = adb('shell', 'date', '+%m-%d\\ %H:%M:%S.000')
        component = app+'/studio.app.StudioActivity'
        duration = cold(adb('shell', 'am', 'start', '-S', '-W', '-n', component).replace('\r',''))
        pid = adb('shell','pidof','-s',app)
        if not pid.isdigit():
            sys.exit('No live app process')
        if index == 9:
            opening(app, steps)
        logs = adb('logcat','-d','--pid='+pid,'-T',start,'-v','brief','*:V')
        if not re.search(r'^[VDIWEAF]/', logs, re.M):
            sys.exit('No application log available')
        if re.search(r'FATAL EXCEPTION|Fatal signal|Abort message|StrictMode.*(?:violation|Violation)|ANR in ', logs):
            sys.exit('Crash, ANR, strict-mode or native failure')
        if adb('shell','pidof','-s',app) != pid:
            sys.exit('Process changed during the trial')
        records.append(duration)
    return dict(firstFrameMs=records, notificationSeen=True, faults=0)


if __name__ == '__main__':
    file = Path('build/reports/device/first-run.json')
    file.parent.mkdir(parents=True, exist_ok=True)
    file.unlink(missing_ok=True)
    observations = first_run(Path(sys.argv[1]), os.environ['APP_ID'],
                             Path(os.environ['OPENING_ROUTE']).read_text().splitlines())
    file.write_text(json.dumps(observations)+'\n')
    print('Ten cold launches, first notification reached, no detected faults.')
