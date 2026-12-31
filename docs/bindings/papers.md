# Papers: what a sheet carries besides its words

A file of the directory, a page or a picture, becomes a sheet with a table under its id: `[papers.note-a]`. As soon as one file of an episode is
a sheet, every page of the episode is one too, so that having a sheet gives nothing away. Everything but the size is optional.

A place is a part of the sheet from its top left corner: `{ x = 0.16, y = 0.14, width = 0.05, height = 0.10 }`, all between 0 and 1.

| Block | Key | Meaning |
|---|---|---|
| `papers` | `size` | The finished sheet in millimetres. Without it, 210 by 297. For an envelope, the room inside. |
| `papers` | `features` | What a hand does, a block for each trait. |
| `papers` | `machine` | What a typewriter or a printer does. The page is drawn with it. |
| `papers` | `relief` | What was pressed into the sheet and shows in low light. |
| `papers` | `layers` | What shows when a lamp stands behind the sheet. |
| `papers` | `torn` | The torn side. |
| `papers` | `folds` | The creases. |
| `papers` | `envelope` | `true` for something that takes a folded sheet. |
| `papers` | `words` | What stands on a picture for every eye, read to whoever cannot see it. Only for a picture: a page has its words. |
| `papers.size` | `width` | 20 to 1200 millimetres. |
| `papers.size` | `height` | 20 to 1200 millimetres. |
| `papers.features` | `id` | The trait. The same id on two sheets is the same trait. Not the name of a habit of a machine. |
| `papers.features` | `name` | What the player reads: "Tail of the g". |
| `papers.features` | `look` | How it looks here, without judging. Two values never share one look, and no look holds the words of an option of a question about this paper: it is read aloud. |
| `papers.features` | `value` | What decides whether two sheets agree. It never reaches the player. |
| `papers.features` | `places` | Every place of the picture that shows it. |
| `papers.features.places` | `x` | Left edge. |
| `papers.features.places` | `y` | Upper edge. |
| `papers.features.places` | `width` | Width. |
| `papers.features.places` | `height` | Height. |
| `papers.machine` | `margin` | Left margin in per cent of the sheet, 2 to 30, usually 9. |
| `papers.machine` | `leading` | Line spacing in per cent, 100 to 250, usually 100. |
| `papers.machine` | `afterStop` | Spaces after a full stop, 1 to 3, usually 1. |
| `papers.machine` | `sinks` | The letter that sits below the line. It stands on the page. |
| `papers.machine` | `worn` | The letter that prints pale. It stands on the page. |
| `papers.machine` | `numbers` | How paragraphs are counted: `"1."`, `"1)"` or `"(1)"`. |
| `papers.relief` | `map` | The picture of heights. |
| `papers.relief` | `left` | The sheet with the lamp on its left. |
| `papers.relief` | `top` | The sheet with the lamp above. |
| `papers.relief` | `right` | The sheet with the lamp on its right. |
| `papers.relief` | `dents` | What can be read, a block for each. |
| `papers.relief.dents` | `id` | Its name in `paper(..)`. |
| `papers.relief.dents` | `text` | What stands there. |
| `papers.relief.dents` | `place` | Where. |
| `papers.relief.dents` | `sides` | The sides from which it can be read: `["left", "top"]`. Without it, all three. |
| `papers.relief.dents.place` | `x` | Left edge. |
| `papers.relief.dents.place` | `y` | Upper edge. |
| `papers.relief.dents.place` | `width` | Width. |
| `papers.relief.dents.place` | `height` | Height. |
| `papers.layers` | `layers` | What lies in or behind the sheet, a block for each. |
| `papers.layers.layers` | `id` | Its name in `paper(..)`. |
| `papers.layers.layers` | `kind` | `"watermark"`, `"second-ink"`, `"rubbed-out"` or `"back"`. |
| `papers.layers.layers` | `picture` | The picture of this layer alone. |
| `papers.layers.layers` | `text` | What can be read there. |
| `papers.layers.layers` | `place` | Where. |
| `papers.layers.layers` | `from` | The strength of the lamp, 0 to 100, at which it begins to show. |
| `papers.layers.layers` | `clear` | The strength at which it stands clear. |
| `papers.layers.layers.place` | `x` | Left edge. |
| `papers.layers.layers.place` | `y` | Upper edge. |
| `papers.layers.layers.place` | `width` | Width. |
| `papers.layers.layers.place` | `height` | Height. |
| `papers.torn` | `side` | `"top"`, `"bottom"`, `"left"` or `"right"`. |
| `papers.torn` | `teeth` | 8 to 64 heights along the tear, each -0.25 to 0.25. The other half has the same ones. |
| `papers.folds` | `across` | Creases from side to side, as rising parts of the height: `[0.33, 0.66]`. |
| `papers.folds` | `down` | Creases from top to bottom, as rising parts of the width. |

