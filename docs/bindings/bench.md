# Table `bench`: a recording the player can take apart

`tools/assets/soundprint.py` makes the recording out of its layers and measures it. Here stands only what a machine cannot know: what is
heard, when, and which hours the player may lay on it. In `eNN.bind.toml`:

```toml
[[art]]                                     # the voice note as the script plays it
at = 'message(anna, 14.05, "[voice note")'
assets = ["attic"]

[[bench]]
note = "attic"
[[bench.mark]]
id = "first"
from = 0.5
to = 6.1
layer = "VOICE"
side = "LEFT"
text = "A low voice"
[[bench.mark]]
id = "whistle"
from = 8.2
to = 11.0
layer = "BEHIND"
text = "Two high tones, the first one long"

[[hour]]
id = "whistle"
text = "The ferry at the pier"
clock = "16.12"
source = 'message(anna, "The ferry leaves")'
```

| Block | Key | What it means |
| --- | --- | --- |
| `bench` | `note` | The voice note, by the name `soundprint.py --out .../attic` was given. Its layers and pictures are found by that name. |
| `bench` | `mark` | `[[bench.mark]]`, one for everything there is to hear. |
| `bench.mark` | `id` | A short name, once in each recording. The player never sees it. |
| `bench.mark` | `from` | Second at which the sound begins, `8.2`. `soundscape.py` and `soundprint.py` print these numbers. |
| `bench.mark` | `to` | Second at which it is over. |
| `bench.mark` | `text` | What it sounds like, never what it proves: "two high tones", not "the ferry". |
| `bench.mark` | `layer` | `VOICE`, `ROOM` or `BEHIND`. Its words stay a smudge until the player has turned the voice down. Without a layer they can be read at once. |
| `bench.mark` | `side` | `LEFT` or `RIGHT`, needed in a layer that was made with two sides and refused in one without. |
| `hour` | `id` | The `id` of the mark on which it belongs, `"whistle"`, or any other name for an hour that belongs to none. Never shown. |
| `hour` | `text` | The words on the slip that the player lays on a sound. |
| `hour` | `clock` | The time of day it stands for, `"16.12"`. |
| `hour` | `source` | Where he learns it, as an answer: `message(..)`, `hotspot(..)`, `pin(..)`, `file(..)`, `line(..)` or `row(..)`, no other. The slip exists for him from then on. |

## A question about a recording

```toml
[[choice]]
at = "Where does the first tone begin?"
present = "tool"
tool = "bench"
reference = "attic"        # the recording he has in front of him
form = "moment"
[[choice.option]]
at = "Near the end"
targets = ["heard(attic, 8.2)"]
```

| Form | He | The right option has |
| --- | --- | --- |
| `moment` | puts his mark on a place in the recording | `heard(attic, 8.2)`, the second `soundscape.py` prints; `heard(attic, 8.2, 1.5)` lets him be 1.5 s off instead of 0.5 |
| `side` | turns his head to one of two voices | `side(attic, left)` or `side(attic, right)` |
| `clock` | lays an hour on a sound and reads when the recording began | `time(16.11, 16.11)`, that minute |
| `rooms` | lays a second recording against this one | `recording(stair)`, which has a `[[bench]]` of its own |

Without a `[[choice]]` it stays an ordinary question with its options, and the story goes on without a bench.

## What is refused

One who hears nothing must find every answer by reading, and nobody may be handed one. So a bench is refused when:

- no message of the episode carries the note, or the player has not surely got it when the question comes;
- a mark lies outside the recording, or in a layer or on a side that the recording does not have;
- a mark is over in less than 0.02 s, the smallest step of a recording: nobody could stop on it. For one that is no
  time at all the phone would leave out the whole recording;
- a mark on one side reaches over more than a second in which the other side is the louder one, or that is the longer part of it:
  `soundprint.py` prints who speaks from where. A quick "no, wait" may fall into it, a sentence of the other one needs a mark of its own;
- a mark holds the label of an option of its question. In the form `rooms` that goes for the marks in `ROOM` of every recording that has
  come by then, be it on one road only, because he reads them beside this one;
- a moment leaves less than half a second on each side, or an option names a place outside the recording;
- a wrong moment reaches into the right one: he could hear the sound and be told that he missed it;
- no mark begins at the moment, lies on the side or describes the rooms that are the answer, or that mark has no layer;
- the hum of the room breaks and no mark begins within 0.1 s of it;
- no hour laid on the mark with its `id` gives the minute that is the answer, or half a second off it is another minute;
- the player has not surely seen the source of that hour when the question comes: a pin that some road does not give, or a file behind a `[[lock]]` that may have
  stayed shut. Or the source of any hour is something the phone does not look for;
- so many answers lead to its question that the roads cannot be counted. "Not proven, too many roads" is our limit and no fault of the story: let the
  question, and what shows its answer, hang on fewer answers;
- an option of its question has no target, because one such option lays the whole list open;
- an option of its question, a wrong one too, has a target of another form: the phone chooses the keys for the answer by the options;
- an option in the form `rooms`, a wrong one too, names only recordings that he cannot lay beside this one: the recording of the question
  itself, one without a `ROOM`, or one that no road brings to him before the question. Nobody could give that answer;
- on some road the right recording is the only one that can lie beside this one: its key would be the answer. Send one more before the question;
- a layer has no mark: its words could never become clear. Without a mark in `VOICE` nothing hides the rest.

What he "has got" is asked of every road through the season, with the conditions of its blocks and the flags of its answers. A message that was
deleted again counts: the bench keeps its recording, and an hour that was read there stays known.

A file that does not belong to the others, or that is not as long as it was measured, is refused with its name. Then run `soundprint.py` again and take everything it writes.
