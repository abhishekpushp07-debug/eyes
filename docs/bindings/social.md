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
  before or after it, and keeps the picture. It counts the same evening and later, also when he finds it in the feed the next day.
- Write numbers and watchers for later days where the post stands. Each one goes into the game with the episode that reaches its minute, so
  nobody can read tomorrow out of today's file. What lies after the last minute of the season is never shown.
- What the player's own character posts is an ordinary message too. The feed offers it with a button at its foot.
- A page has no place for an answer. Ask every question in a chat or in a scene, also one about a post, or give it a `route` there.
