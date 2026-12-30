# Changed and deleted messages

People edit and delete what they wrote, in a feed and in any chat. In the script that is a system line below the message. The block says which
message it is about.

```toml
[[edit]]
at = 'event("21:58 · Ines changed it to")'
of = 'message(page, 21:40, "Last train")'

[[edit]]
at = 'event("22:01 · Ines changed it to")'
of = 'message(page, 21:40, "Last train")'
```

| In | Key | What it means |
|---|---|---|
| `edit` | `at` | The system line that tells of the change. One line changes one message. |
| `edit` | `of` | The message, further up under the same heading. A second change names the same message. |

- The words change where the message stands. Search and previews follow. A pin keeps the words it was made from.
- What the player kept he can lay on a table in the words he kept, also when the message is gone. Without a pin he has only the words of
  now, so an answer that needs the old ones needs a reason to keep them, or a second way.
- `This message was deleted` takes a message down. For new words, teach `title.toml` the wording once. The part called `text` is the new
  message, and `who` is its writer, for nobody else can change its words:

```toml
[[eventPatterns]]
kind = "msg.edited"
pattern = '^(?<who>.+) changed it to "(?<text>.+)"$'
```
