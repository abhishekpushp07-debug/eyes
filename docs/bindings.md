# Bindings reference

Scripts carry the story and builders leave their text untouched. Bindings change how a moment is performed while preserving its dialogue and narration. An unbound choice remains playable through the decision-sheet fallback.

Place `e<N>.bind.toml` beside its episode. Use `[[block]]` for each entry. Strings and string array elements use TOML quotes.

## Anchors

- A choice anchor uses the start of its prompt. Use `at = "Choose a route"`.
- A message anchor uses thread ID, clock and a text prefix. Use `at = 'message(contact, 06:05, "I found it")'` and omit the clock when a prefix already identifies one message.
- A pin anchor uses the stable ID. Use `at = 'pin(P01)'`.

Each anchor must match exactly once. Extend the prefix when several items match. An item that reads exactly so wins over a longer one that begins like it. Staging also accepts a system line prefix through `event("The bell rings")`.

## Keys

| Block | Key | Type | Default | Example value |
| --- | --- | --- | --- | --- |
| `choice` | `at` | string | required | `Choose a route` |
| `choice` | `nth` | positive integer | absent | `2` selects the second of identical prompts in script order after filtering by thread |
| `choice` | `present` | enum | inferred | `action` |
| `choice` | `resolve` | enum | inferred | `optional` |
| `choice` | `route` | target reference | current context | `thread(contact)` |
| `choice` | `weight` | enum | normal | `heavy` |
| `choice` | `hints` | string array | empty | `Check the timestamp` |
| `choice` | `until` | anchor | next context change | `Choose a route` |
| `choice` | `tool` | string | inferred | `clock` |
| `choice` | `missLimit` | positive integer | tool setting | `3` offers the option list on the third miss |
| `choice` | `missCost` | nonnegative integer | tool cost or zero | `0` waives the cost for this question |
| `choice` | `missLine` | nonblank string | tool setting | `"Look at the time again"` |
| `choice` | `optionPolicy` | `always` or `never` | tool setting | `"always"` |
| `choice` | `optionDelayMs` | positive integer in milliseconds | tool setting | `12000` |
| `choice` | `deadline` | positive integer in seconds, or a story time | no deadline | `10` or `"06:00"` |
| `choice` | `seconds` | positive integer in seconds | from the title's curve | `40` beside a deadline at a story time |
| `choice` | `ring` | positive integer in rings of three seconds | no deadline | `6` gives the player 18 seconds |
| `choice` | `from` | contact who rings | absent | `"Wim"` on a choice with roles |
| `choice` | `option` | table array | empty | `[[choice.option]]` |
| `choice` | `thread` | string | current thread | `contact` |
| `choice` | `draft` | string | absent | `Follow-up draft` |
| `choice` | `compare` | asset ID pair | absent | `[stage-before, stage-after]` |
| `choice` | `artifact` | clock artifact reference | absent | `doc(receipt)` or `pins(P01,P02)` |
| `choice` | `form` | comparison or bench form | option list | `overlay`, `pick`, `moment`, `side`, `clock` or `rooms` |
| `choice` | `earlier` | first image ID | required for overlay | `stage-before` |
| `choice` | `later` | second image ID | required for overlay | `stage-after` |
| `choice` | `tapOn` | image with selectable regions | required for overlay | `stage-after` |
| `choice` | `reference` | item to pair, or the note on the bench | required for pick and bench | `file(receipt)` |
| `choice` | `kinds` | allowed item kinds | required for pick | `["document", "pin"]` |
| `choice` | `claim` | table array | empty | `[[choice.claim]]` |
| `choice` | `asked` | boolean | false | `true` when somebody asks for the page openly; only on a question with `[pin ...]` options |
| `choice.claim` | `id` | local claim ID | required | `arrival` |
| `choice.claim` | `from` | message anchor or verbatim quote | required | `text("I found it")` |
| `choice.option` | `at` | string | required | `Open the notes` |
| `choice.option` | `say` | boolean or text | inferred | `false` |
| `choice.option` | `onTimeout` | boolean | false, or `true` at the option with `nothing()` when there is a `deadline` | `true` on one option, which always ends the question; it needs a `deadline`, or a phone under `[[exam]]` with `minutes` in the player's hand |
| `choice.option` | `targets` | target array | empty | `[pin(P01)]` |
| `choice.option` | `glyph` | action name | absent | `"opened"` on a silent option |
| `choice.option` | `call` | `answer`, `decline`, `message` or `ringout` | absent | `"answer"` |
| `choice.option` | `role` | the same as `call` | absent | `"answer"` |
| `pin` | `id` | pin ID | required | `P01` |
| `pin` | `grant` | enum | auto | `manual` |
| `pin` | `source` | target reference | absent | `info(contact)` |
| `pin` | `card` | asset ID | absent | `note-photo` |
| `pin` | `model` | asset ID | absent | `clasp-model` |
| `pin` | `alt` | string | absent | `Red folder on a desk` |
| `model` | `pin` | pin ID | required | `P01` |
| `model` | `asset` | model asset ID | required | `box` |
| `model` | `alt` | spoken description | pin description | `A six-coloured box` |
| `model` | `rig` | light rig ID | desk | `office` |
| `model` | `yaw` | degrees | 0 | `25` |
| `model` | `pitch` | degrees | 0 | `12` |
| `model` | `distance` | radii | required | `3.6` |
| `model` | `nearest` | radii | required | `1.2` |
| `model` | `farthest` | radii | required | `12` |
| `model` | `bottom` | degrees | -10 | `-5` |
| `model` | `top` | degrees | 80 | `75` |
| `model` | `idleTurn` | boolean | false | `true` |
| `model` | `hotspots` | table array | empty | `[[model.hotspots]]` |
| `model` | `stills` | table array | required | `[[model.stills]]` |
| `model.hotspots` | `node` | unique node name | required | `front` |
| `model.hotspots` | `region` | region ID | required | `front` |
| `model.hotspots` | `radiusMm` | positive number | required | `30` |
| `model.hotspots` | `altLabel` | spoken label | required | `Front` |
| `model.stills` | `asset` | image asset ID | required | `box-front` |
| `model.stills` | `alt` | spoken description | absent | `Red front face` |
| `model.stills` | `regions` | table array | empty | `[[model.stills.regions]]` |
| `model.stills.regions` | `id` | region ID | required | `front` |
| `model.stills.regions` | `shape` | enum | rect | `circle` |
| `model.stills.regions` | `coords` | normalized numbers | required | `[0.5,0.5,0.07]` |
| `model.stills.regions` | `altLabel` | spoken label | absent | `Front` |
| `art` | `at` | anchor | required | `pin(P01)` |
| `art` | `assets` | asset ID array | empty | `[note-photo]` |
| `art` | `depth` | asset ID | absent | `note-depth` |
| `art` | `aspect` | ratio | 4:3 | `16:9` |
| `art` | `alt` | string | absent | `Red folder beside a lamp` |
| `art` | `taken` | string | absent | `06:00` |
| `art` | `sent` | string | absent | `06:05` |
| `art` | `device` | string | absent | `Rear camera` |
| `art` | `regions` | table array | empty; a picture in two blocks has the same `regions` and `aspect` in both | `[[art.regions]]` |
| `art.regions` | `id` | string | required | `folder` |
| `art.regions` | `shape` | enum | required | `rect` |
| `art.regions` | `coords` | number array | required | `[0.1,0.2,0.3,0.4]` |
| `art.regions` | `altLabel` | string | absent | `Folder at the left` |
| `art.regions` | `cut` | written by the pen | never asked about | `1a2b3c4d` |
| `stage` | `at` | anchor | required | `event("The bell rings")` |
| `stage` | `hold` | seconds | none | `2.5` |
| `stage` | `pause` | seconds | none | `1.5` |
| `stage` | `typing` | seconds or none | contact pacing | `none` |
| `stage` | `cue` | cue ID | absent | `door-bell` |
| `stage` | `tension` | number 0–1 | unchanged | `0.5` |
| `stage` | `ambient` | sound ID | absent | `room-tone` |
| `stage` | `realtime` | table with `until` and an optional `cap` | none | `{ until = "21:15", cap = 120 }` |
| `stage` | `lockKeeps` | boolean | false | `true` retains the original lock-screen preview after deletion |
| `stage` | `forwardedCount` | positive integer | absent | `2` for two forwarded lines in chat narration |
| `stage` | `hand` | `call` | the story dials by itself | `"call"` on a `Calling` line |
| `call` | `at` | the ring or a line of the call | required | `'event("Incoming video call")'` |
| `call` | `kept` | true or false | false | `true` |
| `call` | `still` | image asset ID | absent | `"orla-window"` |
| `call` | `alt` | spoken description of the still | absent | `"Orla at the kitchen window"` |
| `call` | `piece` | tables with `at`, `clip`, `loop` | empty | see below |
| `call.piece` | `at` | a line of the caller; for a loop also the ring or a question | required | `'message(call-orla, 00:54, "Then")'` |
| `call.piece` | `clip` | clip asset ID | required | `"orla-names-him"` |
| `call.piece` | `loop` | true for the face that waits | false | `true` |
| `doc` | `id` | string | required | `receipt` |
| `doc` | `template` | string | default template | `typewritten` |
| `doc` | `pages` | string array | empty | `[Receipt contents]` |
| `doc` | `pin` | pin ID | absent | `P01` |
| `log` | `id` | string | required | `gate-log` |
| `log` | `kind` | string | a plain register | `cars` |
| `log` | `columns` | string array | empty | `["Gate", "Badge"]` |
| `log` | `form` | string | a printed list | `"book"` |
| `log` | `rows` | table array | empty | `[{time="06:05", text="Opened"}]` |
| `log.rows` | `time` | string | required | `06:05` |
| `log.rows` | `text` | string | required | `Opened` |
| `log.rows` | `cells` | string array | one value per extra column | `["North", "A13"]` |
| `info` | `thread` | thread ID | required | `contact` |
| `info` | `created` | string | absent | `14 March 2020` |
| `info` | `pinned` | string array | empty | `[Read the notice]` |
| `info` | `members` | table array | empty | `[{name="Guest", removed="06:05"}]` |
| `info` | `pin` | pin ID | absent | `P01` |
| `info` | `text` | string | absent | `Notice contents` |
| `info` | `createdBy` | cast ID | required for a typed page | `creator` |
| `info` | `createdOn` | story date with optional clock | required for a typed page unless created is dated | `1 Feb 2025 · 08:15` |
| `info` | `description` | string | empty | `Announcements` |
| `info` | `visibleFrom` | nonnegative sequence | 0 | `4` |
| `info` | `pinnedEntries` | table array | empty | `[{row="notice", text="Meeting"}]` |
| `info` | `pastMembers` | table array | empty | `[{row="guest", member="visitor", added="1 Feb 2025", removed="2 Feb 2025"}]` |
| `info.pinnedEntries` | `row` | row ID | required | `notice` |
| `info.pinnedEntries` | `text` | string | required | `Meeting` |
| `info.pinnedEntries` | `pin` | pin ID | absent | `P01` |
| `info.pastMembers` | `row` | row ID | required | `guest` |
| `info.pastMembers` | `member` | cast ID | required | `visitor` |
| `info.pastMembers` | `added` | dated stamp | required | `1 Feb 2025` |
| `info.pastMembers` | `removed` | dated stamp | required | `2 Feb 2025 · 06:05` |
| `info.members` | `row` | row ID | generated | `guest` |
| `info.members` | `added` | dated stamp | required on typed pages | `1 Feb 2025` |
| `info.members` | `name` | string | required | `Guest` |
| `info.members` | `removed` | string | required | `06:05` |
| `page` | `index` | integer | required | `1` |
| `page` | `bank` | string array | generated | `[early, late]` |

