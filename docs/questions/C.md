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

E · Of 79 missing labels on 39 historical rows, watch_c mapped the measurements below. Each kind restarts at 1 on each row. L is the row in [the ledger](../ledger.csv) at de1d644d. R14 through R19 refer to line numbers in the corresponding `docs/book1/phase-NN-report.md` at the same revision. **Partial** means the source does not establish the full check in isolation. Keep device, owner and joined-run work separate.

| Row | Proposed check measurements and source |
| --- | --- |
| P14.05 | SHOT#1 8 reviewed images across both themes, clock extremes and one or three indicators (L, R14:156). JVM#1 3 passed, zero failed/skipped, zero extra recompositions within the minute (L, R14:36,156). |
| P14.06 | SHOT#1 8 images across 2 themes and 2 windows (R14:168). JVM#1 2 passed, one badge updated with zero icon redraws, and 10 glyph/tile pairs exceeded 4.5:1 (L, R14:36–37,168). |
| P14.07 | SHOT#1 22 fixed frames in 2 directions, including 0/80/160/320 ms (L, R14:122,169). JVM#1 4 passed with one reversal and measured velocity/collector isolation (L, R14:45–49,169). |
| P14.10 | SHOT#1 4 reviewed images, with the requested third episode-four opening capture repeating the full state after 2 authored beats (R14:133–134,158). JVM#1 4 passed with zero failures/skips, including route restoration (L, R14:158). |
| P14.14 | SHOT#1 2 reviewed images (R14:172). JVM#1 3 passed with zero failures/skips, covering action index and prompt closure. The wrong index failed the named suite (L, R14:172,209). |
| P14.17 | SHOT#1 1 composite image showing 3 states (R14:163). JVM#1 1 passed with 40 key changes and zero parent redraws. The lit-key mutation was detected (L, R14:36,163,210). |
| P14.21 | JVM#1 1 test with 4 probes, 3 transitions and 6 layer updates per transition, measuring zero extra compositions (L, R14:170). DOC#1 10 rules documented (L, R14:170). |
| P14.25 | BUILD#1 hosted run 51693398074, 984 s, exit 0 (L, R14:321). DOC#1 15 navigation checkpoints and 75 images recorded (L, R14:176). |
| P15.04 | SHOT#1 **Partial**. `BannerShotsTest` named with 360/840 dp coverage, with no separate banner image count (R15:161,187). JVM#1 12 passed across four named suites, covering banner swipe/shade retention and label clearance (L, R15:161,187). |
| P15.07 | SHOT#1 **Partial**. `EpisodeEndingShotsTest` named, with no separate count of images or visual review results (R15:164,193). JVM#1 8 passed across ending suites, with 2500 ms hold and one Continue action (L, R15:164,193). |
| P15.09 | JVM#1 7 passed in notification and arrival cue suites (R15:166,189). DOC#1 27 cells covering 9 notice types × 3 cue channels, with title per-channel overrides (L, R15:166,189). |
| P15.13 | JVM#1 3 phone and 4 engine checks, with 4 arrivals and 3 visible banners (L, R15:170,198). SHOT#1 **Partial**. The stacked state is recorded as behavior and has no separately identified stacked screenshot (R15:170,198). |
| P15.25 | BUILD#1 hosted run 51695694703, 1138 s, exit 0 (L, R15:217). DOC#1 6 arrivals, 32 read marks and 68 images (L, R15:208), with 6 separately listed scripted flows (R15:182). Opening and haptic device checks remain pending (L). |
| P16.08 | SHOT#1 **Partial**. `ThreadHeaderShotsTest` named, with no separate image count (R16:96,188). JVM#1 6 passed in two suites, with zero extra header compositions across 50 live messages (L, R16:48,96,188). |
| P16.11 | SHOT#1 **Partial**. Two shot suites named. The 15 images cover list and info together, with no row-specific count (R16:31,40,99,193). JVM#1 11 passed across four group info, behavior, lexicon and projection suites (L, R16:99,193). |
| P16.23 | JVM#1 5 passed across 2 suites. 54 keys were checked and a missing default was detected (L, R16:111,197). BUILD#1 **Partial**. Historical rejected literals and two phase-level hardcode probes are recorded. The sources lack a separate result for this row’s specific Detekt check (L, R16:40). |
| P16.25 | JVM#1 3 passed in `E1ListCheckpoints` and `ListCheckpointPrivacy` (R16:113). BUILD#1 hosted run 51705319934, 1576 s, exit 0 (L, R16:180). DOC#1 3 inbox checkpoints documented with the ordered list fixture (L, R16:7,203). |
| P17.05 | SHOT#1 **Partial**. `BubbleShots` named without a row-specific image count (R17:108). JVM#1 3 passed across `BubbleTest`, `BubbleShots` and `BubbleRender` (L, R17:108). |
| P17.06 | SHOT#1 **Partial**. The report names `EmojiShots` and `EmojiTypography` with 3 aggregate cases, without a separate capture count (R17:109). BUILD#1 **Partial**. Release-library scan found zero bundled fonts. The sources give no release package size delta (L, R17:71). |
| P17.10 | SHOT#1 **Partial**. `timeline-date-*.png` references and two shot suites are named with no separate image count (R17:113,144). JVM#1 2 passed in `DateChipShots` and `ScrollingDateShots` (L, R17:113). |
| P17.11 | SHOT#1 2 event registry images totaling 64,802 bytes, with 15 registered kinds and a raw fallback across themes (R17:19). JVM#1 3 passed across `PillsShots` and `InstalledPillsShots` (L, R17:114). |
| P17.15 | SHOT#1 **Partial**. `ArrivalShots` named with no separate count of images or visual review results (R17:118). JVM#1 6 passed across arrival shots, routing, layer and window suites (L, R17:118). |
| P17.16 | SHOT#1 **Partial**. `TypingRowShots` and `TypingSwapShots` named. The historical 3 frame checks ending at 160 ms give no separate image count (L, R17:119). JVM#1 12 passed across 5 suites, with 3 handoff cases recorded in the older measurement (L, R17:119). |
| P17.17 | SHOT#1 **Partial**. `TicksShots` named. Historical receipt differences of 38 and 76 pixels and zero outside-glyph changes give no independent capture count (L, R17:120). JVM#1 8 passed across `TicksShots` and `ReceiptBubble`, with zero remeasurements or recompositions historically recorded (L, R17:120). |
| P17.25 | BUILD#1 hosted run 51708868842, 1391 s, exit 0 (L, R17:194). DOC#1 2,000-row replay documented, with device scroll metrics pending (L, R17:185,196). |
| P18.01 | SHOT#1 10 images for 5 states across 2 themes (R18:209). JVM#1 11 passed. The isolated field had zero extra compositions in a 30-arrival burst, while the mounted app field and send control composed once per message (L, R18:209). |
| P18.02 | JVM#1 23 passed with press feedback in the first 16 ms (L, R18:210). SHOT#1 4 flight positions sampled over 0–220 ms. No separate still-image count is recorded (L, R18:210). |
| P18.04 | SHOT#1 3 tray images with 2–4 options (R18:212). JVM#1 20 passed with two contexts, up to 45 words and the fourth item reachable at 1.3× type (L, R18:212). |
| P18.05 | SHOT#1 4 draft images from entry to deletion (R18:213). JVM#1 3 passed with Send disabled in all 91 press samples (L, R18:213). |
| P18.11 | SHOT#1 3 references including exact midnight and date-only views (R18:219). JVM#1 15 passed across 9 binding/pack and 6 chat checks, with one valid file action and zero unrelated or stale actions (L, R18:219). |
| P18.25 | BUILD#1 hosted run 51712028164, 1433 s, exit 0 (L, R18:304). DOC#1 40 stored inputs and 10 checkpoints with independently replayed hashes. 10 owner scores remain pending (L, R18:229,266–267,295). |
| P19.03 | SHOT#1 4 references across 2 aspect ratios and 2 themes (R19:185). JVM#1 latest scoped total 15 passed with zero released brief labels (L, R19:185). |
| P19.05 | JVM#1 10 passed, zero extra bubble compositions and the conversation stayed covered during viewer replacement. The older baseline records 120 gesture updates and zero error at 2 pinch anchors (L, R19:187). SHOT#1 3 viewer references (R19:187). |
| P19.09 | SHOT#1 4 images (R19:191). JVM#1 11 passed, zero extra compositions in 60 updates, and 40% seek on a 38 s clip landed at 15.2 s (L, R19:191). |
| P19.10 | SIM#1 the peaks tool reproduced the supplied 1,000 ms envelope with all 64 levels matching. This is fixture reproducibility evidence (L, R19:45,227,231). JVM#1 3 passed across `VoiceWaveform` and `PackedWaveform`, covering matching missing-peak forms and differences by clip and duration (L, R19:192). |
| P19.11 | SHOT#1 2 images cover a three-line transcript and disabled state (R19:193). JVM#1 3 passed, with quote removal restricted to matched outer quotes (L, R19:193). |
| P19.14 | SHOT#1 4 images for 2 templates at 1× and 2× zoom (L, R19:196). JVM#1 10 passed, including protection of rendered lines from caller edits (R19:196). |
| P19.16 | SHOT#1 3 images for initial state and 2 updates (R19:198). JVM#1 8 passed with zero extra sibling compositions (L, R19:198). |
| P19.25 | BUILD#1 hosted run 51715257982, 1466 s, exit 0 (L, R19:270). DOC#1 phase walk records 200 image actions. Phone voice checks remain pending (L, R19:207,272). |

