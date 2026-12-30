# walls · cameras on one clock

One `[[wall]]` in `eNN.bind.toml` for each camera wall of the episode: two to six cameras that recorded the same minutes. You write **times of the
story**, `"17.05"` or `"17.05.10"`, and always the **true** ones. What a wrong clock prints is counted by the game.

Every film on the wall has its own `[[film]]` in the same file, see [films](films.md). Where a camera has neither film nor darkness it shows its
empty view.

```toml
[[wall]]
id = "depot-wall"
at = 'message(brae, "Everything that was filmed")'
starts = "07 Oct 2031, 17.00"
minutes = 20

[[wall.cameras]]
id = "gate"
label = "Gate"
quiet = "gate-quiet"
films = [{ film = "gate-walk", at = "17.02" }]
dark = [{ from = "17.07", to = "17.12", text = "No signal" }]
exits = [{ id = "road", label = "Road", coords = [0.9, 0.3, 0.1, 0.5], to = ["yard", "hall"] }]

[[wall.cameras]]
id = "store"
label = "Store"
quiet = "store-quiet"
fast = 240
dark = [{ from = "17.08", to = "17.12" }]
```

| Block | Key | What it means |
|---|---|---|
| `wall` | `id` | The name a question and an answer use. |
| `wall` | `at` | The line that hands the wall over. Leave it out when he has it from an earlier episode. |
| `wall` | `starts` | Day and time of the first minute. |
| `wall` | `minutes` | How long the wall is. It can cross midnight. |
| `wall` | `cameras` | Two to six, from top to bottom. |
| `wall` | `plan` | The plan of the place, by the `id` of its `[[plan]]` in this file, see [places](places.md). |
| `wall.cameras` | `id` | The name an answer uses. |
| `wall.cameras` | `label` | What stands beside its lane. |
| `wall.cameras` | `quiet` | The picture of the place with nobody in it. |
| `wall.cameras` | `fast` | How many seconds its clock is ahead, below zero behind. |
| `wall.cameras` | `known` | The line that says so, written as in `at`, in this episode or an earlier one. Once he has read it the wall opens with this clock set right. |
| `wall.cameras` | `mark` | Where the camera hangs: the `id` of a mark on that plan. |
| `wall.cameras` | `films` | What it recorded. |
| `wall.cameras` | `dark` | When it recorded nothing. |
| `wall.cameras` | `exits` | Where somebody can leave its picture. |
| `wall.cameras.films` | `film` | The `id` of a `[[film]]`. |
| `wall.cameras.films` | `at` | The true time of its first frame. |
| `wall.cameras.dark` | `from` | The true time it goes dark. |
| `wall.cameras.dark` | `to` | The true time it sees again. |
| `wall.cameras.dark` | `text` | What stands in the dark picture. |
| `wall.cameras.exits` | `id` | A name of its own on this camera. |
| `wall.cameras.exits` | `label` | What it is called on the screen. |
| `wall.cameras.exits` | `coords` | Left, top, width and height as parts of the picture. |
| `wall.cameras.exits` | `to` | At least two other cameras it could lead to, or following somebody is no question. |

## Asking about a wall

```toml
[[choice]]
at = "Which minutes did nobody film?"
present = "tool"
tool = "film"
artifact = "wall(depot-wall)"
[[choice.option]]
at = "The four after eight past"
targets = ['span("07 Oct 2031, 17.08", "07 Oct 2031, 17.12", depot-wall)']
```

| Answer | What the player does |
|---|---|
| `span(.., .., depot-wall)` | marks the minutes in which no camera saw anything. Wrong clocks hide them until he sets them right. |
| `camera(depot-wall, gate)` | brings that camera to the front and says that this is it. |
| `sequence(camera(depot-wall, gate), camera(depot-wall, yard))` | follows somebody from camera to camera through the exits. |
| `moment(..)` `stretch(..)` `thing(..)` | finds it in one of the films on the wall, as in a question about a film. |

## Fair answers

A player with a small phone, one finger or no moving picture gets the same questions. So every answer about a film or a wall is checked, right or
wrong, and refused with one of these names:

| Name | What is wrong | What to change |
|---|---|---|
| `BIND_ANSWER_OUTSIDE` | It lies outside the film or the wall. | Name a time that is there. |
| `BIND_ANSWER_TIGHT` | Less than half a second beside it counts. | Leave the last number out, or write 0.5 or more. |
| `BIND_ANSWER_EDGE` | It takes in the first or the last frame, where a film stands by itself. | Move it into the film. |
| `BIND_ANSWER_UNSEEN` | No still shows it. | A `[[film.seen]]` with a `still`, no longer than what counts. |
| `BIND_ANSWERS_TOUCH` | Another option of the question accepts the same, or begins where it ends. | Move them apart, or let less count. |
| `BIND_STRETCH_SHORT` | A stretch is shorter than a second. | Take a longer part, or ask for a moment. |
| `BIND_THING_HIDDEN` | The film has no such thing in its picture. | Write its path under `[[film.things]]`. |
| `BIND_TRAIL_BROKEN` | A step leads to a camera behind no way out. | Add that camera to the exit, or leave the step out. |
| `BIND_HOLE_NONE` | A right option names minutes in which some camera saw something. | Take the minutes of the hole, rounded outwards. |
| `BIND_HOLE_SHORT` | A hole is shorter than two minutes. | Let every camera be dark for longer, or one of them not at all. |
| `BIND_HOLE_EARLY` | A hole is there while a clock is still wrong, and gives the true one away. | Let the clock be wrong by more than the hole is long, let one camera see something then, or let the story tell of the clock (`known`) before the wall comes. |
| `BIND_ASKED_TOO_SOON` | A film or a wall the question opens has not come when it is asked, or it has not come on one of the ways through the episode. The sentence names the way by its flags. | Send the message with the film, or put the wall's `at`, further up, above the branch. Or move the question. What an earlier season sent is not seen. |
