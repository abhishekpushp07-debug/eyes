# Book 1 completion plan · 27 December 2026

This is the integration plan for P01.01 through P25.25. Preserve the original checks, working changes and author files. Read the newest team hands and the joined ledger before choosing work. This branch holds coordination only. It is never merged into the product.

Read the [current technical handoff](next.md) before selecting a task. It includes the P23.25 join order, five reproducible P25.03 route vectors, the five historical evidence checks and the P25.19 device runner candidate.

## Starting evidence

The joined branch studio/e-23-24 at 9ead5f34 has 625 distinct rows. Of these, 551 have done marks, 27 await device checks and 47 are waiting. Five of the 551 also lack some audit evidence. The audit counts 71 findings across 53 IDs, including the 47 waits. Do not add those two counts. See [E-open.csv](https://github.com/abhishekpushp07-debug/eyes/blob/9ead5f34/docs/hand/E-open.csv) for the starting dependency list.

| Scope | Done marks | Pending device | Waiting |
| --- | ---: | ---: | ---: |
| P01–22 | 528 | 22 | 0 |
| P23 | 23 | 1 | 1 |
| P24 | 0 | 2 | 23 |
| P25 | 0 | 2 | 23 |

Of the 47 waits, 45 depend directly or indirectly on P23.25. P25.24 is the parallel audit. Independently, 38 waits need integration only, eight also need device evidence and one needs playtest feedback. There are 35 physical entries after accounting for the overlap. Recompute this table when a ledger mark changes.

## Ownership

Each session has a lead and three distinct contributors when available. The lead assigns one writer per path and publishes only reviewed results. Reviewers challenge assumptions, reproduce failures and check regressions independently. Where the same problem spans two teams, exchange the minimal failing example and expected behaviour.

| Session | Lead | Contributor 1 | Contributor 2 | Contributor 3 |
| --- | --- | --- | --- | --- |
| A | Sequence, assignments and independent decision | Integration review | Ledger and route checks | Device and release review |
| B | App, pack validation and platform | P13.21 positive and negative evidence | Independent route coverage and simulation | Release scans, P25.04 campaign inputs |
| C | Phone shell, session and director | Insets and visible recipients | P17.06 package proof and UI regressions | Interruption and accessibility tests |
| D | Chat, tools, files and viewer controls | Accessible edge and reentry repairs | Two image comparisons | P03.25, P06.09 and P07.12 evidence |
| E | Sole integrator, ledger and joined gate | Integration checks and triage | Audit, dependencies and renderer | Signed build, campaign and device evidence |

B, C and D publish on repair/b, repair/c and repair/d respectively. E alone advances studio/e-23-24 and gate/e. A records technical decisions on cto/book1. Check current heads before every join. No force pushes. Keep private inputs, captures, signing material and binaries out of the repository. No story branch or builder material. No main or orders changes in these workstreams.

## 1. Get the real app through P23.25

- E checks D b8d645f15de7 followed by f3d6cfb4aef0 on the joined base. Check the six resulting paths and recorded scope. Integrate once, preserving any intervening work. B 7a0dac1a describes a separate press issue for D.
- D retires stale actions after unplacement and interrupts a held press when its visible area disappears. Prove fresh actions still work, including a one-pixel motion. Check clipped controls with a reachable 48 dp action or reveal path. C checks shell movement and visibility at 1×, 1.3× and 2×. Preserve access by touch and screen reader.
- D investigates MediaShotsTest and ScrollingDateShotsTest against the intended layouts. Retain the existing references and comparison limits. Fix actual layout faults. If a reference conflicts with the written requirement, provide a private visual comparison and written rationale for independent review.
- E reruns the three A11yAuditTest methods on a materially changed joined candidate. Report raw counts, placed and unplaced nodes and actual user effects separately. Previous 16 + 24 + 18 short targets remain open until measured. Run both image comparisons and ledgerCheck for P19.24. No suppressed observations, skipped operations or lower thresholds.
- Once focused checks support it, E alone runs the full joined gate on the selected revision. Keep test evidence with its own revision. Review P23.25 BUILD and DOC independently. If only its DEV remains, record pending-device under the original rules. Reevaluate downstream work without assigning any automatic passes.

## 2. Resolve the second bottleneck in parallel

- D obtains the correct historical 75-row build and ledger evidence for P03.25, a counted source reference for the P06.09 document and a verified resolution of the P07.12 equality issue. B obtains actual positive, seeded rejection and restoration evidence for P13.21. C obtains the release size and zero-font proof for P17.06.
- E validates the proposed evidence against reachable commits and applies only supported ledger fixes. Track each of the 16 open notes separately. No assertion based on prose alone. Rerun the full selected-history audit after a material change.
- B and A check P25.03 against the actual conditional graph. The previous first-right walk settled 82 of 90 definitions. The seeded walk settled 81 and their union was 85. Derive the eligible IDs independently. Test missing choices through legal alternate histories. A retry or a skipped definition cannot count as an answer. If the single-route demand is impossible, attach a minimal proof and a proposed equivalent-or-stronger decision. Never claim a 90/90 first-right run that did not occur.

## 3. Accept Phase 24 and the playable build

- E reviews the Phase 24 chains from P24.01 onward. Reuse valid scoped evidence, check dependencies and verify all unmet checks. Record P24.10 native texture limits explicitly. D owns viewer controls. E owns renderer lifecycle, loader and integration.
- Drive Episode 1 through three UI routes and twelve engine scenarios. Complete the two carried walks for Episodes 2–6, all 40 interruptions, the second-title isolation tests, the screen and accessibility reviews and the size and spoiler guards. Count all five pages and six endings.
- Run one 24,000-season campaign on the selected release packs. Keep zero faults, zero dead ends and the Book 1 CI limit under 90 seconds. Bind the two generated reports to that same passing run and pack hashes. Check both signed exports, manifest, size, native alignment and scans. No release approval based on fixtures.

## 4. Physical verification and exit

- Device work is in scope. E reconciles the device inventory against the actual specifications. Use authorised, dedicated test hardware only. Test both floor and reference tiers. Separate automatic benchmarks from human hearing, touch, reader and playtest results. Never clear or overwrite personal data.
- Keep missing hardware, credentials or human observations explicitly pending. Finish all independent work. Package a single private install and measurement checklist when eligible. Never post the APK or private feedback publicly.
- On a fresh full-history checkout verify gate, sliceCheck, seamCheck and the ledger audit. Obtain the actual Episode 1 playtest decision. Report 625/625 only with 625 valid done rows, zero outstanding findings, the selected candidate's passing evidence and recorded approval. No Book 2 work.

## Progress and recovery

Each check starts from the remote hands and actual running jobs. Reuse an active job. If the base has changed, read the affected paths before continuing. No check-in commits for unchanged state. Each material handoff identifies the exact commit, files, observed pass and failure counts, independent reviewer and the next owner. After two checks with no movement in the same failure, supply a new hypothesis or a specific external dependency to A. Avoid repeating unchanged tests. Suspend completed work once independently verified.
