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
reference=$(head -n 1 script/model/src/test/fixtures/catalog-ids.txt)
[[ "$reference" =~ ^[a-z][a-z0-9_-]*$ ]] || exit 2
[[ ",$STUDIO_TITLES," == *",$reference,"* ]] || { echo "Campaign title missing from selection" >&2; exit 2; }
[[ "$(git rev-parse --is-shallow-repository)" == false ]] || { echo "Full history required" >&2; exit 2; }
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
if [[ -v STUDIO_BASELINE_BUNDLE ]]; then
    [[ "$STUDIO_BASELINE_BUNDLE" == /* ]] || exit 2
    before=$(realpath -e "$STUDIO_BASELINE_BUNDLE")
    [[ -f "$before" && -s "$before" && "$before" != "$(pwd -P)/"* ]] || exit 2
    baseline=("-Pstudio.baselineBundle=$before")
fi
case "${STUDIO_KEYSTORE:+1}${STUDIO_KEYSTORE_PASSWORD:+1}${STUDIO_KEY_ALIAS:+1}${STUDIO_KEY_PASSWORD:+1}" in
    1111) signing=signed ;;
    "") signing=unsigned
        echo "No signing configuration. Unsigned artifacts cannot be installed." >&2 ;;
    *) echo "Incomplete signing configuration" >&2; exit 1 ;;
esac
# Measure the reference alone first. The unselected gate then restores the complete debug catalog.
./gradlew "${props[@]}" --no-build-cache "-Pstudio.solo=$reference" :app:testDebugUnitTest --tests studio.app.SecondTitleTest
clean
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

def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError
    return fields

try:
    metadata = Path(directory)/'output-metadata.json'
    if not metadata.is_file() or metadata.resolve(strict=True) != metadata.absolute():
        raise ValueError
    data = json.loads(metadata.read_bytes(), object_pairs_hook=unique_fields)
    item, = data['elements']
    name = item['outputFile']
    if (data['variantName'] != 'release' or item['filters'] != [] or '\0' in name or
            Path(name).name != name or
            not name.endswith('.apk') or item['versionName'] != version or
            type(item['versionCode']) is not int or item['versionCode'] != int(count)):
        raise ValueError
except (KeyError, TypeError, ValueError, OSError, RuntimeError):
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
expected=$(python3 - "$stage" "${artifacts[@]}" <<'PY'
import hashlib, json, shutil, sys
from pathlib import Path

def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError
    return fields

report = Path('build/reports/release-audit.json')
error = 'Release audit does not match staged artifacts'
try:
    if not report.is_file() or report.resolve(strict=True) != report.absolute():
        raise ValueError
    audit = json.loads(report.read_bytes(), object_pairs_hook=unique_fields)
    for key in ('manifestFindings', 'shrinkerFindings', 'apkFindings'):
        if type(audit[key]) is not int or audit[key] != 0:
            raise ValueError
except (KeyError, TypeError, ValueError, OSError, RuntimeError):
    sys.exit(error)

keys = ('bundleSha256', 'apkSha256', 'mappingSha256')
for source, key in zip(map(Path, sys.argv[2:]), keys, strict=True):
    copy = Path(sys.argv[1])/source.name
    shutil.copyfile(source, copy)
    with copy.open('rb') as stream:
        digest = hashlib.file_digest(stream, 'sha256').hexdigest()
    if digest != audit.get(key):
        sys.exit(error)
    print(digest)
PY
)
scan=script/cli/build/install/studioc/bin/studioc
"$scan" scan-bundle "$stage/${bundle##*/}"
"$scan" scan-bundle "$stage/${apk##*/}"
# A concurrent build can replace even a clean checkout's ignored outputs.
# Bind this slice invocation to the private copies, not a later index read alone.
STUDIO_CAMPAIGN_RECEIPT="$scratch/campaign.json" ./gradlew "${props[@]}" --no-configuration-cache sliceCheck
clean
python3 - "$out" "$review" "$commit" "$version" "$count" "$signing" "$stage" "$expected" "$reference" "${artifacts[@]}" <<'PY'
import datetime, hashlib, json, os, sys, tomllib, zipfile
from pathlib import Path

out, review, commit, version, count, signing, stage, expected, reference, *artifacts = sys.argv[1:]
out, stage = Path(out), Path(stage)

def inspect(archive, prefix):
    packs = {}
    with zipfile.ZipFile(archive) as z:
        for entry in z.infolist():
            name = entry.filename
            if not name.endswith('.pack'):
                continue
            key = name.removeprefix(prefix)
            if not name.startswith(prefix + 'assets/titles/') or key in packs:
                sys.exit("Invalid pack entry")
            with z.open(entry) as stream:
                packs[key] = hashlib.file_digest(stream, 'sha256').hexdigest()
    return packs

copies = [stage/Path(path).name for path in artifacts]
if set(stage.iterdir()) != set(copies):
    sys.exit("Unexpected staged files")
for source, copy, digest in zip(artifacts, copies, expected.split(), strict=True):
    for path in (source, copy):
        with open(path, 'rb') as stream:
            if hashlib.file_digest(stream, 'sha256').hexdigest() != digest:
                sys.exit("Artifact changed before delivery")
bundle, apk, _ = copies
hashes = inspect(bundle, 'base/')
if not hashes or hashes != inspect(apk, ''):
    sys.exit("No matching pack set")
selected = set(os.environ['STUDIO_TITLES'].split(','))
if {key.split('/')[2] for key in hashes} != selected:
    sys.exit("Unexpected release selection")
# Two archives can lose the same episode. Compare both against the compiler's own inventory.
compiled = {}
for title in sorted(selected):
    index = json.loads((Path('build/releaseTitles') / title / 'index.json').read_bytes())
    if index['title'] != title:
        sys.exit("Unexpected compiler title")
    for entry in index['files']:
        name = entry['path']
        if name.endswith('.pack'):
            key = f'assets/titles/{title}/{name}'
            if key in compiled:
                sys.exit("Duplicate compiler pack")
            compiled[key] = entry['sha256']
if hashes != compiled:
    sys.exit("Release packs differ from compiler output")
def unique_fields(pairs):
    fields = dict(pairs)
    if len(fields) != len(pairs):
        raise ValueError
    return fields

receipt = stage.parent / 'campaign.json'
prefix = f'assets/titles/{reference}/'
measured = {k: v for k, v in hashes.items() if k.startswith(prefix)}
try:
    if not receipt.is_file() or receipt.resolve(strict=True) != receipt:
        raise ValueError
    proof = json.loads(receipt.read_bytes(), object_pairs_hook=unique_fields)
    if len(measured) != 7 or proof != dict(revision=commit, packs=measured):
        raise ValueError
except (OSError, RuntimeError, ValueError):
    sys.exit("Campaign does not match staged release")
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
