#!/usr/bin/env python3
"""Check shell contracts with mock platform tools in isolated temporary folders. No device, APK or Gradle."""
from pathlib import Path
import hashlib, json, re, subprocess as sp, tempfile

script = Path(__file__).resolve().parents[3] / 'final13/tools/device/cold-start.sh'
mock = r'''#!/bin/bash
set -eu
set +o posix
printf "%s\n" "$#" >> "$TMPDIR/calls"
record() {
    local p="$TMPDIR/$1" n=0
    if [[ -f $p ]]; then read -r n < "$p"; fi
    echo "$((n+1))" > "$p"
}
package=org.example.benchmark
component="$package/studio.app.StudioActivity"
if [[ "$*" == "get-state" ]]; then
    if [[ $TEST_CASE == offline ]]; then echo unauthorized; else printf 'device\r\n'; fi
elif [[ "$*" == 'shell getprop ro.product.model' ]]; then
    echo Fixture
elif [[ "$*" == 'shell getprop ro.build.version.release' ]]; then
    echo 13
elif [[ "$1" == install && "$2" == -r && "$3" == "$TMPDIR/fixture app.apk" && $# == 3 ]]; then
    record installed
    if [[ $TEST_CASE == install_failure ]]; then exit 1; fi
    echo Success
elif [[ "$*" == "shell am force-stop $package" ]]; then
    record stopped
    if [[ $TEST_CASE == stop_failure ]]; then exit 1; fi
elif [[ $# == 2 && $1 == shell && $2 == *"/proc/sys/vm/drop_caches"* ]]; then
    record caches
    case "$TEST_CASE" in
        dropped) printf 'dropped\r\n';;
        unknown) echo invalid;;
        *) printf 'retained\r\n';;
    esac
elif [[ "$*" == "shell am start -W -n $component" ]]; then
    record library
    read -r i < "$TMPDIR/library"
    starts=(0 901 500 300 29 150 101 201 700 520 400)
    status=ok; launch=COLD; value=${starts[$i]}
    case "$TEST_CASE" in
        warm) launch=WARM;;
        hot) launch=HOT;;
        no_state) launch="";;
        bad_status) status=timeout;;
        no_total) value=missing;;
    esac
    printf 'Status: %s\r\n' "$status"
    if [[ -n $launch ]]; then printf 'LaunchState: %s\r\n' "$launch"; fi
    printf 'Activity: %s\r\nTotalTime: %s\r\nWaitTime: 901\r\nComplete\r\n' "$component" "$value"
elif [[ $# == 2 && $1 == shell && $2 == "log -p i -t StudioBench start-"*" && am start -W -n $component --es studio.debug.title mini" ]]; then
    record mini
    marker=${2#*StudioBench }
    marker=${marker%% *}
    read -r i < "$TMPDIR/mini"
    [[ $marker =~ ^start-[0-9]+-[0-9]+-$i$ ]]
    echo "$marker" > "$TMPDIR/marker"
    printf 'Status: ok\r\nLaunchState: COLD\r\nTotalTime: 142\r\n'
elif [[ "$*" == "shell pidof -s $package" ]]; then
    record pidof
    if [[ $TEST_CASE == bad_pid ]]; then echo '91 92'; else printf '91\r\n'; fi
elif [[ "$*" == "logcat -b main -d -v epoch -s StudioBench:I Studio:I" ]]; then
    record ready
    read -r marker < "$TMPDIR/marker"
    read -r i < "$TMPDIR/mini"
    spans=(0 911 798 401 505 102 506 208 603 023 730)
    printf '1899999999.000  17  17 I StudioBench: old\r\n'
    printf '1899999999.020  91  91 I Studio  : title ready\r\n'
    printf '1900000000.000  17  17 I StudioBench: %s\r\n' "$marker"
    printf '1900000000.001  78  78 I Studio  : title ready\r\n'
    printf '1900000000.002  91  91 I Studio  : title ready later\r\n'
    if [[ $TEST_CASE == stale_ready ]]; then exit 0; fi
    printf '1900000000.%s  91  91 I Studio  : title ready\r\n' "${spans[$i]}"
    printf '1900000001.008  91  91 I Studio  : title ready\r\n'
else
    echo "Unrecognized mock command" >&2
    exit 99
fi
'''
def check(run, *args):
    assert run, args
sp.run(['/bin/bash', '-n', script],check=True)
print('PASS bash syntax', hashlib.sha256(script.read_bytes()).hexdigest())
cases = dict(help='Usage', too_many='Use --help', offline='Connect and authorize',
             missing='Missing benchmark APK', invalid_package='Set APP_ID', install_failure='',
             stop_failure='Unable to stop', unknown='Unexpected cache status', warm='Expected a cold',
             hot='Expected a cold', bad_status='Expected a cold', no_total='Expected a cold',
             bad_pid='Cannot identify', retained='', dropped='', no_state='', stale_ready='No title ready message')
for test, required in cases.items():
    with tempfile.TemporaryDirectory() as d:
        folder=Path(d)
        adb=folder / 'mock-adb'
        adb.write_text(mock)
        adb.chmod(0o700)
        apk=folder / 'fixture app.apk'
        if test!='missing':apk.touch()
        metadata=folder / 'output-metadata.json'
        metadata.write_text(json.dumps({'applicationId':'org.example.benchmark'}, indent=2))
        env={'PATH':'/usr/bin:/bin', 'TMPDIR':d, 'ADB':str(adb), 'TEST_CASE':test}
        if test=='invalid_package':env['APP_ID']='org.example.demo ; invalid'
        if test=='dropped':env['APP_ID']='org.example.benchmark';metadata.unlink()
        args=['--help'] if test=='help' else [str(apk)] * (2 if test=='too_many' else 1)
        proc=sp.run(['/bin/bash',script,*args],capture_output=True,text=True,cwd=d,env=env,timeout=45)
        def count(label):
            path=folder/label
            return int(path.read_text()) if path.is_file() else 0
        ok=test in {'help','retained','dropped','no_state'}
        check((proc.returncode==0)==ok and required in proc.stdout+proc.stderr,test,proc.returncode)
        check('Unrecognized mock command' not in proc.stderr,test,'invalid mock call')
        if ok and test!='help':
            check(count('installed')==1 and count('stopped')==count('caches')==20,test,'launch preparation')
            check(count('library')==count('mini')==count('pidof')==count('ready')==10,test,'sample count')
            status='dropped' if test=='dropped' else 'retained'
            check(proc.stdout.count('filesystem caches '+status)==20,test,'cache status')
            check(re.search(r'Library cold TotalTime median\s+350\.0 ms',proc.stdout),test,'library')
            check(re.search(r'Mini cold title ready median\s+505\.5 ms',proc.stdout),test,'mini')
        else:
            check('median ' not in proc.stdout or test=='help',test,'partial median printed')
        if test in {'offline','missing','invalid_package','too_many','help'}:check(count('installed')==0,test,'install guard')
        check(not any(p.is_dir() for p in folder.iterdir()),test,'cleanup')
        print('PASS',test)
print('All synthetic cases passed. No device data measured.')
