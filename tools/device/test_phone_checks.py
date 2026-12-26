"""Drive the debug phone checks with synthetic am and logcat replies only."""
import unittest
from unittest.mock import patch

if __package__:
    from .phone_checks import robot, strict_starts
else:
    from phone_checks import robot, strict_starts

PACKAGE = 'studio.app.phonecheck'
COMPONENT = PACKAGE + '/studio.app.StudioActivity'
PLAY = ('--es', 'studio.debug.title', 'mini', '--ez', 'studio.debug.play', 'true',
        '--es', 'studio.debug.policy', 'FIRST', '--el', 'studio.debug.seed', '1')
COLD = (f'Starting: Intent {{ act=PRIVATE_INPUT cmp={COMPONENT} }}\r\nStatus: ok\r\nLaunchState: COLD\r\n'
        f'Activity: {COMPONENT}\r\nTotalTime: {{ms}}\r\nWaitTime: 205\r\nComplete')
LAUNCH = '{now}.201234   {pid}  {pid} D nativeloader: Configuring classloader\n'
READY = '{now}.351000   {pid}  {pid} I Studio  : title ready\n'
HASH = 'f01d34a9' * 8
END = '{now}.821012   {pid}  5132 I Studio  : world hash ' + HASH + ' revealed seq 37 EPISODE_ENDED\n'
STALE = END.replace('.821012', '.123455')
OTHER = END.replace('{pid}', '6112')


class PhoneChecks(unittest.TestCase):
    def trial(self, check, report=COLD, logs=(LAUNCH,), final_pid='{pid}'):
        def script():
            for index in range(10 if check is strict_starts else 1):
                now, pid = 1766588000 + 2 * index, str(4100 + index)
                start = f'{now}.123456789'
                yield ('shell', 'am', 'force-stop', PACKAGE), ''
                yield ('shell', 'date', '+%s.%N'), start
                extra = PLAY if check is robot else ()
                yield ('shell', 'am', 'start', '-W', '-n', COMPONENT, *extra), report.replace('{ms}', str(102 + index))
                yield ('shell', 'pidof', PACKAGE), pid
                for reply in logs:
                    dump = ('logcat', '-d', '--pid=' + pid, '-T', start, '-v', 'epoch', '-v', 'usec', '*:V')
                    yield dump, reply.format(now=now, pid=pid) if isinstance(reply, str) else reply
                    yield ('shell', 'pidof', PACKAGE), final_pid.format(pid=pid)

        calls = script()

        def adb(*args):
            command, reply = next(calls)
            self.assertEqual(args, command)
            if isinstance(reply, RuntimeError):
                raise reply
            return reply

        with patch('time.sleep', lambda _: None):
            result = check(adb, PACKAGE)
        self.assertIsNone(next(calls, None))
        return result

    def test_ten_cold_starts(self):
        self.assertEqual(self.trial(strict_starts), list(range(102, 112)))

    def test_rejects_reused_or_ambiguous_starts(self):
        for report in (COLD.replace('COLD', 'WARM'), COLD.replace('LaunchState: COLD\r\n', ''),
                       'Warning: Activity not started\n' + COLD, COLD.replace('{ms}', '0'),
                       COLD.replace('{ms}', '90 ms'), COLD.replace('Activity: ', 'Activity: other.'),
                       *(COLD + '\n' + field for field in ('Status: ok', 'LaunchState: COLD', 'TotalTime: 93'))):
            with self.subTest(report=report):
                with self.assertRaises(RuntimeError) as failure:
                    self.trial(strict_starts, report=report)
                self.assertNotIn('PRIVATE_INPUT', str(failure.exception))

    def test_adb_failure_is_private(self):
        with self.assertRaises(RuntimeError) as failure:
            self.trial(robot, logs=(RuntimeError('PRIVATE_INPUT'),))
        self.assertNotIn('PRIVATE_INPUT', str(failure.exception))

    def test_requires_live_process_and_fresh_app_logs(self):
        for logs in ('', '--------- beginning of main', STALE, OTHER, STALE.replace('.123455', '.123456')):
            with self.subTest(logs=logs), self.assertRaises(RuntimeError):
                self.trial(strict_starts, logs=(logs,))
        for check in (strict_starts, robot):
            with self.subTest(check=check), self.assertRaises(RuntimeError):
                self.trial(check, logs=(READY + END,), final_pid='5111')

    def test_faults_even_after_completion(self):
        for fault in ('D StrictMode: StrictMode policy violation; android.os.strictmode.DiskReadViolation',
                      'E AndroidRuntime: FATAL EXCEPTION: main', 'F libc    : Fatal signal 6 (SIGABRT)',
                      'F DEBUG   : Abort message: PRIVATE_INPUT'):
            logs = READY + END + '{now}.877000   {pid}  {pid} ' + fault
            for check in (strict_starts, robot):
                with self.subTest(fault=fault, check=check):
                    with self.assertRaises(RuntimeError) as failure:
                        self.trial(check, logs=(logs,))
                    self.assertNotIn('PRIVATE_INPUT', str(failure.exception))

    def test_waits_for_one_current_robot_result(self):
        pending = '--------- beginning of main\n' + READY
        self.assertEqual(self.trial(robot, logs=(pending, pending + END)), 37)

    def test_requires_one_title_ready_before_completion(self):
        for logs in (LAUNCH + END, READY.replace('Studio ', 'StudioX') + END,
                     READY + READY.replace('.351000', '.361000') + END,
                     END + READY.replace('.351000', '.901000'), READY.replace('.351000', '.901000') + END):
            with self.subTest(logs=logs), self.assertRaises(RuntimeError):
                self.trial(robot, logs=(logs,))

    def test_rejects_false_completions(self):
        for marker in ('', STALE, OTHER, END * 2, END.replace('Studio ', 'StudioX'),
                       END.replace('I Studio', 'W Studio'), END.replace(HASH, HASH[1:]),
                       END.replace('37', '0'), END.replace('EPISODE_ENDED', 'PLAYING'),
                       END.replace('world hash', 'old world hash'), END.rstrip() + ' later'):
            with self.subTest(marker=marker), self.assertRaises(RuntimeError):
                self.trial(robot, logs=(READY + marker,) * 60)


if __name__ == '__main__':
    unittest.main()