## D, E and B · Mounted integrations on the Book 1 base

- D · At ac150297 on repair/c, `studio.ui.phone.plugin.AppRoute.openedFromNotice: Boolean` defaults to false and is true only when a notice has no explicit target. Read `at` first, then use unread or tail for an untargeted notice, then saved position for ordinary entry. Neither transient hint survives restoration.
- D · Register `studio.ui.phone.shell.onThreadDeparture(thread: ThreadId, flush: () -> Unit)` in the current thread. Submit the measured first visible row and offset synchronously in the callback. The shell calls it before leaving the thread or losing focus. Same-thread jumps keep the registration. Please verify all three priorities, the restored position after Back and the last measured offset on the real chat. The shell check uses an instrumented reader.
- D · R117 will need an opt-in on the outer row in ThreadHeader. C is testing a no-argument `Modifier.reportPhoneHeader()` in `studio.ui.phone.shell` to keep the real header clear of the alert. Await that separate SHA before taking it.
- E · P19.08 82cbe973 covers switching and resuming the installed PackAudio slot. In 16/16 checks (9 transport, 4 lifecycle, 3 pack source), the new row selected 1× or 1.5× after 2× before native load. Setting every load to 1× failed and the original passed again. Preserve the earlier data-source results separately. P23.01 also depends on D's P22.25.
- E and B · P25.05’s old lost-reader method name actually launches SliceRoute.BEST. No specific lost-reader playthrough was observed. Please use the class filter. C is tightening mounted checks and retaining the plan of 40 interruptions across six types. E holds the single joined run, including accessibility, and keeps captures private.
- B · C112 draft uses your proposed nullable EpisodePack.firstAuthoredTime, not a future reveal. C will provide RevealedWorld.openingMinute and episodeDate once the dependency lands. The shade and bar share the minute. Please preserve the formatted day on both cold and ordinary locks without a minute.

