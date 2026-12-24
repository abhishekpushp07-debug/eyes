# Phase 16: Chat I: the list of conversations, headers and info pages

**Goal.** Replace the chat placeholder with the first half of a real messenger: the list of conversations with previews, times, unread counts and typing; the conversation header with presence; and the info pages of groups and contacts, which in this story are evidence. Everything is driven by selectors, so the list never knows about the engine and never recomposes more than one row for one change.

**After this phase.** Opening the chat app shows the title's conversations ordered by latest activity, with live previews, ticks, badges and "typing…". A conversation opens to a header and (still) a placeholder body. A group's info page shows who created it and when, its pinned entries and its past members with the minute each was removed.

**Exit gate**

- Golden state test: at three checkpoints of Episode 1 the list shows the expected threads in the expected order with expected previews and badges
- One new message recomposes exactly one row and, if order changes, moves rows by animation without recomposing the others (counter)
- Group info of the Episode 1 group renders its creation line, two pinned entries and two past members from binding data
- All strings come from the lexicon; no literal text in `:apps:chat` (lint)
- Screenshots match in both themes

**Reads.** Part 4.8 (app plugins), Part 7.3 (thread kinds), docs/design.md, docs/compose-rules.md

## P16.01 [U] :apps:chat: The chat plugin and its routes

Depends on: P15.25, P13.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/ChatPlugin.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/ChatRoutes.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatPluginTest.kt`

`ChatPlugin` implements `AppPlugin` for kind `chat` and, with a different skin, kind `messages` (the plain SMS app). Routes: `List`, `Thread(threadId, at: seq?)`, `Info(threadId)`, `Media(threadId, seq)`. Each route is a composable taking the `PhoneHost`; state holders are plain classes remembered per route and fed by selector flows. The plugin's badge selector is the sum of unread counts of the threads it hosts. Which threads an instance hosts is decided by each `ThreadDef.host`, so one phone can have a chat app and a messages app showing different conversations with the same code. Register it in the plugin wiring in place of the stub.

Done when:
- [JVM] ChatPluginTest: with the mini title the `chat` instance lists the chat and group threads and the `messages` instance lists only the SMS thread; opening a route to a thread the instance does not host falls back to its list

## P16.02 [U] :engine: Rows for the conversation list

Depends on: P09.24

Files:
- `engine/src/main/kotlin/studio/engine/query/ThreadRows.kt`
- `engine/src/test/kotlin/studio/engine/ThreadRowsTest.kt`

Extend the `threadRows` selector to carry everything the list draws, computed in the engine from the revealed view and view state: thread id, kind, title, avatar reference, the preview (last revealed item rendered to one line by rules: text as is; media by lexicon phrase; a pill by its text; narration omitted; a player action omitted), whether the preview is the player's and its receipt state, the story time of the last item formatted as time today or as a date for earlier days, unread count, typing flag, and whether the thread is visible yet. Visibility: a preexisting thread is visible from the start; any other becomes visible when its first item is revealed. Order: by `seq` of the last revealed item, newest first; threads with none keep manifest order below.

Done when:
- [JVM] ThreadRowsTest: after the first 20 reveals of mini the rows are in the expected order with expected previews; a typing state sets only that row's flag; an unrevealed thread is absent

## P16.03 [S] :apps:chat: A row

Depends on: P16.01, P16.02, P12.13, P12.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadRow.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ThreadRowShotsTest.kt`

One conversation row: avatar at 48 dp; title in body style, one line; under it the preview in low emphasis, one line, with ticks before it when the last message is the player's, or the accent-coloured "typing…" from the lexicon when the typing flag is set; at the right the time in meta style and under it the unread badge. Unread rows show the title in higher weight and the time in accent. The whole row is one `Pressable` with a description "title, preview, n unread". Fixed height so the list can be laid out without measuring each row.

Done when:
- [SHOT] `ThreadRowShots`: read, unread 3, typing, player's last message with each receipt state, a media preview, a long title and preview truncated, at scales 1.0 and 1.3

## P16.04 [S] :apps:chat: Kinds of conversation in the list

Depends on: P16.03

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadKinds.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ThreadKindsShotsTest.kt`

Small differences by kind, all from data. Group: group avatar and, in the preview, the sender's first name before the text. Unknown number: the masked number as title exactly as written, a neutral silhouette, no "add contact" affordance. Archive: a small tag from the lexicon ("old chat") and a read-only style; it never shows typing or badges. SMS, when hosted by the messages app: square avatars and a different accent from the title's tokens, enough that the player feels a different app. The kind never changes a row's height.

Done when:
- [SHOT] `ThreadKindsShots`: one row of each kind in both themes

## P16.05 [S] :apps:chat: Two apps, one implementation

Depends on: P16.01

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/Skin.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SkinShotsTest.kt`

