# `book/watch.toml`: who reads along

One file for the whole title. A window is somebody who can read a conversation he is not in. Write it once and the phone does the rest:
the second "online", the read marks, the unread count, the page of open devices. Nothing of it stands in the script.

```toml
[[watch]]
id = "laptop"
reader = "rask"                            # who reads
through = "tove"                           # on whose account, or on whose phone
way = "linked"
over = ["app:chat"]
from = 'e1 message(tove, "Where did")'     # without it: he read along before the story began
given = "-CUT"                             # an answer that sets CUT shuts the window
```

The player can only cut what stands open on the phone in his hand, that is through himself. Any other window he notices by small signs, or
not at all: then `told` names the line that tells him, and the check refuses a plot that hangs on a window nobody could notice.

`[[watch]]` is one window. `[[device]]` is a second device of the player's own: it stands on the same page, so a row there is no verdict.
"Last active" is the minute at which whoever holds a row last read or wrote, never the minute of somebody else's message. Where a line of the
script names a device and a minute, the check warns when the page would say another one.

| Block | Key | Meaning |
|---|---|---|
| `watch` | `id` | Its name for the studio, small letters with hyphens. The player never sees it. |
| `watch` | `reader` | Who reads along, a contact. |
| `watch` | `through` | Whose account or phone stands open, a contact of that conversation. |
| `watch` | `way` | `linked` a second device on the account, `granted` an app that was allowed to, `in-hand` he holds the phone itself. |
| `watch` | `over` | What he can read: conversations by id, `app:chat` for a whole app, `all` for everything. Never one he is in himself. |
| `watch` | `from` | The first line he reads. Leave it out if he read along before the story began. |
| `watch` | `until` | The first line he no longer reads. |
| `watch` | `given` | Open only while this holds, `-CUT` or `KEPT_LEFT`. |
| `watch` | `past` | `true` if he can scroll up to what was written before. |
| `watch` | `told` | The line by which the player can find out when the phone itself shows nothing. |
| `watch` | `name` | What the page of open devices calls it. Needed for a window through the player himself. |
| `watch` | `place` | Where that page says it is, or what the app may do. |
| `device` | `id` | Its name for the studio. |
| `device` | `name` | What the page calls it. |
| `device` | `place` | Where the page says it is. |
| `device` | `from` | The line at which it appears. |
| `device` | `until` | The line at which it is gone. |
| `device` | `given` | On the page only while this holds. |
| `device` | `by` | Who holds it, a contact. The page says it was last active when he last wrote anything. Left out, the page knows no minute for it, and the row stands out among the others. |
| `quote` | `at` | A line that repeats another one without quotation marks. |
| `quote` | `of` | The line it repeats. Left out, the words between quotation marks at `at` are nobody's, and nothing is asked. |

A line that is played in one branch only opens or shuts the window in that branch only. When a later answer could still change that branch,
the file is refused and `given` has to say it.

## Nobody quotes what he could not have read

Four or more words between quotation marks that stand in an earlier line are a quotation, if at least two of them are no everyday words
and no names. The words must have come to whoever says them: he wrote them, he was in that conversation then, he stood there when they were
said, a window was open, or somebody passed them on in a line of the script. Otherwise the check names both lines and the world in which it
cannot be: "not if CUT". A message under a note `# TICKS: one, then two` was only delivered: whoever sits in that conversation has its words
from the moment he comes online there, types or writes, not before. A scene that names nobody counts as heard by anybody. When the words came to him on a way the script does not
show, or are a saying, write `[[quote]]` with `at` alone.

## One message, two ways

A question with `tool = "channel"` asks only how the player says it. Each option names its way in `targets`: `thread(<id>)`, or
`contact(<id>)` for telling it to a face. The words are not written here. They are the first line the player writes in that thread because he
took this option, in the answer itself or in its branch, and they must be the same for every written way. Different words, no line, a single
way, an option without a way, a thread nobody can write in and a group the player has never seen are named. Whoever is told to the face counts as
standing in the first scene of that branch, even when it names nobody. Without `targets` the question stays a list of answers.

## Where is your account open

A question with `present = "tool"` and `tool = "devices"` is answered on the page of devices. The option that shuts a row is the button of that
row, and the one option that shuts nothing stands below the rows in your words. Write no `targets`. Every answer needs its place there: each
shuts exactly one device that has a name, and at most one shuts nothing. Otherwise, or in an app without that page, the same question stands on
a card with all its options. He can go back from the page without an answer. The question then waits at the top of the phone.

## The conversation through his eyes

The row `watch.seen` with the fields `rule` and `thread` opens it. A title makes that row out of a line of the script with an `[[eventPatterns]]`
entry in `title.toml`. Put a group `text` around the whole pattern, `'^(?<text>The (?<rule>laptop) … (?<thread>chat) …)$'`, or the row in the chat has no
words. After a block that is played in some worlds only, write the minute in front of the line (`* 00:04 · The laptop …`): without one it takes the
minute from before the block, and the chat puts "Yesterday" over it.

## Nobody is punished for a reader he could not have noticed

For every window that reads the message of such a question the player must have had a chance to notice it before he chose, in every world in
which it is open: his own message in the chat with the person whose second device it is (the tick turns), or a message that came in where the
window is on his own account (the badge is opened). Either counts only if the window still stands open when the next thing comes in that
chat, or when the question waits. Groups, texts, unsaved numbers, an app that may read and a phone in another hand show nothing: there `told`
names the line, and it has to stand on every road to the question. Otherwise the check warns.
