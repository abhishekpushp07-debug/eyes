S=/tmp/claude-0/s/678034537761/scratchpad; cd /home/user/s13-w; O=$S/evening2.txt; T=titles/p69; echo "head $(git rev-parse --short HEAD), second look laid over the first" > $O
export STUDIOC=script/cli/build/install/studioc/bin/studioc
rm -rf $S/chapters; mkdir $S/chapters; cp $T/seasons/s1/e1.story $S/chapters/e1.story; cp $T/seasons/s1/e2.story $S/chapters/e2.story
$STUDIOC compile $T > $S/evening-compile.log 2>&1; echo "compile $?" >> $O; rm -rf $S/out-now; cp -r build/titles/p69 $S/out-now
go() { echo "== $1" >> $O; shift; ( time bash tools/book3/episodes-in.sh p69 1-2 --before $S/out-now --no-glass "$@" ) >> $O 2>&1; echo "exit $?" >> $O; }
go "whole, chapters from a folder" --from $S/chapters
go "whole, no folder"
mv $T/assets/clip/e1/gate.mp4 $S/film.away; go "a film is gone"; mv $S/film.away $T/assets/clip/e1/gate.mp4
git status --short | head -5 >> $O; echo done >> $O
