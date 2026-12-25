# Session C · Repairs 75–85
Edition 14 · 20c3c2f6 from studio/d-20-25, work only on repair/c.
Part 1 · Keep the real bars clear, return to episode endings, give every scene time and legible text, use kit icons.
Part 2 · Keep bookmarks through playback, finish the overlay and shade work, share the text cache and fix locks and alerts.
Each part needs independent fault detection, restoration, a mount scan, module tests and GitHub gate/c.
The lead owns joins, verification, the watch on Episode 4–6, marks and pushes. No changes to the titles.
75 · Story bar and controls clear 48 px top, 120 px bottom and a corner cutout across 32 views. Built 4 with 1, checked 2 on both edges, watched 3.
76 · Restored the final lock on compacted saves. 8 tests, 1 ending fault caught, 2 restored. Built 4, checked 2, watched 3.
77 · Episodes 4–6 at NORMAL, 6 scenes, 4200–6792 ms on each last row. Built 2, checked 4 with a non-narration fault, watched 1.
78 · Episode 4 opens with the event. No invented heading, 28 dp to the first beat without a header. Built 2, checked 3 by hiding an explicit event.
79 · Kit controls, receipts and clocks. 12 checks, 2 rejected icon faults and 129 changed views including photo dismissal. Built 3, checked and watched 1.
80 and 85 · 4 owns session navigation and director alerts. 82 · 3 owns the chat text cache.
83 · 2 owns intermediate locks. 84 and 81 · 1 coordinates the single overlay and settings entry.
Wait for D’s Phase 22 finish before 84 and B’s repair 61 before 81. E integrates both branches.

Part 1 · Waiting on the nine Inspector references after joining D bf81b865. [gate/c 51748046456](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51748046456) on 3cbd13ae failed only ToolsTwoShotsTest.questionAndConfirmedSpot after 1240 s.
Local engine 448, phone 248, chat 509. Corrected the two failed chat checks and reran them successfully. P10.08 median 45.084 ms locally, passed on GitHub. Mount scan 0 in C and 21 elsewhere among 1030.
A nine-pair sheet from the mounted chat shows only the new back, call and video controls changed. All pixel changes fall in 21 px high header strips. See docs/questions/C.md.
