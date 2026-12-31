# P33.07 · Resolve stream events on each lowering

Run here with Python 3, GNU patch, Bash, Java 21 and the isolated Kotlin
2.5.0 and JUnit classpath listed in [the quote checks](../quotes/README.md).
Use a technical checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`.
Keep the sibling P33.06 files and parent P33.07 binder and host helper.

```sh
bash check.sh "$TECH" "$LIB" --legacy
bash check.sh "$TECH" "$LIB"
```

The first run is a deliberate failing control. It calls the existing
index-taking binder with positions from a previously valid lowering.
Inserting another notice and caption with identical displayed text moves
the requested pair from 1 and 3 to 5 and 7. All six cues still bind
successfully to the earlier pair if the caller reuses those old positions.
The second run resolves the original selectors again. All three tests must
pass, including the empty report for the path through only the earlier pair.

Use `bindResolvedStream` with event selectors, the binding reference and one
current episode's Anchors, grammar, apps, words, ops and OpSourceMap. Call it
after every lowering. Supply `event("08:02 · Frame")` to distinguish equal
bodies by their authored prefix. Identical full events stay ambiguous.
The adapter retains compiler lookup diagnostics and rejects a missing or
inconsistent emission. It verifies the active context and skips Enter on
the same source before binding the payload. It also checks every event’s source kind,
clock and content, including unselected scene changes, then calls the existing typed binder. Other adapter
errors are reported as BIND_INVALID with the specific failure in the
message until the host has stream diagnostic codes.

## Scope

The runner verifies 17 parent and 11 additional technical inputs and the
26 generated Kotlin files. It uses the original AST, TimeResolver, anchor
lookup and source-map declarations, plus an event-only slice of Lowering.
The runner supplies AST items and contexts and substitutes a small tree
containing the corresponding maps. It excludes choices, the initial clock
calculation and forwarded counts. Default grammar uses the parent patch.
Only the synthetic host constructor accepts items, times and contexts.

This covers event anchors on a straight path. Use ops and refs from the
same current lowering. Structural checks cannot certify where an arbitrary
pair came from. Redundant Enter is rejected on straight paths. When the
AST contains a branch, a context reset can legitimately require another
Enter, so that check is relaxed. Mixed item and branch lowering are outside
the proof. No production caller is connected here.
Full context inference, other item anchors
including non-event effects and ends, post-lowering direction edits, TOML
intake, custom grammar, pack and session wiring and authored checks remain
open. A successful isolated test gives no integration or release status.
