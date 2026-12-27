# Simplicity review · Book 1 integration

## Sources at de1d644d and e4f1dcb9

The 25 module paths gained 3,510 Kotlin lines overall and 713 in production.
Of 94 changed Kotlin paths, 79 were modified and 15 were added. No tracked
PNG, JPEG or WebP changed between the two revisions. This is a file comparison.
Image verification and the full gate still require the same candidate.

Keep the import policy with its shared scanner in `CheckPurityTask.kt`.
This is the sole file above 300 lines, at 320. Both checks use the same
position calculations for comments and string templates. No function
exceeded 60 lines. One test starting at line 120 of
`CheckReleaseContentsTaskTest.kt` measured 115 lines under the old parser.
The corrected scanner recognizes quotes inside interpolation and reports
the actual six lines. The limit did not change.

Run `python3 tools/loc_report.py --seam PhoneHost --seam AppPlugin --seam SurfacePlugin --seam Fx`.
Add `--coverage build/reports/kover/report.xml` with an aggregate report
from the same gate. No branch result is available from the source scan.
Check module coverage, mixed branch hits and multi-line bodies separately.
An empty report now fails instead of supplying a zero.

| Module | Before | After | Production before | Production after |
| --- | ---: | ---: | ---: | ---: |
| `app` | 16,113 | 16,426 | 5,465 | 5,465 |
| `apps/chat` | 49,075 | 49,216 | 20,100 | 20,150 |
| `apps/evidence` | 10,530 | 10,530 | 4,419 | 4,419 |
| `apps/files` | 4,295 | 4,295 | 2,218 | 2,218 |
| `apps/ledger` | 2,414 | 2,414 | 1,693 | 1,693 |
| `benchmark` | 767 | 767 | 67 | 67 |
| `build-logic` | 203 | 203 | 203 | 203 |
| `build-logic/convention` | 4,808 | 5,370 | 3,908 | 4,103 |
| `engine` | 35,506 | 35,522 | 15,280 | 15,284 |
| `kernel` | 2,580 | 2,580 | 1,416 | 1,416 |
| `media` | 6,338 | 6,778 | 3,333 | 3,422 |
| `platform` | 2,319 | 2,319 | 1,359 | 1,359 |
| `render/fx` | 1,926 | 2,037 | 1,048 | 1,048 |
| `render/scene3d` | 5,943 | 6,098 | 3,677 | 3,715 |
| `script/cli` | 3,525 | 3,525 | 2,096 | 2,096 |
| `script/compiler` | 22,646 | 22,802 | 12,036 | 12,075 |
| `script/model` | 6,285 | 6,371 | 4,263 | 4,296 |
| `sim` | 6,803 | 6,803 | 3,169 | 3,169 |
| `surfaces` | 16,825 | 16,931 | 6,729 | 6,733 |
| `testkit` | 1,036 | 1,036 | 660 | 660 |
| `ui/hub` | 1,387 | 1,387 | 954 | 954 |
| `ui/kit` | 6,539 | 6,539 | 2,896 | 2,896 |
| `ui/phone` | 25,598 | 27,022 | 10,866 | 11,127 |
| `ui/settings` | 660 | 660 | 377 | 377 |
| `ui/testkit` | 1,700 | 1,700 | 1,198 | 1,198 |
| **Total** | **235,821** | **239,331** | **109,430** | **110,143** |

## Interface review

The name scan found 33 candidates with one named implementation. Anonymous objects and delegation need manual review.

