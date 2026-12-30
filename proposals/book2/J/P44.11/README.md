# P44.11 · Welcome back

This draft handles the two title-page actions before first open. One serialized
host owns a visit. Retire any old view before looking up a cloud offer. Ignore
a returned lookup if the visit, selected title, local slot or profile changed.
For an empty local slot and a nonempty offer, pass its episode, fraction and
write time to `present`. Format those three facts in a single localized line.
Show `writtenAtEpochMs` as last played only with proof it records the last
local play time. A later upload timestamp cannot substitute. If provenance is
unknown, leave that wording and the associated UI check open.
Reject invalid metadata and use the title's episode range when it is known.
A device backup counts as local progress.

Bind `current` to the original visit, empty local revision, closed session and
exact `offer.isCurrent()`. Once an identity expires it cannot become current
again. Call `leave` and cancel pending work on departure or replacement. Bind
`inspect` to P44.06 `inspectOffer` on that same title and offer, forwarding the
supplied selection check. An interrupted result cannot retire a newer view.
Each button consumes both actions before querying the host.

With P44.09, supply Welcome.current, Welcome.retire, Welcome.claim and
Welcome.accept from one lookup. Pass `claim` by name before the final
inspection lambda. The default applies only to a fresh, unshared observation.
A duplicate claim returns null before disturbing either view. Once selection
fails during review, a later equal account or empty slot cannot restore it.
If an observation throws during inspection, dismiss that exact sheet
before propagating the failure. An inspector that catches the failure
cannot revive the old result or invalidate a replacement.
The host records its visit before calling claim. A replacement or departure
during claim, validation or disposal invalidates the attempt, even if the
host ends up empty again. Only the rejected attempt's own successful claim
is retired.
Pass the retirement callback as
`retire` and use the selected check inside `inspect`. Retirement is
synchronous, idempotent and scoped to that lookup. It runs after the
last validation or when the sheet is dismissed, replaced or rejected.
An action also checks its visit after disposal. If retirement opens a new
sheet or leaves the host, discard the old review and deny the old request
to start again. The successor keeps its own actions and Back handler.
Use Sheet.dismiss for a captured Back handler and leave for host exit.
A stale callback cannot dismiss a later sheet. Use a fresh lookup on
return, even when the profile label and summary still look identical.
The default empty callback is for observations with no host disposal.

- `review()` requests a read-only download and replay. A matched report is
  evidence about that observation only. Show an update message for a newer
  format. Keep pending, refused and retired results separate. No result here
  authorizes installation.
- `startAgain()` returns a one-use local request. It runs no transfer. The
  writer still owes a final empty-slot and selection check, a fresh lineage
  and preservation of the remote save. Subsequent sync must compare the two
  histories and obtain an explicit choice before replacing either copy.

## Reproduction

Use the JDK and JARS from P44.04 with the pinned checkout at
`5318a2bce38e7d2a08aaed51390d89613e977155`. From this directory run

```bash
export KERNEL="$CHECKOUT/kernel/src/main/kotlin/studio/kernel"
export CODEC="$CHECKOUT/engine/src/main/kotlin/studio/engine/save/SaveCodec.kt"
JARS=/absolute/path/to/jars bash check.sh
```

Sixteen JVM methods exercise the presentation with adjacent P44.02, .04 and .06.
The read-only tests use the same synthetic payload and replay, a no-op test
quarantine and two in-memory phones. Keep cross-module scenarios in a separate
app harness. The hub main source imports no services. These tests cannot
establish durable quarantine, real replay or a matching world hash.

P44.05, .06 and .10 are drafts. Keep actual lineage, pack fetching, consent
and title-page wiring, verified installation, session safety, conflict choice,
localization, rendering and SHOT open. No platform account or device is used.
