# `[sittings.<id>]`: a hearing or an interrogation

A sitting is a stretch of the episode that is played in the room: with seats, a record that writes itself and a table for the player's papers.
The script does not change. Without this table its questions play as ordinary ones. After a chat a scene line leads back into the room for good only
if `title.toml` has an `[[eventPatterns]]` row with `kind = "scene.open"` that fits it. Without one the next `*` line stands in the chat again.
The table stands in `eNN.bind.toml`, one row to a line:

```toml
[sittings.first]
kind = "hearing"
name = "First sitting"
from = 'event("All rise")'
until = 'event("The bench rises")'
custody = { who = "nell", since = "29 Feb 2028, 06:00", until = "1 Mar 2028, 06:00" }
voices = { P04 = "nell", receipt = "nell" }
seats = [
  { who = "kit", role = "Chair", side = "bench" },
  { who = "nell", role = "Witness", side = "witness" },
  { who = "ash", role = "For the tenant", side = "ours", mark = "R-" },
]
floors = [{ from = 'message(nell, "I closed")', who = "nell" }]
moves = [
  { at = "She breathes in", kind = "objection", strikes = ["Object"] },
  { at = "What do you show?", kind = "exhibit", answers = [{ option = "The receipt", by = "nell", item = "file(receipt)" }] },
  { at = "Which paper do you sign?", kind = "plea" },
]
degrees = [
  { id = "won", words = "The loan is struck.", when = "SHOWN-LATE" },
  { id = "open", words = "Put off." },
]
```

| Block | Key | What it means |
| --- | --- | --- |
| `sittings` | `kind` | `"hearing"` or `"interrogation"` |
| `sittings` | `name` | the title of the record |
| `sittings` | `from` | its first line |
| `sittings` | `until` | the first line that no longer belongs to it |
| `sittings` | `seats` | who sits in the room |
| `sittings` | `floors` | who may ask and show, and from which line on |
| `sittings` | `moves` | the questions that go on the record |
| `sittings` | `degrees` | the outcomes; the first one that holds at the end is it |
| `sittings` | `custody` | may be left out: how long somebody may be held |
| `sittings` | `voices` | may be left out: whose word a pin, a file or an unknown number is; an id of cast.toml, a pin or a file |
| `sittings.seats` | `who` | an id of cast.toml. `Name: "words"` in the room is this person speaking, by name or by alias |
| `sittings.seats` | `role` | what stands on the card |
| `sittings.seats` | `side` | `"bench"`, `"ours"`, `"theirs"` or `"witness"` |
| `sittings.seats` | `mark` | may be left out: what stands before the number of this side's papers |
| `sittings.floors` | `from` | a line of the script |
| `sittings.floors` | `who` | somebody with a seat |
| `sittings.moves` | `at` | the start of the question |
| `sittings.moves` | `kind` | `"question"`, `"exhibit"`, `"chain"`, `"objection"` or `"plea"` |
| `sittings.moves` | `voices` | for a chain: how many different voices it takes, 2 or more |
| `sittings.moves` | `strikes` | the start of the options after which the other side's last line is struck |
| `sittings.moves` | `silent` | the start of the options with which he says nothing: the record says "No answer" and never the option itself |
| `sittings.moves` | `answers` | what the other side puts in after an option |
| `sittings.moves.answers` | `option` | the start of that option |
| `sittings.moves.answers` | `by` | somebody with a seat |
| `sittings.moves.answers` | `item` | the paper, as in a question's targets: `"file(receipt)"` |
| `sittings.degrees` | `id` | a name for it |
| `sittings.degrees` | `words` | the last line of the record |
| `sittings.degrees` | `when` | flags as in `% IF`. The last degree has none |
| `sittings.custody` | `who` | an id of cast.toml |
| `sittings.custody` | `since` | `"29 Feb 2028, 06:00"` |
| `sittings.custody` | `until` | the same. When it is reached, the side that holds this person has lost |

- What the player sees of a question comes from its `[[choice]]` as always: `targets`, `deadline`, `until`, `route`. An exhibit and a chain need the
  table there too, `present = "tool"` and `tool = "exhibit"` or `"chain"`, with `[ok]` and `[x]` options.
- An objection with `present = "tool"` and `tool = "objection"` is one button in the room for as long as the witness draws breath. It has two options and
  the player reads neither: the one with `onTimeout = true` lets the answer come. The bench asks for the ground in the next question, without a clock.
  Without the tool it is asked in words, like every other question.
- A window needs something of the player's between its question and its `until`: a question that waits, or a line of his own. The story runs on
  until it meets one, so a window without it opens and shuts in the same breath. At a line of his own he lays a paper only while nobody else has the
  floor. A question is his to answer whoever has it.
- A `[[choice.claim]]` quotes the record, and the record begins at `from`: what was said before it, by somebody without a seat, in a chat of another
  place or in a voice note is not on it, and no paper can be laid against that.