| Interface | Implementation | Decision |
| --- | --- | --- |
| `ArgumentOffers` | `ArgumentLinks` | Retain the adapter between argument offers and phone navigation. |
| `BedTrack` | `Track` | Retain the audio track boundary used to test loop transitions without hardware. |
| `BubbleCanvas` | `DrawTarget` | Retain the drawing boundary for the chat renderer. |
| `ChatImageErrors` | `BoundImages` | Retain the chat contract for image loading failures. |
| `ChatLoopAssets` | `BoundImages` | Retain the chat contract for title-specific loop assets. |
| `ClipTransport` | `ExoClipTransport` | Retain the playback boundary for substituting the player during tests. |
| `CueOutput` | `AndroidCues` | Retain the Android audio output boundary. |
| `CueTarget` | `Feedback` | Retain the delivery boundary between session cues and app feedback. |
| `Director` | `RevealLoop` | Keep reveal control separate from session persistence so the virtual clock can drive the same loop as the phone. |
| `EngineDriver` | `ProcessEngine` | Retain the renderer lifecycle boundary exercised by EngineHolderTest. |
| `FaultSink` | `NativeViewer` | Retain fault injection and fallback routing exercised by FaultMatrixTest. |
| `FileSearch` | `BoundFileSearch` | Keep the selector that returns file identities and first matching line numbers without granting the UI storage access. |
| `FileSpace` | `AndroidFileSpace` | Retain the hardware storage check exercised by AndroidFileSpaceTest. |
| `FrameClock` | `AndroidClock` | Retain the deterministic clock boundary exercised by RenderLoopTest. |
| `GestureTarget` | `SurfaceTarget` | Retain the motion adapter exercised by ViewerGesturesTest. |
| `GraphPorts` | `AndroidPorts` | Keep the platform adapter separate from the composition root. |
| `GroupWords` | `GroupLexicon` | Retain the localized group language contract. |
| `HapticRequest` | `Channel` | Keep the hardware request channel separate from pattern selection. |
| `HubSource` | `HubBridge` | The hub loads a catalog and requests resets through this boundary. Only the host can commit them. |
| `LoopBudget` | `SessionLoops` | Keep the session loop limit outside individual message cells. |
| `MediaBodyServices` | `InstalledBodies` | Retain the chat row adapter that selects the installed body renderer and its fallback. |
| `ModelDriver` | `NativeModel` | Retain the loader boundary exercised by ModelLoaderTest. |
| `NotebookReader` | `BoundNotebookReader` | Keep bookmark writes and signed-page reads behind the selector so the UI cannot edit session state directly. |
| `PackCodec` | `CanonicalGzip` | Retain the versioned binary format boundary. |
| `PhoneSearch` | `BoundPhoneSearch` | Retain title-scoped search binding outside the phone UI. |
| `ProofPresentation` | `InstalledProof` | Retain the boundary between proof state and the installed evidence UI. |
| `Sleeper` | `ClockSleeper` | Retain the controllable delay boundary for virtual-time runs. |
| `Stages` | `EmptyStages` | Keep the diagnostic pipeline in compileWith. CompilerShapeTest proves the empty implementation cannot emit a playable pack. |
| `SurfaceDriver` | `NativeRenderer` | Retain swap-chain lifecycle isolation exercised by SwapChainOwnerTest. |
| `SystemNotifier` | `NoOpSystemNotifier` | Retain the deliberate no-op notification policy for offline play. |
| `Tilt` | `SensorTilt` | Retain sensor isolation for the still-image fallback. |
| `TomlSource` | `ParsedToml` | Keep parsed values and one-based source positions together so a type error can identify its field. |
| `VisibleSurface` | `FilamentSurface` | Retain the projection boundary exercised by HotspotMathTest. |

## Public declarations

The [review list](simplicity-review.csv) covers all 256 candidates in this snapshot. It records a reason for every proposed decision. Blank caller cells mean that no separate same-module source file was confirmed. Registered Android components, Gradle entry points, same-file uses and binary compatibility members have an explanation in the last column. Visibility and removal recommendations still need confirmation against the final joined sources and any public API obligations.

The scanner checks names with explicit `public` in main, hub, solo and release sources against Kotlin references in other modules, including tests and benchmarks. It groups same-file overloads. Implicit visibility, constructors, reflection, operators called through syntax and unrelated names can affect the result. A candidate alone cannot justify removing a declaration.

Of the 256 entries, 202 have same-module caller references.
The new opening-clock projection leaves firstStoryTime in the public
engine API. Retain it for compatibility. The new reportPhoneHeader
modifier belongs at the measured chat boundary. On this pin the test
header uses it. Real chat alignment remains a separate check.

### Names outside the candidate list

The two scans share the following seven differences from b8cd7595.

| Previous row | Current evidence | Recommendation |
| --- | --- | --- |
| Revealed.storyDate | EarlierEpisodesTest.kt:138 reads view.storyDate from apps/chat. | Keep cross-module access. |
| SessionStorage | EarlierEpisodesTest.kt:196 constructs the engine storage value. | Keep the public constructor used in chat tests. |
| CrashGuard.debugText | Recovery.kt:136 and RecoveryTest.kt:65 use the report property. | Keep the diagnostic property available to app recovery. |
| EventKinds.CALL_DIALING | PillText.kt:98 uses the same name on LexKeys. DefaultGrammar.kt:108 uses EventKinds. | Retain the original compiler visibility review separately. The lexical match does not prove a new caller. |
| EventKinds.CALL_MISSED | PillText.kt:93 uses LexKeys, while DefaultGrammar.kt:84 uses EventKinds. | Recheck the original compiler-local proposal with TimeResolver before changing visibility. |
| Present.Reply | LoweredEpisode.kt:29 maps this variant. QuoteGestures.kt:51 uses Icons.Reply. | Preserve the compiler variant. The icon does not consume it. |
| Icons.Grid | InstalledSurfaces.kt:255 supplies this fallback icon outside ui/kit. | Keep public. Discard the prior proposal to narrow it. |