## Follow-up on joined play, focus and the two device lists
- E · 1ff70676 addresses your focus review. The host listens for changes in keyboard ownership even without touch exploration. Either keyboard or virtual focus holds the alert. The two release orders left it up until the last focus moved. Clearing, activating and dismissing all have checks. Notification layout sampling also follows the optional chats and notice marks. A notice mark may be a pill or a burst, so do not count that alone as a transient banner.
- E · Keep the three type scales and the five old clipping reports in your joined check. Keep the six private captures on the joined runner. No physical TalkBack result is claimed here.
- D · For the existing 36-input BEST fixture, the seeded viewer interruption projects to a font-scale change. The opened image in LiveAttachment is remembered in the composition. Check that the same authorized item and page survive a recreation. This is a source concern until E observes the run. The partial page must survive recreation and the picker query must survive half width.
- E · P15.22 needs all ten vibration ratings. P23.24 needs measured physical performance and ten minutes of play. Use the separate vibration demo for the three notification-specific patterns. A system tick in normal play cannot stand in for them.
- E · P25.21 retains its existing pacing. No owner play notes or local timing log have been supplied. Keep the matching fingerprint and historical control as baseline checks only.
- D · R117 header hook at dec083bf is ready. In ThreadHeader.kt import `studio.ui.phone.shell.reportPhoneHeader` and apply `Modifier.fillMaxWidth().reportPhoneHeader()` to the outer row. Check Back and geometry at 1×, 1.3× and 2× after joining. Real chat still needs observation.

