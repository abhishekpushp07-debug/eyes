# P49.08 · Hot reload

Run `bash K/P49.08/run.sh lib build-reload` from the checkpoint root or
`bash proposals/book2/K/P49.08/run.sh lib build-reload` from the checkout root.
Use a fresh output path, JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars.
The rehearsal code is in app/src/debug instead of shared main. Wire the test only in debug.

Call changed under one session writer with the exact accepted P49.07 occurrence. Select
before any reads. Consume only immutable checked bytes, retire the occurrence on any
change or disappearance and never reuse it. An identical reinstall needs a fresh selection.
The loader, start, each replay step and finished history use the same installation.
Recheck selection after each read, including a null reply or a throw, so that the
owner observes a changed plan before a later restoration. A throwing read gets one
selection check, then its failure propagates. If both fail, keep the other failure
suppressed unless both are the same instance. A non-IO selection failure takes
precedence over a read IOException so the owner cannot swallow cancellation.
A failed selection check is never retried here. It cannot prove a plan change.
Keep the last good redraw and pending attempt. A consumed marker stays spent.
Recovery requires the independent decision for that exact attempt and a fresh save.

A rejected input on a changed structure still keeps the fitting prefix if the selection
is live. Apply a returned redraw immediately under that same selection. On null keep
the last good display.
A marker grants no save or dispatch authority. Keep independent recovery and receiver decisions separate.

Keep the reader's row lists stable throughout the call. The final frame copies its rows
before mapping the cursor so the reader can reuse its buffer after return. This includes
hidden rows and a restart or partial replay. A lost row read follows the same selection
check as a lost replay reply. Keep returned lists read-only. Generic worlds, journal
inputs and finished history must stay immutable for the lifetime of each redraw.
Keep the retained journal and cursor readable during replay. Read the journal once,
stopping at the first rejected input. Retain only the entries accepted by that replay.
Check selection on a lost retained read before the host can restore the reader.
A withdrawn occurrence stays retired even if the same bytes reappear. Loss alone
does not retire an unchanged selection or authorize a retry of a consumed marker.
If output is draining, retain the last good display and the complete pending redraw
separately. Recheck the exact installation after terminal and drain before applying it.
Supply the full title, season and episode key.
Start from the saved carry and seed. Each trial is pure, returning null for an input rejection.
Check the exact prompt occurrence and outcome including attempts. Provide a mapped frame
at the next input boundary and a unique stable occurrence per row, independent of sequence
numbers. A deleted cursor on structural change falls back to the replay boundary. A matching
header with a failed replay or changed world hash withholds the redraw. Refresh finished
views separately per P35.08, using full fits, prior fits or closed stubs without changing
stored results. Keep any proposed cache changes private until the redraw is accepted.

Synthetic JVM only. The debug fitting prefix does not change P10.09 release restart policy.
Actual pack validation, engine replay, saved director and bookmark queues, history cache,
source maps, actor wiring, Android variant exclusion and device latency remain open.
Retain P49.07, P10.09, P35.08, P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO,
CAST-01 and 2D fallback. No formal acceptance.
