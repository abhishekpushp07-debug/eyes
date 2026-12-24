# Phase 21: Tools I: search the phone, open the files, read the clock

**Goal.** Give the player a detective's first three instruments. Search: find any message on the phone by word or by time and use it as an answer. Files: the protagonist's own archive of papers and old chats. Clock: read a log or a page for what its times reveal. Each is a generic tool surface selected by the title's vocabulary; Tareekh calls two of them TALAASH and GHADI.

**After this phase.** The player can pull down a search field, type a word, see every revealed message that contains it across all conversations, jump to it, and submit it as the answer to a tool question. The files app lists case files and opens typed pages. A clock surface shows an info page or a log as rows on a time axis and accepts a row or an interval as the answer. Episode 1 is playable through its tools with real surfaces.

**Exit gate**

- Search over a synthetic season of 5,000 messages returns in under 10 ms on the JVM and never returns an unrevealed item (property test)
- UI end-to-end: Episode 1's search question is solved by typing a word, opening the result and submitting it, setting the expected flag
- The clock question of Episode 1 is answered on the group's info page
- Typing in the search field causes no dropped frames on device (pending-device)
- Goldens match

**Reads.** Part 4.6 (revealed view), Part 8 (targets), Part 7.7 (tools), Law 2, Law 9

## P21.01 [U] :engine: The search index

Depends on: P20.25, P02.09, P09.02

Files:
- `engine/src/main/kotlin/studio/engine/search/SearchIndex.kt`
- `engine/src/test/kotlin/studio/engine/SearchIndexTest.kt`

An in-memory inverted index over what the player has been shown, and only that. Each revealed item that has text contributes its folded tokens (message text, captions, transcripts, pill text, narration, document lines, info-page rows, pin titles and descriptions) mapped to a posting of context, `seq` and field. The index is an immutable persistent structure updated incrementally as `revealed` rises and rebuilt from the revealed view after a load; history of finished episodes is indexed lazily on first search. It lives beside the director because it must follow reveal, not story state. Memory budget: under 3 MB for a full season of 5,000 items.

Contract:
```kotlin
class SearchIndex private constructor(...) { fun plus(item: Item, ctx: Ctx): SearchIndex; fun query(q: Query): List<Hit> ; companion object { val empty: SearchIndex } }
```

Done when:
- [JVM] SearchIndexTest: adding 5,000 synthetic items one by one and querying gives the same hits as a naive scan; heap for the index under 3 MB, measured

## P21.02 [U] :engine: Queries and ranking

Depends on: P21.01

Files:
- `engine/src/main/kotlin/studio/engine/search/Query.kt`
- `engine/src/main/kotlin/studio/engine/search/Rank.kt`
- `engine/src/test/kotlin/studio/engine/QueryTest.kt`

`Query(terms, from, to, contexts, senders, kinds)`. Text is folded with `Fold.tokens`; all terms must match (the last term matches as a prefix so results update while typing); a quoted phrase must match as consecutive tokens. Optional filters: a story-time range, a set of contexts, a set of senders, media only. Ranking: exact phrase first, then all whole-word matches, then prefix matches; within a rank, newest first. A hit carries context, `seq`, the field matched and the token offsets for highlighting. Times typed as `21.15` or `21:15` match either written form. An empty text with a time range returns everything in that range in time order: this is search by time.

Done when:
- [JVM] QueryTest: prefix on the last term; phrase match; time-form equivalence; a pure time-range query returns items across three threads in order; ranking order for a constructed case of five hits

## P21.03 [U] :engine: Fast, and blind to the future

Depends on: P21.02, P02.23

Files:
- `engine/src/test/kotlin/studio/engine/SearchBudgetTest.kt`
- `engine/src/test/kotlin/studio/engine/SearchPrivacyTest.kt`

