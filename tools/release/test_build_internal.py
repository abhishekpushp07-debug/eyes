"""Exercise both archive checks without a checkout, signing material or real build."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile


class InternalExport(unittest.TestCase):
    def trial(self, reject='', *, change='', wrong_root='', mismatch=False, payload=b'synthetic', drift='',
              baseline=False, pack_path='s1/e02.pack', invalid_pack=False, measurement='', audit_error='', native_drift='',
              asset_drift=''):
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
printf '%s\\0' "$@" '' >> gradle-argv
case "$*" in
  *sliceCheck*)
    test -f checked-aab && test -f checked-apk || exit 98
    touch slice
    case "$CHANGE" in
      staged) printf x >> "$(cat checked-apk)" ;;
      ?*) printf x >> "app/build/outputs/$CHANGE" ;;
    esac ;;
  *:sim:finalCampaign*)
    touch campaign
    if test "$MEASUREMENT" = changed-baseline; then printf x >> "$STUDIO_BASELINE_BUNDLE"; fi
    if test "$REJECT" = native; then exit 35; fi ;;
  *gate*) touch gate ;;
  *) exit 99 ;;
esac
''')
            put('script/cli/build/install/studioc/bin/studioc', '''#!/bin/sh
touch scan
test "$1" = scan-bundle && test -f "$2" && test -f gate && test -f campaign || exit 98
ext=${2##*.}
printf '%s\n' "$2" >> "checked-$ext"
if test "$ext" = "$REJECT"; then exit 34; fi
''')
            tools = ['gradle', 'agp', 'kotlin', 'buildTools', 'bundletool']
            put('gradle/libs.versions.toml', '[versions]\n' + ''.join(k + '="1"\n' for k in tools))
            builds = 'app/build/outputs/'
            mapping = put(builds + 'mapping/release/mapping.txt', 'sample')
            apk = dict(outputFile='test.apk', filters=[], versionName='testtag', versionCode=42)
            put(builds + 'apk/release/output-metadata.json', json.dumps(dict(variantName='release', elements=[apk])))
            def index(files):
                entries = [dict(path=name, size=len(data), sha256=hashlib.sha256(data).hexdigest())
                           for name, data in sorted(files.items())]
                return json.dumps(dict(title='sample', version=1, engineApi=1, files=entries),
                                  sort_keys=True, separators=(',', ':'))

            compiled = {'title.pack': b'root', 's1/e01.pack': b'first', pack_path: payload, 'catalog.days': bytes(8),
                        'still.webp': b'fallback'}
            if drift.startswith('stale-'):
                compiled.update({f's1/e{i:02}.pack': bytes([i]) for i in range(3, 7)})
            put('build/releaseTitles/sample/index.json', index(compiled))
            packaged = compiled.copy()
            if drift in ('stale-still', 'stale-index'):
                packaged['still.webp'] = b'FALLBACK'
            if drift in ('root-only', 'subset'):
                del packaged[pack_path]
            if drift == 'root-only':
                del packaged['s1/e01.pack']
            if drift == 'wrong-hash':
                packaged[pack_path] = b'synThetic'
            compiler = root / 'build/releaseTitles/sample/index.json'
            if drift == 'redirect':
                compiler.symlink_to(compiler.rename(root / 'other-index.json'))
            if drift == 'duplicate':
                field = '"path":"s1/e01.pack"'
                compiler.write_text(index(compiled).replace(field, '"path":"s1/e90.pack",' + field))
            if drift == 'missing':
                compiler.unlink()
            def digest(path):
                return hashlib.sha256(path.read_bytes()).hexdigest()

            bundle = root / builds / 'bundle/release/app-release.aab'
            package = root / builds / 'apk/release/test.apk'

            def write_archive(path, prefix, library):
                path.parent.mkdir(parents=True, exist_ok=True)
                files = packaged.copy()
                if mismatch and path.suffix == '.apk':
                    files[pack_path] = b'different'
                with ZipFile(path, 'w', compression=ZIP_DEFLATED if path == package else ZIP_STORED) as archive:
                    for abi in ('arm64-v8a', 'armeabi-v7a'):
                        name = prefix + 'lib/' + abi + '/libsample.so'
                        if path == package and native_drift == 'missing' and abi == 'armeabi-v7a':
                            continue
                        data = b'other' if path == package and native_drift == abi else library
                        archive.writestr(name, data)
                    if path == package and native_drift == 'extra':
                        archive.writestr('lib/arm64-v8a/libextra.so', library)
                    if path.suffix == wrong_root:
                        prefix = '' if prefix else 'base/'
                    folder = prefix + 'assets/titles/'
                    delta = asset_drift if path == package else ''
                    if drift in ('stale-extra', 'stale-catalog'):
                        delta = drift.removeprefix('stale-')
                    archive.writestr(folder + 'catalog', b'other' if delta == 'catalog' else b'sample\n')
                    if delta == 'extra':
                        archive.writestr(folder + 'sample/extra.webp', b'extra')
                    # The two archives can agree even when both carry a stale index and payloads.
                    archive.writestr(folder + 'sample/index.json', index(files))
                    for relative, data in files.items():
                        if relative == 'still.webp':
                            if delta == 'missing':
                                continue
                            if drift == 'stale-index':
                                data = compiled[relative]
                            if delta == 'changed' or drift == 'stale-bytes':
                                data = b'FALLBACK'
                        archive.writestr(folder + 'sample/' + relative, data)

            write_archive(bundle, 'base/', b'old')
            measured = digest(bundle)
            stale = '0' * 64
            header = stale if measurement == 'header' else measured
            if baseline:
                previous = base / 'previous release.aab'
                with ZipFile(previous, 'w') as archive:
                    archive.writestr('base/lib/arm64-v8a/libsample.so', b'old')
                alias = base / 'baseline alias.aab'
                alias.symlink_to(previous)
            paired = f'baseline measured sha256={digest(previous)}' if baseline else 'baseline historical phase=23'
            if measurement == 'historical':
                paired = 'baseline historical phase=23'
            if measurement == 'wrong-baseline':
                paired = 'baseline measured sha256=' + stale
            rows = f'bundle sha256={header}\n{paired}\n'
            if measurement == 'duplicate-header':
                rows += f'bundle sha256={stale}\n'
            if measurement == 'duplicate-baseline':
                rows += 'baseline historical phase=23\n'
            rows += ('arm64-v8a download bytes before=101 after=100 delta=-1\n'
                     'armeabi-v7a download bytes before=90 after=92 delta=2\n')
            native = put('build/reports/native.txt', rows)
            budget = json.dumps(dict(bundleSha256=stale if measurement == 'budget' else measured,
                                     nativeSha256=digest(native), baseBytes=100, stackBytes=-1, largestEpisodeBytes=10,
                                     episodeCount=1, baselineRules=1, profileBytes=33, codeBytes=1, resourcesBytes=0,
                                     nativeBytes=40, studio_assetsBytes=29, title_packsBytes=10))
            if measurement == 'duplicate':
                budget = '{"bundleSha256":"' + stale + '",' + budget[1:]
            put('build/reports/size-budget.json', budget)
            if measurement == 'native':
                native.write_text(rows + '\n')
            # A later audit can match the staged files even though the measured library has changed.
            if measurement == 'library':
                write_archive(bundle, 'base/', b'new')
            write_archive(package, '', b'new' if measurement == 'library' else b'old')
            audit = dict(manifestFindings=0, shrinkerFindings=0, apkFindings=0, bundleSha256=digest(bundle),
                         apkSha256=digest(package), mappingSha256=digest(mapping))
            if audit_error in ('mapping', 'apk', 'bundle'):
                audit[audit_error + 'Sha256'] = stale
            if audit_error in ('manifestFindings', 'shrinkerFindings', 'apkFindings'):
                audit[audit_error] = 1
            if audit_error == 'boolean':
                audit['manifestFindings'] = False
            summary = json.dumps(audit)
            if audit_error == 'duplicate':
                summary = '{"apkFindings":1,' + summary[1:]
            put('build/reports/release-audit.json', summary)
            env = dict(PATH=f'{root}:/usr/bin:/bin', STUDIO_TITLES='sample', REJECT=reject, CHANGE=change,
                       MEASUREMENT=measurement)
            if baseline:
                env['STUDIO_BASELINE_BUNDLE'] = str(alias)
                put('mktemp', '#!/bin/sh\ntouch staging\nexec /usr/bin/mktemp "$@"\n')
            trial = subprocess.run(['bash', script, out], env=env, cwd=root, capture_output=True, text=True)
            if baseline:
                calls = [args.split('\0') for args in (root / 'gradle-argv').read_text().split('\0\0') if args]
                release, = (i for i, args in enumerate(calls) if ':sim:finalCampaign' in args)
                self.assertTrue(any('gate' in args for args in calls[:release]))
                required = {'-Pstudio.titles=sample', ':script:cli:installDist', ':app:assembleRelease',
                            ':app:bundleRelease', ':app:sizeBudget', ':app:releaseAudit',
                            ':app:nativeReport', ':app:sizeReport'}
                self.assertLessEqual(required, set(calls[release]))
                self.assertEqual([(i, arg) for i, args in enumerate(calls) for arg in args
                                  if arg.startswith('-Pstudio.baselineBundle')],
                                 [(release, f'-Pstudio.baselineBundle={previous.resolve()}')])
                if reject == 'native':
                    self.assertEqual(trial.returncode, 35, trial.stderr)
                    self.assertEqual(len(calls), release + 1)
                    for marker in ('staging', 'scan', 'slice'):
                        self.assertFalse((root / marker).exists(), marker)
                    self.assertFalse(any(base.glob('.studio-internal.*')))
                    self.assertFalse(out.exists())
                    return
            if measurement or audit_error:
                self.assertFalse(out.exists(), 'Delivered archives without matching release evidence')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                error = ('Release audit does not match staged artifacts' if audit_error else
                         'Size measurements do not match staged bundle')
                self.assertIn(error, trial.stderr)
                self.assertNotIn('Traceback', trial.stderr)
                for marker in ('scan', 'slice'):
                    self.assertFalse((root / marker).exists(), marker)
                self.assertFalse(any(base.glob('.studio-internal.*')))
                return
            if asset_drift:
                self.assertFalse(out.exists(), 'Exported APK with different title assets')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn('Title assets differ', trial.stderr)
                self.assertFalse(any(base.glob('.studio-internal.*')))
            elif native_drift:
                self.assertFalse(out.exists(), 'Exported APK with different native code')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn('Native libraries differ', trial.stderr)
                self.assertFalse(any(base.glob('.studio-internal.*')))
            elif drift:
                self.assertFalse(out.exists(), 'Delivered archives disagree with compiler output')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                if drift in ('redirect', 'duplicate', 'missing'):
                    self.assertIn('Invalid compiler index', trial.stderr)
                    self.assertNotIn('Traceback', trial.stderr)
                    self.assertFalse(any(base.glob('.studio-internal.*')))
                    return
                if drift.startswith('stale-'):
                    self.assertIn('Title assets differ from compiler output', trial.stderr)
                else:
                    self.assertIn('Release packs differ from compiler output', trial.stderr)
            elif change or wrong_root or invalid_pack or mismatch:
                error = ('Artifact changed' if change else 'No matching pack set' if mismatch else 'Invalid pack entry')
                self.assertFalse(out.exists(), 'Delivered invalid artifacts')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn(error, trial.stderr)
            else:
                self.assertEqual(trial.returncode, 34 if reject else 0, trial.stderr)
            for name in ('app-release.aab', 'test.apk'):
                receipt = root / ('checked-' + name.rsplit('.', 1)[1])
                if reject == 'aab' and name == 'test.apk':
                    self.assertFalse(receipt.exists())
                    continue
                scanned, = receipt.read_text().splitlines()
                path = Path(scanned)
                self.assertEqual(path.name, name)
                self.assertEqual(path.parent.parent.parent, base)
                self.assertEqual(path.parent.name, 'delivery')
                self.assertFalse(path.parent.parent.exists())
            self.assertEqual((root / 'slice').exists(), not reject)
            if trial.returncode:
                self.assertFalse(out.exists())
            else:
                self.assertEqual({p.name for p in out.iterdir()},
                                 {'app-release.aab', 'test.apk', 'mapping.txt', 'provenance.json'})
                info = json.loads((out / 'provenance.json').read_text())
                self.assertEqual(info['signing'], 'unsigned')
                return info['packs']

    def test_clean_scans_allow_unsigned_export(self):
        first = self.trial()
        expected = {'title.pack': b'root', 's1/e01.pack': b'first', 's1/e02.pack': b'synthetic'}
        self.assertEqual({'assets/titles/sample/' + name: hashlib.sha256(data).hexdigest()
                          for name, data in expected.items()}, first)
        self.assertEqual(first, self.trial())
        self.assertNotEqual(first, self.trial(payload=b'changed'))

    def test_baseline_reaches_release_and_native_failure_stops_export(self):
        for reject in ('', 'native'):
            with self.subTest(reject=reject):
                self.trial(reject, baseline=True)

    def test_matching_archives_must_match_the_compiler(self):
        for drift in ('root-only', 'subset', 'wrong-hash'):
            with self.subTest(drift=drift):
                self.trial(drift=drift)

    def test_library_changed_after_measurement_with_matching_audit_prevents_delivery(self):
        self.trial(measurement='library')

    def test_measurements_must_identify_staged_bundle_and_native_report(self):
        for measurement in ('header', 'duplicate-header', 'budget', 'native', 'duplicate'):
            with self.subTest(measurement=measurement):
                self.trial(measurement=measurement)

    def test_historical_export_rejects_a_different_baseline_mode(self):
        for measurement in ('wrong-baseline', 'duplicate-baseline'):
            with self.subTest(measurement=measurement):
                self.trial(measurement=measurement)

    def test_selected_baseline_must_match_native_measurements(self):
        for measurement in ('historical', 'wrong-baseline', 'duplicate-baseline', 'changed-baseline'):
            with self.subTest(measurement=measurement):
                self.trial(baseline=True, measurement=measurement)

    def test_staged_artifacts_must_match_clean_audit_with_valid_measurements(self):
        for error in ('mapping', 'apk', 'bundle', 'manifestFindings', 'shrinkerFindings', 'apkFindings',
                      'boolean', 'duplicate'):
            with self.subTest(error=error):
                self.trial(baseline=True, audit_error=error)

    def test_changed_outputs_after_scanning_prevent_delivery(self):
        for name in ('bundle/release/app-release.aab', 'apk/release/test.apk', 'mapping/release/mapping.txt'):
            with self.subTest(name=name):
                self.trial(change=name)

    def test_compiler_index_must_be_local_and_unambiguous(self):
        for drift in ('redirect', 'duplicate', 'missing'):
            with self.subTest(drift=drift):
                self.trial(drift=drift)

    def test_staged_copy_changed_after_scanning_prevents_delivery(self):
        self.trial(change='staged')

    def test_pack_roots_are_specific_to_each_archive(self):
        for extension in ('.aab', '.apk'):
            with self.subTest(extension=extension):
                self.trial(wrong_root=extension)

    def test_matching_archives_and_index_require_canonical_pack_paths(self):
        nested = 'season/s1/e02.pack'
        self.assertIn('assets/titles/sample/' + nested, self.trial(pack_path=nested))
        for path in ('s1/../e02.pack', 's1/./e02.pack', 's1//e02.pack', '/e02.pack', r's1\e02.pack'):
            with self.subTest(path=path):
                self.trial(pack_path=path, invalid_pack=True)

    def test_apk_must_ship_the_measured_title_assets(self):
        for delta in ('missing', 'changed', 'extra', 'catalog'):
            with self.subTest(delta=delta):
                self.trial(asset_drift=delta)

    def test_matching_exports_must_ship_the_indexed_still(self):
        for drift in ('stale-still', 'stale-index', 'stale-bytes'):
            with self.subTest(drift=drift):
                self.trial(drift=drift)

    def test_matching_exports_must_only_contain_selected_title_assets(self):
        for drift in ('stale-extra', 'stale-catalog'):
            with self.subTest(drift=drift):
                self.trial(drift=drift)

    def test_apk_must_ship_the_measured_bundle_libraries(self):
        for drift in ('arm64-v8a', 'armeabi-v7a', 'missing', 'extra'):
            with self.subTest(drift=drift):
                self.trial(baseline=True, native_drift=drift)

    def test_mismatched_pack_bytes_prevent_delivery(self):
        self.trial(mismatch=True)

    def test_rejected_bundle_stops_before_export(self):
        self.trial('aab')

    def test_rejected_apk_stops_before_export(self):
        self.trial('apk')


if __name__ == '__main__':
    unittest.main()
