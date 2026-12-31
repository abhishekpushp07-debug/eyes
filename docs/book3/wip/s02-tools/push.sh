#!/usr/bin/env bash
# push.sh "<title>" "<body>": saves every worktree of the crew as a patch against the pushed branch's base and pushes them with the pages
cd /home/user/eyes || exit 1
for p in b:look d:d k:k1 m:m2; do t=${p%%:*}; n=${p##*:}; r=/home/user/w/$t; base=$(git -C $r merge-base HEAD fb62165df)
  git -C $r diff --binary $base -- . ':!docs/book3/wip' > /tmp/save.patch; grep -q '<<<<<<< ' /tmp/save.patch && echo "$t holds conflict marks"
  first=$(head -1 docs/book3/wip/s02-$n.patch 2>/dev/null); [ -s /tmp/save.patch ] && { echo "base $base · branch s02-$t at $(git -C $r rev-parse --short HEAD) and its open files, $(date -u +%H:%M) UTC · git apply --3way"; cat /tmp/save.patch; } > docs/book3/wip/s02-$n.patch; done
cp /home/user/w/brk/*.py /home/user/w/brk/run.sh /home/user/w/direct.sh /home/user/w/cp.init.gradle.kts /home/user/w/fails.py /home/user/w/push.sh docs/book3/wip/s02-tools/ 2>/dev/null
git add docs/book3/wip docs/book3/hand/s02.md docs/book3/ledger/s02.csv docs/book3/resume 2>/dev/null
git commit -q -m "$1" -m "$2
[skip ci]" -m "Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01Y1KhxXZLFx6Bdc7ofaQG6Z" && git push -q origin book3/s02; git log --oneline -1; git show --stat HEAD | tail -8
