# Session C · Phone and playback
Edition 15 · Work on repair/c. E joins the branches and owns the whole gate. No further gate/c runs.
REPAIR C, PART 1 READY · ae49bb3699df3b80392bf500c0ce7846328231bd under orders 9186e01b.
REPAIR C, PART 2 READY · ae49bb3699df3b80392bf500c0ce7846328231bd under the same decision. Repair 84 moved to part 4.
At that head 0 unmounted in C, 21 elsewhere among 1031 main files. The live gear awaits both editions on the join.
75 · Story bar and controls clear 48 px top, 120 px bottom and a corner cutout across 32 views. Built 4 with 1, checked 2 on both edges, watched 3.
76 · Restored the final lock on compacted saves. 8 tests, 1 ending fault caught, 2 restored. Built 4, checked 2, watched 3.
77 · Episodes 4–6 at NORMAL, 6 scenes, 4200–6792 ms on each last row. Built 2, checked 4 with a non-narration fault, watched 1.
78 · Episode 4 opens with the event. No invented heading, 28 dp to the first beat without a header. Built 2, checked 3 by hiding an explicit event.
79 · Kit controls, receipts and clocks. 12 checks, 2 rejected icon faults and 129 changed views including photo dismissal. Built 3, checked and watched 1.
80 · Saved 2 bookmarks mid-reveal through process death and another pause. 400 reopen comparisons, 200 with write failures. Built 4, checked 2, watched 1.
81 · A 48 dp gear dismisses the shade and calls settings once. Skipping the shared action broke settings and notices. All 4 checks passed after restoration. Built 1, checked 3.
82 · One timeline cache for 36 rows and 600 measured texts. Heap increase at most 1,899,072 bytes in the sample. Built 3, checked 2, watched 1.
83 · Reopened both consecutive locks. Reversing their order failed 1 check and restoring it passed all 4. Built 2, checked 1.
84 · D finished Phase 22 at 3ae8ec05. First in part 4 after merging JOINED 1.
85 · Leaving after Send shows no self alert. The old behavior failed 1 check, and all 3 passed on restoration. Built 4, checked 1.
86 · E4 stopped twice before the repair. All 139 inputs now lead through 6 endings with every tool reachable. Built and joined by U workers, independently checked by disabling release, watched by 1.
87 · Dismiss and Open survive recreation. Two restore checks failed without the saved values, both passed restored. Optional A returns after B, replay starts fresh. Built 4, checked 1.
88 · Seven defaults, 2 mounted checks. Removing the recorder-off default failed 1, restoring it passed both. Authored text wins, matched ride updates stay on the card. Built 4, checked 3.

## Part 3 · Before the first app
99 · Two seconds away, 2 messages delivered. Removing the focus change on wake failed the activity check, restoring it passed. Built 1, checked 2.
100 · Reopened a real save. One dismissed app alert stayed gone and one reminder returned silently. Both faults failed the test. Built 1, checked 2.
101 · Restored 2 photos and 1 voice note across a reply. Removing the replay index lost the first photo. Built 2, checked 1.
102 · Both invalid cursors restarted the episode and one earlier page survived. All 3 regressions caught. Built 2, checked 1.
103 · All 124 taps gave an immediate first beat. Across 6 episodes all 836 reveals matched. Early notice and blank restore faults caught. Built and checked by separate U workers, watched 1.
104 · A fast flick or 25% pull opens, a swipe or margin tap closes. All 6 gesture tests passed and all 8 shade views reviewed. Removing speed failed. Built 4, checked 2, watched 1.
105 · 1 waiting question, 1 home dot, 0 self banners. Losing the dot failed the mounted return trip. Built 4, checked 2, watched 1.
106 · E1 reached the requesting app after 2 inputs, with 3 permissions and both actions. Substituting the phone name failed. Built 4, checked 2, watched 1.
Checks · Phone 259 passed after the 29 focused reruns. Engine 474 ran, the notebook fix and the new restore case passed in 17 focused checks. HistoryTest and LoaderTest exceeded local time limits. E judges both on the joined gate. Thresholds unchanged.
Checks · ktlint, detekt, engine API, purity and genericity passed. No unmounted C files, 21 elsewhere among 1031. One sheet reviewed with 17 changed references and the live E1 dialog.
REPAIR C, PART 3 READY · 30fb431cf2576ecdaaab71c0665970fa0cead081

## Part 4 · On JOINED 1
Joined aba857b0 once at ad3b80c4. Phone 41/41, engine 4/4. Losing the restored cue guard failed one case, all 5 passed restored. API, ktlint and detekt passed. B notified of purity and genericity findings on the join.
R84 · One phone overlay, both first-screen permission routes visible. Four faults caught across two probes, 7/7 restored, 17/17 phone checks passed. All 1097 sources mounted.
R110 · Delivery clears either matching sender. Two senders exercised, one fault caught and one restored.
R113 · Old messages leave the clock alone. One fault caught, one restored and 15 shared engine checks passed. Own-message ticks still need DirectorReceipts.get in apps/chat, see C113 in docs/questions/D.md.
R107 · A scene now covers the phone through both insets. Two faults caught and restored, 9 of 28 pictures changed and reviewed.
R109 · Lock, shade and status share a forward clock. Engine 11/11 and phone 8/8. Removing the deadline failed one check, green again on restore.

## Edition 16 · Handoff to Claude
R108 · Done at 8fd86be2. BannerBurst.kt holds each batch for two seconds in order. A 350 ms fault failed and restored green. Eight engine checks cover legacy save bytes in DirectorSnapshot.kt and replay in Restore.kt.
R111 · Done at f746133b. Restore.kt excludes unsent input and Playback.kt holds the next reveal until recap dismissal. Removing that hold advanced the cursor from 1 to 2. Restored green, engine 13/13, phone 30/30.
R112 · Open. JOINED 1 has the day only. Use B98’s first authored time in StoryMinutes.kt and SessionNoticeSurfaces.kt when available. Keep the day without inventing a clock for untimed older packs. See docs/questions/B.md.
R114 · Done at f16df10a. AppTransitions.kt releases taps within three pixels in both directions. Zero failed and three passed. InstalledSurfaces.kt pulses both required prompts on Back.
R115 · Done at fc0f5410. ImeSupport.kt protects both keyboard types. Removing the privacy flag failed, restored green. Dropped unused gesture bands. Phone 29/29 after window focus, 0 unmounted among 1099. Style and API passed.
R116 · Open. E1OpeningUiTest.kt uses synthetic controls for six checkpoints. Keep that oracle and drive StoryPhone with ChatPlugins and real touches from lock to first answer. The local EpisodeOneTouchTest.kt draft hit an unused Unit at line 157 before tests ran. The twelve regressions still need joined proof.
R117 · Open. SessionNoticeSurfaces.kt listens for keyboard focus, so track Android accessibility focus and clear the real header in StoryPhone.kt. CallRows.kt needs localized labels wired into EventRow.kt. See docs/questions/D.md for PlaybackDock and singular search results. No new overload shipped.
