"""Exercise memory report publication with a synthetic six-checkpoint phone."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest


SAMPLES_KIB = {
    'hub': 100_000,
    'title': 110_000,
    'chat-2000': 150_000,
    'photo': 130_000,
    'viewer-3d': 200_000,
    'returned': 101_000,
}

DRIVER = r'''#!/usr/bin/env bash
set -eu
[[ "$2" == test.memory ]]
printf '%s\n' "$1" > checkpoint
'''

ADB = r'''#!/usr/bin/env bash
set -eu
case "$*" in
    get-state) echo device ;;
    'shell getprop ro.kernel.qemu') echo 0 ;;
    'shell pidof -s test.memory')
        read -r point < checkpoint
        if [[ -e restarted || ( "$MEMINFO_CASE" == changed-pid && "$point" == title ) ]]; then
            echo 482
        else
            echo 481
        fi
        ;;
    'shell dumpsys meminfo 481')
        read -r point < checkpoint
        value=$(awk -v point="$point" '$1 == point {print $2}' samples.tsv)
        [[ -n "$value" ]]
        if [[ "$point" == chat-2000 ]]; then
            case "$MEMINFO_CASE" in
                zero) value=0 ;;
                duplicate) echo 'TOTAL PSS: 100000' ;;
                malformed-duplicate) echo 'TOTAL PSS: unavailable' ;;
            esac
        fi
        if [[ "$MEMINFO_CASE" == restart-during-final && "$point" == returned ]]; then
            touch restarted
        fi
        printf '  TOTAL PSS: %s   TOTAL RSS: 250000  TOTAL SWAP PSS: 0\n' "$value"
        ;;
    *) exit 99 ;;
esac
'''


class MeminfoPublication(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)
        self.script = self.root / 'tools/device/meminfo.sh'
        self.script.parent.mkdir(parents=True)
        self.script.write_bytes(Path(__file__).with_name('meminfo.sh').read_bytes())
        self.report = self.root / 'build/reports/device/floor-pss.json'

        limits = self.root / 'docs/book1/slice.toml'
        limits.parent.mkdir(parents=True)
        limits.write_text('[budgets.floor.maximum]\nchatPssMb=180\nviewerPssMb=260\nreturnMb=10\n')
        for name, contents in [('adb', ADB), ('driver', DRIVER)]:
            executable = self.root / name
            executable.write_text(contents)
            executable.chmod(0o700)

    def run_meminfo(self, case='', samples=SAMPLES_KIB):
        (self.root / 'samples.tsv').write_text(''.join(f'{point}\t{kib}\n' for point, kib in samples.items()))
        env = dict(PATH=f'{self.root}:/usr/bin:/bin', ANDROID_SERIAL='test', APP_ID='test.memory',
                   CHECKPOINT_DRIVER=str(self.root / 'driver'), MEMINFO_CASE=case)
        return subprocess.run(['bash', self.script, 'floor'], cwd=self.root, env=env,
                              capture_output=True, text=True)

    def test_pid_change_retires_previously_published_report(self):
        result = self.run_meminfo()
        self.assertEqual(result.returncode, 0, result.stderr)
        previous = self.report.read_bytes()
        self.assertEqual(json.loads(previous), {point: kib * 1024 for point, kib in SAMPLES_KIB.items()})

        result = self.run_meminfo('changed-pid')
        self.assertNotEqual(result.returncode, 0)
        self.assertIn('Process changed or exited', result.stderr)
        self.assertFalse(self.report.exists())
        backups = list(self.report.parent.glob('pss-floor-*/previous.json'))
        self.assertEqual(len(backups), 1)
        self.assertEqual(backups[0].read_bytes(), previous)
        self.assertEqual(backups[0].stat().st_mode & 0o077, 0)

    def test_restart_during_the_final_dump_invalidates_the_table(self):
        result = self.run_meminfo('restart-during-final')
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse(self.report.exists())

    def test_existing_symlink_is_not_a_report(self):
        self.report.parent.mkdir(parents=True)
        target = self.root / 'existing'
        target.write_text('unrelated')
        self.report.symlink_to(target)
        result = self.run_meminfo()
        self.assertNotEqual(result.returncode, 0)
        self.assertTrue(self.report.is_symlink())
        self.assertEqual(target.read_text(), 'unrelated')

    def test_zero_or_ambiguous_pss_never_publishes(self):
        for case in ('zero', 'duplicate', 'malformed-duplicate'):
            with self.subTest(case=case):
                result = self.run_meminfo(case)
                self.assertNotEqual(result.returncode, 0)
                self.assertFalse(self.report.exists())

    def test_complete_over_budget_table_is_published_with_failure(self):
        samples = {**SAMPLES_KIB, 'chat-2000': 190_000}
        result = self.run_meminfo(samples=samples)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(json.loads(self.report.read_text()), {point: kib * 1024 for point, kib in samples.items()})


if __name__ == '__main__':
    unittest.main()
