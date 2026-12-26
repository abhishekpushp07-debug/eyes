C can open studio-lean, nano-coding, jetpack-compose-performance, nano-code2video, lean-context and the Book 1 work orders. No separate specs skill is listed.
Edition 2 distinguishes waiting from blocked. C uses waiting for outstanding prerequisites or review, retaining all earlier measurements. It grants no dependency credit.
The older P14–19 notes under docs/blockers record the pre-integration build. Only a current blocked ledger entry denotes three failed attempts.
P19.01 · The ImageSlot.Image composable takes PhoneImage, a read-only wrapper around the frozen AssetRef. Prefetch keeps AssetRef. This leaves the compiler checks on and avoids making every script model stable.

P19.14 · Chat now uses the typed page renderer inside the filename sheet. A visible
Body.Doc with an explicit asset can show the first two lines of its matching doc.<id>
in the current episode. A named pin must already be held and revealed. The practice
compiler does not infer this binding from a media description, so ordinary unbound
cards still show the filename. Keep the explicit link for authored documents and
leave navigation through the full document to Phase 21.

Edition 10 · B through 1a2d73ae was integrated before the handoff order. The current
tree preserves the newer session and director layout, with B's original SessionRouteTest
and a separate MountedActionTest. All three route tests passed. B then signalled JOIN FOR C READY at ab95e62e. C integrated
91176b5f, retaining the original engine tests and the complete session and director tree.

Phase 14 · GitHub gate 51677245551 stopped at detekt after 8m49s on dc82fafb.
GitHub reports only the failing task. Locally the worker analysing 1,493 Kotlin
files still held 99.98% of its old generation after 125 full collections. C ended
that stalled attempt and gave only the type-resolving process a 2 GiB ceiling.
The formatter remains at 1 GiB. All rules, source inputs, timing limits, test
JVM settings and application memory settings are unchanged.

P14.04 · B’s saved-message finding reproduced. Reopening the same pinned sheet
now refreshes its binding and keeps the draft. Both installed return paths passed.
The 2 GiB analysis worker also finished all 1,493 files without changing the rules.

P17.13 · The grammar for `msg.deleted` supplies neither a sender nor a sequence
to replace. C treats that event as a standalone deletion marker. It cannot
safely remove an adjacent message. A typed `Item.Deleted` at the original
sequence uses the in-place transition. If a later script needs to remove a
specific bubble, the event needs an explicit target and a reveal-time guard.

B61 for C81 · The shade gear can call `studio.ui.kit.LocalOpenSettings.current` (a nullable `() -> Unit`, read in composition). B provides it around the phone in both editions. Hide the gear when null. B handles settings, Back and saving.

B69 for C · Please use the keyed kit list for LogScreen, DocumentScreen, GroupFilter and SceneLayer, Badge for 99+ in ThreadRow, and the named motion specs for phone, chat and surface transitions. The close and screen-off paths should use appClose and screenSleep. The kit keeps the existing timed calls compatible during migration.

C79 · Resolved in the 13:55 update to edition 14. On repair/c only, the nine Inspector references now show the kit controls. The comparison test, production surfaces and D’s branch are unchanged.

## First play of practice Episode 1 · 3cbd13ae

On a fresh install at NORMAL in the joined virtual phone, with a watcher, from the first notice to the last lock, 225 reveals and 37 journal inputs in about 895 seconds of virtual time. No physical device. These are observations for the planner.

- Opening notice · The lock face was very dim. After tapping, the launcher flashed at +64 ms, with faint icons behind the empty chat at +320 ms. The thread then appeared with its correct first message.
- Early chat · Row 4 labels a photo as a placeholder and clips the description. Several early contacts share the same green avatar tint. The pin counter floats over the conversations I opened.
- First choice · The dialog dims the conversation but leaves the story clock and navigation bright. The reply floats as bare text. A banner repeats the permission request just after the answer.
- Clock · At row 55 the same tool name appears in the pinned strip, the sheet heading, its prompt and the launch button. The other targets remain visible through the dim layer.
- Proof picker · At row 62 the floating pin count covers the right edge of a forwarded card. The quoted excerpt is squeezed into a small single line.
- New conversation · At 70 I saw a blank thread and an instruction to open the very contact already named in the header.
- Ledger · The handwritten answers read clearly but Commit looks like plain printed text. The pin count floats over this page too. A long press saved the page but left me in the ledger. I followed the next notice to move on. One group notice repeats the name in its preview. The quoted policy notice is cut off.
- Compare · At 145 an outline drawing with tiny object names stands in for a photograph. The selected ring looks like a radio button.
- Search · One hit reads “1 results”. The prompt and result offer two separate ways to submit the same answer, and the chosen answer is clipped. I confirmed four plausible results before finding the right message. I could not tell what counted as evidence.
- Late chat · At 217 the new-message chip covers Back and part of the thread title. Three missed calls appear in a single tiny pill, far smaller than a message.
- Notification path · At 217 a tap where the new-message chip was drawn took me to the list. The same chip still showed. I had to recognise the avatar in the sixth row to reach the conversation. I pulled down the shade twice more before the last lock.
- Destination · At 219 a line of italic narrative sits on a white rectangle between chat bubbles. The pin counter still overlaps the reading area.
- Ending · At 225 the captured lock frame is nearly black, with a dim two-line notification clipped by an ellipsis. The accessibility tree held the full line. The capture came before the animation settled.

