"""Exercise profile publication with synthetic reports and no Android installation."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest

DRIVER = '''#!/usr/bin/env bash
set -eu
case "$*" in
    *:app:installBenchmark*) exit 0 ;;
    *ProfileGenerator*)
        out=benchmark/build/outputs
        mkdir -p "$out"
        for kind in startup-startup startup-baseline; do
            echo "Lstudio/$kind;" > "$out/ProfileGenerator_$kind-prof.txt"
        done
        echo "$PLAYER_RULE" > "$out/ProfileGenerator_player-baseline-prof.txt"
        player="$out/ProfileGenerator_player-baseline-prof.txt"
        case "$FAIL" in
            other) mv "$player" "$out/ProfileGenerator_playerExtra-baseline-prof.txt" ;;
            suffix) mv "$player" "$out/ProfileGenerator_player-baseline-profExtra.txt" ;;
            *) mv "$player" "$out/ProfileGenerator_player-baseline-prof-2026-12-27-12-00-00.txt" ;;
        esac
        ;;
    *ProfileStartupBenchmark*)
        grep -q 'Lstudio/startup-startup' app/src/main/baselineProfiles/startup-prof.txt
        grep -Fxq -- "$PLAYER_RULE" app/src/main/baseline-prof.txt
        if [[ "$FAIL" == appeared ]]; then mkdir build/reports/profiles.json; fi
        if [[ "$FAIL" == timing ]]; then exit 17; fi
        cp samples.json benchmark/build/outputs/benchmarkData.json
        if [[ "$FAIL" == split ]]; then
            cp other.json benchmark/build/outputs/other-benchmarkData.json
        fi
        ;;
    *) exit 99 ;;
esac
touch -d '+2 seconds' benchmark/build/outputs/*
'''


class ProfilePublication(unittest.TestCase):
    def trial(self, fail='', seeds=True, player_rule='Lstudio/player-baseline;'):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            script = root / 'tools/device/make-profile.sh'
            script.parent.mkdir(parents=True)
            script.write_bytes(Path(__file__).with_name(script.name).read_bytes())
            for name, source in [('adb', '#!/bin/sh\necho device\n'), ('gradlew', DRIVER)]:
                (root / name).write_text(source)
                (root / name).chmod(0o700)
            route = root / 'route'
            keys = ('open', 'receive', 'reply', 'send', 'day', 'dayReady')
            route.write_text(''.join(k + '=button\n' for k in keys))
            main = root / 'app/src/main'
            profiles = [main / 'baselineProfiles/startup-prof.txt', main / 'baseline-prof.txt']
            if seeds:
                profiles[0].parent.mkdir(parents=True)
                for p in profiles:
                    p.write_text(p.name)
            report = root / 'build/reports/profiles.json'
            report.parent.mkdir(parents=True)
            if fail == 'occupied':
                report.mkdir()
            else:
                report.write_text('old')
            samples = [
                dict(className='studio.benchmark.ProfileStartupBenchmark', name=label,
                     metrics={'timeToInitialDisplayMs': {'runs': [ms] * 10}})
                for label, ms in [('withProfile', 20), ('withoutProfile', 30)]
            ]
            if fail == 'bad':
                samples[1]['metrics']['timeToInitialDisplayMs']['runs'][0] = True
            if fail == 'split':
                (root / 'other.json').write_text(json.dumps({'benchmarks': samples[1:]}))
                samples = samples[:1]
            (root / 'samples.json').write_text(json.dumps({'benchmarks': samples}))
            env = dict(PATH=f'{root}:/usr/bin:/bin', APP_ID='test.profile', PROFILE_ROUTE=str(route),
                       ANDROID_SERIAL='test', FAIL=fail, PLAYER_RULE=player_rule)
            result = subprocess.run(['bash', script], cwd=root, env=env, capture_output=True, text=True)
            if fail:
                self.assertEqual(result.returncode, 17 if fail == 'timing' else 1, result.stderr)
                if fail == 'bad':
                    self.assertIn('Invalid cold startup samples', result.stderr)
                if fail == 'split':
                    self.assertIn('Expected one cold startup report', result.stderr)
                if fail in ('partial', 'other', 'suffix'):
                    self.assertIn('Missing fresh player baseline rules', result.stderr)
                if fail in ('occupied', 'appeared'):
                    self.assertTrue(report.is_dir())
                    self.assertEqual(list(report.iterdir()), [])
                else:
                    self.assertFalse(report.exists())
                for p in profiles:
                    self.assertEqual(p.read_text() if p.exists() else None, p.name if seeds else None)
                if fail != 'occupied':
                    self.assertEqual(next(report.parent.glob('profiles-*/previous.json')).read_text(), 'old')
            else:
                self.assertEqual(result.returncode, 0, result.stderr)
                expected = dict(startupRules=1, baselineRules=2, withProfileMs=20, withoutProfileMs=30)
                self.assertEqual(json.loads(report.read_text()), expected)
                self.assertIn('Lstudio/startup-startup', profiles[0].read_text())
                self.assertIn(player_rule, profiles[1].read_text().splitlines())

    def test_publish_after_both_measurements(self):
        self.trial()

    def test_unrelated_method_cannot_supply_player_rules(self):
        self.trial('other')
        self.trial('suffix')

    def test_cold_start_pair_cannot_span_reports(self):
        self.trial('split')

    def test_comment_only_player_report_cannot_borrow_startup_rules(self):
        self.trial('partial', player_rule='# no player rules')

    def test_garbage_containing_a_studio_descriptor_cannot_replace_profiles(self):
        self.trial('partial', player_rule='garbage Lstudio/player/Panel;')

    def test_third_party_method_with_studio_parameter_cannot_replace_profiles(self):
        self.trial('partial', player_rule='HSPLexternal/Tools;->show(Lstudio/player/Panel;)V')

    def test_invalid_method_cannot_supply_a_player_rule(self):
        for rule in ('HHHLstudio/player/Panel;->show()V', 'PLstudio/player/Panel;-><bad>()V',
                     'SLstudio/player/Panel;->show([V)I'):
            with self.subTest(rule=rule):
                self.trial('partial', player_rule=rule)

    def test_studio_class_and_flagged_method_each_qualify(self):
        for rule in ('Lstudio/player/Panel;', 'HSPLstudio/player/Panel;->show(I)V',
                     'PLstudio/player/Panel$Row;-><init>([ILjava/lang/String;)V'):
            with self.subTest(rule=rule):
                self.trial(player_rule=rule)

    def test_report_path_must_not_be_a_directory(self):
        self.trial('occupied')

    def test_rollback_when_report_path_becomes_occupied(self):
        self.trial('appeared')

    def test_rollback_on_instrumentation_failure(self):
        self.trial('timing')

    def test_rollback_on_bad_measurement(self):
        self.trial('bad', seeds=False)


if __name__ == '__main__':
    unittest.main()
