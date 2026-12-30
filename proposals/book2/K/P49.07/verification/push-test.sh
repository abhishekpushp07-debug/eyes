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
# Withdraw an already copied file or an unchanged one during the last copy.
printf newer > incoming/title.pack
printf next > incoming/index.json
for victim in title.pack s1/e01.pack; do
    status=0
    (
        cp() {
            command cp "$@"
            if [[ ${!#} == "$out/index.json.tmp" ]]; then mv "incoming/$victim" spare; fi
        }
        source "$push" --fake demo 4 title.pack s1/e01.pack
    ) > log 2> err || status=$?
    [[ -f spare && $status == 2 && $(<"$out/generation") == 3 ]]
    [[ $(<"$out/title.pack") == new && $(<"$out/index.json") == index ]]
    mv spare "incoming/$victim"
done
bash "$push" --fake demo 4 title.pack s1/e01.pack > log
[[ $(<"$out/generation") == 4 && $(<"$out/title.pack") == newer && $(<"$out/index.json") == next ]]
# Interrupt the second rename. A retry should reuse the first installed file.
printf final > incoming/title.pack
printf revised > incoming/s1/e01.pack
printf last > incoming/index.json
status=0
(
    mv() {
        if [[ ${!#} == "$out/s1/e01.pack" ]]; then exit 73; fi
        command mv "$@"
    }
    source "$push" --fake demo 5 title.pack s1/e01.pack
) > log 2> err || status=$?
[[ $status == 73 && $(<"$out/generation") == 4 && $(<"$out/title.pack") == final ]]
[[ $(<"$out/s1/e01.pack") == updated && $(<"$out/index.json") == next ]]
# Lose the already-installed file during the retry. The marker must stay put.
status=0
(
    mv() {
        command mv "$@"
        if [[ ${!#} == "$out/index.json" ]]; then rm "$out/title.pack"; fi
    }
    source "$push" --fake demo 5 title.pack s1/e01.pack
) > log 2> err || status=$?
[[ $status == 2 && $(<"$out/generation") == 4 && ! -e $out/title.pack ]]
if grep -Eq 'title[.]pack|^mark ' log; then exit 1; fi
bash "$push" --fake demo 5 title.pack s1/e01.pack > log
diff -u - log <<EXPECTED
stage $out/title.pack.tmp
rename $out/title.pack.tmp $out/title.pack
mark $out/generation 5
EXPECTED
for file in title.pack s1/e01.pack index.json; do cmp "incoming/$file" "$out/$file"; done
[[ $(<"$out/generation") == 5 ]]
# Fail after all data renames. Neither a partial marker nor a failed swap may survive.
printf next-title > incoming/title.pack
printf next-index > incoming/index.json
for fault in write swap; do
    status=0
    (
        printf() {
            if [[ $fault == write && $1 == '%s' && $2 == 60 ]]; then
                builtin printf 6
                return 74
            fi
            builtin printf "$@"
        }
        mv() {
            if [[ $fault == swap && ${!#} == "$out/generation" ]]; then return 75; fi
            command mv "$@"
        }
        export -f printf mv
        export fault out
        bash "$push" --fake demo 60 title.pack s1/e01.pack
    ) > log 2> err || status=$?
    if [[ $fault == write ]]; then [[ $status == 74 ]]; else [[ $status == 75 ]]; fi
    [[ $(<"$out/generation") == 5 ]]
    if compgen -G "$out/generation.*" >/dev/null || grep -q '^mark ' log; then exit 1; fi
    for file in title.pack s1/e01.pack index.json; do cmp "incoming/$file" "$out/$file"; done
done
bash "$push" --fake demo 60 title.pack s1/e01.pack > log
[[ $(<log) == "mark $out/generation 60" && $(<"$out/generation") == 60 ]]
# Lose the size read or a single comparison, including an unchanged episode.
cp -a "$out" before
printf newest > incoming/title.pack
printf newest-index > incoming/index.json
for fault in count title.pack s1/e01.pack index.json; do
    status=0
    (
        wc() {
            command wc "$@"
            if [[ $fault == count ]]; then : > fired; return 1; fi
        }
        cmp() {
            if [[ ! -e fired && $2 == "incoming/$fault" ]]; then : > fired; return 2; fi
            command cmp "$@"
        }
        export -f wc cmp
        export fault
        bash "$push" --fake demo 61 title.pack s1/e01.pack
    ) > log 2> err || status=$?
    [[ -f fired && $status == 2 && ! -s log ]]
    diff -r before "$out"
    rm fired
done
bash "$push" --fake demo 61 title.pack s1/e01.pack > log
[[ $(<"$out/generation") == 61 && $(tail -1 log) == "mark $out/generation 61" ]]
if grep -q 'e01[.]pack' log; then exit 1; fi
for file in title.pack s1/e01.pack index.json; do cmp "incoming/$file" "$out/$file"; done
echo '20 push checks passed'
