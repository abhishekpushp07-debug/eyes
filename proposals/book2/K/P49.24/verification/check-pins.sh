#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C
cd "$(dirname "$0")/../.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT

# Stop at the nested call. The real outer runner and sha256sum still execute.
mkdir "$tmp/bin"
cat > "$tmp/bin/bash" <<'STUB'
#!/bin/sh
[ "$1" = P49.14/run.sh ] || exit 2
exit 73
STUB
chmod +x "$tmp/bin/bash"

pins=P49.24/verification/inputs.sha256
mapfile -t files < <(awk '{print $2}' "$pins")
files+=(P49.14/run.sh
        P49.14/script/cli/src/main/kotlin/studio/script/cli/DiffSince.kt
        P49.14/script/cli/src/test/kotlin/studio/script/cli/DiffSinceTest.kt
        P49.23/script/cli/src/main/kotlin/studio/script/cli/Handoff.kt)
[[ ${#files[@]} == 12 ]]
for file in P49.24/run.sh "$pins" "${files[@]}"; do
    mkdir -p "$tmp/${file%/*}"
    cp "$file" "$tmp/$file"
done

probe() {
    status=0
    PATH="$tmp/bin:$PATH" "$BASH" "$tmp/P49.24/run.sh" "$tmp" "$tmp/out-$1" "$tmp" > "$tmp/log" 2>&1 || status=$?
}

probe clean
[[ $status == 73 ]] || { cat "$tmp/log" >&2; exit 1; }
failed=0
for i in "${!files[@]}"; do
    file=${files[i]}
    printf '\n' >> "$tmp/$file"
    probe "$i"
    if [[ $status != 1 ]] || ! grep -Fxq "$file: FAILED" "$tmp/log"; then
        echo "Expected checksum rejection for $file, got status $status" >&2
        failed=1
    fi
    cp "$file" "$tmp/$file"
done
(( failed == 0 )) || exit 1
echo 'Clean control reached P49.14. All 12 changes rejected before P49.14.'
