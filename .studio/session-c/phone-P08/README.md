# P15 replay, P16 routing and B08 interactions

Private checks for an integrated Session C revision containing B08.25, the seed/proof changes and the restored badge correction. The measured source was C d92233d plus B 8a6acfd and those pending integration changes. The unmerged C revision alone cannot run these checks. Source preparation was verified against the published integration commit 5c2aa37f0038991fda96c71a6e2841a7cb9d625d.

From this directory, with the integrated revision checked out, run

```sh
source /workspace/tooling/env
./run /workspace/session-c --revision 5c2aa37f0038991fda96c71a6e2841a7cb9d625d
```

Use `--repo PATH` for a different integrated local checkout. The session folder supplies `session.py` and its private inputs. The runner creates a temporary local clone, checks out the selected commit, restores inputs there and installs six temporary Kotlin files. Add `--prepare-only` to stop before Gradle. Gradle defaults to offline mode, uses the shared build lock, runs `:compileTitles` and selects only the five test classes in `cases.tsv`. Use `--allow-downloads` for a cold cache.

All 16 selected cases passed on the measured source, with no skips. The runner verifies counts and prints only class names and counts. It discards its temporary clone and leaves the input checkout alone.

- Authored episodes exercise real tool attempts, retries, proof hints, control events and reminder pills. The probe selects revealed incoming text and handles reminder pills separately.
- Small controlled instruction sequences over real compiled definitions check timeout, closure, two replies on one step, queue deadlines, pressed lock targets and source routing after the active thread changes.
- Restored badge checks cover repeated snapshots, duplicate sequence IDs, history and read marks. A debug-only bridge exercises shell save/restore, chat focus, the unread divider and the 299/300 ms dwell boundary.
- Disclosure timing and read marks are supplied in memory. Replay checks retain notification state. No durable read store, live director, OS alerts, hardware cues or screenshot claims are implied.
