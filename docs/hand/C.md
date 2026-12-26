# Session C · Book 1 resumption

Joined de1d644d is a descendant of C's handoff 7473dd70. The earlier handoff and measured repair notes remain there.
- Lead owns C112, integration, evidence reconciliation and handoffs. B owns the lock and B98. D consumes the R123 hooks.
- build_c owns R123 phone navigation and tests. check_c checks the actor and independently breaks the behavior. watch_c checks visible outcomes and accessibility. Isolated copies, one publisher.
- Verify C112, R123, R116 and R117 on the installed path. Follow the checks of P15.22/25, P19.08/25, P23.01/02/04/05/06/07/10/14/22/24 and P25.05/12/16/17/21.
- E owns the shared app driver, ledger, phase reports and joined gate. Keep device, TalkBack and owner observations pending until observed.
- C112 now has B98’s model 1ef9905e and lock 3327db21. C is testing the projection and the mounted surfaces against those pins.
- R116 keeps the six synthetic checkpoints as an oracle. Real touch evidence below.

## Reviewed checkpoints
- c7b2a549 · P14–19 history only. check_c reviewed 229 findings and 144 unique matching SHA proposals in docs/questions/C.md. E owns ledger and blocker reconciliation. No device status changed.
- cbfd0703 · R117 virtual focus. watch_c reviewed the Android bridge. Phone 18/18 across six suites, including call rows and input privacy. A real virtual button kept its banner for 5 s until focus cleared. Ignoring focus failed, restored 1/1. ktlint and detekt passed, 0 unreferenced of 1,107. Next are installed clearance, actions, large type and human TalkBack.
- 82cbe973 · P19.08 for P23.01. ClipPlayer, ClipLifecycle and PackAudio. check_c built, build_c and lead reviewed. Transport 9/9, lifecycle 4/4, pack source 3/3. New clip starts at the requested rate. Constant 1× failed and restored 1/1. Device hearing remains pending.
- ac150297 · R123 ready for D. AppRoute, HistoryPlace, InstalledRoutes, SessionNavigation, SessionShell, ShellLayers and StoryPhone. build_c built, check_c and watch_c reviewed. Phone 16/16 including mounted focus, notice, same-thread jump and Back. Removing the notice hint or reversing the departure check failed the relevant test. Both restored 2/2. D owns actual chat placement and jump priority. Signatures in docs/questions/C.md.
- Both checkpoints passed ktlint and detekt. Mount scan 0 unreferenced of 1,107.
- 534bb09c · R116. check_c built EpisodeOneTouchTest, build_c and lead reviewed. Installed Robolectric finger path 1/1 through first answer, including delivery prefixes and VM hash after release. Disabling the locked route failed on the first installed bubble. Restored 1/1. No synthetic oracle change.
- 9cba55e6 · P23.01/02/04/05. build_c added AudioEngineTest, CuePoolTest, DefaultCuesTest and BedPlayerTest checks. Lead verified 11/11. Doubling a retarget ramp, increasing the cap by a byte and dropping the second bed each failed, restored 3/3. All 13 native files verified as mono Vorbis at 24 kHz and at most 12,000 bytes each.
- bd8da6bb · P23.07. watch_c built AndroidCues and TitleSound, build_c and lead reviewed. Focus, voice and mute 24/24 including TitleCueMuteTest. Skipping recovery gain failed at 150 ms. Restored 1/1. Zero at resume, full at 300 ms, UI mute stops paused taps while previews keep separate gain. Device listening remains pending.
- 73676d5a · P23.06/10. Lead built TensionStateTest and HeartbeatTest, build_c reviewed. Both suites 8/8, including the tightened boundary retest. Moving the threshold or skipping the fade failed, restored 2/2. ktlint and detekt passed across the media changes, 0 unreferenced of 1,107.
- E · watch_c mapped all 79 historical check labels by source for 39 rows in docs/questions/C.md. Keep partial evidence open. R117 ordinary keyboard focus with an enabled service is being fixed. Keep the hold until both focus paths pass.
