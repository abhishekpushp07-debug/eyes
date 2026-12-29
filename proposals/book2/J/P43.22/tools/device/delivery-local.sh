#!/usr/bin/env bash
# Offline proposal. No device, store, build or installation commands.
set -euo pipefail
export LC_ALL=C

# One monotonic timeline in milliseconds. Tokens are observations, never commands.
check_trace() {
    awk '
        BEGIN {
            n = split("mini-release local-testing clean-online launch-online finish-one pending downloading verified ready airplane-on clean-offline launch-offline finish-one-offline needs-download", plan)
        }
        function reject() {
            print "invalid trace at record " NR > "/dev/stderr"
            bad = 1
            exit 1
        }
        NR == 1 {
            if (NF != 3 || $1 != "device" || $2 !~ /^[a-zA-Z0-9_.-]+$/ || $3 !~ /^[0-9]+([.][0-9]+)*$/) reject()
            next
        }
        {
            if (NF != 2 || $1 !~ /^(0|[1-9][0-9]*)$/ || length($1) > 12 || $1 + 0 < last) reject()
            last = $1 + 0
            if ($2 == "downloading" && plan[i] == "downloading") next
            if ($2 != plan[++i]) reject()
        }
        END {
            if (!bad && i != n) reject()
        }
    '
}

if [[ $# != 1 ]]; then
    printf '%s\n' 'Expected --dry-run or --check-trace' >&2
    exit 2
fi
case "$1" in
    --dry-run)
        trace='device synthetic 0
0 mini-release
1 local-testing
2 clean-online
3 launch-online
4 finish-one
5 pending
6 downloading
7 verified
8 ready
9 airplane-on
10 clean-offline
11 launch-offline
12 finish-one-offline
13 needs-download'
        check_trace <<< "$trace"
        printf '%s\n' "$trace"
        ;;
    --check-trace) check_trace ;;
    *) printf '%s\n' 'Unsupported mode' >&2; exit 2 ;;
esac
