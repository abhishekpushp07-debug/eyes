#!/usr/bin/env bash
# Simulation only. Run --fake in a private disposable directory containing incoming/ and phone/.
set -euo pipefail
export LC_ALL=C
bad() { printf 'expected --dry-run|--fake TITLE GENERATION title.pack [SEASON/eNN.pack ...]\n' >&2; exit 2; }
number() {
    [[ $1 =~ ^[1-9][0-9]{0,18}$ ]] && [[ ${#1} -lt 19 || $1 < 9223372036854775808 ]]
}
[[ $# -ge 4 ]] || bad
mode=$1 title=$2 generation=$3
shift 3
[[ $mode == --dry-run || $mode == --fake ]] || bad
[[ $title =~ ^[a-z0-9]+(-[a-z0-9]+)*$ && ${#title} -le 48 && $1 == title.pack ]] || bad
number "$generation" || bad
declare -A seen=()
for file in "$@"; do
    [[ $file == title.pack || $file =~ ^[a-z0-9]+(-[a-z0-9]+)*/e(0[1-9]|[1-9][0-9]+)\.pack$ ]] || bad
    [[ ! -v seen[$file] ]] || bad
    seen[$file]=1
done
out=phone/files/titles/$title
marker=$out/generation
if [[ $mode == --fake ]]; then
    for dir in incoming phone phone/files phone/files/titles "$out"; do
        [[ ! -L $dir ]] || bad
    done
    [[ -d incoming && -d phone ]] || bad
    if [[ -e $marker || -L $marker ]]; then
        [[ -f $marker && ! -L $marker ]] || bad
        size=$(wc -c < "$marker") || bad
        [[ $size -le 19 ]] || bad
        prior=$(<"$marker")
        number "$prior" || bad
        printf '%s' "$prior" | cmp -s - "$marker" || bad
        (( generation > prior )) || bad
    fi
fi
changed=()
declare -A snapshot=()
for file in "$@" index.json; do
    dest=$out/$file
    if [[ $mode == --fake ]]; then
        [[ ! -L ${dest%/*} && ! -L $dest && ! -L incoming/${file%/*} ]] || bad
        [[ -f incoming/$file && ! -L incoming/$file ]] || bad
        [[ ! -e ${dest%/*} || -d ${dest%/*} ]] || bad
        [[ ! -e $dest || -f $dest ]] || bad
        if [[ -f $dest ]]; then
            # Only status 1 means different bytes. A failed read must stop before staging.
            comparison=0
            cmp -s "incoming/$file" "$dest" || comparison=$?
            (( comparison <= 1 )) || bad
            if (( comparison == 0 )); then
                snapshot[$file]=$dest
                continue
            fi
        fi
        snapshot[$file]=$dest.tmp
    fi
    changed+=("$dest")
done
# Validate the complete snapshot before staging any part of it.
for dest in "${changed[@]}"; do
    if [[ $mode == --fake ]]; then
        file=${dest#"$out"/}
        mkdir -p "${dest%/*}"
        cp -T --remove-destination "incoming/$file" "$dest.tmp"
    fi
    printf 'stage %s.tmp\n' "$dest"
done
verify_set() {
    local file copy
    for file in "$@" index.json; do
        copy=${snapshot[$file]}
        [[ -f incoming/$file && ! -L incoming/$file && ! -L incoming/${file%/*} ]] || bad
        [[ -f $copy && ! -L $copy && ! -L ${copy%/*} ]] || bad
        cmp -s "incoming/$file" "$copy" || bad
    done
}
# A later copy can outlive an earlier input, including an unchanged pack.
if [[ $mode == --fake ]]; then verify_set "$@"; fi
for dest in "${changed[@]}"; do
    if [[ $mode == --fake ]]; then
        mv -fT "$dest.tmp" "$dest"
        snapshot[${dest#"$out"/}]=$dest
    fi
    printf 'rename %s.tmp %s\n' "$dest" "$dest"
done
if [[ $mode == --fake ]]; then
    verify_set "$@"
    tmp=$(mktemp "$marker.XXXXXXXX")
    trap 'rm -f -- "$tmp"' EXIT
    printf '%s' "$generation" > "$tmp"
    mv -fT "$tmp" "$marker"
    trap - EXIT
fi
printf 'mark %s %s\n' "$marker" "$generation"
