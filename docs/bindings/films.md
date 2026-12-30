# films · moving pictures

One `[[film]]` in `eNN.bind.toml` for each film of the episode. You write **seconds** and **parts of the picture**; the game counts frames.

`tools/video/intake.py` makes the files and prints the first four keys, ready to paste:

| File | What it is |
|---|---|
| `assets/clip/e<N>/<id>.mp4` | the small film, which every phone has |
| `assets/clip/e<N>/<id>.large.mp4` | the large one, if there is one |
| `assets/img/e<N>/<id>-poster.webp`, `<id>-strip.webp` | the first picture and the sheet of stills |

The compiler reads the files again. When the row and the file disagree it names both numbers and stops, because every answer would lie in another
frame. While a film is not made yet its row is enough to play on.

The film for large screens, the poster and the strip need no words of their own: they belong to the film.

A message shows a film when its `[[art]]` names it: `assets = ["yard"]`. A line that is only typed, such as the first row of a log, brings a film when the
film names the line: `at = 'message(rae, 08:12, "21.04")'`. The words stay as they are. A film that came in an earlier episode has its row again and no `at`.

```toml
[[film]]
id = "yard"
size = { frames = 105, fps = 15 }
poster = "yard-poster"
strip = { sheet = "yard-strip", columns = 4, rows = 6, count = 24 }

[[film.seen]]
from = 2.0
to = 5.5
text = "Somebody in a yellow jacket comes in from the left and puts a bag down."

[[film.heard]]
from = 5.0
to = 5.4
text = "A door falls shut."

[[film.things]]
id = "bag"
label = "bag"
[[film.things.path]]
at = 3.0
coords = [0.40, 0.60, 0.10, 0.15]
[[film.things.path]]
at = 6.9
coords = [0.40, 0.60, 0.10, 0.15]
```

| Block | Key | What it means |
|---|---|---|
| `film` | `id` | The name of the file: small letters, digits, single dashes. |
| `film` | `size` | How many frames the film has and how many a second. |
| `film` | `poster` | The first picture, which stands there until the film plays. |
| `film` | `strip` | The sheet of stills and how it is cut. A phone that cannot play the film shows these. |
| `film` | `seen` | What is to be seen, for somebody who cannot see it. A release refuses a film without. |
| `film` | `heard` | What is heard, for somebody who cannot hear it. A release refuses a film with sound and without this. |
| `film` | `things` | What can be touched in the picture. |
| `film` | `opening` | `true` for the film before the first message. One an episode, at most two minutes. |
| `film` | `at` | The typed line that brings the film. Leave it out when a message shows it by `[[art]]`. |
| `film.size` | `frames` | All frames of the film. |
| `film.size` | `fps` | Frames a second, a whole number. |
| `film.strip` | `sheet` | The picture that holds them. |
| `film.strip` | `columns` | Stills beside each other. |
| `film.strip` | `rows` | Stills below each other. |
| `film.strip` | `count` | Stills on the sheet, evenly spread over the film. |
| `film.seen` | `from` | The second it begins. |
| `film.seen` | `to` | The second it ends. |
| `film.seen` | `text` | **What is there, never what it proves.** Words that hold the words of a right option are refused. |
| `film.seen` | `still` | A sharp picture of this moment, for a phone that cannot play the film, when the strip is too coarse. |
| `film.heard` | `from` | The second it begins. |
| `film.heard` | `to` | The second it ends. |
| `film.heard` | `text` | The words that are said, exactly as they are said, or the sound. |
| `film.heard` | `who` | Who says it. |
| `film.things` | `id` | The name an answer uses. |
| `film.things` | `label` | What it is called on the screen. It gives nothing away either. |
| `film.things` | `path` | Where it is. Between two places it moves in a straight line; before the first and after the last it is not there. |
| `film.things.path` | `at` | The second. |
| `film.things.path` | `coords` | Left, top, width and height as parts of the picture, 0 to 1. Six numbers and more are the corners of an outline. |

## Asking about a film

```toml
[[choice]]
at = "When does the bag appear?"
present = "tool"
tool = "film"
artifact = "film(yard)"
[[choice.option]]
at = "Three seconds in"
targets = ["moment(yard, 3)"]
```

The message that shows the film comes first, `[video, 0.07]` in the script, on every way through the episode, or the question is refused as
[`BIND_ASKED_TOO_SOON`](walls.md#fair-answers). `artifact` opens one film, or two takes beside each other: `"film(yard-one,yard-two)"`. Two takes run in the time of the first, so a moment or a stretch is told in the first one; a thing can lie in either. After three misses the options stand there as a list.

| Answer | What the player does |
|---|---|
| `moment(yard, 12.4)` | stops the film there. Half a second beside it still counts; `moment(yard, 12.4, 0.8)` says how much. |
| `stretch(yard, 12, 15.5)` | marks from here to there. Each end may be half a second off, or as much as a third number says. |
| `thing(yard, bag)` | touches the thing, at any moment while it is in the picture. `thing(yard, bag, 4, 6)` takes only the seconds from 4 to 6. |

The film may be written `clip(yard)` as well, and each number may carry its name, in any order: `moment(yard, at = 12.4, within = 0.5)`,
`stretch(yard, from = 12, to = 15.5, within = 0.5)`, `thing(yard, bag, from = 4, to = 6)`.

An answer has to be one that anybody can find, on the poorest phone: what is refused and why stands under [fair answers](walls.md#fair-answers).
It has to lie in what the question opens. A recording has no `[[film]]` and is counted in frames instead, see
[answers](targets.md). An answer in a film whose `[[film]]` was forgotten is refused, or twelve seconds would be twelve frames.
