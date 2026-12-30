#!/bin/bash
# What stands in my worktree now is what the next run takes, even if it waits for the lock.
S=/tmp/s14/c2; cd /home/user/eyes-c
export GIT_INDEX_FILE=$(mktemp -u $S/idx.XXXX); git read-tree HEAD; git add -A; t=$(git write-tree); rm -f $GIT_INDEX_FILE; unset GIT_INDEX_FILE
git update-ref refs/c2/ready $(git commit-tree $t -p HEAD -m snap); git rev-parse --short refs/c2/ready
