# Private P17.20 and P18.21 diagnostic

Keep this directory local. The isolated checkout, pack files and test logs may contain private content. Do not commit them.

The original private staging SHA is in `evidence/base`. For a clean reproduction, use the published P19.25 commit in HANDOFF.md. The subsequent formatting, tests and ledger edits leave this P07 runtime unchanged. The host is an isolated copy with the private test sources under `overlay`. The `prepare-chat` helper copies the four unmodified P07 test adapters into the private chat unit-test source set and declares the generated reference fixtures as test inputs. No production source changed.

## Reproduction

From this private directory with a clean copy of the base in `host` and the same authorized private title inputs available, run these targeted tests in order.

```sh
umask 077
source /workspace/tooling/env
cp -r overlay/* host/
(cd host && flock /workspace/tooling/build.lock ./gradlew :engine:test --tests '*SupportedPrefixProbeTest')
./prepare-chat
(cd host && flock /workspace/tooling/build.lock ./gradlew :apps:chat:testDebugUnitTest \
  --tests '*ReplayReferenceTest' --tests '*LiveTimelineProbeTest')
```

The strict test can be run separately by selecting `*PrivateEpisodeProbeTest` under `:engine:test`. Its 40-input assertion currently fails and is intentionally left intact. The strict evidence folder keeps the source snapshot and numeric shortfall. Raw logs and XML are omitted. A later extraction of boundary accounting into a small helper preserved the full prefix evidence byte for byte.

## Evidence

- P07 FirstRight ends after 35 accepted Episode 1 inputs. Each live world, VM block and hash matched a fresh full-journal replay from the start. The Android unit-test process separately verified all 35 live hashes before mounting the timeline.
- Each `prefixes.tsv` row has an input ordinal, live hash, fresh replay hash, furthest mapped source line, total thread item count and current thread tail size capped at three. A tail of -1 indicates no matching current thread. The line map comes from a parallel compiler fixture whose decisions, visited operations and block must align. The ten entries in `sampled.tsv` use the ceiling of each decile. They report engine observations only.
- Input 11 reaches line 93. Input 12 includes line 97 and also reaches 98. The mapping provides no separate end-of-input world for 97 on this policy. This does not rule out a different reviewed route or an intermediate director reveal. The comparator rejects short traces and mismatched boundaries before invoking the existing UI comparator. It accepts only an independently reviewed set of UI checkpoints.
- `timeline.txt` records a 360 by 288 dp Robolectric viewport under unit density. The 15 text rows are the longest single delivered text history ending at a player bubble. The row bodies, times and directions come from P07. The receipt and typing toggles are diagnostic stimuli. No private label, text, screenshot, choice, asset or journal is written to the evidence.
- One appended row composed and measured once. The receipt transition had no row work. Typing composed and measured one row. A 288 px scroll composed and measured four rows. No measurements fell outside the calculated window. The cold text preparation recorded 3 hits in 30 lookups. This tiny cold sample is different from the P17 synthetic 2,000-row scripted scroll and does not establish its 95 percent target.
- P18 still needs the production director, notice and decision controls, a reviewed 40-input choice trace with a defined line-97 boundary, and ten real semantic checkpoints with action and virtual-time counts. This probe makes no full UI claim. P17 still needs a rerun against the final production kit and cache.