- `caller = "P07"` and `P07 = "nell"` under `voices` say: whoever holds P07 knows that the number is Nell's. Until then it is a voice of its own.

## What is refused

| You read | You do |
| --- | --- |
| this question is asked outside the sitting | move `from` or `until`, or take the move away |
| one sitting begins before another is over | give every line to one sitting |
| an objection without a deadline, or without an end | `deadline` at the `[[choice]]`, `onTimeout = true` at the option that lets the answer come |
| one button cannot say which objection it is | leave two options, and ask for the ground in the next question |
| a plea offers only one paper | write a second option |
| somebody has the floor, or answers, without a seat | add a row to `seats` |
| the last outcome still has a condition | take away its `when` |
| an outcome can never be the one | move it above the one that always holds first |
| a question asks for a paper that no road brings in time | give the paper earlier, or close the window later |
| a question asks for a line of an old chat that no file opens | an old chat is read in the files and nowhere else. Give `files.toml` a `[[file]]` with `thread = "..."` and the moment from which it is there |
| on this road he comes to a question without anything that is right there, and stands still for good | the question waits, and he has nothing that ends it. The message names the shortest such road. Bring the paper before that road parts, for the same pin cannot stand in two branches. Or give that road a right paper of its own, or write an option that needs no paper. `# MEANT` does not help here |
| a question can never be answered | put a question or a line of the player's before its `until`. If somebody has the floor at each of them, give it to the player in `floors` |
| a sentence is not on the record by then | let `from` begin before it, give whoever says it a seat, or quote other words in the `[[choice.claim]]` |
| an answer asks for more papers than the table has places | an exhibit is one paper, a chain has as many places as its `voices`. Several papers of which one is enough are several `against(..)` |
| an answer asks for something that cannot be laid on the table | a paper is `pin(..)`, `file(..)`, `line(..)`, `row(..)`, `message(..)` or `thread(..)` |
| an answer names no sentence | the others do, so write `against(..)` around its paper too |

Seven things are only warnings, because each of them may be the point:

| You read | You do |
| --- | --- |
| this line is not on the record | the record is kept in the room, and in every conversation where the sitting begins, gives somebody the floor or puts a question. Let a floor or a move stand in this one too, or leave it if it is said under the table. You read it once for each conversation |
| "..." is not on the record | a clerk writes down `Name: "words"`, with a name or an alias of the cast at the start of the line or after a stop, and what the same person goes on to say in that line. `A stranger: "..."`, `Nell turns to Kit: "..."` and a new line that begins with a quotation are nobody's. If somebody says these words, put their `Name:` right before them. Something that is only read needs no colon: `The sign says "open"` |
| on this road he comes to a question without anything that is right there, and the scene is lost | the evening goes on, but he has never had a chance. Bring the paper, or the sentence it is laid against, before that road parts, or give that road a right paper of its own. A paper that was only offered comes for sure when you take `grant = "manual"` away. If it is the price of what he did, write `# MEANT: why` above the question in the story: a release waits for one or the other. You read it once for each question |
| on this road the story runs past a question without waiting for him | the table opens and shuts before he can lay anything. Put a question or a line of his own before its `until` on that road too, or write `# MEANT: why` |
| not checked: more roads lead here than the studio can follow | go through it yourself: does he always have one of these papers by then? Then write `# MEANT: why` above the question: a release waits until you have. Fewer `% IF` around the papers let the studio count again |
| "Kit" speaks here without a seat | a clerk writes down only who has a seat. Add one to `seats`, or leave it if nobody writes it down. You read it once for each person |
| this question counts two voices, and both are one person | leave it if that is the secret. The room cannot know it yet |

## `chain(..)`: any two of these

It stands only in a question with `present = "tool"` and `tool = "chain"`, and `voices` are those of the sitting around that question.

`chain(shut, 2, pin(P01), line(register, 4), message(kit, "I was"))` at an option of a chain: any two of these that are not one voice carry the claim
`shut`, in any order. At most 60 ways fit in one chain, so eight proofs make every group of three and nine do not. The same proofs may not stand in
two options. A message speaks with its sender. A pin speaks with the message it was cut from, else as `voices` says, else for itself. A line, a row
and a file speak as `voices` says, else with their paper: two lines of one paper are one voice.

Whoever passes a sentence on is no witness of it. A `[forwarded]` message speaks with its first writer: the oldest message with the same words, or the
same picture, that is not forwarded itself. While the player has read none, all copies together are one voice without a name. `chain(..)` leaves a
pair out when the two could be one voice on some road, so a first writer who stands in a branch, in an answer or in an old chat counts as well.
The `source` of a pin that was cut from such a message leaves the label out, `message(kit, 10:03, "The shutter")`: the phone does not show it.
