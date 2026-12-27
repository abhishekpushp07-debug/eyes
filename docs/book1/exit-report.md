# Owner decision pending · Book 1 remains open

## Measured on the joined branch

At `c6a4cd05` the ledger contains 625 distinct pockets.
It records 551 done, 27 pending-device, 47 waiting and 0 blocked. The 75
Phase 23–25 rows include 23 done, 5 pending-device and 47 waiting.
The [restart audit](ledger-audit.md) measured 581 findings at de1d644d.
The row reviews support 510 of them. The remaining 71 comprise four
with D, two with B, one with C and 64 with E. A clean audit and gate
are still required.

[Run 52070372297](phase-23-report.md#p2325--hosted-result-on-c6a4cd05)
on c6a4cd05 passed all 13 timing comparisons. It failed three tasks
with five reported methods. The two chat image checks, three app
accessibility checks and the ledger check remain. Aggregate coverage
was skipped. This measurement predates joined 212 and later changes.

[Run 52057847965](phase-23-report.md#p2325--runner-shutdown-at-4bbd51aa)
on 4bbd51aa ended on a runner shutdown during verification, exit 143.
It published no replacement timings or task failure list. The aggregate
review was skipped. Later changes are outside that run.

[Hosted run 52043947042](phase-23-report.md#p2325--hosted-result-on-ac865d96)
at ac865d96 failed six tasks with eleven reported methods. The private
preview at 088cc012 and later navigation fixes used different revisions.
Keep those older clocks on their original revision.

The ledger counts are unchanged. Five of the 551 historical done marks
have seven unresolved findings. Of the 47 waits, 38 are integration
only, eight also require a device and one awaits playtest feedback.
The 27 pending-device rows and eight mixed waits account for 35 physical
entries. Device work and the owner decision are deferred.

| Evidence | Measured result | Scope |
| --- | --- | --- |
| [Phase 23](phase-23-report.md) | 1,504 of 1,517 passed | Historical joined gate, 13 failures |
| [Phase 24](phase-24-report.md) | 1,765 of 1,789 passed | Historical joined gate, 24 failures |
| [Binding and pack checks](phase-25-report.md) | Four coverage measures at 100%, 6 packs, 0 compiler errors | Practice episodes |
| TareekhE1BindingTest | 1 passed | First episode binding |
| EarlierMessageGrantTest and PinFactsTest | 9 passed | Engine grant checks after D at `80adb489` |
| ContactSheetTest | 8/8 synthetic checks, including a stale capture rejection | 60 reference screens, 6 theme pairs, complete journey outstanding |
| D 30624c96 integration | 52/52 Android checks, 35/35 compiler checks after the guide correction | 16 Android suites, no skips |
| Debug hub | 37,765,024 bytes, three catalog entries, zero requested permissions | Private APK, archive and signature checked |
| PlaytestLogTest and HurryObserverTest | Earlier 2/2 joined, later 2/2 export checks | Local recording only, no owner data |
| A11yAuditTest | 354 checkpoints, 6,696 nodes, 588 findings | All three scales failed at 8f49831a, 363 distinct messages |
| DeferredFeaturesTest | D recorded 0 missing of 29 event kinds after ccafe286, with 4 message body kinds | Earlier seven missing labels resolved. Both later walks measured at 3aac34a1 |
| E1SliceTest and SeasonUiSmokeTest | 4/4 and 2/2 at 3aac34a1 | Three routes, twelve model scenarios and ten later episode walks |
| SecondTitleTest | 2/2 modes with matching revision at 3aac34a1 | Before the additional episode decoder assertions |
| A11yAuditTest | 354 checkpoints, 6,611 nodes, 168 findings at 3aac34a1 | 46 undersized targets, 12 clipped texts and 110 overlaps. No accepted captures |
| AbuseRunTest | 40/40 points at 3aac34a1, hash matched, 0 delivery mismatches | Scrolled chat failed. The final six-kind check did not run |
| AbuseRunTest | 40/40 across six kinds and seven mandatory states at 8215629c | Scrolled chat restored before the notice at cursor 26, hash matched, zero delivery errors |
| SecondTitleTest | 2/2 typed modes at 8215629c, 29.872 s and 17.265 s | One paired fact, debug only |
| A11yAuditTest | 354 observations, 6,611 nodes and 157 findings at d6cf03c4 | 46 targets, 4 clips and 107 overlaps. All sizes failed. No accepted captures |
| AbuseRunTest | 40/40 at ea433c84 with stricter visibility, 278.692 s | Six kinds, seven required states, restored at 26 before the notice, final hash matched, zero delivery errors |
| A11yAuditTest | 354 observations, 6,567 nodes, 444 contrast checks and 81 findings at e206f6b8 | 19, 33 and 29 by scale. 58 short targets, 23 overlaps, 0 clips. No accepted captures |
| AbuseRunTest | 40/40 at e206f6b8 in 190.197 s and 40/40 at 1f0d204e in 310.720 s | Both restored the scrolled chat at input 26 before the notice. Both final hashes matched. The latter includes stricter lock and pane checks |
| SecondTitleTest | 2/2 modes at 1f0d204e, 21.630 s solo and 22.170 s hub | Reverse primary save verified in memory. The combined command failed one formatting check, fixed and rechecked at b9077f06 |
| Mounted controls | 3/3 at 3ffb1420 in a 280 s command | Nested alert, installed touch through the first answer and 34 registry rows. 28 positive differences and six status-only zeros |
| Visible controls | 6/6 at b0131b35, including both restored selectors | Registry 28 positive differences and 6 status-only zeros. Hub only. No new route or screen audit |
| History and notice controls | 5/5 chat and 4/7 application methods at bac536ed | All 40 interruptions passed. 81 findings across 354 observations and 6,584 nodes. No accepted captures |
| Retained history under the shade | Two stale activations accepted at bac536ed. Four rejected and one fresh press accepted at 3306be5c | Separate synthetic probes. No pointer or device claim |
| Title pair and narrow images | 2/2 title modes and 3/3 gallery and album cases at 062bd479 | Same revision verified. Notebook focus and physical behavior were unmeasured at 062bd479 |
| Campaign and staged exports | 51/51 reader and export tests at 0ec07044 | Synthetic data only. Switched campaign, swapped paths and wrong revision all rejected |
| SizeBudgetTest | 6 passed | Archive limits and comparison identity |
| Seam check | 20 contracts, 38 files, 3 JVM signatures | Both selector mutations detected |
| [Ledger audit](ledger-audit.md) | 71 findings across 53 IDs at c6a4cd05 | Exit 1 across 3,542 reachable commits |
| [Simplicity review](simplicity-report.md) | 25 modules, 263,509 Kotlin lines, 114,525 production, 252 public decisions and 33 interface pairs at fea8aff5 | No image changes since ac865d96. Coverage and comparison pending |

### Later joined checks

- Both notebook transitions recovered at 42dda91d. Both carried journeys
  at e71f2b66 passed their mounted checks. They reached 82/90 and 81/90
  with 85 distinct answers combined. The slice still requires 90 first-right.
- At ac865d96 the three accessibility checks reported 58 undersized
  targets and 23 overlaps across 354 observations, 6,584 nodes and
  444 contrast checks. Preserve the five earlier truncations separately.
- At 5b98eaf2 the [three departure checks](phase-23-report.md#p2325--focus-restoration-at-5b98eaf2)
  passed in 80.558 s. Retaining focus during pause produced a duplicate save.
- The three episode routes failed on 85d1563ec. A private check on
  ac7bcc2c passed 3/3. D's corresponding change joined at 81422850.
  At 4d0c66a5 [all three routes passed](phase-25-report.md#p2512--joined-routes-and-media-at-4d0c66a5)
  in 282.085 s. Eight of nine comparisons matched across two suites,
  four in ArtPlaceholderGoldenTest and four in MediaShotsTest. In
  MediaShotsTest the first light placeholder pair differed
  at 7,110 of 376,980 pixels by direct RGBA comparison. There is no
  acceptance for the remaining images or subsequent chat changes.

- At b4671b1a [nine notification and five selection cases](phase-25-report.md#p2512--notification-actions-and-media-selection-at-b4671b1a)
  passed. The same passage comparison failed. Its rendered frame
  matched the earlier failing render byte for byte. The held-day
  comparison remains a separate open case.
- At 67d68822 [the save and compatibility checks](phase-25-report.md#p2523--saved-notifications-at-67d68822)
  passed 14/14 and 4/4. The guard flagged one change to the decoder.
  After review, the 38 source fingerprints and three API signatures
  matched on 619e4ffe8. The next-chat restart passed there.
- At 2723d445 [eleven lock checks](phase-25-report.md#p2512--lock-actions-at-2723d445)
  passed. At 171ca0e5 [four card and six replay checks](phase-25-report.md#p2512-and-p2523--lock-notices-and-replay-at-171ca0e5)
  passed. The retained tap refused twice with zero dispatches. One
  fresh press routed once. The next preview survived and a missing
  replay row no longer advanced the restored position.
- At 04efd89d [22 chat list and menu checks](phase-25-report.md#p2512--chat-list-and-menu-at-04efd89d)
  passed. The restored controls cover interruptions, search and
  selection. The three-scale and image findings remain open.

- At 2a79031e the [twenty multipart recovery checks](phase-25-report.md#p2523--multipart-notices-at-6436ccdc)
  passed after the decoder review. At 7e162d22, [35 recovery checks](phase-25-report.md#p2523--numbered-and-legacy-previews-at-7e162d22)
  passed. Three additional inconsistent-save checks failed. Two
  restored a future numbered reply and one retained a negative part.
  At 8501ddd0 [62 checks](phase-25-report.md#p2523--focus-interrupted-drafts-and-holds-at-8501ddd0)
  passed, including the three regressions. A separate synthetic
  unnumbered preview appeared early during a partial hold. At de3c9327
  all three variants passed through both lock waits in HoldRecapTest.
  These changes are outside hosted candidate c6a4cd05.
- At d98c58b8 [21 focused checks](phase-25-report.md#p2512--reachable-controls-at-d98c58b8)
  passed. At b535c37c ten chat checks passed. A separate [fast cancel
  probe](phase-25-report.md#fast-cancellation-still-fails) revived the
  old reveal in three of three cases.
- At 803d28fa all four native report controls passed. At 483fbc4d all
  57 selected phone, chat and verifier methods passed. The one formatting
  failure was corrected at ed8d49b9. All [eight focused controls](phase-25-report.md#focused-confirmation-at-ed8d49b9)
  passed, including the 47 px banner and five cancellation cases.
- At 3b9d598f all 53 focused methods passed. A detekt finding in the
  scale fixture was resolved at 979d0c85, where [24 scaled pairs](phase-25-report.md#text-geometry-at-3b9d598f)
  and both affected Kotlin checks passed. P25.12 still needs the app
  and device evidence.
- The [three application methods](phase-25-report.md#p2512--joined-application-measurement-at-979d0c85)
  failed at 979d0c85 with 58 short targets in 354 observations.
  The audit measured 6,585 nodes and reported zero text overlaps and
  zero clipped text issues. All 58 targets remain open.
- The [nested Android controls](phase-25-report.md#p2512--inner-android-dispatch-at-247a8809)
  at 247a8809 passed 12 layouts. Of 48 taps, 22 clicked the inner
  button and 26 had no recorded recipient. The root-level application
  findings remain open.
- At fea8aff5 the [ten chat checks](phase-25-report.md#p2512--transcript-presses-and-date-clearance-at-fea8aff5)
  passed in 485 s after three faults were caught and removed. These
  checks cover date clearance and transcript activation. The 20 px
  strip still reported a 44 px touch height. Both picture comparisons
  and all three app methods remain open.

## Measured budgets and outstanding evidence

| [Budget](../budgets.md) | Earlier evidence | Joined release status |
| --- | --- | --- |
| Base and 3D | [5,161,409 / 15,000,000 bytes and 3,181,883 / 6,500,000](../size.md), packs excluded | Final paired size pending |
| Episode pack and media | Staged maximum 20,206 / 60,000 bytes | Mean media against 8 MB and final asset limits pending |
| Decode and replay | [Joined 211](phase-23-report.md#p2325--hosted-result-on-c6a4cd05) recorded six medians from 3.076 to 10.629 ms | All six below 15 ms. Replay passed at 66,312.80888743211 inputs/s against 20,000 |
| History and late load | History 7,940 µs and late load 23,953 µs at c6a4cd05 | Both passed below 10,000 and 40,000 µs respectively |
| Saved startup | Three warmups and nine trials at c6a4cd05 | 91.245196 ms passed below 120 ms |
| Apply input and season search | P95 limit 2 ms per input, 10 ms per search | Both pending. Replay throughput cannot establish latency |
| Mid-episode save | [LoaderTest](phase-10-report.md) measured 11.301 ms median over 11 opens against 40 ms | Joined run and 80 ms phone check pending |
| Phone budgets | [Floor and reference limits](device-report.md) include cold start, lock, response, scroll, memory, decode and save | All [hardware observations](pending-device.md) pending |
| Robot campaign | Three mini seasons and three planted violations detected | Target of 24,000 seasons with zero faults or dead ends in under 90 s pending on final packs |

The mounted runs at 3aac34a1 reached six endings and
five committed pages on both routes. The first-right route settled 82
of 90 definitions in 82 submissions. The seeded route settled 81 in 108
submissions. See [the per-episode accounting](phase-25-report.md) for the
conditional skips. The two route tables span 85 distinct questions. Neither
route proves 90 first-right answers.

On a19eac55 the seeded route rendered five generic events, all app.notice,
and zero generic message bodies. First-right stopped at Episode 5 input 8.
Ten lifecycle journeys retained zero watched objects. The demo passed both
episodes and kept its save separate. The midpoint restored correctly 12/12
times but its nine-read median was 152.649237 ms against 120 ms. On 04c61399
the interruption case reached all 40 points and the correct final hash but
failed the older-chat scroll assertion. Those measurements predate the
latest integration. A separate solo check on 9a35e652 verified ten mounted
files including six episodes and no demo files. At 3aac34a1 the paired reader verified both
modes together. Both carry routes completed at that revision. Each used five
app.notice fallbacks and zero generic bodies. The routes share 78 settled
questions and miss five on both. The reader at 5327cc4b rejected the season fact because first-right
still falls eight short of 90.
The later 8215629c driver and typed checks passed. At e206f6b8 all three
text sizes failed. At 1f0d204e the revised interruption driver and both
catalog modes passed their tests. A new joined journey must include the
subsequent chat and alert changes and use one revision for all evidence.

P13.21 rejected two required metadata fields in an unsigned 15,995,739-byte
trial bundle with 16 stand-ins. The later P25.11 scanner passed 11 fixture
checks. At 5d7301cc the individual archive checks passed 19/19
and at aa1d9a3e the independent export checks passed 8/8. Both use fixtures.
The real signed pair, two matching exports and download size remain open.

## Inferred risks and deviations

P24.10 remains open for hardware verification. The standalone selector supports
ASTC. [Filament 1.82.0](../questions/E.md) chooses ETC2, BC3 or RGBA8 in its
native loader and exposes no ASTC override through the Android API.

The R123 mounted checks cover chat departure and re-entry on the D pin.
At ae6bf065 with the four proposed chat files from 631700a9, a separate
single-thread probe exposed an enabled history action that rejected a
fresh press while focus was absent. The same row remained 21 dp high.
After refocusing and clipping again, a fresh press exposed 56 dp. The corrected version joined at
bac536ed and passed the null-focus check. A retained action could still
scroll the conversation behind the shade there. The synthetic check
at 3306be5c rejected all four stale actions. The 81 accessibility
findings at ac865d96 remain open. The final
candidate still needs matching evidence for the chat and header,
both focus paths and a reviewed sheet of captures.
The preview omits unreached journey frames. Internal staging adds clearly marked
photo and card placeholders and reuses existing ambience for three missing
voice slots. Neither stand-in playback nor a reference image measures suspense.

## Pending evidence and owner decision

The final candidate still needs both carried walks, interruption recovery,
paired title checks, an accessibility pass, the campaign, a release audit,
complete coverage and the fresh-clone checks. Obtain the
owner's decision after an uninterrupted session and review the remaining
[art and sound work](../sound-brief.md) and [model brief](../model-brief.md).
There is no completion tag or distribution approval.