Two properties, each with its own test. Speed: on a synthetic corpus of 5,000 messages averaging 14 words, a three-term query returns in under 10 ms median on the JVM, a one-letter prefix query in under 15 ms, and adding one item costs under 0.2 ms. Privacy: for 300 seeded random playthroughs of mini and of Tareekh Episode 1, at random reveal points, query with words taken from items not yet revealed and from branches not taken; the index must return no hit for any of them. An index built from the full world instead of the revealed view fails this test, which is why the test exists.

Done when:
- [JVM] SearchBudgetTest: the three timings recorded and within budget
- [JVM] SearchPrivacyTest: zero leaked hits across all runs

## P21.04 [U] :surfaces: The search surface

Depends on: P21.02, P14.18, P14.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/search/SearchSurface.kt`
- `surfaces/src/main/kotlin/studio/surfaces/search/SearchState.kt`
- `surfaces/src/test/kotlin/studio/surfaces/SearchSurfaceTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/SearchShotsTest.kt`

Registered for kind `search` and also opened directly from the chat apps. A field at the top with the device keyboard; below it, before typing, the player's recent searches; while typing, results as rows: conversation avatar and name, the matched line with the matching words in the accent weight, the story time. Results update 80 ms after the last keystroke and the list never flashes empty between updates. Filter chips under the field: any time or a chosen range, any conversation or one, messages or media or documents. Tapping a result opens it in place with `jumpTo`. The surface can be minimised to a bar so the player can read the conversation and return to the results.

Done when:
- [SHOT] `SearchShots`: recent searches; results for one and for three terms with highlights; no results; filters open
- [JVM] SearchSurfaceTest: typing four characters issues queries after the debounce only; tapping a result routes to the right thread and `seq`

## P21.05 [S] :surfaces: Search by time

Depends on: P21.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/search/TimeSearch.kt`
- `surfaces/src/test/kotlin/studio/surfaces/TimeSearchShotsTest.kt`

The time filter opens a small panel: choose a story day from the days that exist so far, then drag two handles on a 24-hour strip to set a window, with the count of items in the window updating live. Results are then shown as one chronological stream across all conversations, each row labelled with its conversation, which is how the player sees "everything that was said between 18:00 and 18:15". The handles snap to minutes and have 48 dp targets; an accessible alternative offers two time pickers.

Done when:
- [SHOT] `TimeSearchShots`: the strip with a 15-minute window; the cross-conversation stream
- [JVM] moving a handle updates the count from the index without issuing a text query

## P21.06 [U] :surfaces: Using what was found as the answer

Depends on: P21.04, P08.09, P18.10

Files:
- `surfaces/src/main/kotlin/studio/surfaces/answer/Answerable.kt`
- `surfaces/src/main/kotlin/studio/surfaces/answer/AnswerBar.kt`
- `surfaces/src/test/kotlin/studio/surfaces/AnswerableTest.kt`

