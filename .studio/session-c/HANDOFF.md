# Eyes · Session C private handoff

[Reviewed branch](https://github.com/abhishekpushp07-debug/eyes/tree/studio/c-14-19) · [Verified remote head](https://github.com/abhishekpushp07-debug/eyes/commit/b64e2cb00874b32cce306135040ab5d20cc125c4)

`b64e2cb00874b32cce306135040ab5d20cc125c4`

All 150 IDs from P14.01 through P19.25 have one commit and one ledger record each. **7 accepted and 143 blocked.** The accepted rows are P15.17, P16.02, P16.06, P16.07, P16.09, P16.10, P19.18. The branch is a development checkpoint. All six phase exits remain open. Session A owns the final application build, integration and main.

Use `session-c-verification.csv` to inspect the evidence, remaining gap and next check for each pocket. It distinguishes named historical suites from the fresh runs under `recheck/`. Use `session-c-status.csv` to filter the 150 pockets by module, open direct prerequisites, all missing external prerequisites or real-device flag. Each row links to the original commit and its evidence at this checkpoint.

## What passed

| Phase | Accepted of 25 | Focused JVM cases | Fresh gate | Tasks run + cached | Checkpoint |
|---|---:|---:|---|---:|---|
| 14 | 0 | 32 | successful in 41s | 482 + 258 = 740 | [d57eb215](https://github.com/abhishekpushp07-debug/eyes/commit/d57eb215adac990651eedbb7af37cb0783042e29) |
| 15 | 1 | 64 | successful in 1m 13s | 368 + 375 = 743 | [cfef9f1d](https://github.com/abhishekpushp07-debug/eyes/commit/cfef9f1dfd01a1553b6191fe4ce00224b80ba745) |
| 16 | 5 | 49 | successful in 2m 14s | 560 + 189 = 749 | [80bbda58](https://github.com/abhishekpushp07-debug/eyes/commit/80bbda586d5dc8ffdefa8e709d47d36f80167c4d) |
| 17 | 0 | 47 | successful in 1m 2s | 340 + 409 = 749 | [18bcc2dc](https://github.com/abhishekpushp07-debug/eyes/commit/18bcc2dc7aaf6d24bafcb1a32e56b3d4e049c428) |
| 18 | 0 | 69 | failed in 1m 27s | 371 + 379 = 750 | [deaabbef](https://github.com/abhishekpushp07-debug/eyes/commit/deaabbeff68f1b29254369bdc0e5cb63cfb241fa) |
| 19 | 1 | 127 | failed in 1m 47s | 346 + 412 = 758 | [d92233d1](https://github.com/abhishekpushp07-debug/eyes/commit/d92233d13664a8c54e093e8c19fd30bce9b6776f) |

Each gate ran from a fresh clone with local inputs. The per-phase counts show the initial focused receipts. Later regression probes and image comparisons are separate. A green gate at an earlier checkpoint does not certify downstream UI acceptance.

- Phase 18 passed 184 of 187 compiler tests. Phase 19 passed 760 of 763 total tests, with no skips, including all 87 engine tests and 189 of 192 compiler tests. The gate also checked 818 Kotlin files for formatting.
- Both failed gates report the same three checks, `BindingPolicyTest.realBindingsReachTheCompiledRuntime`, `BindingPolicyTest.onlyANamedMinimumCanFailAnUnboundEpisode` and `TareekhE1BindingTest.explicitDecisionsCoverTheWholeFirstEpisode`. The ledger task flags P06.09 for the same reason. The supplied inputs have no `titles/tareekh/seasons/s1/e1.bind.toml`. Restore the approved private file through the authoring workflow before rerunning the affected checks and gate. No checks were disabled.
- The two old archive bubbles in the compiled mini fixture now appear first in the redacted transcript. All lines are retained. Six decisions reach the first send after 44 live items at operation 46.
- With the restored local data and the P07 engine, Episode 1 ended after 35 accepted first-right inputs. Every replay prefix matched its live world, block and hash. The specified line lies within a step. Neither the 40-input test nor the full UI walkthrough passed. The separate phone probe covered six opening checkpoints and 50 rendered comparisons.
- Synthetic image reviews covered 54 notification, 15 conversation, 30 timeline, 24 composer and 49 media comparisons plus eight extra placeholder renders. Production golden approvals remain outstanding.
- Six private development packs were read. Ten message placeholders and six additional briefs were reconciled. Mini image and voice checks used two WebPs, mono Opus and 64 waveform levels. The 27 fault cases produced handled diagnostics. Measured array use peaked at 1,327,104 bytes and retained 24,576 bytes after trim. These are isolated JVM observations.

## Dependency status

The branch contains Session A through P07.25 (`4f7c6ea28a4c3b00af54d232fdcc408c6bb37daf`). The integrated ledger satisfies 23 of 43 external prerequisites. The 20 still outstanding are P10.11, P12.03, P12.04, P12.06, P12.07, P12.08, P12.10, P12.11, P12.12, P12.13, P12.14, P12.16, P12.18, P12.23, P13.04, P13.05, P13.10, P13.12, P13.16, P13.25.

### Session B through P08.25

[Integration commit 5c2aa37](https://github.com/abhishekpushp07-debug/eyes/commit/5c2aa37f0038991fda96c71a6e2841a7cb9d625d) includes Session B through `8a6acfd787343c43af05bfeeb19a3246f225bcab`. The 350 ledger rows at this point preserve all earlier teams' records. P08.21 supplies real interaction views. The phone translates actions, handles immediate retries, rejects stale callbacks and only retires a consumed overlay. `World.replyLine` returns only the compiled words of an open untried reply. The changes also guard carried links, repeated badges, interrupted playback, byte ranges, hidden information targets and exact media identity on rewind. The public engine type index and all three API baselines were checked. ADR-0010 records upstream changes to engine write helpers.

This checkpoint used focused integration checks. Sixteen compiler tests passed. The phone runs passed 20 checks and seven targeted surface cases. The chat runs passed 60 checks and 21 targeted cases. These counts overlap. All 49 synthetic media baselines matched. The scoped engine run passed 55 of 62. I reproduced all seven failures with the same exceptions and messages on a separate unchanged B parent. Affected tests cover one interaction view, two player pins, two actions and two tools. The supplied inputs omit the approved Episode 1 binding. This is separate from the earlier P19.25 gate record.

The private P08 walk compared all 35 replay hashes and observed 13 semantic text sends plus five reply selections. It used the engine policy for six cards, three tools, three proof attempts, one fill and four forwarded messages. A separate test driver provided text for send controls before director integration. These results do not establish full application playback.

One history issue needs a decision at the session level. Carry can retain a player bookmark whose positive sequence later points to a different row. The C bookmark resolver checks the saved episode, exact row, visibility and ownership. The inventory format and VM still need durable episode identity or a history mapping before accepting such evidence across episodes. Negative title history was stable in the private probe.

The private `phone-P08/` and `replay-P08/` runners require a restored copy of the integration commit above. The `media-shots/P08/` harness is the updated copy for this revision. Its captured reference images are the same 49 files under `media-shots/recorded/`.

### Session B through P09.25

[Integration commit 1fac47b](https://github.com/abhishekpushp07-debug/eyes/commit/1fac47bfd1a796844ef2e75fde64028443de1083) retains B through `2cb10b73b1ffb8c5b9c71a4b3f5521266f21043e`. P15.17, P16.02 and P19.18 now pass their stated checks. The platform binds an inert notifier to a real session gate. Neither source nor merged debug manifest requests notification permission. A compiled mini run checks 20 reveals. A revealed photo has the same glyph and caption on the list, banner, shade and quote. Its pending alert cannot expose the caption.

The combined integration covered 59 cases with 58 passes and no skips. The failure in `TareekhE1VirtualPlayTest.scriptedPlayStaysWithinTheDurationBudget` also occurs in an untouched B P09.25 checkout with identical local inputs. It hits the same rejected scripted pin input and the same 13 project stack frames before the duration assertion. B's own timing report remains blocked separately. Both API checks passed. Additional named runs covered 20 preview tests, 18 cursor and consumer checks, the platform default, scene restoration and measured typing transitions. Counts overlap. The 5,000-row private selector sample fell from 102,855 to 4,721 allocated bytes per visible update over 400 updates. This is a local sample, not device certification.

The real session compared 36 public states over 35 first-right inputs. Mounted controls served 17 sends including four forwards and five replies. Thirteen decisions used the direct engine policy. It also used 41 programmatic focus changes and one unlock. The phone probe verifies the first presentation delay, routed focus and the absence of an implicit read on open. The app must install these collectors at the registered route host. Run the private `phone-P09/` and `replay-P09/` checks against the commit above.

The engine API retains the VM program counter and the prior media address through overloads on `Emit.ItemAdded`. `Notice` gains occurrence order, `SceneStarts` carries the visible beat prefix and `SessionState.playback` isolates restarts. `Intent.View` advances only displayed rows. `TitleSession.playFrom` confirms mounted inputs. `ConversationRow`, incoming message IDs, media preview and media origin queries disclose only the matching revealed prefix. The script model adds a localizable draft deletion phrase. No new runtime library was introduced.


### Session B through P10.25

[Integration commit 510acab](https://github.com/abhishekpushp07-debug/eyes/commit/510acab9aae60d06d500b7d2b264c24e994f6c31) brings in the verified P10.21 pack source and all 25 original B records. The 400 ledger entries preserve every prior outcome. P10.11 is still blocked, leaving view restore and durable read marks outstanding.

The API checks for engine and script model passed along with the module graph. Both parent signature sets are retained. The upstream engine dump adds PackCache, PackSource and the catalog extension. The script model dump adds PackReader.readTitle including its default argument bridge. AssetPackSource also accepts an expected content hash for new stream opens while preserving the original overload. No new library version was selected.

Overlapping focused runs passed 18 pack and API cases, ten host and navigation cases, 15 photo and sizing cases, 23 clip and media cases, and four focus and restart cases. The restart case replaces the active host and stack, tests old controls against the new playback and checks exactly-once service disposal. The installed app graph and physical device remain pending. No final assembly was run.

### Session B through P11.25

[Integration commit 0897fab](https://github.com/abhishekpushp07-debug/eyes/commit/0897faba7bca9eeddd2cedf0ea7df3d28e42ef13) integrates B through `4b2d5cce01cb55127941808233bb1438f4b9c9c5`. The ledger now contains 425 unique entries. All 143 remaining C blockers have at least one open external dependency. Of these, 142 depend on P13.04 and P13.10 directly or transitively. The fetched B checkpoint at P12.24 supplies no additional completed prerequisite. P12 and P13 ownership stays with B.

- The API check passed. P11.24 internalizes ClockSleeper, PackCache, ResolveActKt, CarryKt, OutcomeFrame, PageResult, PinUse and ProofAnchor. The 139 removed signature entries match B exactly. C adds `Selectors.groupInfo` and retains the eight C types beyond B's 152. The script model retains both parents' entries. The phone adds masked contact helpers and voice service contracts. The media module exposes PackAudio, ClipPlayback and ClipPhase. No new version pin or engine API version bump was needed.
- The private page used real compiler and reader checks. An initial parallel consumer ran before its pack existed. After generation, the same bound-page test passed directly on the JVM. The portable runner now serializes discovery, compilation and verification. The full title-wide binding remains absent. The 24 successful prefixes are separate from the three outstanding gate failures.
- The predictive-back suite passed five cases. The destination stays at CREATED until commit. Five API and mounted control cases and four season-rule checks passed. The P11 integration included five bot and live session cases and the module graph. The later named runs overlap and must not be added to the original gate totals.
- In the first P11 phone trial, 11 chat checks and eight phone checks passed. Six notice checkpoints matched the journal and independent world. A separate replay reached three list snapshots after 35 inputs. They had 6, 7 and 16 rows. The first group appears without an explicit creation event. Six viewport profiles checked 174 accessible rows. Fifty reveals caused no extra header compositions. These are development observations without visual approval.
- The P18 opening reached its exchange with 24 semantic actions, 12 accepted inputs, 13 public states, ten checkpoints and zero direct inputs. Ten three-row windows and both replay boundaries matched. The later 41-command run used 33 controls, eight direct policy inputs and one direct route. Of the first 40 commands only 32 used mounted controls. All 84,480 explored send-first paths reached a mandatory page after 23 to 31 commands. A released page projection and Fill control are missing. The first trial used the synchronous sheet driver. The newer asynchronous session sheet has its own tests.
- The 500-event guard test recorded 12 accepted actions, each once. It checked every accepted prefix against an independent engine. The private adapter used each session publication as its guard version. The shipping player must install the same guard, tap handler, pace settings and progress line. Physical-device checks, app installation, finals for screenshots and debug diagnostics remain open.

The final scoped checks passed 44 chat cases in 13 suites, four engine projection cases, a private application audio case and 19 phone cases. Anonymous senders are hidden in contact and thread paths, including previous group members, notice prefixes, preview identities, photo accessibility labels and media placeholders. Paused sessions reject media controls. A cancelled page loses its overlay and cannot commit a retained action. The 68 checks overlap earlier trials. The public and test checkout copies of all 53 overlaid Kotlin files matched byte for byte.


### Session B through P12.25

[Session B](https://github.com/abhishekpushp07-debug/eyes/commit/7f67e18e3919cc45fa71a116aae7e10d54beb8a9) is integrated into [this checkpoint](https://github.com/abhishekpushp07-debug/eyes/commit/b64e2cb00874b32cce306135040ab5d20cc125c4). The incoming change resolves the shared genericity check in the simulator comments. It keeps all 25 phase 12 blockers. The shared UI kit and frame are still unavailable. The ledger now has 450 unique entries.

- We revisited all 150 rows. 30 blocked rows carry additional numeric evidence. Of the 143 blocked rows, 142 trace to both P13.04 and P13.10, with other obligations listed per row. P19.14 instead needs P12.03. None can be certified by a component test alone.
- The new checks total **139 passing cases across 73 distinct suites**. The breakdown is 15 shell, 38 notices and lists, 17 conversation, 61 media, seven additional photo cases and one anonymous-list case from the combined run. The 17 conversation cases include five retained results from the same review. The combined checkout passed 29 cases across 14 suites. Its 28 repeats count once. There were no errors, failures or skips in the retained runs. The combined genericity and module graph checks passed. No full gate or final application build was run for this checkpoint.
- The mounted navigation walk preserved the engine world at all 15 checkpoints with no journal input. One Home swipe succeeded and two other directions were ignored. The fixed viewport helper confirmed 360 × 640 and 412 × 915. All 24 synthetic shell images matched their remounts and retained their hashes after the shade update. Three additional shade comparisons cover empty, grouped and half-open states. The navigation walk restores a saved route snapshot. Process death remains untested. System keyboard insets were simulated.
- The ending tests use the actual session, suppress taps and Back behind the overlay, and exclude paused time from the 2.5 second hold. A live sequence kept lock and shade consistent over 50 deliveries and 12 marks. A notification opened the first unread row. Back restored the same pre-shade list key and offset. An independent remount preserved an eight-pixel offset. At 299 ms the row was still unread. At 300 ms the targeted mark changed.
- The JVM trace checked 2,000 shared timeline items with 36 cached rows and 128 texts. Five measured differences had a median of 766,848 bytes and maximum of 782,824 against 6,000,000. Delivery and read changed 38 and 76 pixels respectively, all inside the glyph, with no extra row measure or composition. These observations exclude device allocations and GPU command counts.
- All four stale document and forward actions failed on the prior revision and passed with guarded ownership. The loop checks isolate failed and replaced readers. In a later eight-case photo run a delayed receipt produced the same tick as an early one. Rewinding restored the fallback stamp. One case overlaps the conversation run. All 49 private media comparisons were unchanged. The photo runner predates a test-only correction in `SessionReceiptTest` that compares captured ticks at the same location. The implementation hashes are identical. During 200 native Coil actions the cache peaked at 491,520 of 503,316 bytes, 20 reopens hit memory and 64 streams opened and closed. This is a cache counter under an artificial memory class with explicit trim. Device playback, platform callbacks and production visual sign-off remain open.
- The 36 updated Kotlin sources are listed by content hash under `recheck/`. All implementation additions at this integration are internal. The commit changes no published API dump, library version, build configuration, authored text or release branch.


P14.01 still requires P13.10 and P13.04. The provisional phone can bind the real session, route a notice and release title resources on restart. The installed title owner and registry, the shared UI kit, view persistence and physical-device evidence are outstanding. Phase checks remain open even if an earlier snapshot had a green gate.

P16.10 passed with a private, source-derived Episode 1 binding. One former member needed an added contact. Its ID follows the compiler's slug convention. I linked the page to the exact displayed grant because the retry adds two sequence positions. The compiler emitted and reread the page. All 24 choice paths hide five targets before the grant and resolve them on display. These data are private. The original ZIP and public repository still lack the complete P06.09 binding.

**Device evidence is pending for P15.22, P15.25, P17.21, P17.25, P18.25, P19.08, P19.25.** These seven rows still carry dependency blockers. They include notification and haptic review, two physical scrolling tiers, ten owner interaction marks and real voice playback, focus, speed, seeking and replacement. No phone measurement or release readiness is claimed.

## Integration notes for Session A

- Use the measured, private evidence link when reconciling the title. The page cites the automatic evidence and the grant points to the same group page. Other pages keep their authored boundary. A manual collection is never a prerequisite to opening its own source.
- P11.24 intentionally moves engine implementation details behind the module boundary. Reconcile clients using the old pre-release API. C retains its displayed-row guards, read intent and media addresses. The engine index has 160 types after this merge. The 60-type version-one target and P10.24 are still open. The API version stays at zero.

- The phone host exposes parameterized navigation, host and surface contracts. The production registry must supply real route, selector and intent types. The UI can consume thread, timeline, presence, membership and media projections at the displayed boundary.
- Kernel diagnostics cover invalid history, unknown seed threads and pin mismatches. Model additions include immutable `SeedEntry`, `SeedHistory`, `TitlePack.seeds`, `InfoPage`, `InfoTarget`, `EpisodePack.infoPages`, picture metadata and voice peaks on `AssetRef`. Compatibility bridges retain previous header entry points. Lexicon additions cover chat, live controls and media.
- The engine adds `World.resolveAnchor` and optional `Emit.ItemAdded.mediaOrigin` with episode, operation and content hash. Reply outcomes cannot borrow a later operation. The media layer must consume the current reveal and rebuild its lookup on replay.
- ADR-0001 records Emoji2 1.7.0, AndroidX Macrobenchmark 1.5.0, UI Automator 2.4.1 and Android Test Runner 1.7.0. Coil 3.7.0 and Media3 1.11.2 use the existing stack. No packaged font, signing material, new runtime service or production art was added.

## Private archive

Keep `session-c-handoff.zip` local. Check `SHA256SUMS` after extraction. The archive omits original ZIP inputs, raw stories, builds, signing files and test logs.

1. In a clean clone of the checkpoint, run the original package's `python3 session.py restore /absolute/path/to/clone`. Overlay only the contents of `gate-inputs/` at the clone root for the three synthetic compiler resources. The approved Episode 1 binding is still required.
2. Keep `mini-media/` separate. It is for an isolated media trial, since the baseline compiler checks also exercise an empty media directory. The public generator and usage notes live under `tools/assets/` and the mini asset README.
3. The `private-binding/` directory contains the P16.10 supplement and runner. Read its README before applying either file. Do not replace a future complete episode binding. Keep it and `media-inventory/` private. All synthetic comparisons are engineering checks. They have no production artwork approval.
4. The private runners under `phone-probe/` and `replay-probe/` reproduce the P07 checks against [P19.25](https://github.com/abhishekpushp07-debug/eyes/commit/d92233d13664a8c54e093e8c19fd30bce9b6776f). Use this pinned commit for the original evidence. Later engine revisions can change hashes. The separate strict replay probe retains the unmet 40-input requirement.
5. The P11 adapters and receipts are under `integration/`. Use the pinned checkout in each README. The phone trial predates the additional unknown-contact tests. The conversation runner uses a P09 base and P11.14 policy sources. Use `python3 verify.py` in `integration/conversation11/receipts/` to check the numeric evidence offline. The media probe uses a temporary test-only Gradle snippet. Its baseline receipts precede the pause and privacy cases. Use `integration/combined-checks.tsv` for the latest affected checks.
6. Fill `device-checks.csv` only from a real phone. Keep story-bearing captures local. The worksheet contains no observed results.
7. The current evidence lives in `recheck/` and `shell-review.html`. Inspect `rechecked-suites.tsv` for the deduplicated cross-worker totals. The last column counts checks on the merged sources. The shell README and pinned worker instructions identify their individual baselines. For the photo receipt follow-up use the published checkout and the scoped tests from `recheck/rechecked-suites.tsv`. Do not apply the isolated source overlays to the integration branch.
