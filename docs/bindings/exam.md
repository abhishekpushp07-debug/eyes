# Somebody else's phone: `[[exam]]`

In `eNN.bind.toml`. From the line that hands the phone to the player until the line that hands it on, he may look at everything and
change nothing. The phone itself stands in `book/phones.toml`.

```toml
[[exam]]
phone = "found"
minutes = 40
cost = { chat = 3, paper = 2, picture = 1 }
note = "Bag 4, desk by the window"
custodian = "nell"
```

| Block | Key | What it means |
| --- | --- | --- |
| `exam` | `phone` | The `id` of the phone. One row for each phone. |
| `exam` | `minutes` | Story minutes for looks and wrong codes together, 1 to 1440. Left out: no limit. |
| `exam` | `cost` | What the first look at a thing takes. Looking again is free. |
| `exam.cost` | `chat` | Minutes for a conversation. Left out: 3. |
| `exam.cost` | `paper` | Minutes for a document, a log or an old conversation. Left out: 2. |
| `exam.cost` | `picture` | Minutes for a picture or a clip. Left out: 1. |
| `exam` | `note` | One line, written on the bag. The player reads it. |
| `exam` | `custodian` | Who answers for the phone. The player reads the name beside the minutes. |
| `exam` | `previews` | `false`: the lock screen says who wrote and how often, not what. Left out: `true`. |

While the phone is examined:

- No question may be a `reply` or an `action`, and the player sends no message. Ask with a card, a proof or a tool.
- A message that comes now rings and lies there as a notice. The story never waits until he opens it, because that costs minutes. A question stands over every page and in no chat.
- With `minutes`, each question that the story waits for has one option with `onTimeout = true`. It is played when the time is over, or when the player picks it and gives up, and needs
  no `deadline`. Write there what happens when the phone is taken away.
- `minutes` is at least twice what the right answers need, clues for a second lock included. Whoever knows the way must still have time for
  as many looks that lead nowhere.
