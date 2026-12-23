# Phase 15 verification status

The episode opening, media ports and shell integration still depend on earlier work. The phase remains blocked.
Only revealed synthetic data was used for isolated controls.

| Check | Evidence |
| --- | --- |
| Opening | 0 of 6 real checkpoints run. The comparison also requires equal world hashes. |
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
