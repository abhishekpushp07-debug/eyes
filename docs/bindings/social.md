# A feed: posts, stories, reels, comments and pages

A post is an ordinary message. It stands under a heading with the name of an app of `kind = "social"` in `title.toml` and the name of a page,
such as `@ Noticeboard · Ines`. Declare that heading in `cast.toml` with `kind = "APP"` and the app as its `host`. Without any block the line
is a plain post. A block says what a line *is*. Its words, its writer and its minute stay in the script.

```toml
[[account]]
who = "ines"
about = "Late trains, early lunches"
picture = "ines-face"
followers = [{ at = "7 Mar 2031, 21.00", count = 1204 }]

[[post]]
id = "platform"
at = 'message(page, 21:40, "Last train")'
likes = [{ at = "7 Mar 2031, 21.40", count = 3 }, { at = "7 Mar 2031, 22.30", count = 12 }]

[[comment]]
at = 'message(page, 21:55, "Nice coat")'
on = "platform"

[[story]]
id = "night-bus"
at = 'message(page, 22:05, "On the night bus")'
minutes = 600
watchers = [{ who = "bruno", at = "7 Mar 2031, 22.06" }, { who = "orla", at = "8 Mar 2031, 07.10" }]

[[reel]]
id = "arrival"
at = 'message(page, 22:20, "Look who is here")'
clip = "bus-stop"
poster = "bus-stop-still"
words = "A bus pulls in. The clock over the door says ten past eleven."
```

| In | Key | What it means |
|---|---|---|
| `post` | `id` | A short name of your own. Comments and answers use it, and it is taken once in a season. |
| `post` | `at` | The message that is the post. One line of the script is one thing in the feed. |
| `post` | `likes` | The numbers under it, the earliest first. Without them no number is shown. |
| `post.likes` | `at` | From this moment on. Never before the post. |
| `post.likes` | `count` | So many people like it. |
| `story` | `id` | A short name of your own. |
| `story` | `at` | The message that is the story. It needs its clock in the script, for it burns down by the minute. |
| `story` | `minutes` | How long it stays up, 30 or more. Left out it is a day, 1440. |
| `story` | `watchers` | Who opened it. The writer of the story can read this list. |
| `story.watchers` | `who` | The id of a person in `cast.toml`. |
| `story.watchers` | `at` | When. The story must be up at that minute. |
| `reel` | `id` | A short name of your own. |
| `reel` | `at` | The message that is the reel. |
| `reel` | `clip` | The clip, its file name without folder and ending. |
| `reel` | `poster` | The still picture that stands there before the clip runs. |
| `reel` | `words` | What somebody reads who cannot see or hear the clip. Say everything a question asks for. |
| `comment` | `at` | The message that is the comment. |
| `comment` | `on` | The id of a post, story or reel further up, or in an earlier episode. A story must still be up. |
| `comment` | `id` | Only if an answer points at the comment. |
| `account` | `who` | The id of the person whose page it is. One block for each person. |
| `account` | `about` | The words under the name. |
| `account` | `picture` | The picture of the page, a file name without folder and ending. |
| `account` | `followers` | How many follow the page, the earliest number first. Without them no number is shown. |
| `account.followers` | `at` | From this moment on. |
| `account.followers` | `count` | So many people follow. |

- What stands in the feed can be evidence. `[[pin]]` with `grant = "manual"` and the message as its `source` gives the pin to whoever keeps that
  post, story, reel or comment. `source = 'moment(bus-stop, 288, 4)'` gives it to whoever holds the clip at frame 288, or up to four frames
  before or after it, and keeps the picture. The reel or the message with that clip stands above the pin on every road, or nobody could have it. It counts the same evening and later, also when he finds it in the feed the next day.
- Write numbers and watchers for later days where the post stands. Each one goes into the game with the episode that reaches its minute, so
  nobody can read tomorrow out of today's file. What lies after the last minute of the season is never shown.
- The feed shows a picture between 4:3 and 2:1. Of a taller or wider one it shows the middle, and the whole of it when he opens the post. A story
  shows it between 1:2 and 8:5, and nothing larger stands behind it. When one of the `regions` of its `[[art]]` is not whole in that middle, the
  compiler warns. If he shall open the post for it, write `# MEANT: why` above the post.
- What the player's own character posts is an ordinary message too. The feed offers it with a button at its foot.
- A page has no place for an answer. Ask every question in a chat or in a scene, also one about a post, or give it a `route` there.

## When a question asks for something that is gone

A story ends, a post can be deleted, and a comment goes with what it stands under. So for every question about the feed the compiler tries every
road that leads to it. On each one the player must be able to give one right answer, or `BIND_SOCIAL_GONE` stops the build.

- A thing counts while it is up. In the minute in which a story ends it is gone.
- An optional question does not wait for him: what answers it must be up until the question closes, or the story has pinned it for him before.
  A proof waits, so there it is enough that he can give it when he is asked. What he puts aside then is his own risk.
- A pin counts when the story gives it by itself, or while what it shows is still up, for then the player can keep it that very moment. A pin with
  `grant = "manual"` that he left lying is gone together with its story.
- When a message gets other words, whoever keeps it from then on holds the new ones. A pin of the first words is his only if he kept it before,
  or if the story gave it to him. A picture out of a clip is not touched by that.
- One right answer is enough. A second one from a chat or a paper keeps the question open for somebody who missed the story.
- What a player keeps of his own accord never counts, for nobody can promise that he does.
- Words count too. When only a story, a post or a comment has said what the right answer of a card says, or a typed `text("…")`, that goes with it.
  Whoever slept through it could only guess. Let somebody say it again before the question, give him a pin of it, or write `# MEANT: why` above
  the question if he may guess. A draft gets a warning, and a release does not build.

A page of a feed rings no bell. If only the player can take the pin of a story, and nothing leads him there before it ends, the compiler warns.
A message, a notice or a system line that names the app, the page or the person is enough.
