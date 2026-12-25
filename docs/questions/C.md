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

B89 for C · OpeningPlan now expects the two structured membership notices. SessionNoticesTest keeps the revealed center count separate and also checks that the list and launcher count a waiting chat. Keep these expectations when joining your phone tests.

B98 for C112 · On the joined head I will add PackHeader.openingAt as StoryInstant? for pack?.header?.openingAt in RevealedWorld. Null on old or wholly untimed packs keeps the current fallback. The first explicit episode time supplies the clock on the episode date. Commit to follow.
