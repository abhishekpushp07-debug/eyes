# Phase 15 verification status

The episode opening, media ports and shell integration still depend on earlier work. The phase remains blocked.
Isolated control tests used synthetic data. A separate private P07 run exercised revealed Episode 1 items.

| Check | Evidence |
| --- | --- |
| Opening | 6 of 6 checkpoints passed in a private P07 probe. Production integration is open. |
| Composition | 200 placeholder rows, 100 banner arrivals, 20 badge changes, one sample shade and a burst. |
| Counter deltas | 0 row recompositions and 0 list remeasures. The sample status clock recomposed for 5 minute changes. |
| Ending | JVM timing checks enforce a 2,500 ms hold from the first visible frame. Session completion remains open. |
| Cue selection | 9 kinds across 3 situations, with device policy applied after title overrides. |
| Local module tests | 60 phone tests and 2 platform tests passed, with zero skips or failures. |
| Isolated visual review | 32 lock captures and 22 notification captures recorded and compared locally with synthetic inputs. |
| Title-backed goldens | 0 verified. Isolated renders cannot establish production visual parity. |
| Phase gate | Pending integration and the clean-clone gate. |

The [cue table](../notification-cues.md) and [vibration sheet](../haptics.md) describe the UI decisions.
The final sound and vibration adapter needs a device check.

## Phone review

- With a private local build ready at Play, run `tools/device/record-opening.sh`. Tap Play when the script starts
  recording. Keep the 30-second recording outside version control. Screen capture does not establish sound or feel.
- Judge the transition from black, time to the first notice, preview readability and the timing of the ending.
- Compare sound levels in person and complete the [five vibration marks](../../tools/device/haptics-demo.md).
- Record the build revision and verdict in the ledger after the review. No owner verdict has been received.

## P07 follow-up

The private opening probe observed 25 eligible arrivals, one lock notification,
five banners and 19 focus suppressions. Six semantic taps drove the notice
surfaces. All 25 dwell checks passed, and the replayed world hash matched at
the accepted engine step. The step included seven more items beyond the chosen
boundary. A second probe compared 50 rendered states with 17 focus visits,
five locked steps, 37 banners and ten multi-group states. Neither run claims
the production director or device path.

## P08 integration

Three restored-badge cases passed. Latest complete snapshots replace older
ones and repeated message IDs count once. The common ordered path scans
without allocating a set of IDs. Two private routing and read probes covered
live history and negative seeds, including the 299 and 300 ms dwell boundary.
The checks used in-memory read marks. Durable storage is still pending.

## P09 integration

P15.17 is resolved. The default platform binding uses the inert notifier and the merged debug manifest contains no notification permission. Actual session tests cover the first presentation gap, six notices in three groups, focus pruning, a seven-hour recap and visible read dwell. The P10.11 save round trip remains open.

## P10 integration

Four mounted notice tests exercise the opening, persistent pill, banner swipe, empty lock and seven-hour return. The lock tap also passed through the real session navigator. Overlay styling, reference frames and persisted read marks remain outstanding.

## P11 integration

The P11.14 bot and mounted lock, banner and home controls passed six private checkpoints. Six notice taps, two home visits, two sends and two first choices yielded the same accepted inputs and final world hash as the independent engine run. Dwell advanced 32 marks. Read persistence and approved overlay references remain open.

## Additional verification after P12.25

Eighteen focused phone cases passed. Four ending cases cover the full hold, reduced motion, retained input suppression and lifecycle delivery. No cue was emitted before resume. Resuming repeatedly delivered one event for each of the two cue stages. A 2,880 ms pause did not advance the visible hold. Two Continue taps emitted one return.

Lock and shade matched through 50 deliveries and 12 mark changes. The focused banner stayed visible for ten seconds. The pill avoided a second live region. The recap boundary distinguished one, six and seven hours. Real accessibility events, haptics, the installed title owner, durable completion and final visual references remain open.
