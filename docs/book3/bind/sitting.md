# `[[sitting]]`: a hearing or an interrogation

A sitting is a stretch of the episode that is played in the room: with seats, a record that writes itself and a table for the player's papers.
The script does not change. Without this block its questions play as ordinary ones.

```toml
[[sitting]]
id = "first"
kind = "hearing"                                   # or "interrogation"
name = "First sitting"                             # the title of the record
from = 'event("All rise")'                         # the first line that belongs to it
until = 'event("The bench rises")'                 # the first line that does not
custody = { who = "nell", since = "29 Feb 2028 06:00", until = "1 Mar 2028 06:00" }   # optional

[[sitting.seat]]
who = "kit"                                        # an id of cast.toml
role = "Chair"
side = "bench"                                     # bench, ours, theirs or witness
mark = "P-"                                        # optional: the number before this side's papers

[[sitting.floor]]                                  # from this line on, only this person asks and shows
from = 'message(nell, "I closed")'
who = "nell"

[[sitting.move]]
at = "What do you show?"                           # the start of the question; nth and thread as in [[choice]]
kind = "exhibit"                                   # question, exhibit, chain, objection or plea
strikes = ["Object"]                               # options after which the other side's last line is struck
[[sitting.move.answer]]                            # what the other side puts in after an option
option = "The receipt"
by = "nell"
item = "file(receipt)"

[[sitting.degree]]                                 # the first one that holds is the outcome
id = "won"
words = "The loan is struck."
when = "SHOWN-LATE"
[[sitting.degree]]                                 # the last one has no condition
id = "open"
words = "Put off."

[sitting.voices]                                   # last, or TOML takes it for a part of the row above it
P04 = "nell"                                       # this paper speaks with her voice
```

| Row | Key | Type | Default |
| --- | --- | --- | --- |
| `sitting` | `id`, `kind`, `name`, `from`, `until` | words, one of two, words, anchor, anchor | required |
| `sitting` | `custody` | `who`, `since`, `until`; a time is `29 Feb 2028 06:00` | absent |
| `sitting.seat` | `who`, `role`, `side` | cast id, words, one of four | required |
| `sitting.seat` | `mark` | words | absent |
| `sitting.floor` | `from`, `who` | anchor, cast id | required |
| `sitting.move` | `at`, `kind` | start of a question, one of five | required |
| `sitting.move` | `nth`, `thread` | as in `[[choice]]` | absent |
| `sitting.move` | `voices` | whole number, `2` or more for a chain | `2` for a chain, else `1` |
| `sitting.move` | `strikes` | list of option starts | empty |
| `sitting.move.answer` | `option`, `by`, `item` | option start, cast id, target | required |
| `sitting.degree` | `id`, `words` | words | required |
| `sitting.degree` | `when` | flags as in `% IF` | absent |
| `sitting.voices` | a pin, a file or an unknown number | cast id, pin or file | empty |

- What the player sees of a question comes from `[[choice]]` as always: `targets`, `deadline`, `until`, `route`. A move gives it its tool, unless the
  prompt's keyword or `tool` already chose one.
- An exhibit or a chain takes `[ok]` and `[x]` options with papers as targets. `[pin ..]` options are a proof in a chat, not an exhibit.
- How the script calls a seated person comes from the cast: the name and every alias. In a room `Name: "words"` is speech.
- A window needs something of the player's between its question and its `until`: a question that waits, or a line of his own. The story runs on
  until it meets one, so a window without it opens and shuts in the same breath.

## `chain(..)`: any two of these

```toml
[[choice]]
at = "What carries it?"
[[choice.claim]]
id = "shut"
from = 'message(nell, "I closed")'
[[choice.option]]
at = "Her paper and his word"
targets = ['chain(shut, 2, pin(P01), line(register, 4), message(kit, "I was"))']
```

Any two of these that are not one voice carry the claim, in any order. The number is the number of voices, `2` or more. At most 60 ways fit in one
chain, so eight proofs make every group of three and nine do not. The same proofs may not stand in two options.

- **A message** speaks with its sender. **A pin** speaks with the message it was cut from, else as `[sitting.voices]` says, else for itself.
  **A line, a row and a file** speak as `[sitting.voices]` says, else with their paper. Two lines of one paper are one voice.
- **An unknown number** is a voice of its own until the player knows better. `caller = "P07"` and `P07 = "nell"` say: whoever holds P07 knows that
  the number is Nell's.

## What is refused

| You read | You do |
| --- | --- |
| a question is asked outside the sitting | move `from` or `until`, or take the move away |
| one sitting begins before another is over | give every line to one sitting |
| an objection without a deadline, or without an end | `deadline` at the `[[choice]]`, `onTimeout = true` at the option that lets the answer come |
| a plea offers only one paper | write a second option |
| somebody has the floor, or answers, without a seat | add the `[[sitting.seat]]` |
| the last outcome still has a condition | take away its `when` |
| an outcome can never be the one | move it above the one that always holds first |
| a question asks for a paper that no road brings in time | give the paper earlier, or close the window later |
| a window can never be answered | put a question or a line of the player's before its `until` |

One thing is only a warning: two voices of a chain that are one person in the story. The room cannot know it yet, and that may be the point.