The corrected scan also sees six names used in `LooseDraft.kt`.
Lines 114, 120, 129 and 171 use Item.BranchOpen, RawLine.Candidate and
MediaTags.extract. Retain these across modules. They do not call the
same-named BranchOpen types in RawLine and RawItem or Effects.extract.
Keep those three prior visibility reviews open for the compiler owner.
No visibility change or removal is justified by a simple name collision.

The original 14 tests covered declaration recognition. The expanded
suite passed 17/17. Disabling interpolation recognition broke a targeted
case and the restored sources passed. Empty and zero-only XML also failed
as intended. Earlier inventories remain available at b8cd7595 and 924d04dd.

## Joined source check at 7da7bc04

Seven of the 25 module totals changed after e4f1dcb9. The other 18
retain their earlier totals. The source changes include later feature and
test work. The file comparison found zero changed PNG, JPEG or WebP files.
Image verification and branch coverage on the selected revision remain due.

| Module | Earlier | Joined | Production earlier | Production joined |
| --- | ---: | ---: | ---: | ---: |
| `app` | 16,426 | 17,330 | 5,465 | 5,470 |
| `apps/chat` | 49,216 | 50,090 | 20,150 | 20,363 |
| `apps/evidence` | 10,530 | 10,653 | 4,419 | 4,458 |
| `build-logic/convention` | 5,370 | 5,434 | 4,103 | 4,112 |
| `render/scene3d` | 6,098 | 6,274 | 3,715 | 3,757 |
| `ui/phone` | 27,022 | 27,237 | 11,127 | 11,132 |
| `ui/testkit` | 1,700 | 1,986 | 1,198 | 1,238 |
| All 25 | 239,331 | 241,973 | 110,143 | 110,496 |

The 33 interface pairs match the decisions above. CheckPurityTask.kt remains
the only file over 300 lines, at 320. No block function exceeded 60 lines.
All 255 public candidates have decisions in the 256-row historical review.
The extra row covers reportPhoneHeader. ThreadHeader.kt now uses the modifier
from another module, confirming the original decision to keep it public.

## Joined source check at c0c2f850

Since 7da7bc04, 87 Kotlin files changed and 33 were added. The diff
added 7,799 lines and removed 617. Production gained 1,584 lines. The
remaining increase covers 5,202 test lines, 334 debug test lines and 62
app debug lines. The two Gradle scripts are outside these totals.
Fourteen modules changed. Eleven retained both counts.

| Module | Earlier | Joined | Production earlier | Production joined |
| --- | ---: | ---: | ---: | ---: |
| `app` | 17,330 | 18,664 | 5,470 | 5,470 |
| `apps/chat` | 50,090 | 51,620 | 20,363 | 20,936 |
| `apps/evidence` | 10,653 | 10,779 | 4,458 | 4,476 |
| `apps/files` | 4,295 | 5,107 | 2,218 | 2,415 |
| `build-logic/convention` | 5,434 | 6,172 | 4,112 | 4,319 |
| `engine` | 35,522 | 35,753 | 15,284 | 15,297 |
| `media` | 6,778 | 6,817 | 3,422 | 3,425 |
| `render/scene3d` | 6,274 | 6,275 | 3,757 | 3,757 |
| `script/cli` | 3,525 | 3,576 | 2,096 | 2,102 |
| `script/compiler` | 22,802 | 22,915 | 12,075 | 12,103 |
| `script/model` | 6,371 | 6,407 | 4,296 | 4,301 |
| `sim` | 6,803 | 6,850 | 3,169 | 3,176 |
| `ui/phone` | 27,237 | 29,219 | 11,132 | 11,613 |
| `ui/testkit` | 1,986 | 2,128 | 1,238 | 1,284 |
| All 25 | 241,973 | 249,155 | 110,496 | 112,080 |