Presentation values are `reply`, `proof`, `tool`, `card`, `action` and `dialog`. Resolution values are `commit`, `retry`, `patience` and `optional`. A route is `thread(id)`, `app(id)` or `scene`. An `action` has no buttons: the player answers it by what he touches in the phone, so at least one of its options names such a thing in `targets`. A draft warns of one that names none, a release refuses it. A hold is unskippable and may last up to 12 seconds. For regions, use `rect` with x, y, width and height, `circle` with center x, center y and radius, or `polygon` with successive x and y pairs. Coordinates are normalized to the image. A place that is drawn by hand remembers its picture as `cut`: when the picture is made anew, the compiler asks once whether the place still fits. Nobody has to type it, and a region without it is never asked about.

## Clocks

Nobody writes a timer. A clock is one line in a binding, and the player may give himself more time or none at all.

**A question that runs out.** `deadline` is the time the player has once he sees the question. Mark the option that comes when it is over with `onTimeout`.

```toml
[[choice]]
at = "Do I call him back?"
deadline = "06:00"

[[choice.option]]
at = "Let it ring"
onTimeout = true
```

A plain number is seconds. A story time is the minute at which the chance is gone: the compiler turns the minutes left into 25 to 90 seconds, on the title's own curve, and the screen can show the minute. Set `seconds` beside it to choose them yourself. A story time may lie up to twelve hours ahead, over midnight too. Everything else has passed.

