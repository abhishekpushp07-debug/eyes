# P27.15 · Things that arrive while it runs

Isolated recorder adapter for a single retained P27.12 live take. Keep selector,
director and banner delivery on one serial writer. Require pure current reads.
Bind appendMarker to the exact P27.05 selector and take handle. Use the director's
original reveal sequence and compiled offset, including ties. Never renumber a
retry. Refresh the current frame synchronously on commit. Keep the same authorized
line, active interval and caption scroll anchor. A notice is a text-free marker.
Route its context to the existing shell banner without changing focus or speech.
If delivery is uncertain, hold for independent reconciliation before continuing.

Check canStartLine with current focus before starting the next line. A notice never
enters that wait. Supply null focus while paused. Refresh the frame on navigation
and sample the same LiveRecording.timeMs for P27.14 and the recorder. Exclude app
pauses. The counter can advance only within an authorized interval. Hold at the
endpoint until the writer supplies another. Never derive a future line from a timer.

Run from the packet root with JDK 21 and the existing pinned jars.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P27.15/verify.sh
```

Four synthetic cases compile internal selector, director, shell and caption APIs in
one JVM module with ID and pacing doubles. A notice followed by speech demonstrates
ordering only. Actual Episode 2 lines 75–76, the document, real focus and banner
hosts, clock endpoints and rendered caption anchoring remain unverified. Preserve
P27.12, P27.14, P15.04, P09.17, P25.25, Book 1 owner GO, approved immutable P26.01,
later holds, CAST-01, LOG_ROW and the 2D fallback. No formal pass or ledger entry.