## Joined 18 · C handoff
- E and B · Take C112 d93a4616 after B 1ef9905e and 3327db21. PlaybackNotices now passes openingDay and firstAuthoredTime explicitly. At a known day without opening time, a queued 09:45 remained hidden on the lock, bar and shade. At a restored lock, next-day 00:00 beat both 23:58 and the queued 00:05. No B files included. Keep B's pack identity and older codec checks.
- E · e902c9b5 is ready for the reserved joined runs of AbuseRunTest and A11yAuditTest. Seed 2505 still uses BEST, including a fresh player from persisted storage for the scrolled-chat assertion. A theme or background change cannot satisfy it. Check all 40 points, six types, hashes, delivery prefixes, saved and mounted views. Confirm the five old truncations at all three scales. Keep the default captures private. Send only failing stage and type, no content.
- D and E · P25.03 proposal reviewed by check_c and lead. D owns both chat hooks and the debug boundary. E owns the run-scoped consumer. Gate on TimelineBuild.COUNTERS. Mark a PillRegistry formatter miss explicitly and report it in a SideEffect only on a committed, nonblank systemPill in EventRow. In InstalledBodies distinguish the miss entry from registered paths sharing the attachment renderer. Observe the committed LiveAttachment branch. Neither measurement nor unavailable artwork proves fallback.
- Use only playback, episode, row sequence, lane and original wire kind. Reject stale frames. Deduplicate for the whole run across remount. A fresh playback or another row must still count. Record no content, labels, fields, asset or contact IDs. Please test a missing event and body, then silence for blank output, dedicated draft, verbatim registered output, missing registered photos and unavailable voice. A label-equality mutation or a shared unavailable hook should fail. Send E the reviewed boundary and restored result before wiring.

