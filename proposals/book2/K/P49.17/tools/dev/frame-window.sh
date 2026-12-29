#!/usr/bin/env bash
# Review manually identified recording frames in the save clock's time base.
set -euo pipefail
export LC_ALL=C
invalid() { echo 'Expected word, insert, option with ordered nanosecond timestamps' >&2; exit 2; }
[[ $# == 1 && -f $1 ]] || invalid
# Bash skips NUL in line reads. Reject binary and oversized input before parsing.
if IFS= read -r -d '' -n 513 data < "$1"; then invalid; fi
mapfile -t rows < <(printf '%s' "$data")
[[ ${#rows[@]} == 4 && ${rows[0]} == edit,save_ns,unchanged_ns,changed_ns ]] || invalid
digits='(0|[1-9][0-9]{0,17})'
previous=-1
i=0
report=()
for edit in word insert option; do
    ((i+=1))
    [[ ${rows[i]} =~ ^$edit,$digits,$digits,$digits$ ]] || invalid
    save=${BASH_REMATCH[1]}
    unchanged=${BASH_REMATCH[2]}
    changed=${BASH_REMATCH[3]}
    (( previous < save && save <= unchanged && unchanged < changed )) || invalid
    previous=$changed
    low=$((unchanged - save))
    high=$((changed - save))
    result=unrated
    if [[ $edit == word ]]; then
        if (( high <= 2000000000 )); then
            result=within
        elif (( low >= 2000000000 )); then
            result=over
        else
            result=uncertain
        fi
    fi
    report+=("$edit,$low,$high,$result")
done
printf '%s\n' 'edit,after_ns,by_ns,word_target' "${report[@]}"
