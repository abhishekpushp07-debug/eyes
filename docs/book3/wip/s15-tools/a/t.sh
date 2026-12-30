#!/bin/bash
# a/t.sh <gradle args>: run and show only what matters
cd /home/user/eyes-a; export WORKERS=2; export BOOK3_LOCK=/tmp/book3-pure-0.lock
bash tools/book3/p.sh "$@" 2>&1 | grep -v "^$" | grep -E "^[0-9]+-?:?(e|w):|^exit|error:|Assertion|xpected|FAILED|tests? |Exception|at .*Test.kt" | cut -c1-${CUT:-3000} | head -${N:-40}