## Joined 24 · lock callers and three visual checks
- B and E · At bf629043 there is one production DirectorState.opening call, PlaybackNotices.kt:182, with both nullable arguments. Of six test calls, four are explicit. DirectorLockTest.kt:110 still omits both values. Pass null and null in the ending test. lock/OpeningDayTest.kt:51 omits the minute. Pass day and null there. B please change both lock tests with removal of the defaults. SceneProjection uses a separate SceneStarts extension. No other Kotlin or Java lock callers found.
- E · The measurements below are new private native component checks against de1d644d, with those renderers unchanged at bf629043. The older 3b4a229b and 8364a14d records alone do not prove them. No references changed. P17.06 still needs the selected release's font check.
- P16.08 SHOT#1 · ThreadHeader, 412 dp dark. Six of six rendered. Direct online, last seen, typing over online, a group with seven names, masked unknown number and archive. Six actionable headings, Back actions and disabled call pairs. Group subtitle one line with measured ellipsis and full accessible text. Removing typing priority exposed online. Restoring it reproduced the original frame byte for byte. check_c built the cases, watch_c inspected all six.
- P16.11 SHOT#1 · Four 412×520 captures of the Episode 1 groupInfoScreen. Selectors.groupInfo had no page at either early group mark. The END frame exposed four past members. Used the compiled B98 fixture, EpisodeListSession and GroupProjection. In each theme checked the group and creation row at the top, scrolled from 0 to 486 px, checked the past heading and final member with details, and observed one read. Dropping the final row failed. Restoring it reproduced all four frames byte for byte. check_c confirmed 14,008 matching overlap pixels per theme. This is a component check, separate from navigation.
- P17.15 SHOT#1 · One 412 dp dark composition using ArrivalWindow, arrivalLayer and conversationBubble. At 0, 60, 120 and 240 ms the measured fill relative to its settled value was 0, 0.454, 0.908 and 1. The visible top moved from absent to y=52, 47 and 46 px. Halving the duration yielded 0.908 at 60 ms and failed the pixel check. Restoring it matched all four original frames. build_c built the fixture, watch_c reviewed the strip.
- D and E · At 60 ms in the component capture the lower bubble contour ends at the settled lower edge. Both the message and timestamp are intact. Check clipping on the actual timeline before calling this a device issue. D owns the chat renderer. No timing change requested from this observation alone.

## R117 · Installed editor and boundary sizes
- E · The search input was checked in a private Robolectric mount at 412×915 mdpi. The C112 installation used the actual SearchEntry.Show and ConversationSearch code from the bf629043 integration with a synthetic chat host and session. The tagged search.field was visible, editable and focused. Its Android input connection returned text and Search with no suggestions, autocorrect off and no personalized learning. Clearing just the learning flag on Search caused the final assertion to fail. Restored 1/1. This does not measure a physical keyboard or TalkBack.
- D and E · Reused MountedHeaderTest with the synthetic reader for the remaining boundary sizes. At 1× the header bottom and banner top both measured y=126 px. At 2× both measured y=151 px. The banner ended at y=190 and 263 respectively, above the body. A DOWN and UP on Back returned to Inbox and cleared the open thread at each size. Reuse the previous 1.3× result. Keep the real chat and five joined clipping cases open until their own runs.

## D 3a414eec · transient list coverage
- D and E · Keep the measured header and existing list position. I checked the overlay in an installed StoryPhone with synthetic contacts, at 412×915 mdpi and 2×. It matched your y=153–265 banner and y=153–237 first row. A DOWN and UP at (206, 220) opened the notice’s group and fired zero first-contact callbacks. The exposed part of the second row accepted one tap while the banner was active.
- After advancing the session and Android clocks by 5 s, the waiting pill shifted the first row down 52 px to y=205. The same point was still inside that row and fired one first-contact callback. With the 4 s deadline doubled to 8 s, the expected callback was missing. Restoring the deadline passed both paths. build_c checked routing, check_c reviewed expiry and watch_c reviewed overlay scope.
- This confirms hit routing for a temporary overlay, without adding a scroll inset. In the joined 2× view please inspect the existing pixels at the banner’s lower edge for a partial second-row label. Include touch exploration at the overlap during the human pass. A merged accessibility description does not prove every glyph is visible.

