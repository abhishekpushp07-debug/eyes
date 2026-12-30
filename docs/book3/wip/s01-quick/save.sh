#!/usr/bin/env bash
# Puts what the workers have beyond book3/s01 into docs/book3/wip/ as patches, first line the base hash, and pushes.
cd /home/user/eyes || exit 1
for w in a b c; do
  f=docs/book3/wip/s01-$w.patch; base=$(git merge-base s01-$w HEAD)
  if git diff --quiet $base s01-$w; then rm -f $f; continue; fi
  { echo "base $base · head of the worker $(git rev-parse --short s01-$w) · git apply --3way after leaving out this line"; git log --reverse --format='# %h %s' $base..s01-$w; git diff --binary $base s01-$w -- . ':!docs/book3/wip'; } > $f
done
git add -A docs/book3 && git commit -qm "docs: ${1:-The state of the three workers of S01 as patches}

[skip ci]

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_015M2SqB6wknkktpXs2KBQjK"
git push -q origin book3/s01 2>&1 | tail -1; git log --oneline -1 | cat; ls -la docs/book3/wip | awk '{print $5,$9}' | grep s01
