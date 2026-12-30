# Breaks one rule after another in a clean worktree and runs its tests. A break that stays green is a missing test. TREE=<worktree> bash chain-row
cd "${TREE:?a clean worktree}"
D=surfaces/src/main/kotlin/studio/surfaces/hearing
sub(){ python3 - "$D/$1" "$2" "$3" <<'E'
import sys
f,a,b=sys.argv[1:]; s=open(f).read(); assert s.count(a)==1,(f,s.count(a),a); open(f,'w').write(s.replace(a,b))
E
}
r(){ tools/book3/g.sh :surfaces:testDebugUnitTest --tests '*ChainRowTest' --tests '*TableTest' --tests '*HushTest' --tests '*InTheQuietTest' --continue >/dev/null 2>&1; L=$(ls -t build/book3-logs/*.log | head -1); echo "== $1"; grep -E 'Test > .*FAILED|^e: |tests completed|BUILD SUCC|^exit' $L | cut -c1-170; git checkout -q -- surfaces; }
P=HearingPlace.kt
sub $P 'if (before != null || question == asked) return' 'if (question == asked) return'
r "1 the row changes in the quiet"
sub $P 'state.word = if (empty == NONE) around.lexicon.text(FULL) else null' 'state.word = null'
r "2 a full row says nothing"
sub $P 'if (tender is Tender.Refused || tender == Tender.Unmoved) put' 'if (tender != Tender.Sent) put'
r "3 what came too late lies in the row as well"
sub $P '        state.chain?.clear()
' ''
r "4 the row keeps the papers that were taken"
sub $P '        if (state.hush.paper != null) return
' ''
r "5 he takes a proof out in the quiet"
sub $P '        state.chain?.takeOut(place)
        state.word = null
' '        state.chain?.takeOut(place)
'
r "6 the reason stays when he took one out"
sub $P 'ChainLink(paper.paper.title, mark?.let(paper.paper.lines::getOrNull) ?: paper.paper.words)' 'ChainLink(paper.paper.title, paper.paper.words)'
r "7 the slip shows another line than the marked one"
sub $P '            around.senses.land()
' ''
r "8 a proof lands without a touch"
sub ChainRow.kt 'reason.takeIf { parted != null && meant }' 'reason.takeIf { parted != null }'
r "9 the reason is said of a paper that is not meant"
sub ChainRow.kt 'emptyPlace(Studio.lexicon.text(EMPTY, *number), look, place)' 'emptyPlace(Studio.lexicon.text(PLACE), look, place)'
r "10 an empty place has no number"
sub $P 'if (twice != null) chain?.part(twice.first, twice.second)' 'if (twice != null) chain?.part(0, 1)'
r "11 the wrong join opens"
sub ChainRow.kt '        parted = first..second' '        parted = null'
r "12 no join opens"
sub $P '        proofs.fill(null)
' ''
r "13 old proofs stay behind an empty row"
sub $P 'state.chain = if (voices > ONE) Chain(voices) else null' 'if (voices > ONE) state.chain = Chain(voices)'
r "14 the row stays when the question is over"
