# `book/ledger.toml`: who knows what, and whose hands were on it

One file for the whole title. It is the writer's own: a pack gets who was told and which paper hangs on which thing, but never what a fact is,
whether it is a lie, or in which hour nobody was there.

```toml
[[fact]]
id = "meet"
is = "When they meet at the pump"
false = true                                              # a lie, told to one person only, shows who talks
told = ['e1 message(tove, "By the pump, nine")']          # whoever reads this conversation now knows it, watchers too
acts = ['e2 message(rask, "Half past nine is late")']     # here somebody acts on it. He must have known by then

[[paper]]
file = "bag-label"                                        # a [[log]] page that files.toml shows
thing = "glove"
who = 1                                                   # the first cell of a line is the name
until = 2                                                 # the second one says when he gave it back
```

A register is its own ledger: change a line on the paper and the gap moves with it, so page and truth cannot drift apart.

- `[[fact]]` is something people can know.
- `[[told]]` and `[[acts]]` are for what no message says itself: something said at a door, something somebody does.
- `[[paper]]` is a register the player can open. Every line of it is a hand on a thing or an eye on a place.
  It goes on into the later episodes of its season, so a later question may ask about it. A register without a `[[paper]]` stays in its own episode.
- `[[held]]` is what no paper shows.
- `[[leak]]` makes a question of it: somebody uses words that the player wrote to one person only. Whose copy was it?

| Block | Key | Meaning |
|---|---|---|
| `fact` | `id` | Its name for the studio. It travels in the pack, so a dull one: `kiln`, never `false-address`. |
| `fact` | `is` | What it is, in your own words. For you alone: a pack that holds it is refused. |
| `fact` | `false` | `true` for a lie. |
| `fact` | `told` | The lines that say it. Everybody who can read such a line knows it from then on. |
| `fact` | `acts` | The lines in which somebody acts on it. The check refuses one who could not know it yet. |
| `told` | `fact` | The fact. |
| `told` | `at` | The line at which it happened. |
| `told` | `option` | If the line is a question: the first words of the answer that tells it. |
| `told` | `who` | Who heard it. Leave it out for an answer: then it is everybody who can read it. |
| `acts` | `fact` | The fact. |
| `acts` | `at` | The line at which it shows. |
| `acts` | `option` | If the line is a question: the first words of the answer. |
| `acts` | `who` | Who acts. Leave it out if he says it himself in that line. |
| `paper` | `file` | Its id in `files.toml`. It must be a register. |
| `paper` | `thing` | The thing that went from hand to hand. Either this or `place`. |
| `paper` | `place` | The place somebody watched. |
| `paper` | `by` | Who signs every line. Either this or `who`. |
| `paper` | `who` | The column with the names: `0` the words of the line, `1` the first cell. |
| `paper` | `until` | The column with the time at which it ended. A cell without digits says it still lies there. |
| `paper` | `covers` | Or how many minutes each line counts for. |
| `paper` | `forged` | The numbers of the lines that lie, the first line is `1`. |
| `paper` | `against` | The lines of the script from which the player can tell that it lies. Needed as soon as a line is forged. |
| `paper` | `given` | This page is true only in this world. |
| `paper` | `pin` | The thing on the player's board from which this paper hangs. |
| `held` | `thing` | The thing. Either this or `place`. |
| `held` | `place` | The place. |
| `held` | `by` | Who had it, or who watched. |
| `held` | `from` | Since when, `"28 Feb 2028, 23.49"`. |
| `held` | `until` | Until when. Without it he still has it. |
| `held` | `given` | True only in this world. |
| `leak` | `at` | The question, with `tool = "leak"` in the episode's binding file and `contact(anna)` as an answer. |
| `leak` | `fact` | What the player had told. He has to have sent it in two wordings, or there is nothing to compare. |
| `leak` | `came` | The lines in which his words come back, one for each world. Words from one of the wordings only have to be in it. |

## Three questions that stand on this file

- **Whose words came back?** `tool = "leak"`. The options name people, `contact(anna)`, or messages of the player, never both. The words that
  come back went to one person only, and the player wrote it in at least two ways.
- `form = "book"` on the `[[log]]` of a register says that a person kept it by hand: ruled lines, one hand, a page for each night. Without it the
  page is the printed list of a machine. The rows may run over midnight, they are read downwards.
- **When did nobody have it, when did nobody look?** `tool = "clock"` with `artifact = "log(gate-book)"` and `time(01:00,02:00)` as the right
  answer. It must be the one gap of this file in every world in which the question is asked. Bags and books say who had it, never that a line is
  missing.
- **Who lied on paper?** `forged` says which line did not happen, `against` the lines by which the player can tell. A paper that lies without
  them is refused.