## Questions

`tool = "compare"` with one of these forms. `earlier` is the paper the player holds.

| Form | Papers | Answers |
|---|---|---|
| `hand` | `earlier` and `later` with `features` | `same(earlier, later, n)`, `apart(earlier, later, n)` |
| `machine` | `earlier` and `later` with a `machine` | the same |
| `light` | `earlier` with `relief` | `paper(pad, number)`, a dent |
| `layers` | `earlier` with `layers` | `paper(page, ink)`, a layer |
| `fit` | `earlier`, torn or folded | `file(lower)`, a piece or an envelope |
| `bars` | `earlier`, perhaps `later`, with `█` in the text | `paper(page, bar-2)`, the second bar of the page, or `against(name, paper(page, bar-2))` with a `choice.claim` |

A bar has one `█` for each letter as it is read: a vowel sign stays with its consonant, and joined consonants are one letter. पिता and मीनू take two,
रुक्मिणी takes three. A word of the question that covers a bar exactly has as many letters as the bar has blocks.

`same(note, letter, 3)` takes any three of the traits that agree, `apart(..)` of those that differ. The sheets say which these are. He may lay down
everything he saw: what speaks against his verdict proves nothing and refuses nothing, so the right word with all marks on the table is right.

Each verdict takes as many places as its own option asks for. With fewer the tool says how many it takes, sends nothing and counts no
miss. Enough marks of which too few say it are a miss: papers and marks stay where they are, and the phone says the question's `missLine`.
Write one for `hand` and `machine`, for example `missLine = "Too few of these marks say that."` It does not name them: finding them is the game.

A paper keeps its own language. The letters by which a hand or a machine is known are never translated: the page shows the original, and a translation
stands beside it.

## What the compiler refuses

- A sheet on a file that is no page or picture of the episode, and an answer that does not lie on the table of its question (`BIND_PAPER_UNKNOWN`).
- A limit of the table above, two traits that differ but look alike, a look that says an option, one value with two looks, one id for two things on a sheet, a dent that names a
  side twice, a letter that is nowhere on the page of its machine, a folded sheet that goes
  into no envelope (`BIND_PAPER_INVALID`).
- A picture that carries something and has no `words`, or whose `words` say what a dent or a layer holds; and `words` for a page (`BIND_PAPER_INVALID`).
  A sheet on which nothing is written says so: `words = "An empty sheet."`
- A torn piece on which a stranger closes, or nearly (`STORY_PAPER_FALSE_FIT`).
- A proof with fewer than two places or with fewer traits than it asks for, one that any machine would give, and a machine known by a letter that the
  other page does not have (`STORY_PAPER_NO_GROUND`).
- A question that can be asked before its papers are there: `earlier`, `later`, and for a fit at least one right piece. The table opens only with them.
  A question that may stay open can wait for a paper that comes on every road before it closes (`STORY_PAPER_NO_GROUND`).