All 254 current visibility candidates have a decision. The earlier review
keeps two additional rows for declarations now used across modules.
SessionThreadListTest in apps/chat mounts EvidenceDockTab to check
clearance and independent taps. Keep the public entry point for this
test. The earlier suggestion to remove it assumed only a local caller.
The decision for reportPhoneHeader stands.

All 33 interface pairs are unchanged. The single long file remains
CheckPurityTask.kt at 320 lines. Keep the shared position calculations.
Zero block functions exceeded 60 lines. No tracked PNG, JPEG or WebP
changed. Aggregate branch coverage, actual reference comparison and the
gate remain outstanding on the selected candidate.

## Sources at c0c2f850 and 3cbc1645

The source inventory covered 2,386 tracked Kotlin files across the
same 25 modules. Seventy-two paths changed, adding 3,696 lines and
removing 243. The net change was 3,453 lines, including 802 production
lines. Eight modules changed.

| Module | Earlier | Joined | Production earlier | Production joined |
| --- | ---: | ---: | ---: | ---: |
| `app` | 18,664 | 18,881 | 5,470 | 5,470 |
| `apps/chat` | 51,620 | 53,516 | 20,936 | 21,564 |
| `engine` | 35,753 | 36,213 | 15,297 | 15,319 |
| `render/scene3d` | 6,275 | 6,280 | 3,757 | 3,757 |
| `script/compiler` | 22,915 | 23,024 | 12,103 | 12,119 |
| `script/model` | 6,407 | 6,444 | 4,301 | 4,324 |
| `ui/phone` | 29,219 | 29,713 | 11,613 | 11,644 |
| `ui/testkit` | 2,128 | 2,363 | 1,284 | 1,366 |
| All 25 | 249,155 | 252,608 | 112,080 | 112,882 |

All 253 current visibility candidates have a decision in
[simplicity-review.csv](simplicity-review.csv). Retain the earlier
decision for FrameHistory.poll as well. The activity test rule calls
poll on a concurrent queue. The shared spelling removed the method
from the name-based list. ViewerActivity still calls FrameHistory.poll
when measuring submitted frames. Keep rememberPageAccess public because
MessengerScreen in apps/chat uses it to check the active phone page.

The same 33 interfaces have one implementation. Keep the shared scanner
in CheckPurityTask.kt, the only file above 300 lines at 320. No block
function exceeded 60 lines. The comparison found no changes to tracked
PNG, JPEG or WebP references in scope. The actual reference comparison,
aggregate branch coverage and a passing gate on the same revision
remain outstanding.

## Sources at 3cbc1645 and d4f66df8

The Kotlin sources at d4f66df8 match joined 170 at 61bda4e5. This
comparison covers all 2,392 tracked source files across 25 modules.
Six modules changed. The other 19 retain both earlier totals.
The 40 changed paths added 1,305 lines and removed 207. All six new
files are tests. Fifteen production files added 150 lines and removed 56.

| Module | Earlier | Joined | Production earlier | Production joined |
| --- | ---: | ---: | ---: | ---: |
| `app` | 18,881 | 18,880 | 5,470 | 5,470 |
| `apps/chat` | 53,516 | 54,340 | 21,564 | 21,637 |
| `apps/evidence` | 10,779 | 10,784 | 4,476 | 4,476 |
| `build-logic/convention` | 6,172 | 6,206 | 4,319 | 4,319 |
| `ui/kit` | 6,539 | 6,614 | 2,896 | 2,896 |
| `ui/phone` | 29,713 | 29,874 | 11,644 | 11,665 |
| All 25 | 252,608 | 253,706 | 112,882 | 112,976 |

Keep the upright hinge case in PhoneHinge.kt for PhoneFrameShotsTest.
The new Alignment.Vertical in ArtPlaceholderView.kt shares a name with
PhonePosture.Vertical. That spelling explains why the inventory no longer
flags the latter. The hinge still has the same caller. All 252 current
visibility candidates have individual [decisions](simplicity-review.csv).
Keep the earlier decisions for all 33 unchanged interface pairs and the
shared purity scanner, still the only file over 300 lines at 320.
No block function exceeds 60 lines.

No tracked image changed in the comparison. The two outstanding image
mismatches still require measured comparisons. Aggregate branch coverage,
review of uncovered branches and a passing gate remain open.

## Joined 171 source delta at a5a5601d

Only the chat module changed since d4f66df8. The other 24 module
counts remain as above. The placement guard adds 40 production
lines net. Its two-layout regression adds 184 test lines. The two
files measure 226 and 184 lines. Their longest block functions
measure 42 and 35 lines. Neither file adds an explicit public
declaration or a new interface. Keep the private placement guard
to retire actions when an ancestor hides a row without changing
the lazy list's visible keys.