A clock needs a question the story waits for. A question that waits for the right answer cannot run out. A proof with patience may close without an answer, as it does when he gives up. Every other one needs its `onTimeout`.

**An evening in real time.** `realtime` opens a stretch at a message or an event. `until` is the minute at which it ends and `cap` the seconds it lasts.

```toml
[[stage]]
at = 'message(contact, 21:00, "Are you there?")'
realtime = { until = "21:15", cap = 120 }
```

Every message between the two arrives at its own minute, whatever the player looks at. A stretch may cross midnight: an `until` that is earlier in the day than its beginning means the next day, so 23:50 to 00:10 lasts twenty minutes. The same minute as the beginning is an error. Without `cap` the stretch goes at the player's pace: the evening has a clock, and nothing in it runs out. A stretch also ends where the next one begins.

A timed stretch has no scene in it, no notebook page and no question that waits for the right answer, because what is late comes at once. The title decides how much real time it asks for, in `title.toml`:

```toml
[pacing]
minDeadlineSeconds = 25
maxDeadlineSeconds = 90
timedStretches = 1
minStretchSeconds = 60
maxStretchSeconds = 150
```

`timedStretches` counts the stretches with a `cap` in one episode.

## Help while answering

For search, cross-examination and comparison, the list of options normally becomes available on the third miss. Other tools have no default miss limit. Set defaults for bound questions in `title.toml` under `[toolMiss.search]`, `[toolMiss.cross]` or `[toolMiss.compare]`. Use `line` for the feedback text and at most one of `limit`, `optionDelayMs` or `optionPolicy` for access to the list.

