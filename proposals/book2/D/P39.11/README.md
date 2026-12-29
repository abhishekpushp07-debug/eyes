# P39.11 · Waiting on the title page

Isolated JVM proposal. The serial title writer supplies a current P39.10 Visit from a fresh
P39.02 query, including on tap. Retain its identity only while the inputs stay unchanged.
Replace it on navigation, selection, access, pack, format, zone or policy changes and on
every restore. Retire identities permanently. Return null on uncertainty. Reading current
must be synchronous and non-reentrant. Only Waiting gets a formatted arrival or OpenNow.
Pass every other non-null access object unchanged to the renderer, including Unavailable.
J1's P43.11 must distinguish NeedsDownload, Downloading, WaitingForWifi, NeedsConfirmation,
StorageFull, NotReleased and NeedsAppUpdate. Preserve the supplied bytes or progress.
A missing pack, installation, notification or Ready display never starts an episode.

Observe on entry, relevant changes and at the adjusted access deadline. Pass the device's
day and time formatter. The waiting display carries the deadline and reason in access.
Render the time once and keep the separate read-only phone action available. Notification
status does not affect the row. No polling, permission prompt or automatic opening.
A null display holds all row actions until the writer issues a fresh visit.

Bind the free OpenNow action to the exact Display. The callback receives the matching Visit
once, before any possible re-entry. Recheck the handover, target and independently authorized
occurrence on the writer before applying P39.05. Only that owner may clear the gate and spend
a release. Keep it beyond rollback of both copies. Never reconstruct it from the row or
a save. Reconcile an uncertain dispatch before issuing another action.

P39.02, P39.10 and P35.06 remain integration dependencies. The actual writer, durable authority,
device formatting, clock scheduling, phone navigation, screen reader labels and waiting/ready
SHOTs remain open. No Android, device, ledger, acceptance or release evidence. Keep CAST-01,
LOG_ROW, 2D fallback, Book 1 GO, P25.25, immutable approved P26.01 book2-start and P35.25 GO.

Run here with Bash, JDK 21 and LIB pointing to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.
The nine isolated methods use P39.02 alone. Check the extended service API separately.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compiler=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m
          -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -cp "${cp%:}" -d "$out/services" ../P39.02/services/core/src/main
"${compiler[@]}" -cp "$out/services:${cp%:}" -d "$out/choice" ../P39.10/ui/hub/src/main
"${compiler[@]}" -cp "$out/choice:$out/services:${cp%:}" -d "$out/row" ui/hub/src
java -cp "$out/row:$out/choice:$out/services:$cp" org.junit.runner.JUnitCore studio.ui.hub.WaitingRowTest
```

## Optional handover and delivery binding

The separate `delivery/src` source set asks J P43.07 for the current answer, ignoring
any cached access on the page. Keep one `deliveryRow` per exact title-page Visit and
SelectionDelivery pair. The writer's synchronous, non-reentrant `current(page)`
returns that object only while this same page is visible and the full checkpoint,
pack, policy, adjusted gate and independent occurrence receipt remain current.
Replace both identities permanently on restore or change. On uncertainty return null.
A terminal engine stop supplies no playable key, even if the catalogue retains a target.
Refresh at the deadline and after clock changes. The host applies P39.04 and P39.05
before publishing a new observation, including after a clock rollback.

Only a waiting row can send its exact selection to the writer. The writer must still
recheck the session and receipt, clear the gate, requery engine and delivery eligibility,
and spend the independent release before starting. Notification spending is separate.
The two-copy lost-reply test uses an in-memory journal. No disk, process, platform,
real game or launch proof. All preceding holds and pending SHOT checks still apply.

Run `bash check-delivery.sh` here with LIB as above and absolute paths as follows.

- A20 and A21 point to A's P35.07 at 4541de3fb179e2e86484c1376abeb5a4351cd2db
  and 1cf92e9a907fb828cc7dd5709eec35ccd75275c8 respectively. A31 contains both
  under notes/dispatch-A20/A1/P35.07 and notes/dispatch-A21/A1/P35.07.
- FACTS is A20 P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt.
- KERNEL is kernel/src/main/kotlin/studio/kernel at 5318a2bce38e7d2a08aaed51390d89613e977155.
- J is notes/J41/proposals/book2/J from the J41 packet, supplying P43.02 and P43.07.
  The same five input blobs are in proposals/book2/J at 0e3e089d964ee528d8e0294f3ecd77f8d3d278d3.

Engine, services, hub and tests compile separately. As in P39.02, only the temporary
A20 fixture exposes EpisodeKey publicly. A21's synthetic handover producer runs the
proposed SeasonFlow. The test module alone also builds P39.05 for the writer fixture.
Nine existing row checks and four delivery checks run together.