| Module | Earlier | Joined | Production earlier | Production joined |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 54,340 | 54,564 | 21,637 | 21,677 |
| All 25 | 253,706 | 253,930 | 112,976 | 113,016 |

This is a two-file delta. The full inventory remains tied to
d4f66df8. Actual image comparisons and branch coverage remain open.

## Source inventory at af3b90af

The full count on joined 172 covers 2,393 files. The six changed
paths since d4f66df8 added 404 lines and removed eight. Four production
files added 108 lines and removed seven. All other modules retain
their counts.

| Module | At d4f66df8 | At af3b90af | Production at d4f66df8 | Production at af3b90af |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 54,340 | 54,564 | 21,637 | 21,677 |
| `engine` | 36,213 | 36,385 | 15,319 | 15,380 |
| All 25 | 253,706 | 254,102 | 112,976 | 113,077 |

All 252 visibility candidates and 33 interface pairs are unchanged.
Keep their existing decisions and the shared 320-line purity scanner.
No block function exceeds 60 lines. No reference file changed.
The inventory cannot establish image equality or branch coverage.

## Source inventory at e71f2b66

The 25 modules contain 2,396 Kotlin files. Relative to af3b90af the
17 affected files gained 761 lines and lost 145. The nine changed
production files were all in the phone module. They gained 212 and
lost 70. The app changes are confined to tests. Counts in the other
23 modules are unchanged.

| Module | At af3b90af | At e71f2b66 | Production at af3b90af | Production at e71f2b66 |
| --- | ---: | ---: | ---: | ---: |
| `app` | 18,880 | 18,952 | 5,470 | 5,470 |
| `ui/phone` | 29,874 | 30,418 | 11,665 | 11,807 |
| All 25 | 254,102 | 254,718 | 113,077 | 113,219 |

All 252 visibility decisions and 33 interface pairs still match.
The 320-line purity scanner remains the only file over 300 lines.
No block function exceeded 60 lines. No reference file changed.
The hosted coverage review was skipped at af3b90af. Coverage and
actual image equality remain open on the newer revision.

## Source inventory at ac865d96

From e71f2b66 to ca8f4060, 13 Kotlin files gained 459 lines and lost
52. The capture guards changed tests only. The three chat production
files gained 42 lines net. The next two engine changes added 141 and
48 lines while removing 26 and one respectively. Together they add 55
production lines. All 21 other modules retain their prior counts.

| Module | At e71f2b66 | At ac865d96 | Production at e71f2b66 | Production at ac865d96 |
| --- | ---: | ---: | ---: | ---: |
| `app` | 18,952 | 19,053 | 5,470 | 5,470 |
| `apps/chat` | 54,564 | 54,747 | 21,677 | 21,719 |
| `ui/testkit` | 2,363 | 2,486 | 1,366 | 1,366 |
| `engine` | 36,385 | 36,547 | 15,380 | 15,435 |
| All 25 | 254,718 | 255,287 | 113,219 | 113,316 |

At joined 183 all 252 visibility decisions and 33 interface pairs
still match across 2,398 files. Only the shared purity scanner exceeds
300 lines, at 320. No block function exceeded 60 lines. No reference
changed. Actual comparisons and coverage review remain open.

## Source inventory at ac7bcc2c

Compared with ac865d96, seven production paths gained 91 lines and
lost 38. Six test paths gained 314 and lost 37. Only two modules
changed. The private EpisodeChat experiment is excluded.

| Module | At ac865d96 | At ac7bcc2c | Production at ac865d96 | Production at ac7bcc2c |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 54,747 | 54,953 | 21,719 | 21,741 |
| `ui/phone` | 30,418 | 30,542 | 11,807 | 11,838 |
| All 25 | 255,287 | 255,617 | 113,316 | 113,369 |

The 2,398 files still have 252 reviewed visibility decisions and
33 interface pairs. Only CheckPurityTask.kt exceeds 300 lines at 320.
No block function exceeded 60 lines. No image file changed. Actual
image comparisons and branch coverage remain open.

## Source inventory at 5b98eaf2

Compared with ac7bcc2c, nine Kotlin files gained 335 lines and lost
40. The three production files gained 38 lines and lost 21. E and
e189_watch matched all 50 module counts. The unchanged modules retain
their previous totals.

