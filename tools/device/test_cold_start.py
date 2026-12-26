"""Exercise cold-start.sh using a synthetic APK, activity output and logcat."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ADB = r'''#!/usr/bin/env bash
set -eu
case "$*" in
    get-state) echo device ;;
    'shell getprop '*) echo synthetic ;;
    'install -r '*) test -f "$3" ;;
    'shell am force-stop test.cold') echo stop >> calls ;;
    *drop_caches*) echo retained ;;
    'shell am start -W -n '*) mode=library ;;
    'shell log -p i -t StudioBench '*' --es studio.debug.title mini')
        mode=mini
        rest=${2#*StudioBench }
        echo "${rest%% *}" > marker
        ;;
    'shell pidof -s test.cold') echo 42 ;;
    'logcat '*)
        marker=$(<marker)
        echo "100.000 8 8 I StudioBench: old-$marker"
        echo "100.010 42 42 I Studio  : title ready"
        echo "101.000 8 8 I StudioBench: $marker"
        echo "101.001 77 77 I Studio  : title ready"
        echo "101.002 42 42 I Studio  : title ready later"
        if [[ $DECOY == marker ]]; then echo "101.003 8 8 I StudioBench: old $marker"; fi
        if [[ $DECOY == message ]]; then echo "101.004 42 42 I Studio  : old Studio: title ready"; fi
        echo "101.$((200 + $(<sample))) 42 42 I Studio  : title ready"
        ;;
    *) exit 99 ;;
esac
if [[ -n ${mode:-} ]]; then
    echo "$mode" >> calls
    if [[ $DECOY == stderr ]]; then echo 'Warning: Activity not started SYNTHETIC_INPUT' >&2; fi
    # Permute 0..9 so the two middle samples differ from the middle sorted values.
    n=$((7 * $(grep -cx "$mode" calls) % 10))
    echo "$n" > sample
    echo "${RESPONSE//@/$((100 + n))}"
fi
'''

COLD = 'Status: ok\nLaunchState: COLD\nTotalTime: @'


class ColdStart(unittest.TestCase):
    def trial(self, response, decoy=''):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            adb = root / 'adb'
            adb.write_text(ADB)
            adb.chmod(0o700)
            apk = root / 'empty.apk'
            apk.touch()
            env = dict(PATH=f'{root}:/usr/bin:/bin', TMPDIR=tmp, ADB=str(adb), APP_ID='test.cold',
                       RESPONSE=response, DECOY=decoy)
            command = ['bash', Path(__file__).resolve().with_name('cold-start.sh'), apk]
            result = subprocess.run(command, cwd=root, env=env, capture_output=True, text=True, timeout=10)
            return result, (root / 'calls').read_text().splitlines()

    def assert_medians(self, response, decoy=''):
        result, calls = self.trial(response, decoy)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(calls, ['stop', 'library'] * 10 + ['stop', 'mini'] * 10)
        self.assertRegex(result.stdout, r'Library cold TotalTime median +104\.5 ms')
        self.assertRegex(result.stdout, r'Mini cold title ready median +204\.5 ms')

    def test_ten_force_stops_per_mode_with_or_without_launch_state(self):
        for response in (COLD, 'Status: ok\nTotalTime: @'):
            with self.subTest(response=response):
                self.assert_medians(response)

    def test_requires_exact_marker_and_ready_message(self):
        for decoy in ('marker', 'message'):
            with self.subTest(decoy=decoy):
                self.assert_medians(COLD, decoy)

    def test_stderr_reuse_warning_rejects_the_launch_without_echoing_device_text(self):
        result, calls = self.trial('Status: ok\nTotalTime: @', 'stderr')
        self.assertEqual(result.returncode, 1)
        self.assertEqual(calls, ['stop', 'library'])
        self.assertNotIn('SYNTHETIC_INPUT', result.stderr)
        self.assertNotIn('median', result.stdout)

    def test_rejects_ambiguous_warm_or_unmeasured_activity_starts(self):
        for response in ('Status: ok\n' + COLD, COLD + '\nTotalTime: 500', 'LaunchState: WARM\n' + COLD,
                         COLD.replace('@', '0'), COLD.replace('COLD', 'WARM'),
                         COLD.replace('@', '100 junk'), 'Warning: Activity not started\n' + COLD):
            with self.subTest(response=response):
                result, calls = self.trial(response + '\nSYNTHETIC_INPUT')
                self.assertEqual(result.returncode, 1, result.stderr)
                self.assertIn('Expected a cold activity start', result.stderr)
                self.assertEqual(calls, ['stop', 'library'])
                self.assertNotIn('median', result.stdout)
                self.assertNotIn('SYNTHETIC_INPUT', result.stderr)


if __name__ == '__main__':
    unittest.main()
