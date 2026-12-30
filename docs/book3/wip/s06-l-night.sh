# The one unattended run of S06 on the pushed head, 30 December 2026. One Gradle at a time, begins nothing after 00:30 UTC.
S=/tmp/claude-0/s/212098010016/scratchpad; R=/home/user/s06-l; O=$S/night; mkdir -p $O; cd $R || exit 1
say() { echo "$(date -u +%H:%M) $*" >> $O/log.txt; }
late() { [ "$(date -u +%Y%m%d%H%M)" -gt 202612310030 ]; }
step() { late && { say "NOT BEGUN $1"; return; }; say "begin $1"; n=$1; shift; "$@" > $O/$n.txt 2>&1; say "end $n exit $?"; tail -25 $O/$n.txt | cut -c1-300 | sed 's/^/      /' >> $O/log.txt; }
say "head $(git log --oneline -1) dirty $(git status --porcelain | wc -l)"
M="python3 tools/book3/shards/shards.py"
step app $M $O/m-app :app
step phone $M $O/m-phone :ui:phone
step surfaces $M $O/m-surfaces :surfaces
step files $M $O/m-files :apps:files,:apps:evidence
step photos $M $O/m-photos :apps:photos,:apps:chat
step pure bash tools/book3/p.sh :kernel:test :engine:test :sim:test :script:compiler:test :script:model:test --continue
step guards bash tools/book3/p.sh checkGenericity checkPurity mountCheck ktlintCheck ledgerCheck --continue
step api bash tools/book3/g.sh apiCheck --continue
for m in ui:phone surfaces apps:photos apps:chat apps:files apps:evidence app; do step detekt-${m//:/-} bash tools/book3/g.sh :$m:detekt; done
step breaks bash $S/brk/one/rest.sh
say "all done"
