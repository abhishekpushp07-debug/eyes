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
case "${STUDIO_KEYSTORE:+1}${STUDIO_KEYSTORE_PASSWORD:+1}${STUDIO_KEY_ALIAS:+1}${STUDIO_KEY_PASSWORD:+1}" in
    1111) signing=signed ;;
    "") signing=unsigned
        echo "No signing configuration. Unsigned artifacts cannot be installed." >&2 ;;
    *) echo "Incomplete signing configuration" >&2; exit 1 ;;
esac
./gradlew "${props[@]}" gate
release=("${props[@]}" "-Pstudio.titles=$STUDIO_TITLES" "-Pstudio.internalUnsigned=$([[ $signing == unsigned ]] && echo true || echo false)")
review=0
if [[ -n ${STUDIO_REVIEW_MEDIA:-} ]]; then
    review=1
    media=$(realpath -e "$STUDIO_REVIEW_MEDIA")
    [[ -d "$media" && "$media/" != "$(pwd -P)/"* ]] || exit 2
    release+=("-Pstudio.internalReviewMedia=$media" "-Pstudio.applicationId=studio.eyes.review")
    echo "Internal review media selected. Do not distribute publicly." >&2
fi
./gradlew "${release[@]}" :script:cli:installDist :app:assembleRelease :app:bundleRelease :app:sizeBudget :app:releaseAudit :sim:finalCampaign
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
scan=script/cli/build/install/studioc/bin/studioc
"$scan" scan-bundle "$bundle"
"$scan" scan-bundle "$apk"
./gradlew "${props[@]}" sliceCheck
clean
python3 - "$out" "$review" "$commit" "$version" "$count" "$signing" "$bundle" "$apk" "$mapping" <<'PY'
import datetime, hashlib, json, os, shutil, sys, tempfile, tomllib, zipfile
from pathlib import Path

out, review, commit, version, count, signing, bundle, apk, mapping = sys.argv[1:]
out = Path(out)
def inspect(archive):
    packs = {}
    with zipfile.ZipFile(archive) as z:
        for entry in z.infolist():
            name = entry.filename
            if not name.endswith('.pack'):
                continue
            key = name.removeprefix('base/')
            if not key.startswith('assets/titles/') or key in packs:
                sys.exit("Invalid pack entry")
            with z.open(entry) as stream:
                packs[key] = hashlib.file_digest(stream, 'sha256').hexdigest()
    return packs

hashes = inspect(bundle)
if not hashes or hashes != inspect(apk):
    sys.exit("No matching pack set")
if {key.split('/')[2] for key in hashes} != set(os.environ['STUDIO_TITLES'].split(',')):
    sys.exit("Unexpected release selection")
versions = tomllib.loads(Path('gradle/libs.versions.toml').read_text())['versions']
info = dict(reviewMedia=(review=="1"), commit=commit, versionName=version, versionCode=int(count), signing=signing,
            packs=hashes, date=datetime.datetime.now(datetime.timezone.utc).isoformat(),
            tools={k: versions[k] for k in ('gradle', 'agp', 'kotlin', 'buildTools', 'bundletool')})
with tempfile.TemporaryDirectory(dir=out.parent) as temp:
    stage = Path(temp)/'delivery'
    stage.mkdir()
    for artifact in map(Path, (bundle, apk, mapping)):
        shutil.copyfile(artifact, stage/artifact.name)
    (stage/'provenance.json').write_text(json.dumps(info, indent=2, sort_keys=True)+'\n')
    if os.path.lexists(out):
        sys.exit("Destination already occupied")
    stage.rename(out)
PY
echo "Exported $signing internal build."
