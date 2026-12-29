# P48.21 · The opening film, played and skipped

Isolated JVM transitions. From a checkpoint with JDK 17+, existing Kotlin 2.5.0 and
JUnit 4.13.2 jars and a fresh scratch path, run

```sh
bash K/P48.21/run.sh lib build-film-gate
```

In a checkout use proposals/book2/K. Start one FilmGate per visit after comfort while
loading episode one. Supply the current call and background states and the verified local
duration in milliseconds, or null if absent. Keep FilmView per title in view storage.
For a fresh visit construct FilmGate from that view, with replayRequested set only for
an explicit replay. Save InProgress before playback and checkpoint position. Skip and
Back close with one press while visible. Keep words on even at zero volume. A missing
file also consumes the automatic visit. Never route a film event to the VM.

To resume the same visit, supply its latest checkpoint() as FilmVisit and the current
interruptions. InProgress offers an explicit choice after both interruptions clear.
Closed retains the pending destination even when the file has disappeared. Saving
only FilmView.Closed loses a replay's return to the title and permits repeat delivery.
The checkpoint after takeExit() records that the exit has been consumed. A new visit
still uses the title view and can begin the episode or request another replay.

The four-run test sends the observed exits to a synthetic episode counter and one-byte
journal. It compares those bytes and the hash of the counter. It does not exercise engine
state or real persistence. The host must bind checkpoints to a title and visit, exclude
stale snapshots and coordinate saving the delivery state with navigation. A crash
between those operations can still repeat or lose an exit. Check actual journal and
world parity, preloading, visit-bound decoder events, focus and sizing, captions,
volume, call routing, Android UI and SHOT separately. No assets, playback or device work.

Keep P48.04/.20, P10.11, P13.06/.10, P28.21, P35.07, P40.12, CAST-01, LOG_ROW, level 0,
2D, P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42 reviews,
P42.25 GO and P50 owner GO open. No ledger or formal acceptance.