While a tool or action interaction that accepts targets is open, things on the phone become answerable. `Modifier.answerable(target)` marks a composable (a message row, a search result, a pin tile, a document line, an info row, a log row, an app icon); the long-press menu or a trailing action on such an item then offers "Use as answer". Choosing it shows a one-line confirmation bar ("Answer with this?" and the item's first words) with a confirm button; confirming issues `Submit(interaction, target)`. The set of markable target kinds comes from the open interaction's view, so nothing is answerable when no question is open, and every item of an accepted kind is answerable, not just the right ones.

Done when:
- [JVM] AnswerableTest: with a search question open every message row offers the action; confirming sends one `Submit(Message)`; with no question open the action is absent everywhere

## P21.07 [U] :surfaces: A tool question in progress

Depends on: P21.06, P14.04

Files:
- `surfaces/src/main/kotlin/studio/surfaces/tool/ToolPrompt.kt`
- `surfaces/src/main/kotlin/studio/surfaces/tool/ToolFlow.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ToolFlowTest.kt`

When a tool interaction opens, show its prompt once as a sheet (the question, the tool's label from the title, and one button that starts the tool), then keep it as a slim bar pinned under the status bar wherever the player goes, tappable to read again. The player is free to roam: open chats, search, read files. Submitting an answer plays out through the engine: in commit mode the bar closes and the story continues; in retry mode a wrong answer is delivered as the story's reply and the bar stays. A miss (a target no option names) shows the tool's miss line from the lexicon for two seconds and nothing else happens. Back never closes the bar.

Done when:
- [JVM] ToolFlowTest: the bar persists across three app switches; a miss leaves the journal unchanged; a retry wrong answer keeps the bar; a commit answer closes it

## P21.08 [S] :surfaces: Falling back to the option list

Depends on: P21.07, P20.01

Files:
- `surfaces/src/main/kotlin/studio/surfaces/tool/ToolFallback.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ToolFallbackTest.kt`

The prompt bar has an overflow with "Show options", which opens the decision sheet for the same interaction. A title decides when it is offered: always (the default while an episode is unbound, so it is always playable), after a number of misses, after a delay, or never. For an interaction none of whose options has a bound target, the option list is offered immediately, because the tool surface could not accept any answer. The setting is per title with a per-choice override in bindings.

Done when:
- [JVM] ToolFallbackTest: an unbound tool offers options at once; a bound one under "after 2 misses" offers them after the second miss

## P21.09 [U] :apps:files: The files app

Depends on: P13.04, P19.14

Files:
- `apps/files/src/main/kotlin/studio/apps/files/FilesPlugin.kt`
- `apps/files/src/main/kotlin/studio/apps/files/list/FilesList.kt`
- `apps/files/src/test/kotlin/studio/apps/files/FilesPluginTest.kt`
- `apps/files/src/test/kotlin/studio/apps/files/FilesListShotsTest.kt`

`FilesPlugin` implements `AppPlugin` for kind `files`. It shows the protagonist's archive as the title declares it: folders and files with names, kinds (document, old chat, image, log) and dates. A file exists on the phone from the moment the title says: from the start, or when a story event or a script line in the files context unlocks it. The list has its own search field over file names and contents (the same index, filtered to files). Opening a document uses the typed-page viewer; opening an old chat opens it read-only in the chat app's style; opening a log opens the table view. The app's context is where script lines under `@ Files` are shown, as narration rows at the top of the list.

Done when:
- [SHOT] `FilesListShots`: three folders and five files; search results by name; a narration row at the top
- [JVM] FilesPluginTest: a file unlocked by an event appears after that event is revealed and not before

## P21.10 [U] :script:compiler: Files as title data

Depends on: P06.07, P05.12

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/FilesBinding.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/FileDef.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FilesBindingTest.kt`

Add `files.toml` to the title format: folders, and files with id, name, kind, date, the document or log or archive thread they show, and `visibleFrom` (always, an episode and anchor, or a pin id: the file appears when that pin is granted). A pin whose description is a paper in a file should name that file as its `source`. The compiler emits `FileDef` values into the title pack, checks that every referenced document, log and thread exists, and adds `file(id)` and `line(file, n)` targets to the vocabulary. Document text is story text: it is authored by the writer in the binding's `[[doc]]` blocks, never invented by the builder; a file with no text yet shows its name and "empty" in development builds and is an error in release.

Done when:
- [JVM] FilesBindingTest: the mini title's two files compile with visibility rules; a file pointing at a missing document is `BIND_FILE_TARGET_MISSING`

## P21.11 [S] :apps:files: Reading a document

Depends on: P21.09, P19.14

Files:
- `apps/files/src/main/kotlin/studio/apps/files/doc/DocViewer.kt`
- `apps/files/src/test/kotlin/studio/apps/files/DocViewerTest.kt`
- `apps/files/src/test/kotlin/studio/apps/files/DocViewerShotsTest.kt`

The viewer shows typed pages one under another with page numbers, pinch zoom up to 3 times and double-tap zoom using the same `ZoomState` as photographs. A long press on a line selects it (the whole line, never a free text range) and offers "Save as evidence" and, when a question is open, "Use as answer", producing a `line(file, n)` or `text(...)` target as the interaction accepts. Search hits inside a document open it scrolled to the line with the words highlighted. Handwritten-style pages use the serif italic role on a ruled paper background; the template decides.

Done when:
- [SHOT] `DocViewerShots`: a two-page typed document; a selected line with the action bar; a search-highlighted line
- [JVM] DocViewerTest: selecting line 7 and using it as answer submits the line target

## P21.12 [S] :apps:files: Logs and registers

Depends on: P21.09, P06.07

Files:
- `apps/files/src/main/kotlin/studio/apps/files/log/LogViewer.kt`
- `apps/files/src/test/kotlin/studio/apps/files/LogViewerShotsTest.kt`

A log is a table of rows, each with a time and text and optional extra columns (a camera's entry list, a gate register, a key-card record, a list of vendors). Draw it as a ruled table in the monospace role with a sticky header; rows are selectable and answerable as `row(log, n)`, and a pair of adjacent rows can be selected together to mean "the gap between these", producing a `time(from, to)` target. Nothing in the table marks a gap or an oddity; seeing it is the player's work. Long logs virtualise like any list.

Done when:
- [SHOT] `LogViewerShots`: a 12-row log; two adjacent rows selected with the gap shown in the confirmation bar

## P21.13 [U] :surfaces: The clock surface

Depends on: P21.07, P21.12, P16.10

Files:
- `surfaces/src/main/kotlin/studio/surfaces/clock/ClockSurface.kt`
- `surfaces/src/main/kotlin/studio/surfaces/clock/ClockModel.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ClockSurfaceTest.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ClockShotsTest.kt`

Registered for kind `clock`. It presents one artifact that the binding names for the question (an info page, a log, a document, or a set of pins) as a list of statements, each with its time or date, and beneath it a horizontal time axis on which those statements are dots. The player answers in one of three ways the question's targets allow: choose a statement (a row), choose an interval by tapping two dots or dragging on the axis, or, when the question is a deduction with no pointable answer, choose from the option list shown under the artifact. The axis zooms by pinch from days to minutes and labels in story time. Without a binding the surface shows the prompt and the option list only.

Done when:
- [SHOT] `ClockShots`: an info page with four dated statements and the axis; an interval selected; the deduction form with three options
- [JVM] ClockSurfaceTest: tapping two dots submits `time(from, to)`; choosing a row submits its row target

## P21.14 [S] :script:compiler: Binding a clock question

Depends on: P21.13, P06.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ClockBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ClockBindingTest.kt`

Extend choice bindings for tool kind `clock`: `artifact = info(thread) | log(id) | doc(id) | pins(...)`, and per option either targets (rows, intervals) or nothing (the option stays in the list form). This adds `row(log, n)` and `info(thread, row)` to the target vocabulary of P06.03, with equality by id and index. Validate that row targets exist in the artifact and intervals lie within its span. When every option of a clock question is list-only, the compiler marks the interaction so that the surface opens directly in deduction form with the artifact above, which is the right presentation for "read this again: what does it tell you?".

Done when:
- [JVM] ClockBindingTest: Episode 1's group-info question binds the info page as artifact with its three options as a list; a fixture with a row target outside the artifact is `BIND_TARGET_NOT_IN_ARTIFACT`

## P21.15 [S] :apps:chat: The info page as an artifact

Depends on: P21.13, P16.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/info/InfoAnswerable.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/InfoAnswerableTest.kt`

Make the rows of a conversation's info page answerable through `Modifier.answerable` with `info(thread, row)` targets, and let the clock surface embed the same page component read-only as its artifact, so the player sees one consistent page whether they reach it from the conversation or from the tool. Reading the page to its end still reports the act of P16.11. The embedded page scrolls inside the surface with the axis fixed below.

Done when:
- [JVM] InfoAnswerableTest: a row of the Episode 1 group's page used as answer submits `info(thread, row)`; the embedded page shows the same rows as the standalone one

## P21.16 [S] :surfaces: The time axis

Depends on: P21.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/clock/TimeAxis.kt`
- `surfaces/src/test/kotlin/studio/surfaces/TimeAxisTest.kt`

One reusable component: a horizontal axis over a story-time span with ticks and labels that adapt to zoom (days, hours, ten minutes, minutes), dots for events, and an optional selected interval drawn as a band with its duration in words ("9 min"). Pinch zooms around the pinch centre, drag pans, a fling settles; all transforms are in the draw phase. Dots closer than 8 dp merge into a count that splits on zoom. Tapping a dot selects its statement in the list above and vice versa. Hit targets are 48 dp wide regardless of dot size.

Done when:
- [JVM] TimeAxisTest: label granularity at four zoom levels; merge and split of close dots; the selected band's duration text for three intervals

## P21.17 [S] :ui:phone: A question travels with the player

Depends on: P21.07, P14.05

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionBar.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/QuestionBarShotsTest.kt`

Host the tool prompt bar of P21.07 in the shell so it is drawn in one place above every app, below the status bar, and survives navigation, app transitions and the keyboard. It shows the tool's glyph, the first line of the prompt and a chevron; tapping expands the full prompt. While it is shown the status bar gains a small indicator so the player knows a question is open even on the home screen. On the lock screen it is not shown. Its height is reserved in the shell's insets so apps do not relayout when it appears or goes: content is padded once.

Done when:
- [SHOT] `QuestionBarShots`: over home, over a conversation, expanded; both themes

## P21.18 [U] titles: Episode 1's tools, bound and played

Depends on: P21.08, P21.14, P06.09

Files:
- `titles/tareekh/seasons/s1/e1.bind.toml`
- `titles/tareekh/files.toml`
- `apps/files/src/test/kotlin/studio/apps/files/E1ToolsBindingTest.kt`

Complete Episode 1's bindings for its tool and files moments, using only what the script says. The files moment: declare the three case files the script names as opening and nothing for the two names that find nothing. The group-info deduction: a clock question over the group's info page in list form. The reason search: targets for the three options as messages (the planner's own line in the vendors' group, her voice note, the lights man's line). Where the script's builder notes say "nobody tells the player to look here", bind nothing that would point. Add `files.toml` for Tareekh with only those files; their page text is the pin description already in the script, and anything more is listed for the writer.

Done when:
- [JVM] E1ToolsBindingTest: Episode 1 compiles with 0 binding problems and tool coverage 100 percent; the three case files exist and two searched names are absent

## P21.19 [S] :apps:files: Old conversations from the archive

Depends on: P21.09, P16.06

Files:
- `apps/files/src/main/kotlin/studio/apps/files/archive/ArchiveThread.kt`
- `apps/files/src/test/kotlin/studio/apps/files/ArchiveThreadShotsTest.kt`

A file of kind old chat opens a read-only conversation in the chat app's rendering with the archive skin: a paper-toned background from the tokens, the "old chat" tag in the header, full dates on every day break, no composer, no typing, no receipts. Its messages are searchable and answerable like any others, and can be saved as evidence. It is reached from the files app and from search results, and does not appear in the chat app's list unless the title says so.

Done when:
- [SHOT] `ArchiveThreadShots`: an eight-message old conversation with two day breaks; a selected message with the action bar

## P21.20 [S] :surfaces: What search must never do

Depends on: P21.03, P21.04

Files:
- `surfaces/src/test/kotlin/studio/surfaces/SearchUiPrivacyTest.kt`

Repeat the privacy property at the interface: during scripted play of Episode 1, at twenty points, type words that occur only later in the episode or only on branches not taken, and names of pins not yet granted; assert the results list is empty each time and that the recent-searches list stores what was typed without suggesting anything. Also assert that search suggestions are never generated from content: the only suggestions are the player's own earlier queries.

Done when:
- [JVM] SearchUiPrivacyTest: zero results for all future and off-branch words at all twenty points

## P21.21 [S] :surfaces: Goldens for the instruments

Depends on: P21.04, P21.05, P21.09, P21.11, P21.12, P21.13

Files:
- `surfaces/src/test/kotlin/studio/surfaces/ToolsOneShotsTest.kt`

Full-screen goldens: search with results over a dimmed conversation; time search; the question bar over two different apps; the answer confirmation bar; the files list; a document with a selected line; a log with a selected gap; the clock surface in its three forms; `PhoneTall` in both themes, and `PhoneSmall` at font scale 1.3 for search and clock.

Done when:
- [SHOT] `ToolsOneShots` verifies its goldens; count recorded

## P21.22 [U] :surfaces: Episode 1 solved with real tools

Depends on: P21.18, P20.20

Files:
- `surfaces/src/test/kotlin/studio/surfaces/E1ToolsUiTest.kt`

Extend the end-to-end play of Episode 1 to script line 255. The files moment is answered in the files app. The group-info question is answered on the clock surface. The compare question at line 219 has no surface of its own yet and is answered from the option list; the proof at line 239 uses the flow of Phase 20. After guarding the console, the reason search is solved the way a player would: open search, type a word from the planner's line, open the result in the vendors' group, use it as the answer; assert the expected flag through the engine-only twin. On a second run answer with the voice note and assert the story takes the other path and offers the second chance. On a third run submit an unrelated message and assert a miss with nothing changed.

Done when:
- [JVM] E1ToolsUiTest: three runs pass with world hashes equal to their engine-only twins

## P21.23 [S] :surfaces: Instruments for screen readers

Depends on: P21.13, P21.04, P12.18

Files:
- `surfaces/src/main/kotlin/studio/surfaces/ToolsA11y.kt`
- `surfaces/src/test/kotlin/studio/surfaces/ToolsA11yTest.kt`

Search results are a list with count announced after each update, politely and at most once per second. The time strip has two adjustable handles with increment and decrement actions by one and by ten minutes. The clock surface's axis has an equivalent list of statements with "select as start" and "select as end" actions, so an interval can be answered without the gesture. Log rows expose "select gap after this row". The question bar is a button reading the full prompt.

Done when:
- [JVM] ToolsA11yTest: the semantics trees contain the stated actions; an interval can be submitted using only semantics actions

## P21.24 [S] :benchmark: Typing into search on a device

Depends on: P21.04, P17.21

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/SearchBenchmark.kt`
- `tools/device/bench-search.sh`

A macrobenchmark with the 2,000-message synthetic title: open search, type a ten-letter word one letter at a time with 120 ms between letters, scroll the results, open the fifth. Report frame timing during typing and during the results list update. Budget: no frame over 16.6 ms on the reference device and at most two on the floor device during typing; the keyboard's own animation is excluded by starting measurement after it settles.

Done when:
- [BUILD] the benchmark compiles
- [DEV] figures recorded against budget (pending-device)

## P21.25 [S] :surfaces: Phase 21 gate

Depends on: P21.20, P21.21, P21.22

Files:
- `docs/book1/phase-21-report.md`
- `docs/ledger.csv`

Report: search timings and index size; the privacy tests' zero counts; the three Episode 1 tool runs; goldens count; and the list of Tareekh file contents the writer still needs to supply for Episodes 2 to 6 (taken from the writing brief). State for the owner in two sentences what "search" means in this game: anything the player has already seen can be found by a word or a time and used as an answer, and nothing they have not seen can ever be found.

Done when:
- [BUILD] `gate` green
- [DOC] report with figures and the writer's list
