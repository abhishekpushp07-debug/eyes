#!/usr/bin/env bash
# Exercise the real script against a disposable folder. No device or JVM needed.
set -euo pipefail
push=$(cd "$(dirname "$0")/../tools/dev" && pwd)/push.sh
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cd "$tmp"
args=(demo 2 title.pack s1/e01.pack)
bash "$push" --dry-run "${args[@]}" > plan
[[ ! -e phone && $(tail -1 plan) == 'mark phone/files/titles/demo/generation 2' ]]
out=phone/files/titles/demo
mkdir -p incoming/s1 "$out/s1"
printf 1 > "$out/generation"
printf old > "$out/title.pack"
printf new > incoming/title.pack
printf episode > incoming/s1/e01.pack
printf index > incoming/index.json
reject() {
    local code=0
    bash "$push" --fake "${args[@]}" > log 2> err || code=$?
    [[ $(<"$out/title.pack") == old && $(<"$out/generation") == 1 ]]
    [[ $code == 2 && ! -s log && ! -e $out/title.pack.tmp && ! -e $out/s1/e01.pack.tmp ]]
}
mkdir "$out/index.json"
reject
rmdir "$out/index.json"
rmdir "$out/s1"
: > "$out/s1"
reject
rm "$out/s1"
mv incoming/index.json spare
reject
mv spare incoming/index.json
bash "$push" --fake "${args[@]}" > log
cmp plan log
for file in title.pack s1/e01.pack index.json; do cmp "incoming/$file" "$out/$file"; done
[[ $(<"$out/generation") == 2 ]]
printf updated > incoming/s1/e01.pack
bash "$push" --fake demo 3 title.pack s1/e01.pack > log
diff -u - log <<EXPECTED
stage $out/s1/e01.pack.tmp
rename $out/s1/e01.pack.tmp $out/s1/e01.pack
mark $out/generation 3
EXPECTED
cmp incoming/s1/e01.pack "$out/s1/e01.pack"
[[ $(<"$out/generation") == 3 ]]
echo '6 push checks passed'
