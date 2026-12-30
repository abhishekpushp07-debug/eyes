# all work of a tree since it left book3/s07, committed or not, as one patch with its base:  save.sh <tree> <name> <folder of the patches>
cd "$1" || exit 1; out=$3/s07-now-$2.patch; base=$(git merge-base HEAD book3/s07)
i=$(mktemp); cp "$(git rev-parse --git-dir)/index" "$i"; export GIT_INDEX_FILE=$i; git add -A -- . ':!docs' ':!*FilmTest.kt' ':!*WalkTest.kt'
{ echo "# base $base · work in progress of $2, saved $(date -u +%T) UTC; resume/s07.md says what of it ran"; git diff --cached --binary "$base" -- . ':!docs'; } > "$out"; rm -f "$i"; wc -l "$out"
