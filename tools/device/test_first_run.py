from pathlib import Path
import unittest
from unittest.mock import patch

import first_run


class Launch(unittest.TestCase):
    def check_run(self, log):
        taps = []
        calls = []
        def command(*args):
            if args[0]=='get-state':
                return 'device'
            if args[0]=='install':
                return 'Success'
            if args[:2]==('shell','pidof'):
                return '70'
            if args[0]=='logcat':
                return log
            if args[:2]==('shell','am'):
                calls.append(args)
                return 'Status: ok\nLaunchState: COLD\nTotalTime: 300'
            if args[:2]==('shell','input'):
                taps.append(args[-2:])
            if args[0]=='exec-out':
                label='Ready' if taps else 'Start'
                return (f'<hierarchy><node package="sample.app" enabled="true" text="{label}" '
                        'bounds="[10,40][40,80]"/></hierarchy>')
            return ''
        with patch.object(first_run,'adb',command):
            observed = first_run.first_run(Path('sample.apk'), 'sample.app', ['tap=Start','notification=Ready'])
        self.assertEqual([300]*10, observed['firstFrameMs'])
        self.assertEqual(10, len(calls))
        self.assertEqual([('25','60')], taps)

    def test_cold_and_notification(self):
        self.check_run('I/Studio(70) startup')

    def test_warm_start_and_faults(self):
        with self.assertRaises(ValueError):
            first_run.cold('Status: ok\nLaunchState: WARM\nTotalTime: 99')
        for item in ['StrictMode policy violation', 'Fatal signal 11', 'FATAL EXCEPTION', 'Abort message']:
            with self.assertRaises(SystemExit):
                self.check_run('E/AndroidRuntime: '+item)


if __name__ == '__main__':
    unittest.main()