`Skin` is the small set of differences between the chat app and the messages app: header style, bubble shape radius, accent role, whether ticks exist, whether "online" and "typing" exist, and lexicon key prefixes. It is chosen by the app kind and read through a composition local inside the plugin. The scripts say of one such channel that it cannot be read by the antagonist: that is story meaning and is not the engine's business; the engine and UI only guarantee that the two apps look and feel distinct and keep separate thread lists.

Done when:
- [SHOT] `SkinShots`: the same three rows and header drawn in both skins

## P16.06 [U] :script:compiler: Threads that already exist, and their history

Depends on: P06.07, P04.14

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/SeedBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SeedBindingTest.kt`

A phone has a past. Support two sources of messages that exist before the first morning. First, `ARCHIVE` threads in scripts: their messages carry full dates and are delivered as history, not as new arrivals. Second, a title-level file `seeds.toml`: for a preexisting thread, a list of old messages (date, time, sender, text) and optionally only a count ("this chat has 212 earlier messages" drawn as a collapsed "earlier messages" stub the player cannot expand). The compiler emits seeds into the title pack. Seeded messages are placed before all episode items with negative `seq` values in date order, never raise notices and are searchable from the start.

Done when:
- [JVM] SeedBindingTest: a mini seed of three old messages compiles into the title pack and they appear first in that thread with negative `seq`; a seed for an undeclared thread is `BIND_SEED_THREAD_UNKNOWN`

## P16.07 [S] :engine: Seeding the world

Depends on: P16.06, P07.02

Files:
- `engine/src/main/kotlin/studio/engine/world/Seeds.kt`
- `engine/src/test/kotlin/studio/engine/SeedsTest.kt`

`World.start` for episode 1 loads the title pack's seeds into their threads; later episodes inherit them through history (P10.16). A message the story delivers into a seeded thread appears after the seeds. Seeds are part of the revealed view from the first moment (their `seq` is below any reveal counter). The story clock is not moved by seeds. A script may later reveal a seeded message as a pin source; anchors can therefore match seeded messages too.

Done when:
- [JVM] SeedsTest: at the start of mini the seeded thread shows three items and zero unread; a proof anchor that names a seeded line resolves to it

## P16.08 [S] :apps:chat: Conversation header

Depends on: P16.01, P12.13

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/thread/ThreadHeader.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ThreadHeaderShotsTest.kt`

The header of an open conversation: back, avatar, title, and a subtitle that shows, in priority order, "typing…", "online", "last seen" with its time, or for groups the member first names in one line. Tapping the title area opens the info page. Trailing icons for call and video are drawn but inert in Book 1, with a description saying so. The header reads its own small selector (title, presence, typing) and must not recompose when messages arrive.

Done when:
- [SHOT] `ThreadHeaderShots`: one-to-one online, last seen, typing; group with seven members truncated; unknown number; archive
- [JVM] 50 message reveals leave the header's recomposition counter unchanged

## P16.09 [S] :engine: Presence

Depends on: P07.10

Files:
- `engine/src/main/kotlin/studio/engine/query/Presence.kt`
- `engine/src/test/kotlin/studio/engine/PresenceTest.kt`

Expose presence per thread from what the story says and nothing else: `presence.online` sets online until the contact's next `presence.seen`; `presence.seen` sets last seen to the written value (a time or a date and time, kept as text because scripts write it in the fiction's own form); a contact who has just sent a message is online for the profile's linger time in director time; a contact removed from the phone's story by an event is never online again. No presence is invented when the script is silent: the subtitle is then empty.

Done when:
- [JVM] PresenceTest: the Episode 1 line "last seen 20.52" shows that text; after a message the contact is online for the linger time in virtual time, then blank

## P16.10 [U] :script:compiler: Info pages as evidence

Depends on: P06.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/InfoPages.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/InfoPage.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/InfoPagesTest.kt`

Complete the `[[info]]` binding of P06.07 into a typed model: `InfoPage(thread, createdBy, createdOn, description, pinnedEntries, pastMembers with added and removed stamps, visibleFrom)`. Membership events in the script are merged in automatically: a member added or removed by an event appears in the page from the moment that event is revealed. An info page can be the `source` of a pin and the artifact of a clock tool, and its rows are addressable as targets (`info(thread, row)`). Text on the page that repeats a pin's description must match it (warning if not).

Done when:
- [JVM] InfoPagesTest: Episode 1's binding yields a page with the creation line, two pinned entries, two past members each with added and removed stamps, and row ids usable as targets

## P16.11 [S] :apps:chat: Group info screen

Depends on: P16.10, P16.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/info/GroupInfoScreen.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/GroupInfoShotsTest.kt`

