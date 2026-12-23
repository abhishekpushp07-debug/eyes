# Phase 05 · Meaning, instructions and story checks

The Kotlin compiler matched every event, outcome segment and choice in the reference tables.
The compiler and loader accepted six Tareekh packs and two mini packs. The verifier also
rejected all nine malformed examples, including invalid jump targets and unknown senders.

## Six episodes through the check stage

The median was **124.027825 ms** against a 400 ms limit. The JVM benchmark performed
6 warmup runs and 11 timed samples, including file reads and private author
checks. The manifest and cast are loaded once. Use `./gradlew :script:compiler:benchmarkChecks`
to generate the local measurement.

| Episode | Instructions | Interactions | Pages | Verifier errors |
|---|---:|---:|---:|---:|
| 1 | 253 | 18 | 1 | 0 |
| 2 | 142 | 14 | 0 | 0 |
| 3 | 117 | 16 | 1 | 0 |
| 4 | 158 | 15 | 1 | 0 |
| 5 | 189 | 15 | 1 | 0 |
| 6 | 159 | 12 | 1 | 0 |
| **Season** | **1018** | **90** | **5** | **0** |

## Reference parity

The JVM tests compare ordered source positions and decisions against the episode tables.
The shared presentation term `reply` is now in the generic vocabulary. The source
guard still checks 82 title-specific words. Tests read long story examples from the
local pinned scripts by source coordinates.
Each row below counts the matching records. The 72 typed system lines span 29 kinds.
Another 59 lines produce 160 narration beats. There are 21 tool choices.

| Group | Kind | Expected | Matched |
|---|---|---:|---:|
| System line | `app.notice` | 4 | 4 |
| System line | `banners` | 1 | 1 |
| System line | `call.dialing` | 1 | 1 |
| System line | `call.ended` | 1 | 1 |
| System line | `call.missed` | 2 | 2 |
| System line | `card` | 7 | 7 |
| System line | `draft.deleted` | 1 | 1 |
| System line | `email` | 1 | 1 |
| System line | `group.added` | 3 | 3 |
| System line | `group.created` | 1 | 1 |
| System line | `group.joined` | 1 | 1 |
| System line | `group.left` | 1 | 1 |
| System line | `group.removed` | 5 | 5 |
| System line | `ledger.open` | 5 | 5 |
| System line | `ledger.synced` | 5 | 5 |
| System line | `location` | 7 | 7 |
| System line | `msg.delayed` | 1 | 1 |
| System line | `msg.deleted` | 1 | 1 |
| System line | `msg.media` | 6 | 6 |
| System line | `msg.private` | 1 | 1 |
| System line | `narration` | 59 | 59 |
| System line | `perm.request` | 1 | 1 |
| System line | `presence.online` | 1 | 1 |
| System line | `presence.seen` | 3 | 3 |
| System line | `recorder.off` | 1 | 1 |
| System line | `recorder.on` | 1 | 1 |
| System line | `reminder` | 5 | 5 |
| System line | `ride.update` | 2 | 2 |
| System line | `typing.start` | 2 | 2 |
| System line | `typing.stop` | 1 | 1 |
| Outcome | `narration` | 158 | 158 |
| Outcome | `narration.foreign` | 14 | 14 |
| Outcome | `say` | 173 | 173 |
| Outcome | `say.cont` | 23 | 23 |
| Outcome | `say.led` | 6 | 6 |
| Outcome | `say.me` | 22 | 22 |
| Outcome | `sys` | 11 | 11 |
| Presentation | `card` | 26 | 26 |
| Presentation | `proof` | 14 | 14 |
| Presentation | `reply` | 29 | 29 |
| Presentation | `tool:COMPARE` | 3 | 3 |
| Presentation | `tool:GHADI` | 7 | 7 |
| Presentation | `tool:JIRAH` | 3 | 3 |
| Presentation | `tool:TALAASH` | 8 | 8 |
| Resolve | `commit` | 56 | 56 |
| Resolve | `patience` | 13 | 13 |
| Resolve | `retry` | 21 | 21 |
| Say | `label` | 83 | 83 |
| Say | `none` | 168 | 168 |
| Say | `quoted` | 3 | 3 |

## Story checks

| Rule family | Expected | Passed | Failed |
|---|---:|---:|---:|
| Structure, including pin uniqueness | 68 | 68 | 0 |
| Title rules | 26 | 26 | 0 |
| Clue ledger | 41 | 41 | 0 |
| Character guards | 15 | 15 | 0 |
| All Kotlin results | 150 | 150 | 0 |
| Distinct original check lines mapped | 149 | 149 | 0 |

The extra result records the episode 2 reminder exemption. The original checker skips
that line. The writer review contains 90 choice rows and 14 cases of foreign speech
kept as narration. Cells are limited to 60 characters. Reports and private inputs
stay in build directories. The two TOML inputs are derived locally from the owner's
reference checker because the protected author directory cannot be changed.

## Story decisions

The explicit committed proof in episode 5 records a partial selection under the
P05.08 rule. Retriable near misses reject story flags under P05.10. This resolves a
conflict between the two instructions while preserving the reference decisions.
Prompt inference retains the last authored thread across scene events. Resolved
message contexts still switch to the scene. The original six scripts are unchanged.
The editable mini fixture gained a final notification in episode 1 to exercise the
same ending invariant as the full title.

The Gradle gate exited 0. Compiler tests passed 139/139 with 2502/2544 (98.349%) line
coverage. Model tests passed 38/38 with 990/1072 (92.351%) coverage. Checked instruction
lists remain local until the pack emission stage is implemented.
