# `[speeches.<id>]`: his closing words

A speech is a run of ordinary questions, one for each breath. In between the room answers. The options with the same words are the same point: he has a
card with his points in his hand, says one in each breath and in what order he likes, and what he has said is off the card. The script does not change,
and without this table the same questions are asked one by one. The table stands in `eNN.bind.toml`:

```toml
[speeches.closing]
name = "Closing words"
breaths = ["You have the floor.", "And then?", "Anything else?"]
paper = { id = "closing", title = "Closing words", by = "ash", head = ["First sitting"] }

[[choice]]
at = "You have the floor."
deadline = 12
[[choice.option]]
at = "Say nothing"
onTimeout = true
[[choice]]
at = "And then?"
deadline = 10
[[choice.option]]
at = "Say nothing"
onTimeout = true
[[choice]]
at = "Anything else?"
deadline = 10
[[choice.option]]
at = "Say nothing"
onTimeout = true
```

| Block | Key | What it means |
| --- | --- | --- |
| `speeches` | `name` | what stands on top of the card |
| `speeches` | `breaths` | the starts of its questions, in the order of the script; two or more |
| `speeches` | `paper` | may be left out: the speech lies in his files when it is over, in his own words and with an empty line for a silence |
| `speeches.paper` | `id` | the name of the paper. One evening has one paper of each name, a statement counts too |
| `speeches.paper` | `title` | its title in his files |
| `speeches.paper` | `by` | who speaks, an id of cast.toml |
| `speeches.paper` | `head` | may be left out: printed lines above his |
| `speeches.paper` | `foot` | may be left out: printed lines below his |

- Write more points than breaths. What he leaves out is half of the speech.
- Write every point into every breath, in the same words, also after the one in which he may have said it. The card takes it away by itself. A new
  point may come later, when the room gives it to him: from then on it stands in every breath.
- The silence has the same words in every breath too. It is no point, and he can choose it as often as he likes.
- What the room answers stands between the breaths, or behind the option. An `% IF` there may ask for what he has said.
- The story can take the floor from him: put the last breath under an `% IF`. His card goes with the first line after it.
- On the paper stands what he was heard to say, `Ash: "The book was wet."` behind an option. If nothing is heard there, the point itself stands.

## What is refused

| You read | You do |
| --- | --- |
| this line asks nothing | name the start of a question |
| one breath is a question | give it a second breath, or take the table away |
| this breath comes before the one above it | write each breath once, in the order of the script |
| a question is asked between this breath and the one before | move the question out of the speech, or make it a breath |
| this breath belongs to another speech already | leave it to one of the two |
| no road has both this breath and the ones before | two breaths stand in two branches that shut each other out. Ask one question, and let the room differ |
| this question opens something else | take `present` and `tool` away, or a proof |
| this breath never ends, and nobody says what a silence is here | `deadline` at its `[[choice]]`, an option for the silence and `onTimeout = true` at it |
| a point is on his card, and this breath has no such option | write the option here too, letter by letter |
| a point stands twice in one breath | give one of the two other words |
| a point is the silence of another breath | give one of the two other words |
| another paper of this evening has the same id | give it an id of its own |
