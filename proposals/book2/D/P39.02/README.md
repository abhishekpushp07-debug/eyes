# P39.02 · Episode eligibility

Partial JVM proposal. The engine owns the handover. `Handover` and `NoNextReason` are stand-ins for P35.07. Replace them with the approved engine types before integration. The caller supplies the trusted selection and any adjusted deadline. Reading the policy never issues a grant, writes a gate, or posts a notification. An independent occurrence record remains necessary for one-time effects after a rollback.

The public policy can be used across modules. Five existing tests cover pace, clock boundaries, terminal reasons, cleared gates and repeatability. Two new tests cover one clock sample per decision at the limits of Long and a cleared wait with a terminal handover. All inputs are synthetic. P39.01, P35.07 and P26.04 remain dependencies. The Book 1 GO, P25.25, P26.01 and P35.25 GO holds remain.

Run from this directory with Bash, JDK 21 and `LIB` set to the existing pinned Kotlin 2.5.0 and JUnit 4.13.2 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" services/core/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.services.core.AccessPolicyTest
```

## Public engine boundary

The optional `handover/src` proposal uses the P35.07 public projection. It compiles with the
services sources and keeps the original standalone test and P43.07 consumer working unchanged.
The runner builds three Kotlin modules in order, engine, services and consumer tests. No friend
access. Its temporary copy of the earlier test fixture makes only EpisodeKey public, matching
the technical reference. Journal, World and the synthetic handover producer stay in test scope.

Under the session writer, publish one immutable SelectedEpisode from a freshly confirmed engine
handover and its selection, revision, occurrence, pace and adjusted gate. The separate authority
must return that exact object from `current` only while the checkpoint, profile, installation,
policy and occurrence remain current. Retire it even on a restore with identical fields. Use
null on uncertainty or loss. A null result holds the action until fresh evidence is available.
The available key stays on the observed handover. Missing content preserves the engine's exact
target. Both hard stops stay keyless. Delivery never implies completion.

This query has no release effects. Recheck the selected key, ownership, release, complete chapter,
policy and independent durable occurrence at launch. Spend that occurrence before attempting
a start and reconcile a lost reply. Never mint an occurrence from either rollback copy.
Durable storage, the writer publication path, coordinated launch and real replay remain open.

For the boundary tests use Bash, JDK 21 and LIB as above. Use absolute paths in these variables.

- A20 points to `proposals/book2/A/P35.07` at `4541de3fb179e2e86484c1376abeb5a4351cd2db`.
- A21 points to `proposals/book2/A/P35.07` at `1cf92e9a907fb828cc7dd5709eec35ccd75275c8`.
  Its `handover/src/test/kotlin/studio/engine/EpisodeHandoverTest.kt` supplies syntheticHandovers.
- FACTS points to `proposals/book2/A/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt`
  at `4541de3fb179e2e86484c1376abeb5a4351cd2db`.
- KERNEL points to the source package containing Ids.kt, Outcome.kt, Problem.kt and SourceRef.kt
  at `5318a2bce38e7d2a08aaed51390d89613e977155`.

The seven additional synthetic tests cover all engine outcomes, the deadline, own pace,
selection replacement, invalidation during a clock sample and loss of authority.

```bash
export LIB A20 A21 FACTS KERNEL
bash check-handover.sh
```
