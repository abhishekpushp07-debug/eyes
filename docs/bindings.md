# Bindings reference

Scripts carry the story and builders leave their text untouched. Bindings change how a moment is performed while preserving its dialogue and narration. An unbound choice remains playable through the decision-sheet fallback.

Place `e<N>.bind.toml` beside its episode. Use `[[block]]` for each entry. Strings and string array elements use TOML quotes.

## Anchors

- A choice anchor uses the start of its prompt. Use `at = "Choose a route"`.
- A message anchor uses thread ID, clock and a text prefix. Use `at = 'message(contact, 06:05, "I found it")'` and omit the clock when a prefix already identifies one message.
- A pin anchor uses the stable ID. Use `at = 'pin(P01)'`.

Each anchor must match exactly once. Extend the prefix when several items match. Staging also accepts a system line prefix through `event("The bell rings")`.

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
| `choice` | `deadline` | positive integer in seconds | no deadline | `10` |
| `choice` | `option` | table array | empty | `[[choice.option]]` |
| `choice` | `thread` | string | current thread | `contact` |
| `choice` | `draft` | string | absent | `Follow-up draft` |
| `choice` | `compare` | asset ID pair | absent | `[stage-before, stage-after]` |
| `choice` | `artifact` | clock artifact reference | absent | `doc(receipt)` or `pins(P01,P02)` |
| `choice` | `form` | comparison form | option list | `overlay` or `pick` |
| `choice` | `earlier` | first image ID | required for overlay | `stage-before` |
| `choice` | `later` | second image ID | required for overlay | `stage-after` |
| `choice` | `tapOn` | image with selectable regions | required for overlay | `stage-after` |
| `choice` | `reference` | item to pair | required for pick | `file(receipt)` |
| `choice` | `kinds` | allowed item kinds | required for pick | `["document", "pin"]` |
| `choice` | `claim` | table array | empty | `[[choice.claim]]` |
| `choice.claim` | `id` | local claim ID | required | `arrival` |
| `choice.claim` | `from` | message anchor or verbatim quote | required | `text("I found it")` |
| `choice.option` | `at` | string | required | `Open the notes` |
| `choice.option` | `say` | boolean or text | inferred | `false` |
| `choice.option` | `onTimeout` | boolean | false | `true` on one option requires a deadline |
| `choice.option` | `targets` | target array | empty | `[pin(P01)]` |
| `choice.option` | `glyph` | action name | absent | `"opened"` on a silent option |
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
| `art` | `regions` | table array | empty | `[[art.regions]]` |
| `art.regions` | `id` | string | required | `folder` |
| `art.regions` | `shape` | enum | required | `rect` |
| `art.regions` | `coords` | number array | required | `[0.1,0.2,0.3,0.4]` |
| `art.regions` | `altLabel` | string | absent | `Folder at the left` |
| `stage` | `at` | anchor | required | `event("The bell rings")` |
| `stage` | `hold` | seconds | none | `2.5` |
| `stage` | `pause` | seconds | none | `1.5` |
| `stage` | `typing` | seconds or none | contact pacing | `none` |
| `stage` | `cue` | cue ID | absent | `door-bell` |
| `stage` | `tension` | number 0–1 | unchanged | `0.5` |
| `stage` | `ambient` | sound ID | absent | `room-tone` |
| `stage` | `lockKeeps` | boolean | false | `true` retains the original lock-screen preview after deletion |
| `stage` | `forwardedCount` | positive integer | absent | `2` for two forwarded lines in chat narration |
| `doc` | `id` | string | required | `receipt` |
| `doc` | `template` | string | default template | `typewritten` |
| `doc` | `pages` | string array | empty | `[Receipt contents]` |
| `doc` | `pin` | pin ID | absent | `P01` |
| `log` | `id` | string | required | `gate-log` |
| `log` | `columns` | string array | empty | `["Gate", "Badge"]` |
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

Presentation values are `reply`, `proof`, `tool`, `card`, `action` and `dialog`. Resolution values are `commit`, `retry`, `patience` and `optional`. A route is `thread(id)`, `app(id)` or `scene`. A hold is unskippable and may last up to 12 seconds. For regions, use `rect` with x, y, width and height, `circle` with center x, center y and radius, or `polygon` with successive x and y pairs. Coordinates are normalized to the image.

