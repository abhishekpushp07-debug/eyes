#!/usr/bin/env bash
# Export only fully checked, single-variant local artifacts. Never copy a signing key.
set -euo pipefail
umask 077
[[ $# == 1 && ! -e "$1" && ! -L "$1" ]] || { echo "Supply a new private destination" >&2; exit 2; }
out=$(realpath -m "$1")
cd "$(dirname "$0")/../.."
[[ "$out/" != "$(pwd -P)/"* && -d "$(dirname "$out")" ]] || exit 2
: "${STUDIO_TITLES:?Set approved release title ids, comma separated}"
[[ "$STUDIO_TITLES" =~ ^[a-z][a-z0-9_-]*(,[a-z][a-z0-9_-]*)*$ ]] || exit 2
commit=$(git rev-parse HEAD)
version=$(git describe --tags --exact-match HEAD)
count=$(git rev-list --count HEAD)
[[ "$count" =~ ^[1-9][0-9]*$ && "$version" =~ ^[a-zA-Z0-9._+-]+$ ]] || exit 2
clean() {
    local status current
    status=$(git status --porcelain --untracked-files=normal)
    current=$(git rev-parse HEAD)
    [[ -z "$status" && "$current" == "$commit" ]] || { echo "Need the same clean checkout" >&2; exit 1; }
}
clean
props=("-Pstudio.versionName=$version" "-Pstudio.versionCode=$count")
baseline=()
baseline_hash=
if [[ -v STUDIO_BASELINE_BUNDLE ]]; then
    [[ "$STUDIO_BASELINE_BUNDLE" == /* ]] || exit 2
    before=$(realpath -e "$STUDIO_BASELINE_BUNDLE")
    [[ -f "$before" && -s "$before" && "$before" != "$(pwd -P)/"* ]] || exit 2
    baseline_hash=$(sha256sum < "$before")
    baseline_hash=${baseline_hash%% *}
    baseline=("-Pstudio.baselineBundle=$before")
fi
case "${STUDIO_KEYSTORE:+1}${STUDIO_KEYSTORE_PASSWORD:+1}${STUDIO_KEY_ALIAS:+1}${STUDIO_KEY_PASSWORD:+1}" in
    1111) signing=signed ;;
    "") signing=unsigned
        echo "No signing configuration. Unsigned artifacts cannot be installed." >&2 ;;
    *) echo "Incomplete signing configuration" >&2; exit 1 ;;
esac
./gradlew "${props[@]}" gate
release=("${props[@]}" "-Pstudio.titles=$STUDIO_TITLES" "-Pstudio.internalUnsigned=$([[ $signing == unsigned ]] && echo true || echo false)")
release+=("${baseline[@]}")
review=0
if [[ -n ${STUDIO_REVIEW_MEDIA:-} ]]; then
    review=1
    media=$(realpath -e "$STUDIO_REVIEW_MEDIA")
    [[ -d "$media" && "$media/" != "$(pwd -P)/"* ]] || exit 2
    release+=("-Pstudio.internalReviewMedia=$media" "-Pstudio.applicationId=studio.eyes.review")
    echo "Internal review media selected. Do not distribute publicly." >&2
fi
./gradlew "${release[@]}" :script:cli:installDist :app:assembleRelease :app:bundleRelease \
    :app:nativeReport :app:sizeReport :app:sizeBudget :app:releaseAudit :sim:finalCampaign
base=app/build/outputs
bundle=$base/bundle/release/app-release.aab
mapping=$base/mapping/release/mapping.txt
apk=$(python3 - "$base/apk/release" "$version" "$count" <<'PY'
from pathlib import Path
import json, sys
directory, version, count = sys.argv[1:]
data = json.loads((Path(directory)/'output-metadata.json').read_text())
item, = data['elements']
name = item['outputFile']
if (data['variantName'] != 'release' or item['filters'] or Path(name).name != name or
        not name.endswith('.apk') or item['versionName'] != version or int(item['versionCode']) != int(count)):
    sys.exit("Expected a single matching release APK")
print(Path(directory)/name)
PY
)
[[ -s "$bundle" && -s "$mapping" && -s "$apk" ]]
# Keep both scans and delivery on the same private copies, even during a concurrent rebuild.
scratch=$(mktemp -d "$(dirname "$out")/.studio-internal.XXXXXXXX")
trap 'rm -rf -- "$scratch"' EXIT
stage=$scratch/delivery
mkdir "$stage"
artifacts=("$bundle" "$apk" "$mapping")
expected=$(python3 - "$stage" "$baseline_hash" "${artifacts[@]}" <<'PY'
import hashlib, json, os, shutil, sys
from pathlib import Path

def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError
    return fields

def report(name):
    path = Path('build/reports') / name
    if not path.is_file() or path.resolve(strict=True) != path.absolute():
        raise ValueError
    return path.read_bytes()

# A rebuild can replace native libraries without changing any compiled pack.
error = 'Size measurements do not match staged bundle'
try:
    budget = json.loads(report('size-budget.json'), object_pairs_hook=unique_fields)
    native = report('native.txt')
    if hashlib.sha256(native).hexdigest() != budget['nativeSha256']:
        raise ValueError
    measured = budget['bundleSha256']
    lines = native.splitlines()
    if sum(line.startswith(b'bundle sha256=') for line in lines) != 1:
        raise ValueError
    paired = b'baseline historical phase=23'
    if sys.argv[2]:
        with open(os.environ['STUDIO_BASELINE_BUNDLE'], 'rb') as stream:
            if hashlib.file_digest(stream, 'sha256').hexdigest() != sys.argv[2]:
                raise ValueError
        paired = f'baseline measured sha256={sys.argv[2]}'.encode()
    if lines[1:2] != [paired] or sum(line.startswith(b'baseline ') for line in lines) != 1:
        raise ValueError
except (KeyError, TypeError, ValueError, OSError, RuntimeError):
    sys.exit(error)

audit_error = 'Release audit does not match staged artifacts'
try:
    audit = json.loads(report('release-audit.json'), object_pairs_hook=unique_fields)
    for key in ('manifestFindings', 'shrinkerFindings', 'apkFindings'):
        if type(audit[key]) is not int or audit[key] != 0:
            raise ValueError
except (KeyError, TypeError, ValueError, OSError, RuntimeError):
    sys.exit(audit_error)

keys = ('bundleSha256', 'apkSha256', 'mappingSha256')
for source, key in zip(map(Path, sys.argv[3:]), keys, strict=True):
    copy = Path(sys.argv[1])/source.name
    shutil.copyfile(source, copy)
    with copy.open('rb') as stream:
        digest = hashlib.file_digest(stream, 'sha256').hexdigest()
    if digest != audit.get(key):
        sys.exit(audit_error)
    if key == 'bundleSha256' and (digest != measured or not native.startswith(f'bundle sha256={digest}\n'.encode())):
        sys.exit(error)
    print(digest)
PY
)
scan=script/cli/build/install/studioc/bin/studioc
"$scan" scan-bundle "$stage/${bundle##*/}"
"$scan" scan-bundle "$stage/${apk##*/}"
./gradlew "${props[@]}" sliceCheck
clean
python3 - "$out" "$review" "$commit" "$version" "$count" "$signing" "$stage" "$expected" "${artifacts[@]}" <<'PY'
import datetime, hashlib, json, os, sys, tomllib, zipfile
from pathlib import Path

out, review, commit, version, count, signing, stage, expected, *artifacts = sys.argv[1:]
out, stage = Path(out), Path(stage)

def inspect(archive, prefix):
    packs = {}
    libraries = {}
    assets = {}
    with zipfile.ZipFile(archive) as z:
        for entry in z.infolist():
            name = entry.filename
            if entry.orig_filename != name:
                sys.exit("Invalid pack entry")
            if name.endswith('.so'):
                key = name.removeprefix(prefix)
                if not name.startswith(prefix + 'lib/') or key in libraries:
                    sys.exit("Invalid native entry")
                with z.open(entry) as stream:
                    libraries[key] = hashlib.file_digest(stream, 'sha256').hexdigest()
            if not name.endswith('.pack'):
                if name.startswith(prefix + 'assets/titles/') and not entry.is_dir():
                    key = name.removeprefix(prefix)
                    if key in assets:
                        sys.exit("Duplicate title asset")
                    with z.open(entry) as stream:
                        assets[key] = hashlib.file_digest(stream, 'sha256').hexdigest()
                continue
            key = name.removeprefix(prefix)
            parts = key.split('/')
            if (not name.startswith(prefix + 'assets/titles/') or key in packs or len(parts) < 4 or
                    '\\' in key or parts[-1] == '.pack' or any(p in ('', '.', '..') for p in parts)):
                sys.exit("Invalid pack entry")
            with z.open(entry) as stream:
                packs[key] = hashlib.file_digest(stream, 'sha256').hexdigest()
    return packs, libraries, assets

copies = [stage/Path(path).name for path in artifacts]
if set(stage.iterdir()) != set(copies):
    sys.exit("Unexpected staged files")
for source, copy, digest in zip(artifacts, copies, expected.split(), strict=True):
    for path in (source, copy):
        with open(path, 'rb') as stream:
            if hashlib.file_digest(stream, 'sha256').hexdigest() != digest:
                sys.exit("Artifact changed before delivery")
bundle, apk, _ = copies
hashes, measured_libraries, measured_assets = inspect(bundle, 'base/')
apk_hashes, apk_libraries, apk_assets = inspect(apk, '')
if not measured_libraries or measured_libraries != apk_libraries:
    sys.exit("Native libraries differ from measured bundle")
if not hashes or hashes != apk_hashes:
    sys.exit("No matching pack set")
if measured_assets != apk_assets:
    sys.exit("Title assets differ from measured bundle")
selected = set(os.environ['STUDIO_TITLES'].split(','))
if {key.split('/')[2] for key in hashes} != selected:
    sys.exit("Unexpected release selection")
# Two archives can lose the same episode. Compare both against the compiler's own inventory.
def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError
    return fields

compiled = {}
# StudioTitleAssets adds one sorted catalog to the compiler directories.
catalog = ''.join(f'{title}\n' for title in sorted(selected)).encode()
indexed_assets = {'assets/titles/catalog': hashlib.sha256(catalog).hexdigest()}
for title in sorted(selected):
    path = Path('build/releaseTitles') / title / 'index.json'
    try:
        if not path.is_file() or path.resolve(strict=True) != path.absolute():
            raise ValueError
        raw = path.read_bytes()
        index = json.loads(raw, object_pairs_hook=unique_fields)
        if index['title'] != title or not isinstance(index['files'], list):
            raise ValueError
        indexed_assets[f'assets/titles/{title}/index.json'] = hashlib.sha256(raw).hexdigest()
        for entry in index['files']:
            name = entry['path']
            if not isinstance(name, str):
                raise ValueError
            key = f'assets/titles/{title}/{name}'
            inventory = compiled if name.endswith('.pack') else indexed_assets
            if key in inventory or not isinstance(entry['sha256'], str):
                raise ValueError
            inventory[key] = entry['sha256']
    except (KeyError, TypeError, ValueError, OSError, RuntimeError):
        sys.exit("Invalid compiler index")
if hashes != compiled:
    sys.exit("Release packs differ from compiler output")
if measured_assets != indexed_assets:
    sys.exit("Title assets differ from compiler output")
versions = tomllib.loads(Path('gradle/libs.versions.toml').read_text())['versions']
info = dict(reviewMedia=(review=="1"), commit=commit, versionName=version, versionCode=int(count), signing=signing,
            packs=hashes, date=datetime.datetime.now(datetime.timezone.utc).isoformat(),
            tools={k: versions[k] for k in ('gradle', 'agp', 'kotlin', 'buildTools', 'bundletool')})
(stage/'provenance.json').write_text(json.dumps(info, indent=2, sort_keys=True)+'\n')
if os.path.lexists(out):
    sys.exit("Destination already occupied")
stage.rename(out)
PY
echo "Exported $signing internal build."
