# Session C · Book 1 resumption

Joined de1d644d is a descendant of C's handoff 7473dd70. The earlier handoff and measured repair notes remain there.
- Lead owns C112, integration, evidence reconciliation and handoffs. B owns the lock and B98. D consumes the R123 hooks.
- build_c owns R123 phone navigation and tests. check_c checks the actor and independently breaks the behavior. watch_c checks visible outcomes and accessibility. Isolated copies, one publisher.
- Verify C112, R123, R116 and R117 on the installed path. Follow the checks of P15.22/25, P19.08/25, P23.01/02/04/05/06/07/10/14/22/24 and P25.05/12/16/17/21.
- E owns the shared app driver, ledger, phase reports and joined gate. Keep device, TalkBack and owner observations pending until observed.
- C112 waits for B98's published first authored time. PackHeader on the join has the day only. R123 needs unambiguous notice entry and an anchor flush before Route or Focus.
- R116's six synthetic checkpoints remain an oracle. The actual touch journey and R117 focus, placement, call labels and input privacy need separate installed evidence.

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