| Module | At ac7bcc2c | At 5b98eaf2 | Production at ac7bcc2c | Production at 5b98eaf2 |
| --- | ---: | ---: | ---: | ---: |
| `ui/phone` | 30,542 | 30,640 | 11,838 | 11,845 |
| `ui/testkit` | 2,486 | 2,683 | 1,366 | 1,376 |
| All 25 | 255,617 | 255,912 | 113,369 | 113,386 |

There are 2,398 Kotlin files, including 1,124 production files. The same
252 public candidates have decisions and all 33 interface pairs match.
Only CheckPurityTask.kt exceeds 300 lines at 320. Zero block functions
exceed 60 lines. No tracked reference image changed in scope. Rendering
comparisons and full branch coverage remain open.

## Source inventory at 4d0c66a5

Compared with 5b98eaf2, five Kotlin files gained 120 lines and lost
28. The thumbnail file gained 20 lines and lost one. The other four
paths are tests. e189_watch independently counted the net growth
of 92 total and 19 production lines, with no new long file.

| Module | At 5b98eaf2 | At 4d0c66a5 | Production at 5b98eaf2 | Production at 4d0c66a5 |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 54,953 | 55,044 | 21,741 | 21,760 |
| `surfaces` | 16,931 | 16,932 | 6,733 | 6,733 |
| All 25 | 255,912 | 256,004 | 113,386 | 113,405 |

All 2,398 paths remain. The candidate lists for visibility and
single implementations did not change. All 252 visibility decisions
and 33 pairs still match. One file exceeds 300 lines. Zero block
functions exceed 60 lines. Zero reference images changed in scope.
Coverage and actual image comparison remain separate checks.

## Source inventory at ba38cc26

Six chat files gained 102 lines and lost 41 compared with 4d0c66a5.
Three production paths gained 45 and lost 21. e189_watch independently
matched both deltas. The other 24 modules did not change.

| Module | At 4d0c66a5 | At ba38cc26 | Production at 4d0c66a5 | Production at ba38cc26 |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 55,044 | 55,105 | 21,760 | 21,784 |
| All 25 | 256,004 | 256,065 | 113,405 | 113,429 |

The file count remains 2,398. All 252 visibility decisions still apply
and the same 33 single-implementation pairs remain. One file exceeds
300 lines, zero block functions exceed 60 lines and there were zero
reference image changes in scope. Actual pixel comparisons remain
separate from this source inventory.

## Source inventory at 4bbd51aa

Since ba38cc26 five engine files gained 69 lines and lost 17. One
161-line test file was added. The other 24 modules did not change.
e189_watch independently matched both deltas.

| Module | At ba38cc26 | At 4bbd51aa | Production at ba38cc26 | Production at 4bbd51aa |
| --- | ---: | ---: | ---: | ---: |
| `engine` | 36,547 | 36,760 | 15,435 | 15,487 |
| All 25 | 256,065 | 256,278 | 113,429 | 113,481 |

The 2,399 Kotlin files retain 252 reviewed visibility decisions and
33 identical interface pairs. Only CheckPurityTask.kt exceeds 300
lines at 320. No block function exceeds 60 lines. No reference file
changed in scope. The failed passage comparison at 4d0c66a5 still
needs resolution. Aggregate coverage remains open.

## Source inventory at b4671b1a

Since the selected hosted revision 4bbd51aa, 14 files gained 424 lines
and lost 46. The six production files in the phone module gained 100
and lost 22. The two chat paths are test fixtures. e189_watch matched
the net changes of 378 total and 78 production lines.

| Module | At 4bbd51aa | At b4671b1a | Production at 4bbd51aa | Production at b4671b1a |
| --- | ---: | ---: | ---: | ---: |
| `apps/chat` | 55,105 | 55,205 | 21,784 | 21,784 |
| `ui/phone` | 30,640 | 30,918 | 11,845 | 11,923 |
| All 25 | 256,278 | 256,656 | 113,481 | 113,559 |

The 2,400 Kotlin files retain the same 252 visibility decisions and 33
interface pairs. There is still one file above 300 lines and no block
function over 60 lines. No source reference images changed. The hosted
measurement at 4bbd51aa excludes these 14 files' later changes.

## Source inventory at 67d68822

The decoder and its new synthetic recovery test add 166 lines and
remove one across two engine files since b4671b1a. Engine totals move
from 36,760 to 36,925 lines and from 15,487 to 15,503 in production.
e189_watch independently counted the same net changes of 165 and 16.