The list of a search names only what lies open to the player at that moment: a message, line, row, file, photo or clue he could touch now, and on a phone under `[[exam]]` only what he has already opened there, because the rest still costs him minutes. What he comes upon later joins the list then.

```toml
[toolMiss.search]
line = "Check the sender again"
limit = 2

[proof]
hint = "subtle"
showOptions = false
```

The optional `cost` is the number of penalty units per miss for the writer’s statistics. The default is zero. A miss leaves the question open and preserves dialogue, story flags and proof patience. Search and off-target taps stay local to the current playthrough.

In the episode binding, a choice can replace the feedback, cost or access rule independently. This example keeps the title’s search feedback and offers the list after 12 seconds. Pick just one of `missLimit`, `optionDelayMs` and `optionPolicy` in each choice.

```toml
[[choice]]
at = "Who sent this?"
present = "tool"
tool = "search"
optionDelayMs = 12000
```

Set `showPatience = false` at the top of `title.toml`, before any table header, to hide the patience dots in chat. By default the dots appear after the first lost chance. Hiding them keeps the same budget, replies and haptics.

For proof, `hint` accepts `none`, `subtle` (default) or `explicit`. The proof options are off by default. Enable them with `showOptions = true` and a hint level other than `none`. Only named candidates already held by the player may appear.

Write `asked = true` in the `[[choice]]` of a proof that somebody asks for in so many words, such as "Show me one page." From the first moment a button stands where the player would write, for the eye and for the screen reader. It opens the cards he holds, all of them, and never says which one is right. A title renames it with the lexicon key `paper.show`.

```toml
[[choice]]
at = "What do you put on the counter?"
asked = true
```

Leave it out when somebody lies and nobody asks. Then the player has to notice it himself, and with `subtle` one quiet line comes after 25 seconds. It is a hint and no button. The compiler cannot tell the two apart, because every proof has a prompt, so the choice is yours. `asked` works with every `hint`, also with `none`.

## Targets

| Target | Example |
| --- | --- |
| Claim and evidence | `against(arrival, pin(P01))` |
| Case on its grounds | `grounds(pin(P01), pin(P02) \| file(receipt))` |
| The same case with one ground empty | `lacks(2)` |
| Any papers, in a sealed case | `grounds(*)` |
| Ordered prefix | `sequence(pin(P01), file(receipt), *)` |
| Message | `message(contact, 06:05, "I found it")` |
| Pin | `pin(P01)` |
| Hotspot | `hotspot(note-photo, folder)` |
| Time range | `time(06:00, 06:05)` |
| Thread | `thread(contact)` |
| App | `app(files)` |
| File | `file(receipt)` |
| Document line | `line(receipt, 2)` |
| Text | `text("early")` |
| Side of a recording | `side(attic, left)` |
| Another recording | `recording(stair)` |
| Ordered combination | `sequence(thread(contact), pin(P01))` |

The answers of the third book (words inside a message, moments of a clip, sets, papers) are in `docs/bindings/targets.md`.
Posts, stories and comments are in `docs/bindings/social.md`, a live broadcast in `stream.md`, changed messages in `edits.md`, messages set for
later in `later.md`, how often a word stands in a long paper in `finds.md`, each with an example to copy.
A hearing is in `sittings.md`, a statement he writes himself in `statements.md`, his closing words in `speeches.md`, and his own sentence read out to him in `quotes.md`.

Use `compare` to identify the two assets whose aspect ratios must agree. Keep targets unique within each choice. Options keep their authored order and remain available through the option list.

In a case, commas part the grounds and `|` parts the papers that can hold one of them. `2 of (pin(P01) | pin(P02) | pin(P03))`
asks for two of the three. `lacks(2)` is the right option of the same question while its second ground is empty, and the first
of them when several are right. Every right option stands above it. When he
chooses a sentence first, write `against(<claim>, grounds(...))` on every option. No case names more than eight papers, and
each ground can be held on every road that leads to the question.

