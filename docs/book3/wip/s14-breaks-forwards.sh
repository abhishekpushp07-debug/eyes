# Breaks one rule after another in a clean worktree and runs its tests. A break that stays green is a missing test. TREE=<worktree> bash forwards
cd "${TREE:?a clean worktree}"
D=engine/src/main/kotlin/studio/engine/sitting
sub(){ python3 - "$D/$1" "$2" "$3" <<'E'
import sys
f,a,b=sys.argv[1:]; s=open(f).read(); assert s.count(a)==1,(f,s.count(a),a); open(f,'w').write(s.replace(a,b))
E
}
r(){ tools/book3/p.sh :engine:test --tests '*sitting*' --continue >/dev/null 2>&1; L=$(ls -t build/book3-logs/*.log | head -1); echo "== $1"; grep -E ' > .*FAILED|^e: |tests completed|BUILD SUCC' $L | cut -c1-170; git checkout -q -- engine; }
F=Forwards.kt
sub $F 'compareBy({ it.bubble.at }, { it.bubble.seq })' 'compareBy({ it.bubble.seq })'
r "a the order of arrival, not of writing"
sub $F 'compareBy({ it.bubble.at }, { it.bubble.seq })' 'compareBy({ it.bubble.at }, { -it.bubble.seq })'
r "b in one minute the later one is the first"
sub $F '            .filter { it.kind != ThreadKind.ARCHIVE || it.id in opened }
' ''
r "c a chat of the past counts before it is opened"
sub $F 'it.kind != ThreadKind.ARCHIVE || it.id in opened' 'it.kind != ThreadKind.ARCHIVE'
r "d a chat of the past never counts"
sub $F '.filterNot { it.bubble.isPassedOn() }' ''
r "e a forward is an original"
sub $F 'meta.forwarded || body is Body.Forward' 'meta.forwarded'
r "f only the mark in the text is a forward"
sub $F 'meta.forwarded || body is Body.Forward' 'body is Body.Forward'
r "g only the body is a forward"
sub Voices.kt 'return WORDS + message.thing()' 'return speaker(place, message.from)'
r "h without a writer it is the one who sent it"
