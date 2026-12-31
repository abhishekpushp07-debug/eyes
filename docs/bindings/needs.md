# `book/needs.toml`: what plays as plain text, and why

You may leave this file out while you write. A thing the studio cannot do yet, an answer inside a film for example, plays as plain text: the
question with its answers as a list. The same happens when the studio can do it and no binding says how, or when a binding names a tool
and no answer in it has a target, so that there is nothing to find. (An `action` with nothing to touch cannot be answered at all: that is told apart.) It never stops the story, and it never stops your evening: each kind
of thing is named once, with the phase that brings it or with what to type. **A release waits for all of them**, each at its line.

What the studio can do and only a binding can say. The first column is the name on the page, the second is what you type in `eNN.bind.toml`:

| What | What you type |
|---|---|
| an answer inside a film | `tool = "film"` and `artifact = "film(yard)"` in its `[[choice]]`, with targets |
| a question that runs out | `deadline = 12` in its `[[choice]]`, and `onTimeout = true` in the `[[choice.option]]` that comes then |
| a hint | `hints = ["..."]` in its `[[choice]]`, one for each `HINT` note |
| by phone or face to face | `tool = "channel"` in its `[[choice]]`, with targets |
| an answer on an object | `targets = ['hotspot(...)']` in its `[[choice.option]]` |
| an answer by searching | `tool = "search"` in its `[[choice]]`, with targets |
| a search in one paper, or with a stated number | `tool = "search"` in its `[[choice]]`, with targets |
| a lock that opens in this chapter | a `[[lock]]` for each of them |
| the file for a picture, sound or film | an `[[art]]` for a message, a `[[model]]` for a paper, or a `[[pin]]` whose `source` is the message with the picture |
| a stretch in real time | `realtime = { until = "21:15" }` in a `[[stage]]` at its first line |
| what silence means | `onTimeout = true` in the `[[choice.option]]` that silence is, with a `deadline` in its `[[choice]]` |

Write a row when you have decided something:

```toml
[[need]]
what = "an answer inside a film"
met = "later"                       # it waits for its phase, and nobody tells you again tonight
by = "S04"

[[need]]
what = "an answer inside a film"
at = "e3 FILM · Which second"       # only this one
met = "text"                        # it stays plain text for good
why = "The answer is said aloud in the film"
by = "writer"
```

| Block | Key | Meaning |
|---|---|---|
| `need` | `what` | The thing, copied from the first column of the page that `studioc needs` writes. Capitals do not matter. Left out, the row speaks of everything that is still open at the line in `at`. |
| `need` | `met` | `later`: it waits for its phase, and a release waits too. `text`: it stays plain text for good, and no release asks again. `binding`: a block of the binding file says how it plays. |
| `need` | `at` | One line of the script, as in every file of `book/`. For a change of place it is the first line under it. A row with it comes before a row without. Left out, the row speaks of every place, also of those you write later. |
| `need` | `why` | Needed with `text`: in three words or more, why the player misses nothing. |
| `need` | `by` | Needed with `text`: who decided it, a part in the work or initials, never a full name. With `later`: who brings it. |

The phase is never written here. The studio knows it, and says so when the thing is built.

What the studio says when a row is wrong. Only the first of them holds a release back, the others are warnings:

- `text` stands here without `why` or `by`. The row is named and not its places, so there is one line to mend.
- Two rows say how the same thing is met. The second is named, with the line of the first.
- `later` or `text` stands here while a binding file says already how the thing plays. Take one of the two out.
- `binding` stands here and there is no binding. The line of the script that lacks it is named, with what to type.
- `later` stands here and the phase has come. Write the binding, or `text` if you like it as it is.
- The thing plays by now and nothing is missing. The row can go.
- The story asks for nothing of this name, or not at this line. The nearest name is shown.

A question may be bound before its phase has come. Its answers are then open as a list from the start, because no hand can use the tool yet.
The release waits for the phase all the same. If it shall go out before, take the binding out and write a row with `text`.

The first two titles were out before this rule, and nobody but their writer may touch them. What was found in them then, 21 findings, stands in
`known-findings.tsv` of the compiler, each with the sum of its chapter, its code and its line. A release prints them ("Known before the rule") and
goes on. Whatever else it finds in those chapters stops it, and so does everything as soon as one letter of the chapter changes. The list only gets
shorter: a new finding gets a binding or a row with a reason, never a line there.

## For the crews: how S06 (P66.18) and S13 (P69.05) move onto this table

1. There is one rule, `WaitsFor(source, seasons).problems(release = true)`. Every error in it is an open need, `STORY_NEED_PLANNED` with its phase
   or `STORY_NEED_OPEN`, at its line. `studioc compile --release` stops at the same ones. No second table and no second rule.
2. S06: drop `PlainRows`, `docs/bindings/plain.md` and the line under 66 in `StoryTables`. `[[plain]] at, why, by` in `eNN.bind.toml` becomes
   `[[need]] at, met = "text", why, by` here, with the episode in front of `at` (`e3 ...`). Without `what` it holds for all of its line, as yours did.
3. S06: `Settled.problems` is the list of rule 1, `Settled.plain` are the rows of `season.books.of(NeedBook.TABLE)` with `met = "text"`. The count of
   placeholders stays yours: a placeholder needs no row.
4. S13: drop `PlainRows`, `docs/bindings/plain.md` and the line under 69. `episode, need, reason, by` becomes `at, what, met = "text", why, by`: `need =
   "note how.call"` is `what = "the player places the call"`, the words of the page. For `beats = 2` write two rows with their `at`: a beat that comes later has
   none and is asked about again.
5. S13: `NeedsClosed.open(season, needs, 5..8)` is the list of rule 1 for the files of these episodes. The three words of a reason are kept.
6. When your phase brings a thing, set its row in `abilities.tsv` to `ready`, and write in its last column what the writer types. From then on an
   unbound one is open without a phase. Only what no binding can say (`ALONE` in `WaitsFor.kt`: a tick, a draft) is done with that. If a note of
   yours needs a key of its own, say so in `NoteNeeds.bound`, or a release waits for a binding that nobody can write. `AbilitiesOnThePhoneTest`
   wants the place that draws it and a test in which it plays.
