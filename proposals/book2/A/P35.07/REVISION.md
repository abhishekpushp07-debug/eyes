# P35.07 · Guard the save through replacement

Give one SeasonSlot to the session writer for the lifetime of a physical slot. Restore through
that same instance each time the host selects the slot, even after a rollback or a failed restore.
Each restore retires all earlier writers before reading. Keep the publication and explicit start
protocol in COLD.md. A host that still selects its earlier writer cannot install its old checkpoint.

The slot serializes restore and replacement. During replacement it checks the writer generation,
rereads the selected save, checks selection, revision, active journal and complete records including
raw replay, and checks the selected writer again before installation. A conflict or lost acknowledgement
leaves SeasonFlow uncertain. Contain the failure at the session boundary, reconcile the actual file,
then restore a fresh writer. Never retry that tap or substitute a backup during comparison.

The host must serialize profile changes and all other file writers with these calls. Supply a trusted
current read and synchronous whole-checkpoint installation. Do not dispatch callbacks or suspend inside
storage. Keep opening pure. The monitor covers one shared instance in one JVM. Other slot instances,
processes and out-of-band file writers require an external storage transaction.

## Reproduce

Run Bash here. Set BASE to an absolute checkout with A proposals at
dcf35ee8ab176c79344b4c4f4f901d785b99c16d and technical sources at
5318a2bce38e7d2a08aaed51390d89613e977155. Use JDK 21, an absolute scratch directory RUN and
the existing LIB with Kotlin compiler and runtime 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3.

```bash
set -euo pipefail
src="$PWD"
boundary="$BASE/proposals/book2/A/P35.07/BOUNDARY.md"
sha256sum REVISION.md revision/src/main/kotlin/studio/engine/session/*.kt revision/src/test/kotlin/studio/engine/*.kt
mkdir -p "$RUN"
cd "$RUN"
source <(awk '/^```bash/{go=1;next} /^sha256sum BOUNDARY/{exit} go' "$boundary" |
    sed 's@ boundary/src/@ "$f"/boundary/src/@g')
e="$BASE/engine/src/main/kotlin/studio/engine"
atomic="$e/save/AtomicStore.kt"
sed -n -e '/^package /p' -e '/^import studio.engine.session.FileSpace/p' -e '/^import java.io.IOException/p' \
    -e '/^public class AtomicFile(/,/^}/p' "$atomic" > "$out/AtomicFile.kt"
sources+=("$e/session/FileSpace.kt" "$out/AtomicFile.kt" "$f"/cold/src/main/kotlin/studio/engine/session/*.kt
          "$f"/cold/src/test/kotlin/studio/engine/*.kt)
sha256sum "$boundary" "$atomic" "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt "$ir/Interaction.kt" \
    "$f/fixture/World.kt"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" "$src"/revision/src/{main,test}/kotlin -d "$out/test.jar"
run=("${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.engine.SeasonSlotTest
"${run[@]}" studio.engine.BetweenEpisodesTest studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

The tests use the pinned FileSpace and AtomicFile with local files, forced temporary writes and
atomic renames. An 18-byte test record encodes selection, revision, a fixed mini history and phase.
The fixtures and constructor extracts in BOUNDARY.md remain in use. Production SaveFile, codec,
recovery, VM provenance, Android and device behavior, full campaign and durability remain open.
Preserve CAST-01, LOG_ROW, level zero and 2D fallback. No gate or ledger change.
