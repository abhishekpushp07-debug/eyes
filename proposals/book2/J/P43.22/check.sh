#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
script=tools/device/delivery-local.sh
bash -n "$script"
trace=$(bash "$script" --dry-run)
check() { bash "$script" --check-trace; }
refuse() {
    if check <<< "$1" 2>/dev/null; then
        printf '%s\n' 'invalid trace accepted' >&2
        exit 1
    fi
}
check <<< "$trace"
check <<< "${trace/6 downloading/$'6 downloading\n6 downloading'}"
refuse "${trace/device synthetic 0/device synthetic}"
refuse "${trace/7 verified/3 verified}"
refuse "${trace/7 verified/7 ready}"
refuse "${trace/10 clean-offline/10 launch-offline}"
refuse "${trace%13 needs-download*}"
refuse "${trace/13 needs-download/13 ready}"
refuse "$trace"$'\n14 pending'
if bash "$script" --run 2>/dev/null || bash "$script" --dry-run extra 2>/dev/null; then exit 1; fi
printf '%s\n' 'Bash syntax, two valid traces, seven invalid traces and two invalid invocations passed.'
