# P35.21 · Committed journal checks

This test helper counts one selected episode's observed journal only after its complete contents agree
with the compacted result. The eleven JVM tests use plain values, StateFlow and the pinned kernel types.
They do not run a player, the save codec or SeasonUiTest.

## Smallest failure

Observe one entry on playback 7. Let the ending frame report two committed entries after the second
appears only in the compacted write. Closing now must report `Incomplete final journal`. There is no
evidence for the second kind. With a complete observation of three entries, two of one kind and one of
another, the control returns exactly those counts once. Repeated observations add nothing.

A second failure keeps the count and playback fixed and switches the selected stream. A foreign first
observation must fail before reading the primary. A stale callback on an unchanged live playback is
rejected separately so a valid callback can still complete it.

## Nested callbacks

During the last playback check, call finish again once from the playback callback. The stream, frame,
playback and one-entry primary stay unchanged. The original helper returned the same counts twice.
An observation at this point could also accept a second kind and then overwrite it with the first.

Only one observe or finish call can run per journal. Nested calls fail before the primary read.
An owner may catch the error and complete the outer call. An uncaught error releases the guard so a
valid owner can retry. Existing revocation and closure rules still apply. Keep a single serialized owner.
The guard addresses synchronous callbacks only.

## Reproduce

Use Bash here with absolute paths in `TECH`, `LIB` and `RUN`. Set `TECH` to a read-only checkout of
`5318a2bce38e7d2a08aaed51390d89613e977155`, `LIB` to a directory containing only the nine verified JARs
below, and `RUN` to writable scratch. The compiler runs on Java 21 and targets JVM 17.

```bash
set -euo pipefail
: "${TECH:?}" "${LIB:?}" "${RUN:?}"
kernel="$TECH/kernel/src/main/kotlin/studio/kernel"
src=app/src/test/kotlin/studio/app
(cd "$kernel" && sha256sum --quiet -c -) <<'KERNEL'
52505351318c192ed77c73275c7f56d11299fec9f12d6df216f5849c95b1a691  Hash.kt
919e47b54ee2cb934d3adead1c24ec99682d3c186c9c78d50e2471145748fe4b  Ids.kt
7fac6f2cea8decf7ae6848251f360b58755e479e63323e0d1fbaff1eb9dc91a7  Outcome.kt
99fea44febe540ad564fb0349f22781b38785b2964006164ba3611f74d9feb21  Problem.kt
c3ae4de84cbc7df5240c337ac0d1f077a4ecf6812c35ccc200489aac8e0d45b4  SourceRef.kt
KERNEL
(cd "$LIB" && sha256sum --quiet -c -) <<'JARS'
ace2a10dc8e2d5fd34925ecac03e4988b2c0f851650c94b8cef49ba1bd111478  annotations-13.0.jar
66fdef91e9739348df7a096aa384a5685f4e875584cce89386a7a47251c4d8e9  hamcrest-core-1.3.jar
8e495b634469d64fb8acfa3495a065cbacc8a0fff55ce1e31007be4c16dc57d3  junit-4.13.2.jar
16f389272d6bfd2a02dde9b2f5b99048de8a55ffa03877accb45ec46fba15b81  kotlin-compiler-embeddable-2.5.0.jar
3277ac102ae17aad10a55abec75ff5696c8d109790396434b496e75087854203  kotlin-reflect-1.6.10.jar
6163cdd7e635d01bf9f0329f9b4e7f67bb46454497c235e82d129fee470183a7  kotlin-stdlib-2.5.0.jar
6d174b485a4077f5f913fbd4d2ec5ac4db24dfc59cf9c79f4f063736c31bb569  kotlin-test-2.5.0.jar
a9615fe1546055b04be80691b49aa54e865c24deb99dd0e0b8731a82006774cc  kotlin-test-junit-2.5.0.jar
d1d75aa01dffbb4d1c520e67e4c4e7f5f6174718e7cb4632412503f2f0e604fa  kotlinx-coroutines-core-jvm-1.11.0.jar
JARS
jars=("$LIB"/*.jar)
test "${#jars[@]}" -eq 9
cp=$(IFS=:; echo "${jars[*]}")
out=$(mktemp -d "$RUN/journal.XXXXXX")
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC
     -Xmx248m -Djava.io.tmpdir="$out" -Duser.home="$out")
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -jvm-target 17 -no-stdlib -no-reflect -cp "$cp" -d "$out/classes" \
    "$kernel"/{Ids,Hash,Outcome,Problem,SourceRef}.kt "$src"/SelectedJournal{,Test,ReentryTest}.kt
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.app.SelectedJournal{Test,ReentryTest}
```

Expect `OK (11 tests)`.

## What the caller must establish

* Use one serialized owner and a stable state stream per session. Bind the primary read to the selected
  host, title and slot before any observation. Never take an arbitrary save from a callback or silently
  use a backup. A consistently foreign primary and foreign ending can agree with each other.
* Supply the exact live frame, its committed count, and a validated source including an independently
  expected seed. Check episode, healthy save state, terminal status and result position at the host.
  A replacement seen during a read revokes the episode. An unobserved switch away and back needs
  separate host evidence.
* Supply immutable decoded observations, canonical journal bytes and the saved terminal journal hash.
  The engine's FNV-1a checksum checks consistency only. It cannot identify the owner.
* If compaction overtakes observation, record the missing evidence. A complete route requires a trusted
  observation of the last accepted journal before compaction. These checks establish neither manual
  actions nor UI coverage, fallback counts, world hashes or a completed season.