A `tool = "bench"` asks about a recording. `reference` names the voice note and `form` is `moment`, `side`, `clock` or `rooms`.
Its answers `side(attic, left)` and `recording(stair)` need a `[[bench]]` for that note: see `bindings/bench.md`.

## File directory

A title can add `files.toml` beside its manifest. Declare each folder once.
Give each file a distinct ID. The directory lists the visible name and
the reference to the writer's content. Keep the actual document pages
in a `[[doc]]` block in the episode binding.

```toml
[[folder]]
id = "papers"
name = "Papers"

[[file]]
id = "receipt"
folder = "papers"
name = "Receipt"
kind = "document"
date = "29 Feb 2024"
doc = "receipt-page"
visibleFrom = "always"
```

Pair each kind with exactly one matching source field.

| Kind | Source field | Resolves to |
| --- | --- | --- |
| document | doc | One document block |
| log | log | One log block |
| old-chat | thread | An existing conversation |
| image | image | A registered image asset |

Use `visibleFrom = "always"` for immediate access, a pin ID such as
`visibleFrom = "P01"` for access on grant, or an inline table with a
positive `episode` number and a unique `anchor`. Keep the trigger reachable
before a manual grant. A file that contains a paper can be its pin's source
with `source = "file(receipt)"`.

Whatever opened on one evening stays open in every later episode of its season.
The pages of a document and the rows of a log go on with it, so a later pack
grows by them. What `[papers]` says of the sheet stays in its own episode.

With a directory, `file(receipt)` addresses the directory ID. A document
target such as `line(receipt, 2)` counts lines from one across all pages.
An empty document may omit its pages during development. The player can
show its name with an empty state. Add the writer's pages before release.
An absent document block is an error in both modes.

## History and typed info pages

Use one `[[seed]]` table per preexisting thread in the title's optional `seeds.toml`.
Set `thread` to its cast ID and choose either a positive `count` for earlier unseen
history or a nonempty `messages` array with `date`, `time`, `sender` and `text` for
each entry. Dated ARCHIVE lines join this history. A negative sequence places each
entry before live deliveries.

A typed `[[info]]` page uses a cast creator and a dated creation stamp. Choose one
form for each list. The legacy forms are `pinned` and `members`. Their typed
counterparts are `pinnedEntries` and `pastMembers`. A complete past membership
has dated added and removed stamps. Use unique lowercase row IDs with optional
digits and hyphens. The page reserves `created`, `description` and the `event-`
prefix. Use `info(contact, notice)` to target an authored row. A page becomes
available at its reveal sequence. Event rows appear as the story reveals them.

Who reads along and who knows what have a file for the whole title: `bindings/watch.md` and `bindings/ledger.md`.

## Diagnostics

