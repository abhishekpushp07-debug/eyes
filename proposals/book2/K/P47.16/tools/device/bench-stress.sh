#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 1 || $1 != --dry-run ]]; then
    echo 'usage: bench-stress.sh --dry-run' >&2
    exit 2
fi
exec java -XX:-UsePerfData -cp "${STRESS_PLAN_CLASSPATH:?Compile the isolated plan with run.sh first}" \
    studio.benchmark.StressBenchmark --dry-run