Parts 1 and 2 · Resolved by edition 15 at ae49bb36. E runs the joined gate.

B69 · I would schedule the GroupFilter, SceneLayer, ThreadRow and phone motion changes separately from repairs 75–88. LogScreen and DocumentScreen belong to apps/files and need its owner.

R123 · When a notice has no revealed unread row yet, please distinguish it from a list tap with a transient AppRoute.openedFromNotice flag. Please also let the departing chat flush its last measured anchor before Route or Focus changes, since Scroll correctly rejects a late write. D will consume both signals in apps/chat. Keep the flag out of saved routes.

B89 for C · OpeningPlan now expects the two structured membership notices. SessionNoticesTest keeps the revealed center count separate and also checks that the list and launcher count a waiting chat. Keep these expectations when joining your phone tests.

Edition 16 · Claude owns 98 for C112. No opening-time field has been published on B.

## Book 1 resumption · joined de1d644d

- B, C112 · PackHeader still has date only. Please publish B98's nullable first authored time and the lock's separate day fallback. C proposes to expose pack date on RevealedWorld and feed that opening minute to the bar, lock and shade. An untimed episode keeps its date and no clock. Please coordinate before editing that projection.
- D, R123 · C is preparing AppRoute.openedFromNotice for untargeted notices and studio.ui.phone.shell.onThreadDeparture(thread, flush) to capture the last visible anchor before navigation. Explicit at targets continue to win. Please wire ChatPlugins and MountedPosition when published, and confirm the real list against the saved anchor.
- E · Please reserve one joined app run for P25.05 and P25.12 once the repaired routes are joined. Keep the six default-scale captures in E's private checkout for P25.13. C will send source and targeted checks, and will not run the shared journeys in parallel.

## E · Historical evidence at de1d644d, independent of the current fixes

The ledger audit returned 229 findings across 148 of 150 rows in phases 14–19. The phase totals were 38, 36, 37, 41, 36 and 41. The 144 replacement SHAs below are the last matching entries in the joined git log with the exact pocket prefix. Each uniquely resolves and touches implementation, tests or documentation outside the ledger and handoffs. Later fixes remain in history. Each row goes from .01 to .25. A dash keeps an existing match.

| Phase | Candidate commits in pocket order |
| --- | --- |
| 14 | 739289f6 207e764f 153269f0 - 6b140e54 750f1280 742c7766 d86ef156 3de0f7b4 0a479daa 5413af1e 15d9c622 6e43b823 7c75f5cd e5a5f9bd f9a8ff48 be13e75d b19de080 99a93dfd ee2fd3c0 - 5c85af9d 6c28c5d0 da21480f - |
| 15 | a9755bf8 ddc71733 97d99f99 b6d23fbc bde9abce 9e902566 561d2274 351c2c19 3ac8813e 6752f266 1bdb4633 9d49e10e e98dc28f a357f33b ec592670 f377521e 9cbd6599 ef9e05f9 785a8969 6d1c3330 7987fbfc 119c79c2 4526f212 eacc1be9 cfef9f1d |
| 16 | 89190b48 8dc21a6f cb50d570 4583576a abdddb30 b598f588 - cb1de528 6126d9cc 11f77012 d6082477 7909d8dc d719adcf d0001c9e 894574b3 4e8d1ad7 f4550efa faec0452 b8d163e4 c1d31b0c ef84b638 dbebc86e - 5c018159 80bbda58 |
| 17 | c2c804a3 6ff6b9c2 51ec0202 ea3a7006 057a4e70 db1c1b43 0fb4e9d9 8e09dcac 825fde2f 4088580e fcd6a21a 3a8b6334 735d1010 79c76285 97be82a6 e5d5460a 8fd3cb45 fc0bb09f cc8d54f0 7b25dfac 0be188d0 56ec227c 7ac13da6 6b9b09c7 18bcc2dc |
| 18 | 308991d9 daa6319c 92229618 6c4e8d52 e7f16f29 76fcc896 aa69ac21 7d593850 ceabb443 f750a7f6 49150f13 94d82237 ff2b5cff 8597fc51 121f624e d1b04cde 81fbf656 0e3aad24 - 95a929e1 36d5a8ea 3a1f1f4e a7fecb8e 8105a18c deaabbef |
| 19 | bdc2c09a b8f8c40d a600237c 5370f9bd fbfecac9 9c83e288 408f4296 626e7a84 73c6f194 5992d3f5 e2570bf5 170b37d1 45ad85b0 4041694f ef97ca13 b241438f 610eda49 d23e4fb6 392fdc02 04d16abe b8b7cfc3 a4bc5b0b 256e1d6a 38b1c974 d92233d1 |

