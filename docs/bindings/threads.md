# Promises: `book/threads.toml`

Whatever somebody says will come. The case file shows him what is still open on his road, in the words in which it was said.

```toml
[[thread]]
id = "list"
made = 'e1 message(tarn, 08:50, "I will send you")'
kept = ['e2 message(tarn, 08:31, "Here is the list")']
words = "I will send you the list of keys tomorrow."
```

| table | key | meaning |
|---|---|---|
| `thread` | `id` | A name of its own. The player never sees it. |
| `thread` | `made` | The line that makes the promise, with its episode in front, or `"flag KEY"` when one of his own replies makes it. |
| `thread` | `kept` | The lines that keep it, or `"flag KEY"`. Several when the roads differ. Left out, it stays open on every road. |
| `thread` | `words` | What he is shown: a quote from the episode in which the promise is made. Without it the thread is yours alone and never reaches the phone. He must have read the quote on every road that makes the promise: a line that always comes before it, the line itself, the answer that makes it, or the reply to this answer. |

The case file is an app that lies on his phone only when `title.toml` lists it: `[[apps]]` with `id = "casefile"`, `kind = "casefile"`
and `label = "Case file"`, the name under its icon. A list of apps that you write takes the place of the six that every phone has (chats, messages, files, ledger, evidence, recorder), so
write down all that the story uses: the line to copy stands in [photos.md](photos.md).

`studio threads <title>` writes `build/reports/threads/<title>.md`: for every promise where it is made and kept, on which roads it stays
open, and whether some road keeps it twice or before it was made. The words of a promise stand in the pack of the evening in which it is
made, and no evening knows how a later one keeps it.