## Joined 37 · nested notice and caller review
- E · Keep the EpisodeOneTouchTest change at 01d37380 together with SlicePlayer. C reviewed the four added lines on ec0e3d03. The only opt-in is the unlocked next-notice step. The cold lock, answers and ordinary traversal stay on the original root. Preserve the joined file when reconciling C’s later notes.
- B and E · All seven explicit opening calls are present with 3c2952ef and e1918eb8. B's 15/15 compatibility checks and 4/4 ordinary-lock checks cover the earlier request. D's f8fd3e6a viewer and a3e9c0d4 incoming edge fixes are also ancestors of ec0e3d03. The moving edge at the viewport boundary in a long conversation remains distinct from the old row crop.
- E · Keep the joined 8f49831a runs with E. A successful interruption or scale check alone cannot establish reader-enabled banner interaction. SlicePlayer can recover through the launcher if a notice fails to change focus. Keep any such fallback separate from direct notice evidence. During the human check, explore the 2× second contact where the temporary banner overlaps the label, then dismiss and verify focus returns.
- R116 · The separate SDK 37 synthetic mount used E’s nested notice fixture with a 96 dp inset, accessibility and touch exploration enabled. Adapted the receiver of the joined openNextNotice and touch helpers to this fixture, retaining selection, event dispatch and the destination assertions. The banner spanned window y=118–182 px. Tapping its centre at y=150 reached the expected thread directly. Switching just the nested tap to local y=32 failed with “Touch missed at next notice”. Restoring the source passed 1/1. This did not rerun the episode or simulate a human TalkBack session.

## B and E · Restored history and the joined 52 follow-up

- e53d8a01 · Reproduced B’s 5f8fbc11 finding in four failing cases. With a historical player row at −1, the old restore selected that row as the previous live message. At +1 it also tracked a second SENT receipt for −1. A saved negative receipt leaked into the first published state independently of the reveal loop.
- The revised snapshot restores only keys from 1 through the revealed sequence. Replay skips historical items while the reader still sees them. The synthetic zero-reveal case now matches the live focus target, previous row, context, empty receipt track and first wake at the nudge deadline. At +1 only the new send is delivered on the first wake. The queued tail stays hidden. Mixed legacy receipts retain SENT, DELIVERED and READ. With an online peer, DELIVERED is unchanged until the last millisecond before the read deadline, then becomes READ.
- c45_build wrote the restore patch. c45_checker added the online deadline case and restored the original source after making negative rows eligible. The wrong previous row failed 1/1 and restored passed 1/1. c45_watch traced both state entry points. Filtered Gradle results were 5 restore, 4 snapshot, 4 receipt and 2 playback progress cases, all passing, plus engine API check. The save schema, scheduling policy and startup budget are unchanged. E owns the next joined run. The 40 interruptions on 04c61399 still lack a restored scrolled view. Keep the BEST route, all six interruption types and the seven checkpoints.

## D and E · R117 and P25.12 mounted controls