Draw the group's info page as a real messenger would: large avatar and name; "Created by … · date"; pinned entries as rows with a pin glyph; members with roles (admin tag), the player marked as "You"; then "Past members" with each name and the lines "added" and "removed" with their stamps. Rows that are targets get the answer affordance when a tool is asking (wired in Phase 21). Scrolling to the bottom is reported as an act (`Act(info read)`) so that a story moment bound to "you read to the bottom" can resolve. Nothing on this page is highlighted or hinted: the player finds it.

Done when:
- [SHOT] `GroupInfoShots`: the Episode 1 group's page top and scrolled to past members, both themes
- [JVM] scrolling to the end sends the act once

## P16.12 [S] :apps:chat: Contact info screen

Depends on: P16.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/info/ContactInfoScreen.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ContactInfoShotsTest.kt`

For a one-to-one conversation: avatar, name, the number masked in the fiction's style, an "about" line when the title supplies one, the count of shared media with a row that opens the conversation's media grid, and the groups in common that are visible so far. Block, report and delete are not offered. An unknown number's page shows only the number and "not in your contacts".

Done when:
- [SHOT] `ContactInfoShots`: a contact with about line and two common groups; an unknown number

## P16.13 [S] :apps:chat: Membership lines in a conversation

Depends on: P16.01, P12.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/thread/MembershipPills.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MembershipPillsShotsTest.kt`

Render the group events as centred pills with messenger wording from the lexicon, with the actor and target names: created the group, added, added you, removed, left, joined using the invite link. A removal by the admin uses the standard wording and no special colour: its weight in the story comes from the sound, the vibration and the pause the director gives it, not from decoration. The pill text is built from event fields, never from the script's raw line, so a title in another language gets its own wording.

Done when:
- [SHOT] `MembershipPillsShots`: the six kinds with real names from the cast

## P16.14 [S] :apps:chat: Search entry from the list

Depends on: P16.01

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/SearchEntry.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SearchEntryTest.kt`

Pulling the list down or tapping the search glyph opens the search surface scoped to all conversations; from inside a conversation the header's overflow offers "search in this chat". Until the search surface exists (Phase 21) the entry is present but disabled with a lexicon hint. The title may delay the availability of search to a story moment: the entry is enabled by a boolean selector the engine exposes (Tareekh enables it from Episode 2, as the bible says).

Done when:
- [JVM] SearchEntryTest: with the enabling selector false the entry is disabled and announces why; true enables it and sends the surface request

## P16.15 [U] :apps:chat: The list scrolls and updates without waste

Depends on: P16.03, P12.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/ThreadList.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ThreadListPerfTest.kt`

The list is a `StudioLazyColumn` keyed by thread id with one content type. Rows receive an immutable `ThreadRowData` and a remembered click callback. A change in one row's data recomposes that row only. When a thread's new message makes it rise, rows move with the lazy list's item placement animation and are not recomposed for moving. The list's scroll position is kept when rows reorder above the viewport, and the first visible row stays anchored. Typing state changes are frequent; they touch only the preview line.

Done when:
- [JVM] ThreadListPerfTest: 40 rows; one reveal in row 12 recomposes one row; a reorder of row 12 to the top recomposes one row and animates placement; 100 typing toggles recompose one row each

## P16.16 [S] :apps:chat: The unread divider and marking read

Depends on: P15.06

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/thread/ReadTracking.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ReadTrackingTest.kt`

On opening a conversation with unread items, scroll so the first unread item is one third from the top and draw a divider "n new messages" above it; the divider stays until the player leaves the conversation. Items are marked read as they are displayed for 300 ms (the rule of P15.06), reported in batches. If everything unread fits on screen the view simply sits at the bottom. Opening at a specific `seq` (from search or a notification) centres that item and highlights it once.

Done when:
- [JVM] ReadTrackingTest: opening with 7 unread positions the divider correctly and marks only displayed items; opening at a given `seq` highlights that row

## P16.17 [S] :apps:chat: Motion in the list

Depends on: P16.15, P12.06

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/ListMotion.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ListMotionShotsTest.kt`

Three motions: a row rising to the top uses the list's placement animation with the `sheetUp` spring; a badge appearing or increasing pops with `press` reversed; a thread appearing for the first time fades and expands in 200 ms. Nothing else moves. Under reduce motion placement is instant and the others are fades.

Done when:
- [SHOT] `ListMotionShots`: frame strips for a row rising three places and for a new thread appearing

## P16.18 [S] :apps:chat: Long press on a conversation