## Help while answering

For search, cross-examination and comparison, the list of options normally becomes available on the third miss. Other tools have no default miss limit. Set defaults for bound questions in `title.toml` under `[toolMiss.search]`, `[toolMiss.cross]` or `[toolMiss.compare]`. Use `line` for the feedback text and at most one of `limit`, `optionDelayMs` or `optionPolicy` for access to the list.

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
| Ordered combination | `sequence(thread(contact), pin(P01))` |

The answers of the third book (words inside a message, moments of a clip, sets, papers) are in `docs/bindings/targets.md`.

Use `compare` to identify the two assets whose aspect ratios must agree. Keep targets unique within each choice. Options keep their authored order and remain available through the option list.

In a case, commas part the grounds and `|` parts the papers that can hold one of them. `2 of (pin(P01) | pin(P02) | pin(P03))`
asks for two of the three. `lacks(2)` is the right option of the same question while its second ground is empty. When he
chooses a sentence first, write `against(<claim>, grounds(...))` on every option. No case names more than eight papers, and
each ground can be held on every road that leads to the question.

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

## Feed

A post is an ordinary message. It stands under a heading with the name of an app of `kind = "social"`
in `title.toml` and the name of a page, such as `@ Noticeboard · Ines`. Declare that heading in `cast.toml` with
`kind = "APP"` and the app as its `host`. Without any block the line is a plain post. A block says what
a line *is*. Its words, its writer and its minute stay in the script.

```toml
[[account]]
who = "ines"
about = "Late trains, early lunches"
picture = "ines-face"
followers = [{ count = 1204 }]

[[post]]
id = "platform"
at = 'message(page, 21:40, "Last train")'
likes = [{ count = 3 }, { time = "22:30", count = 12 }]

[[story]]
id = "night-bus"
at = 'message(page, 22:05, "On the night bus")'
lasts = "10h"
watchers = [
    { time = "22:06", who = "bruno" },
    { time = "8 Mar 2031 · 07:10", who = "orla" },
]

[[reel]]
id = "arrival"
at = 'message(page, 22:20, "Look who is here")'
clip = "bus-stop"
poster = "bus-stop-still"
words = "A bus pulls in. The clock over the door says ten past eleven."

[[comment]]
at = 'message(page, 21:55, "Nice coat")'
on = "platform"
```

- `id` is a short name of your own. Comments and answers use it. A comment needs one only if an answer points at it.
- `at` is the message, written like every other anchor. One line belongs to one block.
- `lasts` is a number of hours or minutes, `"24h"` or `"90m"`. Without it a story stays up for a day. The shortest is
  half an hour.
- `time` is a minute of the story. A clock alone is on the day of the post. After midnight write the date too, as in
  `"8 Mar 2031 · 07:10"`. The first number of a list needs no time: it stands there from the start.
- `who` is a person of `cast.toml`, by id or by name.
- `clip`, `poster` and `picture` are file names without folder and ending. `words` is what somebody reads
  who cannot see or hear the clip.
- `on` is the id of a post, story or reel further up, or of an earlier episode.

## Changed words

People edit and delete what they wrote, in a feed and in any chat. In the script that is a system line below the
message. The block says which message it is about.

```toml
[[edit]]
at = 'event("21:58 · Ines changed it to")'
of = 'message(page, 21:40, "Last train")'

[[edit]]
at = 'event("22:01 · Ines changed it to")'
of = 'message(page, 21:40, "Last train")'
```

- `at` is the system line, `of` the message further up under the same heading. A second change names the same message.
- The words change where the message stands. Search and previews follow. A pin keeps the words it was made from.
- `This message was deleted` takes a message down. For new words, teach `title.toml` the wording once. The part
  called `text` is the new message, and `who` is its writer:

```toml
[[eventPatterns]]
kind = "msg.edited"
pattern = '^(?<who>.+) changed it to "(?<text>.+)"$'
```

## Who reads along

One file for the title, `book/watch.toml`. It says who reads which conversations without being in them. Everything the
player can notice follows from it: a second *online*, a tick that turns too early, a badge that somebody has opened, a
row on the page of devices. Nothing else has to be written, and no sign can be put in for effect.

