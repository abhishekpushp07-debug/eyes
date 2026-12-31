# P48.21 · The opening film, played and skipped

Isolated JVM transitions. From a checkpoint with JDK 17+, existing Kotlin 2.5.0 and
JUnit 4.13.2 jars and a fresh scratch path, run

```sh
bash K/P48.21/run.sh lib build-film-gate
```

In a checkout use proposals/book2/K. Keep one FilmGate.Host per title on the UI thread.
After comfort and while preloading episode one, construct Host(title, saved) with the
trusted title ID and its latest FilmSave, or null on first use. Call open(film), supplying
the current call and background interruptions. Pass null for absent or unverified media.
Build FilmEdition from the same verified installation and P48.20 OpeningFilm. Use a
nonblank version that changes whenever any movie or text bytes change, the exact movie,
words and description IDs, and the verified local duration in milliseconds.

Persist the complete result of owner.save(gate) in view storage before playback, after
position changes, on close and after takeExit(). Discard a null result from a retired or
foreign gate. Never reconstruct a live owner. A fresh owner refuses another title's record.
A matching interrupted visit offers a choice once both blockers clear. A changed edition,
ID or duration closes the visit without playing the replacement. Loss of the file has the
same effect. A pending automatic visit begins the episode. A pending replay returns to the
title. An already delivered record emits nothing.

Set replayRequested only for an explicit replay from the title after delivery. This works
directly from a delivered save. It starts at zero even after a replacement. A repeated
ordinary open on this owner returns null. Route a later ordinary title entry outside the
film once its visit is settled. Skip and Back close with one press while visible. Keep
words on even at zero volume. Never route a film event to the VM.

Bind callbacks to the returned gate. For same-process replacement call replaceFilm() on
the owner with that gate's latest checkpoint() object and current FilmEdition, or null
if missing. A save refreshes the checkpoint too. Use its visit if still current.
Pass current interruptions or the owner carries them forward. An outdated or foreign checkpoint,
including an equal copy, returns null and leaves the current gate in charge. Refresh
the checkpoint after position, interruption, resume, close or delivery changes.
A successful restore retires the former gate and its callbacks. InProgress offers
a choice after both interruptions clear. Closed keeps its pending destination even
if the file disappears. A checkpoint after takeExit() records delivery.

If reading the supplied interruption set starts or restores another visit, the
outer request returns null and leaves that visit in charge. A callback that
delivers a pending exit while restoring invalidates the checkpoint too. Bind
delayed callbacks to the original gate and serialize calls on the UI thread.

The duration-only Host(FilmView), begin and restore stay available for isolated
transitions and the P48.22 fixture. They cannot recover a saved visit across editions.
A title-bound owner refuses these duration-only calls. Standalone gate constructors
cannot coordinate instances. The storage owner must supply a fresh, authentic record,
a stable edition and one live owner. This draft has no disk store or navigation receipt.
A stale record, or a crash between saving and navigating, can still repeat or lose an exit.

The four-run test sends the observed exits to a synthetic episode counter and one-byte
journal. It compares those bytes and the hash of the counter. It does not exercise engine
state or real persistence. Check actual journal and world parity,
preloading, real decoder events, focus and sizing, captions,
volume, call routing, Android UI and SHOT separately. No assets, playback or device work.

Keep P48.04/.20, P10.11, P13.06/.10, P28.21, P35.07, P40.12, CAST-01, LOG_ROW, level 0,
2D, P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42 reviews,
P42.25 GO and P50 owner GO open. No ledger or formal acceptance.