Depends on: P16.03

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/list/RowMenu.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/RowMenuTest.kt`

A long press on a row opens a small menu with what makes sense in the fiction and is harmless: "Conversation info" and "Search in this chat". No delete, archive, mute or pin: destroying or hiding evidence is not something this game lets the player do by accident. The menu is a small anchored popup from the kit's sheet primitives with the `tick` haptic.

Done when:
- [JVM] RowMenuTest: the menu offers exactly the two entries and each routes correctly

## P16.19 [S] :apps:chat: Goldens for list and info

Depends on: P16.11, P16.12, P16.15

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatListShotsTest.kt`

Full-screen goldens through the test host with a scripted mini session and with Tareekh Episode 1 at fixed points: the list early in the morning (three conversations), the list after the second group appears, the list with one conversation typing and one with a badge of 12, the group info page, a contact page; on `PhoneTall` in both themes and `PhoneSmall` at font scale 1.3 for the two list states.

Done when:
- [SHOT] `ChatListShots` verifies its goldens; count recorded

## P16.20 [S] :apps:chat: Behaviour tests for the list

Depends on: P16.16, P16.15

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatListFlowTest.kt`

Robolectric Compose tests with a scripted session: a message revealed in another conversation raises that row and its badge; opening it clears the badge by the display rule; a notice tapped from the shade opens the right conversation at the first unread item; back returns to the list at the same scroll position; a thread that becomes visible mid-test appears without disturbing the scroll position.

Done when:
- [JVM] ChatListFlowTest: five behaviours pass; the journal length is unchanged by all of them

## P16.21 [S] :apps:chat: Opening from elsewhere

Depends on: P16.01

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/ChatLinks.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatLinksTest.kt`

Other parts of the phone open conversations through one function, `ChatLinks.route(threadId, seq?)`, which returns the app id and route for whichever plugin instance hosts that thread. Notices, search results, pin sources and forwarded-bundle cards all use it. Opening at a `seq` that is not yet revealed opens at the latest revealed item instead. Back from a conversation opened this way goes to that app's list, then home, like a real phone.

Done when:
- [JVM] ChatLinksTest: a thread hosted by the messages app routes to it; an unrevealed `seq` falls back; the back stack is list then home

## P16.22 [S] :apps:chat: Avatars from the title

Depends on: P16.03

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/Avatars.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatAvatarsTest.kt`

Use a contact's avatar image when the title provides one, loaded through the host's `ImageSlot` at the exact pixel size needed and cached; otherwise the initial disc. Groups may have an image too. Unknown numbers never have one. Avatar loading must not delay the list: the initial disc is drawn first and replaced without layout change. Until the image module exists the slot returns nothing and every avatar is an initial.

Done when:
- [JVM] ChatAvatarsTest: with a fake slot returning a bitmap for one contact, that row shows the image and the others initials; the row height is the same in both cases

## P16.23 [S] :apps:chat: Every string from the lexicon

Depends on: P16.13, P03.20

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/ChatStrings.kt`
- `config/detekt/detekt.yml`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatStringsTest.kt`

Add the chat app's keys to `LexKeys` with English defaults: typing, online, last seen, the six membership phrases, deleted message, forwarded, the media preview phrases, new-messages divider, old-chat tag, info page labels, search hints, and accessibility descriptions. Add a detekt rule for `:apps:*` and `:surfaces` that forbids string literals containing a space inside composable functions, so a hard-coded sentence cannot slip in. A title in another language or with its own wording overrides keys; nothing else changes.

Done when:
- [JVM] ChatStringsTest: every key used by `:apps:chat` exists in the default lexicon
- [BUILD] a literal "No messages yet" inside a composable fails detekt

## P16.24 [S] :apps:chat: Screen readers in the list and info pages

Depends on: P16.19, P12.18

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/ChatListA11yTest.kt`

Verify with semantics tests: the list is a list with a count; each row is one focusable item with the full description; the header announces title and presence as one heading; info page sections are headings; the unread divider is announced once on opening; and the reading order of the info page follows the visual order. All touch targets are at least 48 dp. Font scale 1.5 keeps every row readable with the preview still on one line and the time not overlapping the title.

Done when:
- [JVM] ChatListA11yTest: the assertions above pass; SHOT: the list at font scale 1.5

## P16.25 [S] :apps:chat: Phase 16 gate

Depends on: P16.19, P16.20, P16.24

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/E1ListCheckpointsTest.kt`
- `docs/book1/phase-16-report.md`
- `docs/ledger.csv`

A golden-state test fixes what the list shows at three points of Tareekh Episode 1 on the best route: just after the first group is created; when the second group appears; and at the end of the episode. For each: the ordered thread ids, each preview's kind (text, media, pill) and length, each badge. Report these, the recomposition figures of the list, and the goldens count. Note for the owner anything the info page had to invent because the script and binding did not say it (for example a group description), as questions.

Done when:
- [JVM] E1ListCheckpointsTest passes at the three checkpoints
- [BUILD] `gate` green
- [DOC] report with figures and open questions
