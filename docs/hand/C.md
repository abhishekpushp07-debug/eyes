# Session C · Repairs 75–88
Edition 14 · 20c3c2f6 from studio/d-20-25, work only on repair/c.
Part 1 · Keep the real bars clear, return to episode endings, give every scene time and legible text, use kit icons and release hidden questions.
Part 2 · Keep bookmarks through playback, finish the overlay and shade work, share the text cache and fix locks, alerts, repeated introductions and empty event rows.
Each part needs independent fault detection, restoration, a mount scan, module tests and GitHub gate/c.
The lead owns joins, verification, the watch on Episode 4–6, marks and pushes. No changes to the titles.
75 · Story bar and controls clear 48 px top, 120 px bottom and a corner cutout across 32 views. Built 4 with 1, checked 2 on both edges, watched 3.
76 · Restored the final lock on compacted saves. 8 tests, 1 ending fault caught, 2 restored. Built 4, checked 2, watched 3.
77 · Episodes 4–6 at NORMAL, 6 scenes, 4200–6792 ms on each last row. Built 2, checked 4 with a non-narration fault, watched 1.
78 · Episode 4 opens with the event. No invented heading, 28 dp to the first beat without a header. Built 2, checked 3 by hiding an explicit event.
79 · Kit controls, receipts and clocks. 12 checks, 2 rejected icon faults and 129 changed views including photo dismissal. Built 3, checked and watched 1.
80 · Saved 2 bookmarks mid-reveal through process death and another pause. 400 reopen comparisons, 200 with write failures. Built 4, checked 2, watched 1.
81 · A 48 dp gear dismisses the shade and calls settings once. Skipping the shared action broke settings and notices. All 4 checks passed after restoration. Built 1, checked 3.
82 · One timeline cache for 36 rows and 600 measured texts. Heap increase at most 1,899,072 bytes in the sample. Built 3, checked 2, watched 1.
83 · Reopened both consecutive locks. Reversing their order failed 1 check and restoring it passed all 4. Built 2, checked 1.
84 · Waiting for PHASE 22 FINISHED on D.
85 · Leaving after Send shows no self alert. The old behavior failed 1 check, and all 3 passed on restoration. Built 4, checked 1.
86 · E4 stopped twice before the repair. All 139 inputs now lead through 6 endings with every tool reachable. Built and joined by U workers, independently checked by disabling release, watched by 1.
87 · Dismiss and Open survive recreation. Two restore checks failed without the saved values, both passed restored. Optional A returns after B, replay starts fresh. Built 4, checked 1.
88 · Seven defaults, 2 mounted checks. Removing the recorder-off default failed 1, restoring it passed both. Authored text wins, matched ride updates stay on the card. Built 4, checked 3.
Part 2 checks to date · 47 engine, 13 chat, 10 mounted UI and 2 benchmark checks passed. E integrates both branches.

Part 1 · D joined once at bf81b865. Took D’s later tested picker benchmark correction 0e3a1a1d intact, without any further D merge. No C changes in app.
[Gate 51748046456](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51748046456) first caught stale Inspector references. The 13:55 decision allowed 9 mounted views on C. The watcher saw only the new icons in 21 px strips.
R86 is in part 1. At rows 6 and 10 a tap now advances immediately, otherwise the last grant stands 4,200 ms. Retried and reopened questions accept answers.
[Gate 51758769569](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51758769569) on 5f2959f7 named only PickerFrameTest in 1383 s. Took D’s 35e68c62 picker change and 6fdeca97 field quoting unchanged. All 625 rows have six columns.
P20.09 · 102 evidence checks, 60 pins, 14.658 ms local median. The hosted run decides against 16 ms.
[Gate 51762431786](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51762431786) named only engine coverage in 1535 s. Took D’s 7 session cases from e048e171, including argument, clock and search. No threshold changes.
464 engine cases passed with the 5 timing cases split out as on GitHub. Coverage reached 6150/6550 lines (93.89%). D’s checker caught both the attachment-length fault and the invalid clock choice.
Part 1 · Waiting for a hosted run of 581d8143f466e52fd963d51648db6cca0e94c0b0. [Gate 51766480357](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51766480357) ended before any step started. No result for the new coverage cases on GitHub.
Last mount scan · 0 in C, 21 elsewhere among 1031 production files.

Part 2 · All 11 targeted phone and chat tests passed on ccafe286. The joined 86 and 87 check exposed the tool after the grant, dismissed it and restored the question without a second introduction or input.
Part 2 · Six shade checks, purity and genericity passed on the code in a41b557a with B61’s unchanged declaration. Both editions still need a live gear check after E joins B and C. The gate waits for 84.