```toml
[[watch]]
id = "laptop"
reader = "rask"                 # who reads
through = "tove"                # whose account or phone stands open
way = "linked"                  # linked: a second device · granted: an app that was allowed to · in-hand: the phone itself
over = ["chat"]                 # conversations by ID, "app:sms" for all of an app, "all" for everything
from = "e1 Halt asks for your texts"
until = 'e2 message(tove, "I have shut it")'
given = "-CUT"
past = true
```

- `from` is the first line he reads, `until` the first he no longer reads. Without `from` he read along before the story
  began, and without `until` he goes on. Lines are written as anchors with the episode in front.
- `given` holds the flags that keep the window open, so one answer of the player can shut it.
- `past = true` lets him scroll up to what was written before.
- `told` names the line by which the player can find out, for a way that shows nothing by itself.
- A window on the player's own account needs a `name`, and may have a `place`. Both stand on the page of devices.
- `[[device]]` with `id`, `name` and `place` is a harmless device of the player's own, so that a row there is no verdict.
- `[[quote]]` with `at` and `of` marks a line that repeats another one without quotation marks. Without `of` it says that
  the words in quotation marks are nobody's.

The compiler stops a line in which somebody repeats what he could not have read. It warns when the player had no way to
know that he is read before he has to choose.

A question that asks where to say something has `tool = "channel"`. Each option names one way, `thread(tove)` or
`contact(tove)` for saying it in person. The words are the message that the script writes after the option, and they are
the same on every way.

A question about a device has `tool = "devices"` and is answered on the page where the player's account is open. The option
that shuts a row is the button of that row, and the one option that shuts nothing stands below the rows. No `targets`. When
an answer has no place there, the question stands on a card with all its options. More in `docs/bindings/watch.md`, which
also tells how a line of the script opens a conversation as the watcher saw it (`watch.seen`).

## Who knows, who had it, who looked

One file for the title, `book/ledger.toml`. It is for the compiler. What a fact is, that it is a lie, and in which hour
nobody was there never reach a pack.

```toml
[[fact]]
id = "meeting"
is = "When Joss comes to the weighbridge"
told = ['e1 message(bea, 18:20, "Half past six")', 'e1 message(ivo, 18:24, "Tomorrow at the weighbridge")']
acts = ['e1 message(odell, "I shall let you both")']

[[told]]                         # said at a door: who was there stands on no phone
fact = "window"
at = 'e1 event("She wants to throw him out")'
who = ["bea"]
```

- `told` are the lines that say it. Who learns it follows from who can read the line, watchers included.
- `acts` are the lines in which somebody uses it. The compiler stops one who has not learned it by then in some world.
- `false = true` marks a lie of the player. It is held against the script like any other fact.
- `[[told]]` and `[[acts]]` write one line by itself, with `who`, or with `option` for one answer of a question.

A sentence that comes back:

```toml
[[leak]]
at = "e1 Those are your words"
fact = "meeting"
came = ['e1 message(odell, "I shall let you both")']
```

The question has `tool = "leak"`. Its options name people, `contact(bea)`, or messages of the player, never both. The
words that come back must have gone to one person only, and the player must have written it in at least two ways.

A register whose lines are hands on a thing or eyes on a place:

```toml
[[paper]]
file = "gate-book"               # a [[log]] in files.toml
place = "the harbour gate"       # or thing = "bag 31"
by = "pell"                      # one person signs the page, or who = 1 is the column with the names
covers = 60                      # a line counts for an hour, or until = 2 is the column with its end
forged = [4]
against = ['e3 message(odell, "There is nobody in this kiln")']
pin = "P01"                      # the paper hangs on this kept thing
```

- `[[held]]` with `thing` or `place`, `by`, `from` and `until` says what no paper shows.
- A line in `forged` says what did not happen. `against` names the lines by which the player can tell.
- A question about a stretch of time, `artifact = "log(gate-book)"` with `time(01:00,02:00)`, must have the one gap of the ledger as its
  right answer, in every world in which it is asked.

## Broadcast

A broadcast runs in an app of `kind = "stream"`. The script tells it in ordinary lines, and one block says which of
them the window shows.

```toml
[[stream]]
app = "beam"
open = 'event("23:10 · Beam · Ines is live")'
captions = ['event("Ines holds up a key")']
effects = [{ at = 'event("The lamp goes out")', show = "lights-down" }]
end = 'event("Beam · The broadcast has ended")'
```

