"""Exercise both archive checks without a checkout, signing material or real build."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from zipfile import ZipFile


class InternalExport(unittest.TestCase):
    def trial(self, reject):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp)
            root, out = base / 'checkout', base / 'delivery'

            def put(path, data):
                path = root / path
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(data)
                path.chmod(0o700)
                return path

            script = put('tools/release/build-internal.sh', Path(__file__).with_name('build-internal.sh').read_text())
            put('git', '''#!/bin/sh
case "$1" in
  rev-parse) echo testcommit ;;
  describe) echo testtag ;;
  rev-list) echo 42 ;;
  status) ;;
  *) exit 99 ;;
esac
''')
            put('gradlew', '''#!/bin/sh
case "$*" in
  *sliceCheck*) touch slice ;;
  *:sim:finalCampaign*) touch campaign ;;
  *gate*) touch gate ;;
  *) exit 99 ;;
esac
''')
            put('script/cli/build/install/studioc/bin/studioc', '''#!/bin/sh
test "$1" = scan-bundle && test -f "$2" && test -f gate && test -f campaign || exit 98
ext=${2##*.}
touch "checked-$ext"
if test "$ext" = "$REJECT"; then exit 34; fi
''')
            tools = ['gradle', 'agp', 'kotlin', 'buildTools', 'bundletool']
            put('gradle/libs.versions.toml', '[versions]\n' + ''.join(k + '="1"\n' for k in tools))
            builds = 'app/build/outputs/'
            put(builds + 'mapping/release/mapping.txt', 'sample')
            apk = dict(outputFile='test.apk', filters=[], versionName='testtag', versionCode=42)
            put(builds + 'apk/release/output-metadata.json', json.dumps(dict(variantName='release', elements=[apk])))
            for name, prefix in [('bundle/release/app-release.aab', 'base/'), ('apk/release/test.apk', '')]:
                path = root / builds / name
                path.parent.mkdir(parents=True, exist_ok=True)
                with ZipFile(path, 'w') as archive:
                    archive.writestr(prefix + 'assets/titles/sample/unit.pack', b'synthetic')
            env = dict(PATH=f'{root}:/usr/bin:/bin', STUDIO_TITLES='sample', REJECT=reject)
            trial = subprocess.run(['bash', script, out], env=env, cwd=root, capture_output=True, text=True)
            self.assertEqual(trial.returncode, 34 if reject else 0, trial.stderr)
            self.assertTrue((root / 'checked-aab').exists())
            self.assertEqual((root / 'checked-apk').exists(), reject != 'aab')
            self.assertEqual((root / 'slice').exists(), not reject)
            if reject:
                self.assertFalse(out.exists())
            else:
                self.assertEqual({p.name for p in out.iterdir()},
                                 {'app-release.aab', 'test.apk', 'mapping.txt', 'provenance.json'})
                self.assertEqual(json.loads((out / 'provenance.json').read_text())['signing'], 'unsigned')

    def test_clean_scans_allow_unsigned_export(self):
        self.trial('')

    def test_rejected_bundle_stops_before_export(self):
        self.trial('aab')

    def test_rejected_apk_stops_before_export(self):
        self.trial('apk')


if __name__ == '__main__':
    unittest.main()
