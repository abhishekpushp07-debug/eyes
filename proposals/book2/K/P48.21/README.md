# P48.21 · The opening film, played and skipped

Isolated JVM transitions. From a checkpoint with JDK 17+, existing Kotlin 2.5.0 and
JUnit 4.13.2 jars and a fresh scratch path, run

```sh
bash K/P48.21/run.sh lib build-film-gate
```

In a checkout use proposals/book2/K. Start one FilmGate per visit after comfort while
loading episode one. Supply the current call and background states and the verified local
duration in milliseconds, or null if absent. Keep FilmView per title in view storage.
Save InProgress before playback and checkpoint position. On restore, wait for an explicit
choice. Both interruptions must clear first. Skip and Back close with one press while
visible. Keep words on even at zero volume. Save Closed before consuming takeExit once.
A missing file also consumes the automatic visit. Explicit title-page replay returns
to the title, including after restoring in the middle. Never route a film event to the VM.

The four-run test sends the observed exits to a synthetic episode counter and one-byte
journal. It compares those bytes and the hash of the counter. It does not exercise engine
state or real persistence. Check actual journal and world parity, exactly-once navigation
across process death, preloading, visit-bound decoder events, focus and sizing, captions,
volume, call routing, Android UI and SHOT separately. No assets, playback or device work.

Keep P48.04/.20, P10.11, P13.06/.10, P28.21, P35.07, P40.12, CAST-01, LOG_ROW, level 0,
2D, P25.25, owner GO, approved immutable P26.01, P26.25, independent P35/P42 reviews,
P42.25 GO and P50 owner GO open. No ledger or formal acceptance.