- `BIND_TARGET_NOT_IN_ARTIFACT` — check the time against the selected clock artifact.
- `BIND_COMPARE_ASPECT` — give the two photographs the same aspect ratio.
- `BIND_COMPARE_WRONG_IMAGE` — choose one of the two images for taps and use its regions for every target.
- `BIND_SEQUENCE_SHADOWED` — put a specific sequence before an open prefix that would match it.
- `BIND_CLAIM_NOT_IN_SCRIPT` — use an exact quotation or a message anchor in this episode.
- `BIND_DUPLICATE_KEY` — keep one value for the key.
- `BIND_ANCHOR_NOT_FOUND` — check the anchor against the episode and use a unique prefix.
- `BIND_ANCHOR_AMBIGUOUS` — lengthen the prefix so one item matches.
- `BIND_INVALID` — use a supported key and value shape.
- `BIND_OPTION_NOT_FOUND` — match an existing option label.
- `BIND_TARGET_SHARED` — assign the target to one option.
- `BIND_PIN_SOURCE_UNREACHABLE` — place the source before its manual grant on every path. A picture `moment(clip, 288)` needs the clip above the pin. As a warning: no message matches, so give chat, time and first words, `message(maa, 21:04, "first words")`.
- `BIND_CUE_UNKNOWN` — choose a default cue ID, declare the sound in the title's sounds.toml, or explicitly select none.
- `ASSET_AUDIO_TOO_LARGE` — shorten or compress the audio file for its channel before packaging.
- `BIND_REGION_BOUNDS` — move the region fully inside the normalized image coordinates. As a warning in a feed: move it into the middle that the feed shows. If the picture is a new one, draw the place again or say that it still fits.
- `BIND_REGION_OVERLAP` — separate regions so they overlap by at most half the smaller region.
- `BIND_DEADLINE_RETRY` — take the deadline from a question that waits for the right answer, or let it accept any.
- `BIND_DEADLINE_PASSED` — name a minute after the last message before the question.
- `BIND_TIMEOUT_NOWHERE` — mark one option with `onTimeout`, on a question the story waits for.
- `BIND_REALTIME_ORDER` — end the stretch at a later minute than it begins.
- `BIND_REALTIME_LIMIT` — keep `cap` in the range of the title, and leave it out in every stretch the title does not allow to be timed.
- `BIND_REALTIME_AWAY` — end the stretch before the scene, or leave `cap` out.
- `BIND_REALTIME_RETRY` — end the stretch before the page or the question that waits for the right answer, or leave `cap` out.
- `BIND_HOLD_TOO_LONG` — shorten the unskippable hold to 12 seconds or less.
- `BIND_DOCUMENT_MISMATCH` — align document or info content with its referenced pin.
- `BIND_FILE_TARGET_MISSING` — check the file, folder, author block, visibility trigger and target line. Supply document content before release.
- `BIND_SEED_THREAD_UNKNOWN` — declare the history thread in the cast.
- `BIND_SEED_INVALID` — check the sender, date and mutually exclusive history fields.
- `BIND_INFO_PIN_MISMATCH` — compare the pinned text with the pin description.
- `BIND_TABLE_UNKNOWN` — rename the file or block to one the title format knows.
- `BIND_TABLE_INVALID` — check the keys and values of this table against its format.
- `BIND_TABLE_REFERENCE` — name a contact, thread, file, flag or line that exists in this title.
- `BIND_PHONE_INVALID` — name a phone that is in the file, and keep its look to the rules of `phone` in `title.toml`.
- `BIND_PHONE_THREAD_SHARED` — keep each conversation on one phone and mark the second copy of a message with SAME.
- `BIND_WATCH_INVALID` — check who reads through whom, over which conversations, and that the window opens before it shuts.
- `BIND_CLIP_INVALID` — check the clip, its frames and the marked moments.
- `BIND_WALL_INVALID` — give the wall two to six clips with a common clock.
- `BIND_ALBUM_INVALID` — check the album, its pictures and what the picture facts claim.
- `BIND_PAPER_INVALID` — check the marked features, layers or torn edges of the paper.
- `BIND_PAPER_UNKNOWN` — name a paper of this episode and a place that it declares.
- `BIND_FACT_INVALID` — check the row of the ledger that is named: its fact, its line and its people.
- `BIND_BENCH_INVALID` — check the layers, the marks and the text road of the recording.
- `BIND_SOCIAL_LINE` — point the block at one message with a clock under the heading of a page, and keep its times in order and inside its life. Ask questions in a chat or in a scene, or route them there: a page has no place for an answer.
- `BIND_SOCIAL_GONE` — let the story stay up longer, let the comment or the question come earlier, or pin the story for the player. As a warning: lead the player to the story.
- `BIND_STREAM_CUE` — open with a notice of the app, show lines that tell what the picture shows, and stop before a scene in another place.
- `BIND_EDIT_LINE` — name the line that edits or deletes, and an earlier message of the same writer and heading.
- `BIND_LATER_LINE` — name one message with a clock, of the player or of anybody else, and a time before it goes.
- `BIND_CALL_INVALID` — check the speakers, the lines and the end of the call, its clips and who may be filmed.
- `BIND_FIND_COUNT` — name a document of `files.toml` that is longer than what the phone shows, and count no fewer places than the shown pages hold.
- `BIND_FIELD_INVALID` — check the places, the orders and the outcomes of the field work.
- `BIND_TIMELINE_INVALID` — give the entry a lane, a time and a source on the phone.
- `BIND_TIMELINE_NO_ANSWER` — mark a gap or a clash that the facts of this timeline really have.
- `BIND_PLACE_INVALID` — check the model, the standing points and the floor plan of the place.
- `BIND_SITTING_INVALID` — check the seat, the questions and the exhibits of the sitting.
- `BIND_CLAUSE_INVALID` — check the clauses and make sure that one allowed paper exists. In a speech, check the breath that is named: its clock, its silence and its points. In a quotation, check the paper and the tag; as a warning: on some road he has not written the sentence.
- `BIND_CASE_INVALID` — check the claims and grounds of the case.
- `BIND_ENDING_INVALID` — give every ending an ID and a condition over flags of this season.
- `BIND_CREDITS_INVALID` — check the sections and names of the credits.
- `BIND_CHANNEL_INVALID` — name one way for each option, with the same words on every way and a chat the player has seen.

## Minimum coverage

