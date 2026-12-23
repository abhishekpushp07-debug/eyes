# Phase 08 · Choices and evidence

The engine gate and public API checks passed. The first episode reached its closing lock on 12 routes and the other five episodes reached theirs on 10 routes. All five rule mutations triggered an assertion.

## Verification

- The engine passed 131 tests in 49 suites, zero failures, errors or skips.
- The compiled packs matched 10 smoke counts and 10 presentation/resolve combinations, 90 choices, 254 options.
- Line coverage was 1281/1311 = 97.71% (30 missed).
- The public API includes 110 public types and 1020 public member declarations (1130 total).

Performance depends on build contention. Replay of 2,100 inputs fell to 16,903.91 inputs/s during parallel test execution. The isolated engine suite replayed 69,493.70 inputs/s against the unchanged minimum of 20,000. All six bound episodes ran in 9.574018 ms. The phase gate uses one Gradle worker for these measurements.

## Episode 1

All twelve routes reached the Inspector’s closing lock. The branch counter recorded both outcomes of all nine conditional jumps. Each route checked the actual deliveries against the chosen branch. Every route held P01 through P06 except Old chat unopened, which lacked P03. Every proof exhausted also held three player bookmarks, reused across three contacts for nine unlisted presentations.

| Route | Final flags |
| --- | --- |
| Best route | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Console missed | `ASKED BLESSED GUARD LATA LEAVE WENT` |
| Second chance taken | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Second chance refused | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT` |
| Showed the father first | `BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Stay | `ASKED BLESSED GUARD LATA RIG SCREW STAY WENT WHY` |
| Leave | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Stopped her statement | `ASKED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Did not go to her | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WHY` |
| Old chat unopened | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |
| Every proof exhausted | `ASKED BLESSED GUARD LATA LEAVE RIG WENT WHY` |
| All blanks unknown | `ASKED BLESSED GUARD LATA LEAVE RIG SCREW WENT WHY` |

Best route answers the reason search immediately and reaches 17 questions. Second chance taken reaches all 18 and ends with the same flags. All blanks unknown scores 1/8 because the last answer is unknown in the script.

## Unbound smoke routes

Both paths started from the previous episode’s best result. All ten reached the ending lock without faults or invariant failures. Counts include all thread, app and scene items. Wrong-first tries wrong choices while the question remains open. At a proof it shows one unlisted pin, then wrong pins, then near misses, then a right pin if still open.

| Episode | First-right items | Wrong-first items | Difference |
| --- | ---: | ---: | ---: |
| 2 | 140 | 171 | +31 |
| 3 | 117 | 156 | +39 |
| 4 | 138 | 168 | +30 |
| 5 | 101 | 81 | -20 |
| 6 | 118 | 120 | +2 |

Episode 5 has no retry choice. Wrong commitments there skip later opportunities. Every episode with a retry choice delivered more items on the wrong-first route.

## Mutation checks

Each control passed before the corresponding in-memory mutation failed a story assertion.

| Changed rule | Scenario that caught it |
| --- | --- |
| Retry becomes commit | Leave, when the file question closes on the wrong pick |
| Commit becomes retry | Showed the father first, when the question stays open |
| Near misses cost patience | Old chat unopened, on P01 at the first proof |
| Unlisted pins cost nothing | Every proof exhausted, when the third pin fails to drain patience |
| Wrong retry picks drop flags | File penalty, when the penalty flag is missing after the wrong answer |

Episode 1 has no flagged wrong retry options at lines 77, 87 or 88. The File penalty control applies Episode 3’s `SLOW` flag to the wrong retries in an in-memory Episode 1 pack. The mutation removes it. Neither pack changes the source.

## Choice coverage

Seven playthroughs of different lengths reached all 90 questions through ordinary inputs. The test applied all 254 option picks and all 42 listed proof-pin references from their respective open states. Counts below use one entry per episode and question index.

| Presentation | Resolution | Questions | Options |
| --- | --- | ---: | ---: |
| ACTION | OPTIONAL | 1 | 2 |
| CARD | COMMIT | 19 | 52 |
| CARD | RETRY | 5 | 16 |
| DIALOG | COMMIT | 1 | 2 |
| PROOF | COMMIT | 1 | 3 |
| PROOF | PATIENCE | 13 | 36 |
| REPLY | COMMIT | 27 | 66 |
| REPLY | RETRY | 2 | 4 |
| TOOL | COMMIT | 8 | 27 |
| TOOL | RETRY | 13 | 46 |
| **Total** | | **90** | **254** |

## Questions for the writer

- Episode 1, lines 85–88. Both single-time distractors lie at the endpoints of the correct overnight range. The clock tool accepts either endpoint as correct under first-match rules. Should the two distractors fall outside that range?
- Episode 1, lines 106–109 and 133–138. Skipping the old chat leaves P03 unavailable, but the father’s question assumes the player holds it. Should this path offer a way to retrieve the message or use different wording?
- Episode 5, lines 222–225. Both the near miss and the wrong pin commit the same `BACHA` flag, with different replies. Is the shared consequence intended?
- Episode 6, lines 151–157 and 212–217. Two wrong commitments bypass follow-up questions. Should the later retry and reply disappear after those mistakes?
- Episode 1, lines 106–109. The optional chat originally opened and expired before another input was possible. The current compiler keeps its bound offer through the next player send. Should that window last longer?

## Decisions affecting interpretation

- The lights proof reaches the context boundary with no intermediate player stop. The test checks the interval directly and separately verifies a proof with a public input stop.
- A saved message that has no matching story pin is recorded in the attempt history. Held story pins also record uses on their inventory entries.
- The testkit suite checks prefix matching in isolation. The engine suite checks the same scenario language against the mini VM. Both suites are named ScenarioTest so the ledger also verifies the owning module.
- The API review is documented in ADR 0010. The test checks that every public type has an entry in the engine reference.
