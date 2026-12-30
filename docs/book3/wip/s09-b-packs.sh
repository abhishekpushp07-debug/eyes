#!/usr/bin/env bash
# Compiles every title with the compiler of an older commit and with the one of this head, draft and release, and compares the files and the words.
# Before: SCRATCH=<folder> python3 s09-b-mutq.py snap; the older kernel, script/model and script/compiler as classes in $SCRATCH/basecls/<module>, their
# sources in $SCRATCH/base/<module> (git archive); the jars of qc.sh's LIBS in $SCRATCH/libs.txt. The command line, engine and sim are those of the head.
R=$(git rev-parse --show-toplevel); S=$SCRATCH; cd $R; LIBS=$(cat $S/libs.txt); Q=$S/mutq; export JAVA_TOOL_OPTIONS= _JAVA_OPTIONS=
X=$Q/engine/main:$R/engine/src/main/resources:$Q/sim/main:$R/sim/src/main/resources:$Q/script/cli/main:$R/script/cli/src/main/resources:$R/docs:$R/panel/build/classes/kotlin/main:$R/panel/src/main/resources
old=$S/basecls/kernel:$S/basecls/script/model:$S/base/script/model/src/main/resources:$S/basecls/script/compiler:$S/base/script/compiler/src/main/resources:$X
new=$Q/kernel/main:$Q/script/model/main:$R/script/model/src/main/resources:$Q/script/compiler/main:$R/script/compiler/src/main/resources:$X
rm -rf $S/packs; mkdir -p $S/packs/{old,new,oldr,newr}
for t in titles/*/ titles/_fixtures/*/; do t=${t%/}; [ -f $t/title.toml ] || continue; [ $t = titles/_template ] && continue; n=$(basename $t)
  for v in old new; do
    java -Xmx384m -cp "${!v}:$LIBS" studio.script.cli.MainKt compile $t --out $S/packs/$v > $S/packs/$v-$n.txt 2>&1; echo "exit $?" >> $S/packs/$v-$n.txt
    java -Xmx384m -cp "${!v}:$LIBS" studio.script.cli.MainKt compile $t --out $S/packs/${v}r --release --strict > $S/packs/${v}r-$n.txt 2>&1; echo "exit $?" >> $S/packs/${v}r-$n.txt
  done
  sed -i "s#$S/packs/\(old\|new\)#OUT#g" $S/packs/*-$n.txt
  a=same; diff -rq $S/packs/old $S/packs/new >/dev/null || a=DIFF; b=same; cmp -s $S/packs/old-$n.txt $S/packs/new-$n.txt || b=DIFF; c=same; cmp -s $S/packs/oldr-$n.txt $S/packs/newr-$n.txt || c=DIFF
  echo "$n draft files so far $a · words $b · release words $c · $(tail -1 $S/packs/old-$n.txt) $(tail -1 $S/packs/oldr-$n.txt)"
done
echo "draft: $(cd $S/packs/old; find . -type f | wc -l) files before, $(cd $S/packs/new; find . -type f | wc -l) after"; diff -rq $S/packs/old $S/packs/new && echo "draft packs: no file differs"
echo "release: $(cd $S/packs/oldr; find . -type f | wc -l) files before, $(cd $S/packs/newr; find . -type f | wc -l) after"; diff -rq $S/packs/oldr $S/packs/newr && echo "release packs: no file differs"
