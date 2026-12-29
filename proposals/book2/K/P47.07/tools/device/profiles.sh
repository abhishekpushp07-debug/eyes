#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 1 || $1 != --dry-run ]]; then
    echo 'usage: profiles.sh --dry-run' >&2
    exit 2
fi
exec java -XX:-UsePerfData -cp "${PROFILE_PLAN_CLASSPATH:?Compile the isolated plan with run.sh first}" \
    studio.benchmark.BaselineProfileBook2 --dry-run
