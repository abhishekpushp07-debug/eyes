#!/usr/bin/env bash
# Serial collection keeps the next benchmark from overwriting the current AndroidX report.
set -euo pipefail
umask 077
cd "$(dirname "$0")/../.."
exec python3 -B tools/device/bench_all.py "$@"