- `open` is the notice of the app, a line that begins with the app's name: `* 23:10 · Beam · Ines is live · 61,204 watching`.
- `captions` are lines that tell what the picture shows. They appear as written, beat by beat.
- What people write in the room are ordinary messages between `open` and `end`. They need no block.
- `effects` names a line and what happens there: `lights-down`, `white-out` or `cut`.
- `end` may be left out. The broadcast then ends with the next scene elsewhere or with the episode.
- The number of viewers comes from the script alone: a number in front of the word *watching* in the notice or a
  caption. Symbols become reactions when a caption quotes them after the word *chat*, as in `The chat fills with "🔑"`.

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
- `BIND_PIN_SOURCE_UNREACHABLE` — place the source before its manual grant on every path.
- `BIND_CUE_UNKNOWN` — choose a default cue ID, declare the sound in the title's sounds.toml, or explicitly select none.
- `ASSET_AUDIO_TOO_LARGE` — shorten or compress the audio file for its channel before packaging.
- `BIND_REGION_BOUNDS` — move the region fully inside the normalized image coordinates.
- `BIND_REGION_OVERLAP` — separate regions so they overlap by at most half the smaller region.
- `BIND_HOLD_TOO_LONG` — shorten the unskippable hold to 12 seconds or less.
- `BIND_DOCUMENT_MISMATCH` — align document or info content with its referenced pin.
- `BIND_FILE_TARGET_MISSING` — check the file, folder, author block, visibility trigger and target line. Supply document content before release.
- `BIND_SEED_THREAD_UNKNOWN` — declare the history thread in the cast.
- `BIND_SEED_INVALID` — check the sender, date and mutually exclusive history fields.
- `BIND_INFO_PIN_MISMATCH` — compare the pinned text with the pin description.
- `BIND_TABLE_UNKNOWN` — rename the file or block to one the title format knows.
- `BIND_TABLE_INVALID` — check the keys and values of this table against its format.
- `BIND_TABLE_REFERENCE` — name a contact, thread, file, flag or line that exists in this title.
- `BIND_PHONE_INVALID` — give the phone an ID, an owner from the cast and at least one conversation.
- `BIND_PHONE_THREAD_SHARED` — keep each conversation on one phone and mark the second copy of a message with SAME.
- `BIND_WATCH_INVALID` — check who reads through whom, over which conversations, and that the window opens before it shuts.
- `BIND_CLIP_INVALID` — check the clip, its frames and the marked moments.
- `BIND_WALL_INVALID` — give the wall two to six clips with a common clock.
- `BIND_ALBUM_INVALID` — check the album, its pictures and what the picture facts claim.
- `BIND_PAPER_INVALID` — check the marked features, layers or torn edges of the paper.
- `BIND_PAPER_UNKNOWN` — name a paper of this episode and a place that it declares.
- `BIND_FACT_INVALID` — check the row of the ledger that is named: its fact, its line and its people.
- `BIND_BENCH_INVALID` — check the layers, the marks and the text road of the recording.
- `BIND_SOCIAL_LINE` — point the block at one message under the heading of a page, and keep its times inside its life.
- `BIND_SOCIAL_GONE` — let the post or story exist before it disappears or is deleted.
- `BIND_STREAM_CUE` — open with a notice of the app and point at lines that tell what the picture shows.
- `BIND_EDIT_LINE` — name the line that edits or deletes, and an earlier message of the same writer and heading.
- `BIND_LATER_LINE` — bind a message set for later to one line of the player with a later time.
- `BIND_FIND_COUNT` — make the number of finds agree with the messages that hold the words.
- `BIND_CALL_INVALID` — check the speakers, the lines and the end of the call.
- `BIND_FIELD_INVALID` — check the places, the orders and the outcomes of the field work.
- `BIND_TIMELINE_INVALID` — give the entry a lane, a time and a source on the phone.
- `BIND_TIMELINE_NO_ANSWER` — mark a gap or a clash that the facts of this timeline really have.
- `BIND_PLACE_INVALID` — check the model, the standing points and the floor plan of the place.
- `BIND_SITTING_INVALID` — check the seat, the questions and the exhibits of the sitting.
- `BIND_CLAUSE_INVALID` — check the clauses and make sure that one allowed paper exists.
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
