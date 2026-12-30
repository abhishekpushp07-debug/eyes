# How it ends: `book/endings.toml`

Which roads lead to which ending. The compiler proves that every road has exactly one, and names the road when one has none or two.

```toml
after = 4
epilogue = true

[[ending]]
id = "names"
name = "Six names"
when = ["KEPT+WROTE", "KEPT, chose e3 How do you want to go home · Take the last bus"]

[[ending]]
id = "stop"
name = "Two minutes at stop four"
when = ["otherwise"]
```

| table | key | meaning |
|---|---|---|
| `endings` | `after` | The number of the last episode of the season itself. |
| `endings` | `epilogue` | `true` when one more episode comes weeks later. |
| `endings` | `season` | Only in a title of several seasons: whose end this is. |
| `ending` | `id` | A name of its own for the reports. The player never sees it. |
| `ending` | `name` | What his map of the season calls it once it is over, and never before. |
| `ending` | `when` | Rows of which one has to hold. In a row a comma means "and". |

A row reads flags, `KEPT-WROTE`, and answers, `chose e3 <question> · <answer>`: the start of the question, a dot, the start of the answer.
In a chat the question is `Reply` and the answer is what he says. `otherwise` stands alone in the last ending and takes what no other one takes.

A row cannot read a meter, because nobody could prove such a table. It cannot read a question that he may leave open either: read a flag of its answers.
The table stands in the packs from the last evening on. Whoever opens an earlier one finds no word of it.

The build walks every road to the last evening and asks the table there. A road without an end, a road with two and an end that no road reaches are
faults, each with one road told in your own words. Two rows that never hold together are no fault.

Every ending needs a last scene: at least one `% IF` block of the last evening that only its roads show. In it he looks, or says one thing. A question that he
can get wrong does not belong there, and no tool in which he has to find something. An answer marked `[x]` is wrong whatever `resolve` says. A day page with gaps
and an `action` that the story waits for do not belong there either. Two endings that close with the same words are a warning. When the scenes of one ending read
more flags than anybody can count roads for, the build says so and stops.
A last scene that names a pin or a paper by its title, on a road on which he never found it, is a warning with that road: he may be meant to hear of what he
missed. A thing in a room of a last scene that opens such a pin or file is a fault, because his touch would do nothing.

`studio endings <title>` says for each ending on how many kinds of road it comes and what its last scenes are, with their last words. When the title is built, it also writes
`build/reports/season/endings.json` for the gate of the season: names and numbers, no sentence of the story.
