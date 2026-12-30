#!/bin/bash
# Saves what is not committed yet as patches under docs/book3/wip, without touching any index. Usage: wip.sh
main=${MAIN:?the tree with book3/s13}; trees=${TREES:?the folder with the worktrees a, b, c}; out=$main/docs/book3/wip
for t in lead a b c; do
  dir=$main; [ $t = lead ] || dir=$trees/$t
  tmp=$(mktemp); cp "$(git -C $dir rev-parse --absolute-git-dir)/index" $tmp
  (cd $dir; export GIT_INDEX_FILE=$tmp; git add -A -- . ':!docs/book3/wip'
   # Recorded pictures are drawn again by one command, so they are only named.
   git diff --cached --name-only HEAD -- '*/snapshots/*.png' > $tmp.shots; [ -s $tmp.shots ] && xargs git reset -q HEAD -- < $tmp.shots
   # What the last commit already holds under another name is only named, not carried again.
   git ls-tree -r HEAD | awk '{print $3}' | sort -u > $tmp.have
   git diff --cached --raw --no-abbrev --diff-filter=A HEAD | awk '{print $4"\t"$NF}' | sort > $tmp.new
   join -t $'\t' $tmp.new $tmp.have | cut -f2 > $tmp.same; [ -s $tmp.same ] && xargs git rm -q --cached < $tmp.same
   git diff --cached --binary HEAD > $out/s13-$t.patch
   { echo "base $(git rev-parse HEAD)"; sed 's/^/already in the repository, copy: /' $tmp.same; sed 's/^/record again: /' $tmp.shots; cat $out/s13-$t.patch; } > $tmp.out; mv $tmp.out $out/s13-$t.patch)
  rm -f $tmp $tmp.*; [ $(wc -l < $out/s13-$t.patch) -gt 1 ] || rm $out/s13-$t.patch
done
wc -c $out/s13-*.patch
