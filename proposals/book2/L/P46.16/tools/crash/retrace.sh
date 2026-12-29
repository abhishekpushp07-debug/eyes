#!/bin/sh
set -eu
if [ "$#" -ne 2 ]; then
    echo 'usage: retrace.sh MAPPING_ROOT REPORTS.jsonl' >&2
    exit 2
fi
exec python3 "$(dirname "$0")/group.py" --mappings "$1" < "$2"