A title can require a percentage on one episode in `rules.toml`. Add `[[rules]]` with `type = "min-coverage"`, `episode = 1`, `metric = "choices"` and `minimum = 100`. The metric may be `choices`, `targets`, `pins` or `assets`. Without this rule, coverage is informational.

### Action marks

A silent `[[choice.option]]` may specify `glyph = "opened"`, `"called"`, `"visited"` or `"forwarded"`.
A `[[stage]]` pointing to narration in a conversation may specify `forwardedCount = 2` for two forwarded lines.
The count must be a positive integer. A scene, spoken option or unrelated event cannot carry the mark.
The title setting `showActions = false` suppresses action rows and leaves the original narration in place.

## A ringing phone

A call needs no binding. Bind one to put a choice on the ringing screen, or to let the player press the button.

```toml
[[choice]]
at = "Wim is calling"
ring = 6

[[choice.option]]
at = "Pick up"
call = "answer"

[[choice.option]]
at = "I have it"
say = true
call = "message"

[[choice.option]]
at = "Let it ring"
call = "ringout"

[[stage]]
at = 'event("Calling · Tove")'
hand = "call"
```

Put the choice right behind the ring: whatever is said in between ends it. Give every option of the choice one role, and no role
twice. `message` needs an option that is sent as text. `ring` counts rings of three seconds. It is the deadline of the choice, so
leave `deadline` and `onTimeout` out. When the phone falls silent the `ringout` option happens; without one the question closes and
the story goes on. Leave `ring` out and the phone rings until the player decides. `hand` waits on a `Calling` line until the player
calls. It needs a contact of the cast and an app of the kind `calls`.
`role = "answer"` on an option is the same as `call = "answer"`, and beside it the choice may say `present = "call"` and
`from = "Wim"`, who has to be the one who rings. Both spellings give the same pack, byte for byte. To answer and to hang up are no
answers of the story: nothing is written into the journal for them.
Without a screen for calls the same choice is an ordinary sheet, and the story is the same.

## A call that is filmed or kept

A call is heard and read without any of this. Point `at` to its ring or to one of its lines.

```toml
[[call]]
at = 'event("Incoming video call · Orla")'
still = "orla-window"
alt = "Orla at the kitchen window"
kept = true

[[call.piece]]
at = 'event("Incoming video call · Orla")'
clip = "orla-waits"
loop = true

[[call.piece]]
at = 'message(call-orla, 00:54, "Then it has to be")'
clip = "orla-names-him"
```

`kept = true` works without any film: the words of the call can be read again, pinned and shown as a proof. The words of every
other call are gone when it ends. A looping piece is the face that waits. One on the ring is enough for a whole call, and another one
changes the mood from its place on. Every other piece carries the lines of the caller up to the next piece, a fork or the player's
turn. An answer behind `=>` has no line of its own, so it is spoken over the waiting face. To film an answer, write it under `% IF`.
`filmed = true` beside a person in `cast.toml` means that this face and voice may be shown on film, and only the owner sets it.
The compiler refuses the clip of anybody else and names the person. No player's phone ever gets that word.
`check` lists for each filmed call the seconds of film on its shortest and longest road, and in all of its clips.

## Models

Bind one optional GLB to a pin. If you also set `model` on `[[pin]]`, it must
match this model's asset ID. Use the model asset ID in every
`hotspot(box, front)` target, including answers made on a still. Put the model
under `assets/model` and the two or more distinct WebP views in the episode's image
folder. Give the model and each still a distinct asset ID, such as `box`,
`box-front` and `box-back`. The title resolves IDs across folders and file types.
The compiler rejects different file contents under the same ID.
Declare every hotspot on a still. Give regions neutral spoken labels.
The [artist guide](3d.md) explains the opening pose, budget and supported export.

```toml
[[model]]
pin = "P01"
asset = "box"
rig = "desk"
distance = 3.6
nearest = 1.2
farthest = 12
hotspots = [
    { node="front", region="front", radiusMm=30, altLabel="Front" },
    { node="back", region="back", radiusMm=30, altLabel="Back" }
]

[[model.stills]]
asset = "box-front"
regions = [{ id="front", shape="circle", coords=[0.5, 0.5, 0.07] }]

[[model.stills]]
asset = "box-back"
regions = [{ id="back", shape="circle", coords=[0.5, 0.5, 0.07] }]
```

Both development and release builds reject `BIND_MODEL_NO_STILLS`,
`BIND_MODEL_NODE_MISSING`, `BIND_MODEL_REGION_MISSING`, `BIND_MODEL_PART_INVALID`,
`BIND_MODEL_CAMERA_INVALID` and `BIND_MODEL_RIG_INVALID`. An unreadable GLB gives
`ASSET_MODEL_INVALID`. Reduce oversized assets for `ASSET_MODEL_BUDGET`. For
`ASSET_MODEL_EXTENSION`, export with only EXT_meshopt_compression,
KHR_mesh_quantization and KHR_texture_basisu required.

