"""Exercise both archive checks without a checkout, signing material or real build."""
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from zipfile import ZipFile


class InternalExport(unittest.TestCase):
    def trial(self, reject='', *, change='', wrong_root='', mismatch=False, payload=b'synthetic', drift='',
              shallow=False, titles='sample', receipt='valid', audit='valid', metadata='valid'):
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
            put('script/model/src/test/fixtures/catalog-ids.txt', 'sample\nfixture\n')
            put('git', '''#!/bin/sh
case "$1" in
  rev-parse) if test "$2" = --is-shallow-repository; then echo "$SHALLOW"; else echo testcommit; fi ;;
  describe) echo testtag ;;
  rev-list) echo 42 ;;
  status) ;;
  *) exit 99 ;;
esac
''')
            put('gradlew', '''#!/bin/sh
touch started
case "$*" in
  *sliceCheck*)
    test -f checked-aab && test -f checked-apk || exit 98
    touch slice
    case "$*" in *--no-configuration-cache*) ;; *) exit 95 ;; esac
    case "$RECEIPT" in
      missing) ;;
      redirect) ln -s "$PWD/receipt" "$STUDIO_CAMPAIGN_RECEIPT" ;;
      *) cp receipt "$STUDIO_CAMPAIGN_RECEIPT" || exit 96 ;;
    esac
    case "$CHANGE" in
      staged) printf x >> "$(cat checked-apk)" ;;
      ?*) printf x >> "app/build/outputs/$CHANGE" ;;
    esac ;;
  *"-Pstudio.solo=sample :app:testDebugUnitTest --tests studio.app.SecondTitleTest")
    test ! -e solo && test ! -e gate || exit 97
    test "$REJECT" != solo || exit 34
    touch solo ;;
  *studio.solo*) exit 97 ;;
  *:sim:finalCampaign*)
    test -f gate && touch campaign || exit 97
    if test "$REJECT" = size; then
      for task in :app:nativeReport :app:sizeReport :app:sizeBudget :app:releaseAudit; do
        case " $* " in *" $task "*) ;; *) exit 94 ;; esac
      done
      exit 34
    fi
    if test -n "$SWAP"; then printf x >> "app/build/outputs/$SWAP"; fi ;;
  *gate*) test -f solo && touch gate ;;
  *) exit 99 ;;
esac
''')
            put('script/cli/build/install/studioc/bin/studioc', '''#!/bin/sh
test "$1" = scan-bundle && test -f "$2" && test -f gate && test -f campaign || exit 98
ext=${2##*.}
printf '%s\n' "$2" >> "checked-$ext"
if test "$ext" = "$REJECT"; then exit 34; fi
''')
            tools = ['gradle', 'agp', 'kotlin', 'buildTools', 'bundletool']
            put('gradle/libs.versions.toml', '[versions]\n' + ''.join(k + '="1"\n' for k in tools))
            builds = 'app/build/outputs/'
            put(builds + 'mapping/release/mapping.txt', 'sample')
            apk = dict(outputFile='test.apk', filters=[], versionName='testtag', versionCode=42)
            if metadata == 'nul':
                apk['outputFile'] = 'te' + chr(0) + 'st.apk'
            if metadata == 'string':
                apk['versionCode'] = '42'
            if metadata == 'fraction':
                apk['versionCode'] = 42.9
            if metadata == 'filters':
                apk['filters'] = False
            data = json.dumps(dict(variantName='release', elements=[apk]))
            if metadata == 'duplicate':
                data = data.replace('"versionCode": 42', '"versionCode": 17, "versionCode": 42')
            meta = put(builds + 'apk/release/output-metadata.json', data)
            if metadata == 'redirect':
                meta.unlink()
                meta.symlink_to(put('outside.json', data))
            def index(files):
                entries = [dict(path=name, size=len(data), sha256=hashlib.sha256(data).hexdigest())
                           for name, data in sorted(files.items())]
                return json.dumps(dict(title='sample', version=1, engineApi=1, files=entries),
                                  sort_keys=True, separators=(',', ':'))

            compiled = {'title.pack': b'root', 's1/e01.pack': b'first', 's1/e02.pack': payload, 'catalog.days': bytes(8)}
            compiled.update({f's1/e{i:02}.pack': bytes([i]) for i in range(3, 7)})
            put('build/releaseTitles/sample/index.json', index(compiled))
            prefix = 'assets/titles/sample/'
            proof = {prefix + k: hashlib.sha256(v).hexdigest() for k, v in compiled.items() if k.endswith('.pack')}
            if receipt == 'swap':
                a, b = prefix + 's1/e01.pack', prefix + 's1/e02.pack'
                proof[a], proof[b] = proof[b], proof[a]
            revision = 'other' if receipt == 'revision' else 'testcommit'
            data = json.dumps(dict(revision=revision, packs=proof))
            if receipt == 'duplicate':
                data = '{"revision":"other",' + data[1:]
            put('receipt', data)
            packaged = compiled.copy()
            if drift in ('root-only', 'subset'):
                del packaged['s1/e02.pack']
            if drift == 'root-only':
                packaged = {'title.pack': compiled['title.pack'], 'catalog.days': bytes(8)}
            if drift == 'wrong-hash':
                packaged['s1/e02.pack'] = b'synThetic'
            for name, prefix in [('bundle/release/app-release.aab', 'base/'), ('apk/release/test.apk', '')]:
                path = root / builds / name
                path.parent.mkdir(parents=True, exist_ok=True)
                if path.suffix == wrong_root:
                    prefix = '' if prefix else 'base/'
                files = packaged.copy()
                if mismatch and path.suffix == '.apk':
                    files['s1/e02.pack'] = b'different'
                with ZipFile(path, 'w') as archive:
                    folder = prefix + 'assets/titles/'
                    archive.writestr(folder + 'catalog', b'sample\n')
                    # The two archives can agree even when both carry a stale index and payloads.
                    archive.writestr(folder + 'sample/index.json', index(files))
                    for relative, data in files.items():
                        archive.writestr(folder + 'sample/' + relative, data)
            outputs = dict(bundleSha256='bundle/release/app-release.aab', apkSha256='apk/release/test.apk',
                           mappingSha256='mapping/release/mapping.txt')
            identity = {key: hashlib.sha256((root / builds / name).read_bytes()).hexdigest()
                        for key, name in outputs.items()}
            evidence = dict(identity, manifestFindings=0, shrinkerFindings=0, apkFindings=0)
            if audit == 'incomplete':
                del evidence['mappingSha256']
            if audit == 'finding':
                evidence['apkFindings'] = 1
            report = json.dumps(evidence)
            if audit == 'duplicate':
                report = '{"apkSha256":"stale",' + report[1:]
            if audit != 'missing':
                put('build/reports/release-audit.json', report)
            env = dict(SWAP=outputs.get(audit, ''), PATH=f'{root}:/usr/bin:/bin', STUDIO_TITLES=titles, RECEIPT=receipt, REJECT=reject, CHANGE=change,
                       SHALLOW=str(shallow).lower())
            trial = subprocess.run(['bash', script, out], env=env, cwd=root, capture_output=True, text=True)
            if reject == 'preflight':
                self.assertFalse((root / 'started').exists(), 'Gradle started before rejecting invalid inputs')
                self.assertEqual(trial.returncode, 2, trial.stderr)
                self.assertFalse(out.exists())
                return
            if reject == 'solo':
                self.assertEqual(trial.returncode, 34)
                for receipt in ('gate', 'campaign', 'slice', 'checked-aab', 'checked-apk'):
                    self.assertFalse((root / receipt).exists())
                self.assertFalse(out.exists())
                return
            if reject == 'size' or metadata != 'valid':
                self.assertEqual(trial.returncode, 34 if reject == 'size' else 1, trial.stderr)
                if metadata != 'valid':
                    self.assertIn('Expected a single matching release APK', trial.stderr)
                self.assertFalse(out.exists())
                for marker in ('checked-aab', 'checked-apk', 'slice'):
                    self.assertFalse((root / marker).exists())
                return
            if audit != 'valid':
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn('Release audit does not match staged artifacts', trial.stderr)
                self.assertFalse(out.exists())
                self.assertFalse((root / 'checked-aab').exists())
                return
            if drift:
                self.assertFalse(out.exists(), 'Delivered archives disagree with compiler output')
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn('Release packs differ from compiler output', trial.stderr)
            elif receipt != 'valid':
                self.assertEqual(trial.returncode, 1, trial.stderr)
                self.assertIn('Campaign does not match staged release', trial.stderr)
            elif change or wrong_root or mismatch:
                error = ('Artifact changed' if change else 'Invalid pack entry' if wrong_root else 'No matching pack set')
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

    def test_selected_size_failure_prevents_export(self):
        self.trial(reject='size')

    def test_ambiguous_or_malformed_apk_metadata_stops_before_scans(self):
        for metadata in ('duplicate', 'fraction', 'filters', 'nul', 'string', 'redirect'):
            with self.subTest(metadata=metadata):
                self.trial(metadata=metadata)

    def test_audited_files_cannot_change_before_staging(self):
        for key in ('bundleSha256', 'apkSha256', 'mappingSha256'):
            with self.subTest(key=key):
                self.trial(audit=key)

    def test_missing_ambiguous_or_failed_audit_prevents_export(self):
        for case in ('missing', 'duplicate', 'incomplete', 'finding'):
            with self.subTest(case=case):
                self.trial(audit=case)

    def test_clean_scans_allow_unsigned_export(self):
        first = self.trial()
        expected = {'title.pack': b'root', 's1/e01.pack': b'first', 's1/e02.pack': b'synthetic'}
        expected.update({f's1/e{i:02}.pack': bytes([i]) for i in range(3, 7)})
        self.assertEqual({'assets/titles/sample/' + name: hashlib.sha256(data).hexdigest()
                          for name, data in expected.items()}, first)
        self.assertEqual(first, self.trial())
        self.assertNotEqual(first, self.trial(payload=b'changed'))

    def test_campaign_must_match_the_staged_reference_by_path_and_revision(self):
        for receipt in ('missing', 'redirect', 'duplicate', 'revision', 'swap'):
            with self.subTest(receipt=receipt):
                self.trial(receipt=receipt)

    def test_matching_archives_must_match_the_compiler(self):
        for drift in ('root-only', 'subset', 'wrong-hash'):
            with self.subTest(drift=drift):
                self.trial(drift=drift)

    def test_changed_outputs_after_scanning_prevent_delivery(self):
        for name in ('bundle/release/app-release.aab', 'apk/release/test.apk', 'mapping/release/mapping.txt'):
            with self.subTest(name=name):
                self.trial(change=name)

    def test_staged_copy_changed_after_scanning_prevents_delivery(self):
        self.trial(change='staged')

    def test_pack_roots_are_specific_to_each_archive(self):
        for extension in ('.aab', '.apk'):
            with self.subTest(extension=extension):
                self.trial(wrong_root=extension)

    def test_mismatched_pack_bytes_prevent_delivery(self):
        self.trial(mismatch=True)

    def test_rejected_reference_stops_before_gate_or_release(self):
        self.trial('solo')

    def test_shallow_checkout_stops_before_build(self):
        self.trial('preflight', shallow=True)

    def test_selection_requires_exact_reference_before_build(self):
        for titles in ('fixture', 'sample-extra,fixture', 'fixture,other-sample'):
            with self.subTest(titles=titles):
                self.trial('preflight', titles=titles)
        self.trial('solo', titles='other,sample,more')

    def test_rejected_bundle_stops_before_export(self):
        self.trial('aab')

    def test_rejected_apk_stops_before_export(self):
        self.trial('apk')


if __name__ == '__main__':
    unittest.main()
