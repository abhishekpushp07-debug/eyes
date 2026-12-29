# P48.21 · The opening film, played and skipped

Isolated JVM transitions. From a checkpoint with JDK 17+, existing Kotlin 2.5.0 and
JUnit 4.13.2 jars and a fresh scratch path, run

```sh
bash K/P48.21/run.sh lib build-film-gate
```

In a checkout use proposals/book2/K. Keep one FilmGate.Host per title on the UI thread.
Initialize it from the title's FilmView in view storage. After comfort, call begin()
while loading episode one. Supply the current call and background states and the verified
local duration in milliseconds, or null if absent. Set replayRequested only for an
explicit replay from Closed. The owner refuses a replay from New or InProgress.
Reopen InProgress with begin() and its saved replay flag will choose the exit.
The owner refuses a new visit until the current one delivers its exit.
Save InProgress before playback and checkpoint position. Skip and Back close with one
press while visible. Keep words on even at zero volume. A missing file consumes the
automatic visit. Never route a film event to the VM.

Bind callbacks to the returned gate. For a same-process replacement call restore() on
the owner with that gate's latest checkpoint() object and current duration. Pass current
interruptions or the owner carries them forward. An outdated or foreign checkpoint,
including an equal copy, returns null and leaves the current gate in charge. Refresh
the checkpoint after position, interruption, resume, close or delivery changes.
A successful restore retires the former gate and its callbacks. InProgress offers
a choice after both interruptions clear. Closed keeps its pending destination even
if the file disappears. A checkpoint after takeExit() records delivery.

If reading the supplied interruption set starts or restores another visit, the
outer request returns null and leaves that visit in charge. A callback that
delivers a pending exit while restoring invalidates the checkpoint too. Bind
delayed callbacks to the original gate and serialize calls on the UI thread.

The owner uses object identity in memory. Standalone FilmGate constructors model
individual transitions and do not coordinate different instances. Never reconstruct
a host from an untrusted old snapshot to resume a live visit. Durable recovery needs
a title and visit identity, freshness check and delivery coordinated with navigation.
Saving only FilmView.Closed loses a replay's return to the title. A crash between
saving and navigating can still repeat or lose an exit.

The four-run test sends the observed exits to a synthetic episode counter and one-byte
journal. It compares those bytes and the hash of the counter. It does not exercise engine
state or real persistence. Check actual journal and world parity,
preloading, real decoder events, focus and sizing, captions,
volume, call routing, Android UI and SHOT separately. No assets, playback or device work.

Keep P48.04/.20, P10.11, P13.06/.10, P28.21, P35.07, P40.12, CAST-01, LOG_ROW, level 0,
2D, P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42 reviews,
P42.25 GO and P50 owner GO open. No ledger or formal acceptance.
