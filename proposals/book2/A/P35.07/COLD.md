# P35.07 · Start from the save that supplied the hub row

Use BetweenEpisodes.restore on an authenticated checkpoint between episodes. Call observe under
the session writer. Both selectors must return the current SeasonBoundary instance. Give each restore
a fresh writer, even for the same save. Observe returns null while an episode is active or if the
selection changes during pack lookup. Only the closed EpisodeHandover value belongs in the hub.

Keep the publication with the displayed row. On withdrawal, replacement, pack change or rollback,
call retire and discard the publication. On an authorized tap, pass the current writer to start.
Every attempt consumes that publication. Only an available row can start, and SeasonBoundary
checks the exact checkpoint and pack again. Keep opening pure. A selection change during either
pack check or opening aborts before the replacement callback and retires that writer. The selector
must read the current writer directly without reentering its checkpoint. Serialize selection through
replacement. Atomically compare the selected profile and save revision against the prior checkpoint
before writing. Throw on conflict or uncertain writes and reconcile before restoring a fresh writer.
The host still owns entitlement, waiting policy and duplicate requests.

## Reproduce

Run Bash from this P35.07 proposal. Use absolute BASE for the repository with A proposals at
471b34d44ba8a6b98281122855f1e12e3c622f10 and technical sources at
5318a2bce38e7d2a08aaed51390d89613e977155. Set RUN to an absolute writable scratch directory.
Use JDK 21 and absolute LIB with the existing Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and
Hamcrest Core 1.3. Reuse BOUNDARY.md through the source list with its paths resolved against BASE.

```bash
set -euo pipefail
src="$PWD"
boundary="$BASE/proposals/book2/A/P35.07/BOUNDARY.md"
sha256sum COLD.md cold/src/main/kotlin/studio/engine/session/*.kt cold/src/test/kotlin/studio/engine/*.kt "$boundary"
mkdir -p "$RUN"
cd "$RUN"
source <(awk '/^```bash/{go=1;next} /^sha256sum BOUNDARY/{exit} go' "$boundary" |
    sed 's@ boundary/src/@ "$f"/boundary/src/@g')
sha256sum "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt "$ir/Interaction.kt" "$f/fixture/World.kt"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" "$src"/cold/src/{main,test}/kotlin -d "$out/test.jar"
run=("${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.engine.BetweenEpisodesTest
"${run[@]}" studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

## Evidence limits

A child JVM writes both files from the second finish callback and exits before the parent reads.
In the synthetic mini, choice 0 removes c from room and choice 1 exposes ordinary activity. Both
roads have the same episode 2 result and replay, selection, revision and hub key. The test adapter
stores the changing fields, checks fixed defaults and compares decoded membership with the episode
1 reveal. Only the test adapter knows those codes. It rejects a swapped final membership or truncation.

This uses the actual proposal writer and facts fold with reduced World and Journal fixtures,
constructor extracts and collection aliases. The mini file omits invariant fields. Production
serialization, durability, VM provenance, host wiring, Android, device and campaign checks remain
open. Preserve CAST-01, LOG_ROW, level zero and the 2D fallback. No gate or ledger change.