Across 25 modules there are 2,401 Kotlin files, 256,821 lines and
113,575 production lines. The same 252 public candidates have recorded
decisions and all 33 interface pairs match. The 320-line file remains
the only file over 300. No block function exceeds 60 lines. No reference
image changed. Aggregate branch coverage and visual equality are open.

## Source inventory at 2723d445

B's lock input change and its joined tests add 223 lines and remove
28 relative to 67d68822. The phone module moves from 30,918 to 31,113
lines, with production growing from 11,923 to 11,948. e189_watch
independently matched both adjusted files, including the no-frame test.

The 25 modules contain 2,402 Kotlin files, 257,016 lines and 113,600
production lines. All 252 public candidates retain their decisions.
The 33 interface pairs are unchanged. One file has 320 lines and no
block function exceeds 60. No reference image changed. Rendered equality
and aggregate branch coverage remain open.

## Source inventory at 171ca0e5

Since 2723d445, five files gained 129 lines and lost three. Phone
grew by 37 lines to 31,150 and engine by 89 to 37,014. Production
grew by five phone lines to 11,953 and eight engine lines to 15,511.
e189_watch independently matched all five input and output files and
the net changes. The temporary callback probe is outside this tree.

Across 25 modules, 2,402 Kotlin files contain 257,142 lines including
113,613 in production. The same 252 public candidates have decisions
and all 33 interface pairs match. One 320-line file exceeds 300 and
no block function exceeds 60. Reference images did not change.
Aggregate branch review and rendered equality remain open.

## Source inventory at 04efd89d

Seven chat files gained 267 lines and lost 159 since 171ca0e5. Chat
now has 55,313 lines, up from 55,205. Production rose from 21,784
to 21,790. e189_watch independently matched the 108-line net change
and counted 297 lines in the longest changed file.

The 25 modules now contain 2,403 Kotlin files, 257,250 lines and
113,619 production lines. The 252 public candidates and 33 interface
pairs match their previous sets. One file exceeds 300 lines at 320 and
no block function exceeds 60. Reference images are unchanged.
Aggregate branch review and rendered equality remain open.

## Source inventory at 6436ccdc

Relative to 04efd89d the updated decoder and synthetic save fixtures
add nine lines and remove three. Engine grows from 37,014 to 37,020,
including 15,513 production lines, up from 15,511. e189_watch
independently matched the changes of six total and two production.

The 25 modules have 2,403 Kotlin files, 257,256 lines and 113,621 in
production. The same 252 public candidates have decisions and all 33
interface pairs match. Only one file exceeds 300 lines at 320.
No block function exceeds 60. No reference image changed. Aggregate
branch review and rendered equality remain open.

## Source inventory at 7e162d22

Since 6436ccdc, five engine paths gained 347 lines and lost 13.
The engine now contains 37,354 lines, including 15,538 in production.
Of the 334 additional lines, 25 are production and 309 are tests.

Across 25 modules there are 2,404 Kotlin files, 257,590 lines and
113,646 production lines. All 252 public decisions and 33 interface
pairs match. The existing 320-line file is the only one above 300.
No block function exceeds 60 lines. No reference image changed.
Aggregate coverage and rendered equality remain open.

## Source inventory at efa42898

The first two Files changes at ba71572b measured 5,362 module lines,
including 2,493 production. With the reader selection change these rose
to 5,510 and 2,555 respectively. Relative to 7e162d22, eleven paths
gained 552 lines and lost 149. Of the net increase, 140 lines are
production and 263 are tests. Two new files support tests.

Across 25 modules there are 2,406 Kotlin files, 257,993 lines and
113,786 production lines. All 252 public decisions and 33 interface
pairs match. One file remains above 300 lines at 320. No block
function exceeds 60 lines. No reference image changed. Aggregate
coverage and full visual comparison remain open.

## Source inventory at 1ba55621

Compared with efa42898, seven Kotlin files gained 127 lines and lost
29. The convention build gained 89 lines and the command line gained
nine. Production increased by 47 lines. The 25 modules contain 2,406
Kotlin files, 258,091 lines and 113,833 production lines. The 252 public
decisions and 33 interface pairs are unchanged. One file remains over
300 lines at 320. No block function exceeds 60. No reference image
changed. The aggregate review was skipped on c6a4cd05 and remains
open here as well.

## Source inventory at 8501ddd0