## The timeline

`book/timeline.toml` beside `title.toml` says what the things of the story prove about a time. A title without this
file has no timeline tool. Every mistake is named at its line, with what to write instead.

```toml
shortest = 5                    # optional: a shorter silence is only people being quiet

[[lane]]                        # what is not a person of the cast
id = "red-phone"
name = "The red phone"

[[clock]]                       # a clock that is wrong, and where the player reads of it
id = "gate"
name = "Gate register"
fast = 7                        # or slow = 7, in minutes
                                # or camera = "wall/camera": the clock of a wall camera is as wrong as its binding says
log = "register"                # or doc = "...": it printed every time of that file
learned = 'message(contact, 21:20, "The gate clock")'

[[road]]                        # the same both ways; 0 joins two names of one spot
from = "West Library"
to = "Yard"
minutes = 12                    # two days at most: 2880

[[fact]]
source = "row(register, 2)"     # or message(...), pin(P01), line(note, 3)
who = "contact"                 # a cast ID or a lane; a message speaks for its sender by itself
place = "Yard"                  # a place of a scene or of a road
until = "21:30"                 # or lasts = 25; without either it holds for that minute
about = 10                      # "about nine": up to so many minutes earlier or later, and nobody is caught in a lie by that
                                # not on a message: the phone shows its very minute

[[fact]]
source = "pin(P01)"
who = "contact"
at = "28 Feb 2028 · 21:07"      # only for a clue or a line, whose words you read yourself
clock = "gate"

[[calls]]                       # an operator's list; show it with log = "red-calls" in files.toml
id = "red-calls"
of = "red-phone"
places = { "Tower 3" = "Yard" }
rows = [
  { time = "21:05", way = "out", number = "+44 001", length = "4:32", tower = "Tower 3" },
  { time = "21:40", way = "missed", number = "+44 001" },
  { time = "9:15", way = "in", number = "+44 002", length = "0:41", next_day = true },
]
saved = { "+44 001" = "contact" }   # optional: numbers this phone has under a name, each printed by a row
```

A row and a message carry their own time, so writing it again is an error. A record speaks for a phone and never for
the person who may have held it, and it vouches for whole minutes only.

A row more than ten hours earlier than the one above it is of the next day. `next_day = true` says so where that guess
fails, and a record may pass midnight once.

A fact joins the first episode in which the player can hold its source and the phone can read it. That is the episode
that binds the paper, or, for a clue, the episode that gives it. Only a clue is told again in later episodes. A paper
that opens in a later episode than the one that binds it has no line anybody could keep, so its fact is refused. A fact
may tell of a night long ago when another paper, clue or message stands within two days of it. Alone in another year, or later than the
episode in which the player finds it, it is refused as a slip. One source says one thing of one lane at one minute.

## Places

A place is a room the player can turn, enter, see as a drawing and measure. `tools/place/place.sh` writes its files into
`assets/place`: the drawing `storeroom.json`, the pictures of every stand and the model `storeroom.glb`. No coordinate is
written by hand. The bind file gives the pin that carries the place, and a name to every part of the drawing.

| Key | Value | Default | Example |
| --- | --- | --- | --- |
| `[[place]]` `pin` | pin ID of this or an earlier episode | required | `P05` |
| `[[place]]` `asset` | place asset ID | required | `storeroom` |
| `[[place]]` `label` | spoken name | required | `The store room` |
| `[[place]]` `names` | table array, one for each part | required | `[[place.names]]` |
| `[[place.names]]` `id` | thing, stand, tape point, opening, area or mark | required | `crate` |
| `[[place.names]]` `label` | spoken label | required | `Crate` |
| `[[place.names]]` `opens` | `note("...")`, `pin(P07)` or `file(stock-list)`, on a thing only | absent | `note("Nailed shut")` |
| `[[plan]]` `asset` | asset ID of a drawing without a model | required | `ground-floor` |
| `[[plan]]` `names` | table array as above, without `opens` | required | `[[plan.names]]` |

A thing opens a pin or a file only for a player who already has it. Before that it says only its label, so a link gives
nothing away. Write labels that a player may hear before the answer: `Crate`, not `The empty crate`.

A question with `tool = "place"` asks for one of three things, and all its options must ask for the same one:

- a touch: `hotspot(storeroom, crate)`
- a stand: `hotspot(storeroom, c)`
- a length: `set(hotspot(storeroom, hatch-a), hotspot(storeroom, hatch-b))`, in any order

A phone that shows no 3D shows the pictures. Every thing and every tape point must therefore be in at least one still.
