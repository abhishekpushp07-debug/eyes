#!/usr/bin/env bash
set -euo pipefail
export BOOK1_REF
BOOK1_REF=$(cd "${1:?Pass the technical reference root}" && pwd)
mkdir "${2:?Pass a fresh output directory}"
out=$(cd "$2" && pwd)
cd "$(dirname "$0")"
bash -n tools/device/bench-all.sh
bash tools/device/bench-all.sh --dry-run > "$out/plan.txt"
bash tools/device/bench-all.sh --template > "$out/numbers.md"
cmp docs/book2/numbers.md "$out/numbers.md"
cd tools/device
python3 -B -m unittest discover -s tests -p 'test_bench_book2.py' -v