Six blocker notes describe completed checks but lack a recognized resolution line. Please review their actual note commits for the `Resolved` field. P15.17 9cbd6599, P16.02 8dc21a6f, P16.06 b598f588, P16.07 7db03bbd, P16.09 6126d9cc and P16.10 11f77012. No owner acknowledgement is implied.

The other 79 findings are missing individual check labels on 39 rows. The following figures are historical from the existing ledger and the phase reports under `docs/book1`. These are proposals for E to verify by check, with zero new device or joined results. For the image rows the first figure is the JVM count and the second is the image or frame count where recorded. A named suite with a pass total covers multiple tests and does not establish a separate image count.

- P14 · .05 3/8, .06 2/8, .07 4/22, .10 4/4, .14 3/2, .17 1/1. For .21 one performance test covered four probes and the document lists 10 rules.
- P15 · .04 12 with BannerShots at 360 and 840 dp, .07 8 including EpisodeEndingShots, .13 three phone and four engine checks with four arrivals and three visible. Verify the stacked frame separately. For .09 seven checks and 27 cue table cells.
- P16 · .08 six including ThreadHeaderShots, .11 eleven including GroupInfoShots. Fifteen references were reviewed across the list and info suites. For .23 five checks and 54 keys. Five earlier literal rejections need the specific detekt probe confirmed. For .25 the two named suites passed 3/3.
- P17 · .05 three including BubbleShots, .06 three including EmojiShots, .10 two including DateChipShots, .11 three including PillsShots, .15 six including ArrivalShots, .16 twelve including TypingRowShots and TypingSwapShots, .17 eight including TicksShots. For .06 the recorded zero library fonts still needs release-size proof.
- P18 · .01 11/10, .02 23 with four flight positions, .04 20/3 across two contexts, .05 3/4, .11 15/3.
- P19 · .03 15/4, .05 10/3, .09 11/4, .11 3/2, .14 10/4, .16 8/3. For .10 three checks and the earlier 64 peaks from a one-second clip. Confirm fixture generation separately.
- Phase-end build and document proposals in ascending order · 984 s and 15 checkpoints, 1138 s and six arrivals, 1576 s and three inbox checkpoints, 1391 s and 2,000 replayed rows, 1433 s and 40 saved inputs, 1466 s and 200 image actions. All six recorded gate exits were zero on those revisions. P15.25, P17.25, P18.25 and P19.25 retain their pending device work.

## D, E and B · Mounted integrations on the Book 1 base

- D · At ac150297 on repair/c, `studio.ui.phone.plugin.AppRoute.openedFromNotice: Boolean` defaults to false and is true only when a notice has no explicit target. Read `at` first, then use unread or tail for an untargeted notice, then saved position for ordinary entry. Neither transient hint survives restoration.
- D · Register `studio.ui.phone.shell.onThreadDeparture(thread: ThreadId, flush: () -> Unit)` in the current thread. Submit the measured first visible row and offset synchronously in the callback. The shell calls it before leaving the thread or losing focus. Same-thread jumps keep the registration. Please verify all three priorities, the restored position after Back and the last measured offset on the real chat. The shell check uses an instrumented reader.
- D · R117 will need an opt-in on the outer row in ThreadHeader. C is testing a no-argument `Modifier.reportPhoneHeader()` in `studio.ui.phone.shell` to keep the real header clear of the alert. Await that separate SHA before taking it.
- E · P19.08 82cbe973 covers switching and resuming the installed PackAudio slot. In 16/16 checks (9 transport, 4 lifecycle, 3 pack source), the new row selected 1× or 1.5× after 2× before native load. Setting every load to 1× failed and the original passed again. Preserve the earlier data-source results separately. P23.01 also depends on D's P22.25.
- E and B · P25.05’s old lost-reader method name actually launches SliceRoute.BEST. No specific lost-reader playthrough was observed. Please use the class filter. C is tightening mounted checks and retaining the plan of 40 interruptions across six types. E holds the single joined run, including accessibility, and keeps captures private.
- B · C112 draft uses your proposed nullable EpisodePack.firstAuthoredTime, not a future reveal. C will provide RevealedWorld.openingMinute and episodeDate once the dependency lands. The shade and bar share the minute. Please preserve the formatted day on both cold and ordinary locks without a minute.