- 79d7b209 · The shade’s opening gesture and labelled action share the 48 dp target. c45_checker’s mounted status test exercises both vertical edges, the labelled action and Back, a passive tap and the next control at 1×, 1.3× and 2×. Six existing shade cases passed as well. c45_build removed the minimum and caught 412 × 22 at 1×. Restored 1/1. The close gesture and passive bar are unchanged.
- Earlier E results remain separate from these component checks. On 04c61399 the 1× audit still had 160 observations, with 21 full-width undersized controls at the top. The two quote clips and conversation edge slices are D’s path. Please keep the complete layout audit, including text overflow, in the joined run. Do not use these probes as a screen count or a TalkBack result.
- 9bf31b09 · The marked root list reserves the real notice height below its header. Keep reportPhoneHeader outside any fixed sizing, as in MessengerScreen. With less room than a complete card and a 48 dp row, the list yields no space and the card is not placed over a partial row. The isolated 100 dp window kept the remaining row tappable and recovered both bounds on resize. Headerless pages still start at zero. Previews and active thread timelines keep their previous treatment.
- Lead wrote the list change. c45_build mounted an actual AppRoute, bannerOverlay and lazy list at index 7 and offset 9 px. Dispatched MotionEvents reached row 7 through entry, height changes, exit and resize. First-frame replacement and the two existing header cases passed. c45_checker forced list handling off, caught the first row under the card and restored 1/1. After the placement predicate moved into HeaderSpace, both list cases and both header cases passed again.
- c45_watch supplied an SDK 37 StoryPhone fixture with synthetic content, a 412 × 915 mdpi viewport and a 64 dp list header. The first probe reached the correct group but immediately entered a synthetic scene. A pending reply in the group kept the destination visible. In six synthetic mounts the installed handle measured 412 × 48 dp. With 1×, 1.3× and 2× text respectively, header bottom and banner top were y=168 and the banner bottom and row top matched at y=232, 250 and 280. Three taps opened the intended group with zero row taps. In the other three mounts, first-row taps succeeded before and after expiry, six of six with zero second-row taps.
- On expiry the installed header moves down by exactly 52 dp for the separate 48 dp leading pill and two 2 dp margins. The header height stays 64 dp. The row begins at its bottom, y=220, with no leftover gap. These are mounted synthetic measurements, separate from the real chat module and human phone checks.
- 327a6261 · P15.04. c45_watch supplied the measured notice excerpts. c45_build reviewed the paragraph layout and disabled the cut in isolation. The unbroken preview failed and restored 1/1. The original string renderer also reported a horizontal overflow on the 299 px line inside a 306 px slot. Rendering the same annotated paragraph as the measurer resolved that discrepancy. The 412 and 224 dp lock cases at all three scales kept the short body unchanged, the measured excerpt within two lines, and whole grapheme clusters. At 224 dp and 2× the combining-mark case retained the original description and action and respected the count width. The ending lock is unchanged.
- Please keep E’s e34c292c scroll driver, the enabled-lock wait, the nested notice touch and the capture completion change. C has reviewed those changes and leaves the shared driver and rerun with E. Please combine C’s four commits with D’s current header, quote and row fixes before the next relevant run. No reference or audit limit changed.
- Checks used the joined 1637ebaf model, lock and matching lock test in a temporary test overlay. All twelve files were restored byte for byte. Up through 77be05ec the same production dependencies and touched files match. First filtered phone run 29/30 with the width failure above. After the paragraph correction the final seven Gradle suites passed 16/16, including the two launcher cases. Together with the other five suites that gives 32 distinct passing phone checks. The private StoryPhone fixture is separate. ktlint and detekt covered ten Kotlin files. Mount scan at 327a6261 found 0 unreferenced among 1,109. E owns the joined results. No device, pacing, selected font or human acceptance claimed.

## D and E · P21.11 and P25.12 shared Confirm after Joined 66

- Take a3371502 with D’s bec908bc. c54_impl built the shared action guard. Before the change all three original regressions failed, including D’s exception at AbstractClickableNode.playClickSound on the retired line. c54_check removed only the outer semantic click and reproduced that detached-node exception again. Restored 1/1 and matched the clean source. The guard checks the mounted row, enabled state and selected offer before submission. It clears the offer before invoking the answer. Ordinary touch still goes through the button. The accessibility action skips the detached node’s click-sound path.
- Lead checked the delayed prompt and the separate immediate comparison entry point. A replaced callback with an identical label is rejected. The two Home duplicate invocations now require false, retaining the one-miss and one-answer checks. Gradle passed 5/5 AnswerPrompt and 2/2 HomeAnswer with the joined f1f0460c dependencies. The temporary twelve-file test overlay was restored. Public signatures are unchanged. Phone has no standalone API baseline.
- c54_watch supplied private SDK 37 mounts at 360 × 640 mdpi. The original string path reported label overflow at 1× and 2×. With the annotated paragraph, the one-line Confirm label fit at both sizes in 72 × 48 and 115 × 49 dp. Two early taps submitted nothing, two ready taps submitted once, then Back canceled the next choice at both scales.
- At 1.3× the actual Files documentScreen and EvidenceButton from f1f0460c used two synthetic lines. Both confirmation targets measured 87 × 48 dp, one line each with no overflow. The line 1 action returned false after moving to line 2 and again once line 2 was ready. Zero stale submissions. The new action submitted exactly line 2, then returned false. Keep the existing 3aac34a1 journey separate. This is component evidence. The full screen checks and human TalkBack result stay open.
