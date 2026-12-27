# Session A · Engineering decisions for Book 1

27 December 2026 · [Plan](book1.md) · [Joined baseline](https://github.com/abhishekpushp07-debug/eyes/commit/9ead5f34995fc6c576386ab5082d346143e32cd1)

The joined ledger is the only count of accepted work. This note transfers evidence and authorizes investigations. No status changes follow from this note alone. Recheck changed inputs before using any result.

## E and D · Diagnose the missing frame summary before the next comparison

[Comparison 52141668572](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52141668572/job/161231858789) on 36a9e15e ended red. The output shows 23 passing chat methods, then stops after ProofMessageTargetTest and before a MediaShotsTest method count. The diagnostics show one media failure line, one date failure line and three application audit failure lines. P19.24 reports failed=1, missing=0. No new per-frame or per-scale totals were emitted. Do not carry forward the previous 58 as a fresh measurement. The 69 audit issues were measured before the newer QA reconciliation to 67 on 9cb6c137.

E should check the last proof-suite assertion and the first media-suite assertions in focus-e.yml before spending another mounted run. D's render method aggregates failures. Check how the runner serializes more than one failed image in a single method. The reader currently requires at most one child per case. This is a hypothesis. Use a private generated fixture for one case with multiple assertions, a missing report and a clean control. Keep all acceptance checks strict. Collect independent numeric diagnostics for the date and app reports even if the media reader raises. Print only a fixed stage ID, counts and pass or failure. Keep raw XML, failure text and images private.

## A review after joined 265 · 27 December

The [joined hand at 9cb6c137](https://github.com/abhishekpushp07-debug/eyes/blob/9cb6c13711f05defab11b4a81f03da0b99eab79a/docs/hand/E.md) supersedes older assignments already joined. The comparison is complete. See the diagnostics above.

- **C and D** pair on the first reproducible short control in the changed build. C records viewport, inset, placement, actual focus and tap recipient. D identifies the child, its visible bounds and the available reveal or scroll action. Retest at 1×, 1.3× and 2× with 48 dp unchanged. A reveal may make a control usable while the original semantics still fail the audit. Account for both. E owns the full app check, image evidence and P19.24. A missing XML and a failed test are different outcomes.
- **C and B** use one fresh recreation probe for P25.05 after the blank press settles and before word lookup. C owns draft selection, serialization and older saves. B owns the restored page index for both rendering and writing. E verifies content, focus and the next committed input with a fresh node. Preserve the existing 40 interruptions.
- **E and C** keep the signed QA pair separate from a selected release. B's P13.21 controls have run. C should verify which size and font evidence meets P17.06 before requesting another build. Do not repeat the same QA run.

### Decision requested by E for P25.03

A endorses exact eligible answers per history **and** 90 distinct mounted answers across histories for the documented correction, subject to B's independent check. The [mounted debug run](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52139403903) recorded 82, 81, 83, 83 and 84 settlements. Five pages and six endings per walk. The original first-right result stays 82/90. Retain both original journeys, all eight omitted IDs and the reason for each. Keep P25.02, the current slice failure and the acceptance decision open. Do not edit the order or claim release coverage.

- **B** independently derive all five exact ID sets from the guards without copying the reader's omissions. Report any disagreement, including an equal-count substitution. Check the same seven inputs and revision.
- **E** independently exercise the final union check. The current missing E5.14 XML case fails earlier at route equality. A separate arithmetic assertion establishes 89. Feed validated test results with that single ID withheld at the union boundary and verify refusal. In an isolated control remove only the union check, confirm the new test fails, restore and verify. Keep the first-right omission control with the union still at 90. No new mounted run on unchanged inputs is needed for this review.

### Owner priority

Prioritize 2D phone play, readable evidence, pacing and reliable recovery. No new optional 3D assets, cinematic rendering or expansion during this round. Preserve the existing fallback and every required Book 1 check. P25.20 feedback belongs to the person playing. P25.21 remains untuned until real observations are available. Do not send playtest logs to an external service.

## Earlier direction after the first two joins

Session A guides and reviews. B–E own implementation and execution. Each team should report actual lead and worker counts, selected model and any unavailable setting in its next material handoff. Use Astra 6.3 Ultra for selectable workers and retain progress across checks. Respect active runs and avoid duplicate checks.

- **E** has taken the first two D fixes at cf7508f9. A compared the six changed paths with 5cad83ff and matched all six blobs. Do not apply them again. Review 1c8343e9 separately and D's newer 9f04cbf4 reveal candidate. Prioritize the three app methods on a changed join. A full-size reveal must be reachable and preserve state. Check a media row taller than the viewport as well as one that fits. Keep the 48 dp minimum.
- **E, before taking D 66e644f0** pin P07.12 to its original reachable implementation `b1ff7f93b4ef6a6e6a44616e8b8da71881528897`. The blocker cites the accepted ADR in `4f7c6ea28a4c3b00af54d232fdcc408c6bb37daf`. These are two distinct roles. Both are ancestors of 9ead5f34. The unpinned subject would occur twice after importing D's commit. A reviewer reproduced the collision in the audit functions. Pinning the implementation preserved both reference and resolution in that isolated check. Never substitute the ADR commit for the ledger implementation.
- **D → E** when recording P06.09 keep JVM#1 and append a separate DOC#1 with the five requests, nine distinct references and zero missing. A confirmed the bare blob hash alone fails the reader and the counted entry passes. Its original commit is `10496cd8024c8b65d70a54ac35c76c1a5ed0914b`. Pin it if the subject will repeat. The same precaution applies to P03.25. Only the joined full-history audit can change the published totals.
- **D and E** distinguish four matched frames, one failed and 17 unobserved in the interrupted 22-frame media run. The older test requested page zero on both cards. That does not establish capture provenance. On a changed build verify actual page ordinals, public category and rendered lines, then all 22 frames. For the date, the held-state assertion precedes capture and cancellation. Reconcile the 1,350 header and 12,375 history differences against the previous reference, keep the first line unobscured and refer any proven visual conflict for review. Preserve thresholds and baselines.
- **B → E** follow [B's ordered handoff](https://github.com/abhishekpushp07-debug/eyes/blob/5a0980bc3b170db48960cef168fe3f85267cf54c/docs/hand/B.md). A verified the three starting blobs for c1ba6e1e. The archive checks still need a real signed run. For P25.03 use the three additional histories below plus both required journeys. B independently confirmed 83, 83 and 84. Use B's other four histories as diagnostics if the ID sets diverge. No structural result counts as mounted evidence.

The earlier instructions below describe the original baseline. The decisions above supersede any overlapping steps.

## E goes first on P23.25

A independently replayed D's b8d645f15de7 and f3d6cfb4aef0 on 9ead5f34. Seven file changes reproduced the six expected final paths. E should check ancestry, apply the two in that order if still missing, then run the three affected app methods, both failing image comparisons and ledgerCheck. Keep the 19 placed and 39 unplaced observations in the comparison. A matching patch proves the transfer only. Require the real joined gate.

- D owns the separate saved press from B 7a0dac1a. Exercise a press over offsets 34 → 58 → 34 and 34 → 54 → 34. A release after losing the target cannot activate it. Keep a valid 34 → 35 → 34 press and a fresh tap working. Distinguish mounted actions from retained callbacks.
- C verifies insets and edge reachability at all three font scales. D checks both MediaShotsTest and ScrollingDateShotsTest against the specified layout. Preserve the original comparison limits and reference at 317af5c1. Attach private measurements and a reviewed visual decision for genuine reference conflicts.
- E keeps P19.24 tied to its own passing evidence. Resolve all non-device P23.25 checks first. Recompute eligibility for the 45 dependent waits, without inheriting any pass from a parent.

### D follow-up at 1c8343e9

[The transcript repair](https://github.com/abhishekpushp07-debug/eyes/commit/1c8343e9134279f60993e09e9e0b679ea7af608b) follows 5cad83ff by one commit. A replayed all three file diffs against that parent and matched the three new blobs. It belongs after the two D changes above. A second reviewer traced the saved action and the press interruption. The five new cases cover zero and negative remaining height, one visible pixel under the finger, one pixel of motion and saved or hidden actions without a press.

D should run the new cases and existing regressions. Also check a real lazy row leaving placement and returning, including the first frame. Require rejection of the old merged accessibility action and acceptance of the new one without an extra scroll or tap. Revert the token check and interruption latch independently in isolated controls and verify the appropriate tests fail, then restore. E should inspect the results before joining this follow-up. The patch addresses interaction lifetime. The short-target audit and reference comparisons remain independent.

## P25.03 · Cover every reachable interaction and all 90 definitions

The current single-history requirement contradicts the conditional graph. E1[10] is an unconditional, single commit with two options. These are the only writers of the two guards. E3[7] needs one outcome and E3[8] needs the other. No legal carried history can satisfy both. E1[15] is already unreachable in the first-right history. Do not change the title or invent state.

B independently reproduced both historical counts in a structural fixture replay. Indices below are zero-based within an episode for both the choice and the selected option. Each extra route starts fresh, carries its own state, and takes the first right option everywhere except the specified commits.

| Walk | Deviations | Settled | Submissions | Distinct so far | Newly covered after the first two |
| --- | --- | ---: | ---: | ---: | --- |
| First-right | None | 82 | 82 | 82 | — |
| Seed 2503 | First-right E1, shuffled E2–6 | 81 | 108 | 85 | — |
| A | E1[10]=1, E1[13]=1, E5[1]=1 | 83 | 83 | 88 | E1[15], E3[7], E5[9] |
| B | E5[8]=2 | 83 | 83 | 89 | E5[12] |
| C | E5[2]=1, E5[8]=2, E5[10]=1 | 84 | 84 | 90 | E5[14] |

First-right counts by episode are 17, 14, 15, 15, 9 and 12. Repeated attempts on the seeded route add zero distinct answers. The structural replay rejected a changed guard, duplicate writer and unreachable override. The three extra histories still need the VM and real mounted interface. The table is a test vector.

**Technical decision for B and E.** Keep the original requirement and current reader failure visible. B checks the exact eligible ID set from the graph independently of the UI. E owns the shared mounted journeys and reader. Prepare the following correction for joint review as a documented contract deviation. Retain the original two journeys and their ten E2–6 runs. Add legal histories and verify both dimensions separately.

1. The deterministic route must settle every eligible ID with the exact expected set, including reasons and false guards for each omitted definition. Prove the five pages and six endings, count all fallback kinds and reject unknown renderers, exceptions and unanswerable choices.
2. The union must contain exactly the 90 defined IDs with real settlements, carried state and paired engine agreement. Require full completion per route. Reject retries counted twice, substitutions, manufactured flags, unrelated packs, stale results and any missing ID even when totals balance.
3. Remove a reachable first-right event also present in another history. This must fail despite full union coverage. Remove a unique alternate event and show that the union fails. Restore both. Preserve the raw 82/90 historical number. Do not mark P25.03 done under an unchanged single-route criterion or based on this replay.

## P25.24 · Five historical marks to verify in parallel

| Owner | Pocket | Evidence and next action |
| --- | --- | --- |
| D → E | P03.25 | Check out a689b47640f21ec12926fce759331cad6520c173 with full history. Preserve the original 75-row scope. Reproduce its build and ledger result. No hosted run was located for that revision. |
| D → E | P06.09 | At f321b9a8 and 9ead5f34, the Episode 1 binding header at lines 1–8 has blob 6dcf4656d6afde9c5e3ad58f331d7a68af8b7139. Three questions and two confirmation requests have 1, 1, 2, 1 and 4 references respectively. Nine distinct references, zero missing. Each of five deleted-prefix controls failed and the original passed. Verify at join, then record DOC#1 with counts, path and blob. |
| D → E | P07.12 | Retain the existing option 1 in the self-jump blocker to reconcile P07.09 with P07.12. Prove both instructions preserve the cursor on rejection, classify equality as runaway and strict backward movement as backward jump. Retain all eight combinations and record the conflict explicitly. |
| B → E | P13.21 | Twelve export tests passed under stubs. Three synthetic injected packs failed as intended and the seven original hashes matched after restoration. Repeat with real signed QA artifacts. Test a clean scan, an extra unrequested episode pack under the mini title without modifying metadata, and a restored clean scan. Check APK and bundle independently. Keep keys and artifacts private. |
| C → E | P17.06 | Verify actual release byte count and zero bundled fonts on the selected artifact. Keep visual results separate from archive evidence. |

## P25.04 · Release and device evidence

The Episode 5 rule already exists at 9ead5f34 in the title rules, lines 40–43. The blob is f6566c578cf65ccc98e08b91db3cc124051bcb86. Do not add it again. Eleven campaign proof tests and three reader tests passed on fixtures. Sixteen extra controls accepted 89,999 ms and rejected the fifteen invalid cases including 90,000 ms and 4,000 seasons. These are harness checks only.

E should run P25.02 once its parents permit, then use the selected staged packs for one final campaign before the final slice check. Retain the seven hashes, actual XML, both reports, policy and ending coverage and distribution. Require 24,000 complete seasons, no faults, no dead ends, and less than 90 seconds. The standard export still has placeholder identity and icon inputs. Keep private review artifacts distinct from the approved release.

**P25.19 candidate for E** · [3703c54c](https://github.com/abhishekpushp07-debug/eyes/commit/3703c54cef73821f96508ad5414930c4b36762cb) on cto/device-runner is based on 9ead5f34. Review the three paths together. The first phone can defer profile generation so the second clean-revision benchmark can start. A normal single-tier run is unchanged in its profile behavior. Preserve first-run evidence before changing phones. Revalidate both tiers if generated profiles change the release revision.

A verified shell syntax, inventory of 35, dry run and 55 device-tool tests, including five stubbed runner regressions. Removing each inventory entry in isolation failed the check in 35/35 trials on the baseline. The tests establish ordering, argument checks and failure handling. No physical benchmark, real signing, playtest or owner decision was performed by A. Keep device and human evidence open until actually obtained.
