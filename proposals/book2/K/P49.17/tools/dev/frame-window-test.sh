#!/usr/bin/env bash
set -euo pipefail
tool="$(dirname "$0")/frame-window.sh"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
header=edit,save_ns,unchanged_ns,changed_ns
insert=insert,4000000000,4000000001,4000000123
option=option,5000000000,5000000007,5000000009
sample() { printf '%s\n' "$header" "word,10,$1,$2" "$insert" "$option" > "$work/in"; }
reject() {
    code=0
    bash "$tool" "$work/in" > "$work/out" 2>"$work/error" || code=$?
    [[ $code == 2 && ! -s $work/out ]]
}
sample 10 2000000010
bash "$tool" "$work/in" > "$work/out"
diff -u - "$work/out" <<'EXPECTED'
edit,after_ns,by_ns,word_target
word,0,2000000000,within
insert,1,123,unrated
option,7,9,unrated
EXPECTED
sample 2000000009 2000000011
bash "$tool" "$work/in" | grep -Fx 'word,1999999999,2000000001,uncertain'
sample 2000000010 2000000011
bash "$tool" "$work/in" | grep -Fx 'word,2000000000,2000000001,over'
for pair in '9 11' '10 10' '12 11' '10 4000000000' '010 11' '10 1+10' '10 9999999999999999999'; do
    read -r a b <<< "$pair"
    sample "$a" "$b"
    reject
done
sample 10 11
printf '\0' >> "$work/in"
reject
for last in "" "$insert" "$option," "$option"$'\nextra'; do
    printf '%s\n' "$header" word,10,10,11 "$insert" "$last" > "$work/in"
    reject
done
echo '15 frame window cases passed'
