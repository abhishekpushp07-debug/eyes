# lint of everything that differs from joined, in groups of 45 files, so that detekt keeps to its memory
S=/tmp/claude-0/s/019410762225/scratchpad; cd /home/user/eyes; : > $S/lead/lint.txt
git diff --name-only --diff-filter=d origin/book3/joined...HEAD | grep '\.kt$' | grep -vE '^(tools|build-logic)/' | sort -u > $S/lead/kt.txt
rm -f $S/lead/kt_*; split -l 45 $S/lead/kt.txt $S/lead/kt_
for p in $S/lead/kt_*; do bash tools/book3/lint.sh $(cat $p) 2>&1 | grep -E "\.kt|^lint|xcep" >> $S/lead/lint.txt; done; echo end >> $S/lead/lint.txt
