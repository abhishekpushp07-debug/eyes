"""Exercise the kill robot's CLI failure output with a fake ADB executable."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


RUN_TOKEN = 'synthetic-run-id-not-for-output'
RAW_DETAIL = 'synthetic-raw-diagnostic-not-for-output'

RUN_CLI = '''
import runpy
import sys
from unittest.mock import patch

sys.argv = sys.argv[1:]
with patch('time.sleep'):
    runpy.run_path(sys.argv[0], run_name='__main__')
'''

ADB = r'''#!/usr/bin/env bash
set -eu
launch=-1
stopped=0
if [[ -f session ]]; then read -r launch stopped < session; fi

fail() {
    printf '%s\n' "$RAW_DETAIL" >&2
    exit 9
}

frame() {
    printf '%s %s %s %s %064x %s %s\n' "$RUN_TOKEN" "$1" "$launch" "$2" "$2" "$3" "$4"
}

case "$*" in
    'shell am start '*)
        [[ " $* " == *" --es run $RUN_TOKEN "* ]]
        [[ "$SCENARIO" != start ]] || fail
        printf '%s 0\n' "$((launch + 1))" > session
        ;;
    'logcat '*)
        if [[ "$SCENARIO" == log ]]; then
            printf '%s FAIL %s %s\n' "$RUN_TOKEN" "$launch" "$RAW_DETAIL"
        else
            count=$((launch + 1))
            if (( launch > 0 )); then frame AFTER "$count" "$count" 900; fi
            frame BEFORE "$count" "$count" 1000
            if (( stopped )); then
                frame NEXT "$((count + 1))" "$count" 1001
                frame BEFORE "$((count + 1))" "$((count + 1))" 1002
            fi
        fi
        ;;
    'shell cat /proc/uptime && am force-stop '*)
        printf '%s 1\n' "$launch" > session
        printf '3.25 0.00\n'
        ;;
    'shell am force-stop '*)
        printf '%s\n' "$launch" > cleanup
        [[ "$SCENARIO" != cleanup ]] || fail
        ;;
    *) exit 99 ;;
esac
'''


class KillFailureTest(unittest.TestCase):
    def run_failure(self, scenario, final_launch):
        script = Path(__file__).resolve().with_name('kill_robot.py')
        with tempfile.TemporaryDirectory() as work:
            root = Path(work)
            adb = root / 'adb'
            adb.write_text(ADB)
            adb.chmod(0o700)
            env = dict(PATH='/usr/bin:/bin', SCENARIO=scenario, RUN_TOKEN=RUN_TOKEN, RAW_DETAIL=RAW_DETAIL)
            result = subprocess.run([sys.executable, '-B', '-c', RUN_CLI, script, adb, 'test.kill', RUN_TOKEN],
                                    cwd=root, env=env, capture_output=True, text=True, timeout=15)
            self.assertEqual((root / 'cleanup').read_text(), f'{final_launch}\n')
        self.assertNotEqual(result.returncode, 0)
        output = result.stdout + result.stderr
        for marker, name in ((RUN_TOKEN, 'private run identifier'), (RAW_DETAIL, 'raw diagnostics'),
                             ('Traceback (most recent call last)', 'uncaught traceback'),
                             ('20/20 durable checkpoints matched', 'success summary')):
            with self.subTest(output=name):
                self.assertFalse(marker in output, f'CLI exposed {name}')
        self.assertTrue('FAIL' in output, 'CLI did not report failure')

    def test_initial_start_failure_hides_argv_and_adb_stderr(self):
        self.run_failure('start', final_launch=-1)

    def test_matching_failure_frame_hides_raw_log_content(self):
        self.run_failure('log', final_launch=0)

    def test_failed_final_cleanup_prevents_success_summary(self):
        self.run_failure('cleanup', final_launch=20)


if __name__ == '__main__':
    unittest.main()
