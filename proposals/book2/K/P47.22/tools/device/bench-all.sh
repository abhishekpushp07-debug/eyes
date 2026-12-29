#!/usr/bin/env bash
# Private projection. Never dispatch a device driver, even on malformed input.
set -euo pipefail
umask 077
cd "$(dirname "$0")"
exec python3 -IB bench_book2.py "$@"
