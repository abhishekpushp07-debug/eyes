#!/usr/bin/env bash
# Did only the story move in?   tools/book3/story-gate.sh <title> [base, origin/main] [report]
# Red: a file outside titles/<title>/ that differs from the base, a sealed chapter that no longer has its sum, here or in what
# is committed, and a chapter of <title> that never had one.
# What had to change elsewhere stands in the report, one line each, and then passes:   - `path`: the reason
set -uo pipefail
title=${1:?which title}; base=${2:-origin/main}; report=${3:-docs/book3/phase-55-report.md}
cd "$(git rev-parse --show-toplevel)" || exit 2
[[ $title =~ ^[a-z][a-z0-9_-]*$ && -f titles/$title/title.toml ]] || { echo "no title $title"; exit 2; }
from=$(git merge-base "$base" HEAD) || { echo "no common ground with $base"; exit 2; }
sum() { if command -v sha256sum >/dev/null; then sha256sum "$@"; else shasum -a 256 "$@"; fi; }
red=0; found() { echo "$1"; red=1; }

# What is committed, what is not yet, and what git has never seen. A renamed file counts where it was and where it is.
while IFS= read -r -d '' path; do
  case $path in "titles/$title/"* | "$report") continue ;; esac
  reason=$(grep -F -- "- \`$path\`: " "$report" 2>/dev/null | head -1 | cut -d: -f2-)
  if [ -n "${reason// /}" ]; then echo "known  $path:$reason"; else found "RED    $path is no part of the story. Undo it, or give the reason in $report"; fi
done < <({ git diff -z --name-only --no-renames "$from"; git ls-files -z --others --exclude-standard; } | sort -zu)

# Without a list of sums nobody can say whether a chapter is as it came.
for season in "titles/$title/seasons"/*/; do
  # A list that was there at the base is missed further down, chapter by chapter.
  [ -f "${season}SHA256SUMS" ] || git cat-file -e "$from:${season}SHA256SUMS" 2>/dev/null && continue
  for chapter in "$season"*.txt "$season"*.story; do
    [ ! -e "$chapter" ] || { found "RED    ${season}SHA256SUMS is not there, so nobody knows whether the chapters are as they came"; break; }
  done
done

while IFS= read -r -d '' list; do
  season=$(dirname "$list")
  for chapter in "$season"/e*.txt "$season"/e*.story; do
    [ -e "$chapter" ] || [ -L "$chapter" ] || continue
    grep -qE "^[0-9a-f]{64} [ *]$(basename "$chapter" | sed 's/\./\\./g')$" "$list" || found "RED    $chapter was never sealed"
  done
  while read -r want name || [ -n "$want" ]; do
    file=$season/${name#\*}
    [ -f "$file" ] && [ ! -L "$file" ] || { found "RED    $file is sealed and gone"; continue; }
    [ "$(sum "$file" | cut -d' ' -f1)" = "$want" ] || found "RED    $file was changed after it was sealed"
  done < "$list"
done < <(find titles -name SHA256SUMS -print0 | sort -z)

# What the others get is what git holds, and git may have changed the ends of the lines on the way in.
while IFS= read -r -d '' list; do
  while read -r want name || [ -n "$want" ]; do
    file=$(dirname "$list")/${name#\*}
    [ "$(git show "HEAD:$file" 2>/dev/null | sum | cut -d' ' -f1)" = "$want" ] || found "RED    $file is committed with other bytes than its seal has"
  done < <(git show "HEAD:$list")
done < <(git ls-tree -r -z --name-only HEAD -- titles | grep -z '/SHA256SUMS$')

# A seal does not come off again. Another version of a chapter is no fault: it has its own sum, and the page of the intake says so.
while IFS= read -r -d '' list; do
  while read -r was name || [ -n "$was" ]; do
    now=$(grep -F -- " ${name#\*}" "$list" 2>/dev/null | cut -d' ' -f1)
    if [ -z "$now" ]; then found "RED    $(dirname "$list")/${name#\*} is no longer sealed"
    elif [ "$now" != "$was" ]; then echo "new    $(dirname "$list")/${name#\*} is another version"; fi
  done < <(git show "$from:$list")
done < <(git ls-tree -r -z --name-only "$from" -- titles | grep -z '/SHA256SUMS$')
[ $red = 0 ] && echo "green  only titles/$title/ has changed since $(git rev-parse --short "$from"), and every sealed chapter is as it came"
exit $red
