#!/usr/bin/env bash
# pocket.sh "P75.13: title" status "checks" "notes": commits what is there, then its ledger row, and pushes.
cd /home/user/eyes || exit 1; T=/tmp/claude-0/s/762159047412/scratchpad
git add -A; { echo "$1"; echo; cat $T/trailer; } | git commit -qF - || exit 1; h=$(git log -1 --format=%h)
python3 - "${1%%:*}" "$2" $h "$3" "$4" <<'P'
import csv,sys,datetime
p='docs/book3/ledger/s11.csv'; r=[x for x in csv.reader(open(p)) if x[0]!=sys.argv[1]]
r.append([sys.argv[1],sys.argv[2],sys.argv[3],datetime.date.today().isoformat(),*sys.argv[4:]])
r[1:]=sorted(r[1:],key=lambda x:x[0]); csv.writer(open(p,'w',newline=''),lineterminator='\n').writerows(r)
P
git add -A; { echo "docs: Ledger of ${1%%:*}"; echo; cat $T/trailer; } | git commit -qF -; git push -q origin book3/s11 2>&1|tail -1; echo "$h pushed"
git status --short --ignored | grep -E "^!! .*/src/" && echo "IGNORED SOURCE FILES ABOVE ARE NOT IN THE COMMIT"
