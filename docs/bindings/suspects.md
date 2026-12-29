# The question of the night: `book/suspects.toml`

It closes every evening of a season but the last with one question: whom does he suspect? Without the file nothing
changes. Nothing is said to the choice, and no row of it stands in a conversation.

```toml
ask = "Whom do you suspect tonight?"
nobody = "Nobody yet"

[[suspect]]
contact = "tarn"
from = 'e1 message(floor, 08:42, "Not me.")'

[[suspect]]
contact = "sedge"
from = 'e2 message(unknown, 08:50, "You are looking")'
until = 'e4 message(unknown, 08:31, "My name is Sedge.")'
flag = "NAMED_SEDGE"
```

| table | key | meaning |
|---|---|---|
| `suspects` | `ask` | The question, in your words. |
| `suspects` | `nobody` | What he takes when he suspects nobody. It stands last. |
| `suspect` | `contact` | The person, by the id in `cast.toml`. |
| `suspect` | `from` | The moment from which he can be named: the line at which the player meets him, or `"flag KEPT-LEFT"`. |
| `suspect` | `until` | The moment from which he can no longer be named. |
| `suspect` | `name` | How he is called there. Without it a stranger is his number and everybody else his name in the cast. |
| `suspect` | `flag` | Set when he is named. The script can ask for it from the next evening on, and it stays. |

The question holds only those whom this player has met on his own road. Where two roads know different people, there are two questions, and
he comes by one. With fewer than two names it is not asked. Whom he knows has to hang on a flag or on a line that everybody passes, or the
compiler names the person and an example.
