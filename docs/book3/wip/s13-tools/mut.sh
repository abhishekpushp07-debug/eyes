#!/usr/bin/env bash
# Breaks a rule by hand without Gradle: writes the class path of the tests of :engine and :sim. OUT=<folder> mut.sh, in a worktree.
S=${OUT:?a folder outside the tree}
MUT_CP=$S/mutcp bash tools/book3/g.sh -I "$(dirname "$0")/mut.init.gradle" --no-configuration-cache :engine:printMutCp :sim:printMutCp > $S/mut.txt 2>&1
tail -1 $S/mut.txt; grep -nE '^e: ' $S/mut.txt | head
rm -rf $S/mutjars; mkdir -p $S/mutjars; cp engine/build/libs/engine*.jar $S/mutjars/; cp -r sim/build/classes/kotlin/main $S/mutjars/simmain; ls $S/mutjars
