# `field`: a watch, a walk, a raid

One block in `eNN.bind.toml` turns a question into a scene outside. The question itself is bound with `present = "tool"` and `tool = "field"`, and
each of its options gets one **order** that ends as the option tells it. The engine plays the scene, so every other order finds its option by
itself: you write one example for each end, never a list.

```toml
[[choice]]
at = "Who stands where"
present = "tool"
tool = "field"
resolve = "commit"
[[choice.option]]
at = "Stopped"
targets = ["order(gate: one, gate: two)"]
[[choice.option]]
at = "Hurt"
targets = ["order(gate: three)"]
[[choice.option]]
at = "Away"
targets = ["order()"]

[[field]]
at = "Who stands where"
purpose = "What it costs is his own doing."
[field.raid]
plan = "shed"
[field.raid.doors]
gate = "Gate"
yard = "Yard door"
[[field.raid.unit]]
id = "one"
sign = "Unit 1"
strength = 2
walk = { gate = 1, yard = 3 }
[[field.raid.runner]]
name = "the man inside"
minute = 2
doors = ["yard", "gate"]
strength = 3
[[field.call]]
on = "held.gate"
line = "Stop there!"
[[field.call]]
on = "open.yard"
sign = "Desk"
line = "The yard door stands open."
```

`purpose` says why the story has to go outside here. It is asked of every scene, no player ever reads it, and it is what somebody who approves the
scene looks at. The third watch, walk or raid of a season is not refused, but the compiler names its line.

## The order

| Scene | He writes | In words |
|---|---|---|
| watch | `order(lane-view: 240)` | the clip and the frame he kept, one pair for each picture |
| walk | `order(shop: left.near, bridge: right.far)` | every corner in turn, the way he took, `near` or `far` |
| raid | `order(gate: one, yard: two)` | the door and the unit; who is not named stays behind |
| watch, raid | `order()` | nothing kept, nobody sent |

An end is **clean**, **costly** or **lost**. Every end that some order reaches needs exactly one option. The compiler plays the scene and names an
order for each end you forgot. When the time of the question runs out, the option with `onTimeout = true` is taken, else that of `order()`. A walk
has no empty order, so a walk with a `deadline` needs `onTimeout = true`.

The options are the ends, so a list of them would tell him everything. `optionDelayMs` and `optionPolicy = "always"` are refused at a field question.

## The keys

| Block | Key | What it means |
|---|---|---|
| `field` | `at` | The first words of the question that plays the scene. |
| `field` | `purpose` | Why the story has to go outside here. Every scene needs it, and no player reads it. |
| `field` | `watch` | He watches a place and keeps pictures. Write exactly one of `watch`, `walk` and `raid`. |
| `field` | `walk` | He follows somebody from corner to corner. |
| `field` | `raid` | He sends units to doors, and somebody inside runs. |
| `field` | `call` | What is said over the line while the order plays out. |
| `field.watch` | `place` | What he watches, in a word or two. It stands with the minute on the picture he brings back. |
| `field.watch` | `clip` | The clip he watches. |
| `field.watch` | `fps` | How many frames the clip has in a second. |
| `field.watch` | `shots` | How many pictures the roll holds. |
| `field.watch` | `sight` | What can be seen, for the form in words and for stills. |
| `field.watch` | `window` | From where to where a picture helps. Outside all windows it shows nothing. |
| `field.watch.sight` | `frame` | The frame that is kept with this line. The first of the clip is 0. No two sights stand on one frame. |
| `field.watch.sight` | `line` | What can be seen there. A sound, a colour or a movement that matters has to be in these words. |
| `field.watch.sight` | `still` | A picture for a phone that does not play the clip. |
| `field.watch.window` | `from` | The first frame that counts. |
| `field.watch.window` | `to` | The last one. A window is open for four seconds or longer, and a sight that shows it lies inside. |
| `field.watch.window` | `degree` | `clean` or `costly`. The best picture on the roll decides. |
| `field.walk` | `plan` | The plan of the streets. |
| `field.walk` | `sight` | Out of sight this often, he is lost and the walk ends. |
| `field.walk` | `patience` | Noticed this often, he leads nobody anywhere: costly. |
| `field.walk` | `corner` | The corners in the order of the walk. |
| `field.walk.corner` | `at` | The name of the corner, as orders use it. |
| `field.walk.corner` | `cue` | All that can be read about him here. The right way must follow from it. |
| `field.walk.corner` | `ways` | The ways he can choose, each with words of its own. |
| `field.walk.corner` | `right` | The way the other one took. |
| `field.walk.corner` | `crowded` | In a crowd he has to be near, in an empty street far. Leave it out for an empty one. |
| `field.walk.corner` | `eyes` | Who notices him if he comes too near. |
| `field.raid` | `plan` | The plan of the house. |
| `field.raid` | `doors` | The doors, each with words of its own. |
| `field.raid` | `unit` | Who can be sent. |
| `field.raid` | `runner` | Who tries to get out. |
| `field.raid.unit` | `id` | The name in orders and in calls. |
| `field.raid.unit` | `sign` | The call sign on the card. No two are the same. |
| `field.raid.unit` | `strength` | How much it counts at a door. Units at one door add up. |
| `field.raid.unit` | `walk` | The minutes to each door it can reach. |
| `field.raid.runner` | `name` | Who it is, for the steps after the order. |
| `field.raid.runner` | `minute` | When he runs. A unit that arrives in the same minute is in time. |
| `field.raid.runner` | `doors` | The doors he tries, one a minute. At least one. |
| `field.raid.runner` | `strength` | What it takes to stop him clean. Less stops him too, but somebody is hurt. |
| `field.raid.runner` | `matters` | Write `false` for one who may get away: that is costly and not lost. |
| `field.call` | `on` | The step that sets it off, see below. It is heard once. |
| `field.call` | `sign` | Who speaks, where no unit does it. Leave it out where one does: then that unit says it. |
| `field.call` | `line` | What is said. It is always shown, with or without a voice. |
| `field.call` | `voice` | The recording. |

## The picture he brings back

The best picture of a watch stays with him, with its place and its minute, and he may lay it before somebody later. A pin of the story takes it
as its proof when its source names the frames: `source = "moment(yard-gate, 1529, 90)"` is frame 1529 and ninety on either side. Bind such a pin
with `grant = "manual"`, and give the question another answer too, for whoever comes back without that picture.

## What a call can wait for

| Scene | Steps |
|---|---|
| watch | `kept.lane-view`, by the clip |
| walk | `seen.shop`, `lost.shop`, `looked.shop` by the corner; `noticed.the porter` by the one who noticed, or by the corner |
| raid | `left.one` and `hurt.one` by the unit; `reached.gate`, `open.gate`, `gone.gate` and `held.gate` by the door |

`open` is seen when somebody goes through a door where nobody stands. `gone` is the unit that comes too late and finds it open. A unit speaks for
itself in `left`, `reached`, `gone`, `held` and `hurt`; of several at one door it is the first in your list. All other steps need a `sign`.

## The names on a plan

The screen finds its places on a plan by these names. A place without a mark is missing in the drawing, never in the list below it: the scene
can be played without any plan.

| On the plan | Its name |
|---|---|
| a corner of a walk | a mark `shop` |
| where a way out of it ends | a mark `shop.left`. Keep it well away from the corner, for a finger needs 48 dp. |
| a door of a raid | the opening `gate` in a wall |
| where a unit waits | a mark `one`. Without marks the units stand in a row at the lower edge. |