At 00e4c0db the four recovery files gained 171 lines and lost 63.
The engine had 37,462 lines, 15,544 in production. The decoder and
test then gained 23 lines and lost two. At 8501ddd0 the module has
37,483 lines and 15,547 production lines.

Across 25 modules the 2,406 Kotlin files contain 258,220 lines and
113,842 in production. Every one of the 252 public decisions and
33 interface pairs still matches. One existing file has 320 lines.
No block function exceeds 60 and no reference image changed. The
aggregate coverage and whole-app visual comparison remain open.

## Source inventory at f56cb771

The eight chat files and 17 phone files gained 878 lines and lost
53 since 2ffa27ef. Chat rose from 55,313 to 55,607 lines, including
21,864 in production. Phone rose from 31,150 to 31,681 lines,
including 12,020 in production.

The 25 modules now contain 2,411 Kotlin files and 259,045 lines,
113,983 in production. All 252 public decisions and 33 interface
pairs still match. The one 320-line file predates this change.
Zero block functions exceed 60 lines and zero images changed.
The combined coverage report and visual review remain outstanding.

## Source inventory at de3c9327

In the 24 changed Kotlin files since f56cb771, 1,981 lines were
added and 59 removed. The net additions are 1,437 in engine, 166
in chat, 93 in scene3d, 37 in the compiler and 189 in testkit.
Production grew by 147 lines. Across the 25 modules the 2,420
files contain 260,967 lines, including 114,130 in production.

All 252 public decisions and 33 interface pairs still match. One
pre-existing file is 320 lines and no block function exceeds 60.
No images changed. Coverage and visual acceptance are still open.

## Source inventory at 8eb900cf

Compared with de3c9327, seven Kotlin files gained 190 lines and
lost 61. Chat grew by 60, convention by 33 and simulation by 36.
Across 25 modules, 2,421 Kotlin files contain 261,096 lines and
114,166 production lines. The 252 public decisions and 33 interface
pairs still match. One pre-existing file is 320 lines and zero
block functions exceed 60. No images changed. Full coverage and
visual acceptance remain open.

## Source inventory at b535c37c

At d98c58b8, three files gained 263 lines and lost one against
8eb900cf. Kit gained 44 and testkit grew by 218. That brought the
total to 261,358 lines, including 114,170 production lines.

The four chat changes at b535c37c added 163 lines and removed 29.
Across 25 modules, 2,422 Kotlin files contain 261,492 lines and
114,210 production lines. All 252 public candidates match reviewed
decisions and the 33 interface pairs are unchanged. The one existing
320-line file remains. Zero block functions exceed 60 lines. Neither
comparison changed an image. Coverage and visual acceptance remain open.

### Source inventory at ed8d49b9

Relative to b535c37c, the 19 Kotlin paths added 1,290 lines and removed
380. Net changes were +2 in build conventions, +394 in phone, +206 in
chat and +308 in UI test support. The 25 modules now contain 2,428 Kotlin
files with 262,402 lines, including 114,420 in production. All 252 public
candidates still have reviewed decisions and the 33 interface pairs are
unchanged. CheckPurityTask remains the only file over 300 lines at 320.
Zero block functions exceed 60 lines. No image changed. Coverage and
visual review remain open.

### Source inventory at 979d0c85

Since ed8d49b9 the 12 Kotlin paths added 668 lines and removed 33.
Chat gained 163 lines and UI test support gained 472. Across 25 modules
the 2,434 Kotlin files contain 263,037 lines, 114,475 in production.
The same 252 public candidates have recorded reviews and the 33 interface
pairs are unchanged. CheckPurityTask remains at 320 lines. No other file
exceeds 300 lines and no block function exceeds 60. No reference image
changed. The final coverage and comparison evidence is outstanding.

### Source inventory at 247a8809

The two UI test support paths added 234 lines and removed six compared
with 979d0c85. The inventory counted 2,435 Kotlin files and 263,265
lines in 25 modules, including 114,494 production lines. The 252 public
candidates and 33 interface pairs remain unchanged, with each public
candidate reviewed. CheckPurityTask remains the only file above 300
lines at 320 and no block function exceeds 60. No image changed.

### Source inventory at fea8aff5

The five chat paths added 277 lines and removed 33 since 247a8809.
The 25 modules contain 2,436 Kotlin files and 263,509 lines, including
114,525 production lines. All 252 public candidates have recorded
reviews. The 33 single-implementation interface pairs are unchanged.
Only CheckPurityTask exceeds 300 lines at 320. No block function
exceeds 60 lines. No reference image changed.
