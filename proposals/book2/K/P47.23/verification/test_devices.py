"""Compare the owner's route list to the actual dry plan without opening a device."""
from pathlib import Path
import re
import subprocess
import unittest


class DevicesTest(unittest.TestCase):
    def test_phone_classes_evidence_rule_and_exact_script_order(self):
        root = Path(__file__).resolve().parents[1]
        guide = (root / 'docs/book2/devices.md').read_text()
        rows = [line.split('|') for line in guide.split('## Order for each phone')[0].splitlines()
                if line.startswith('| ')][2:]
        self.assertEqual(['Entry', 'Everyday', 'Strict'], [r[1].strip() for r in rows])
        for row, spec, reason in zip(rows, ['3 GB', '90 or 120 Hz', 'delay alarms'],
                                    ['Floor chat', 'scrolling', 'idle and reboot'], strict=True):
            self.assertIn(spec, row[2])
            self.assertIn(reason, row[3])
        self.assertIn('An emulator can check correctness.', guide)
        self.assertIn('Only a physical phone can supply a budget value.', guide)
        script = root.parent / 'P47.22/tools/device/bench-all.sh'
        plan = subprocess.check_output(['bash', script, '--dry-run'], text=True)
        drivers = re.findall(r'^([0-9]{2}) (\S+)$', plan, re.MULTILINE)
        self.assertEqual(list(range(1, 27)), [int(i) for i, _ in drivers])
        schedule = guide.split('## Inside the benchmark run')[1]
        names = [name for line in schedule.splitlines() if re.match(r'^\| [0-9]', line)
                 for name in line.split('|')[2].strip().split(', ')]
        self.assertEqual([name.split('/')[-1] for _, name in drivers], names)

    def test_owner_guide_keeps_every_separately_observed_probe(self):
        root = Path(__file__).resolve().parents[1]
        script = root.parent / 'P47.22/tools/device/bench-all.sh'
        plan = subprocess.check_output(['bash', script, '--dry-run'], text=True)
        probes = re.findall(r'^  (\w+) .*DEVICE_OBSERVATIONS required', plan, re.MULTILINE)
        guide = (root / 'docs/book2/devices.md').read_text()
        listed = re.findall(r'^\| `(\w+)` \|', guide.partition('## What to keep for step 24')[0], re.MULTILINE)
        self.assertCountEqual(probes, listed)
        self.assertIn('`readyMs`', guide)
