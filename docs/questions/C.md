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
