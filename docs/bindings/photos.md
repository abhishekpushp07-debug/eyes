# Pictures and albums: `[[photo]]`, `[[album]]`

In `eNN.bind.toml`. A picture that arrives in a conversation is in the gallery already. Write a row when its file has something to say about
itself, when it lies in an album, or when nobody ever sent it.

A row counts only for its own episode, and so does a picture that somebody sends: the next evening its conversation keeps the words and not the
picture. If a later episode asks about it, write its row there again. The same holds for a picture that only a film, a post or a room shows:
what stands about it, `detail(gate, made)`, the player hands in from its page in the gallery or in a chat, and without a row it has none.
A film has that page in the gallery only: write its row when you ask what stands about it.

On several phones a picture lies where its row or its message puts it. A question about it is refused when the player holds another phone
at that line, and the compiler names both. Give each phone a row of its own, with `phone = "..."`, or ask where the picture lies.

The player opens them in the gallery, and the phone has one only when `title.toml` lists it. A list of apps that you write takes the place of the six that every phone has (chats, messages, files, ledger, evidence, recorder),
so write them all, in one line above the first `[` of `title.toml`. A draft warns of rows without a gallery and prints this line, a release stops:

```toml
apps = [{ id = "chat", kind = "chat", label = "Chats", dock = true }, { id = "messages", kind = "messages", label = "Messages" }, { id = "files", kind = "files", label = "Files" }, { id = "ledger", kind = "ledger", label = "Ledger" }, { id = "evidence", kind = "evidence", label = "Evidence" }, { id = "recorder", kind = "recorder", label = "Recorder" }, { id = "photos", kind = "photos", label = "Photos" }]
```

An app that the story never uses may go. A chat, a file or a kept paper whose app is not in the list is an error, in a draft too: nobody could open it.

```toml
[[album]]
id = "trips"
name = "Trips"
phone = "found"

[[photo]]
asset = "gate"
phone = "found"
album = "trips"
made = "9 May 2031, 10.00"
place = "North Gate"
edited = false
```

| Block | Key | What it means |
| --- | --- | --- |
| `photo` | `asset` | The picture, or the still of a clip under the same name. One file lies once on each phone. |
| `photo` | `phone` | The phone it lies on. Leave it out in a title that is one phone. |
| `photo` | `album` | The `id` of an album on the same phone. Left out: it lies only among all pictures. |
| `photo` | `kind` | `photo`, `screenshot` or `clip`. Left out: `photo`. |
| `photo` | `burst` | One word shared by all frames of one press of the shutter, two at least. |
| `photo` | `at` | The line that adds it, as in every binding. Left out: it was there before the episode, so a picture that somebody else sends needs it, and never a line above that message. |
| `photo` | `deleted` | When the owner threw it away. It then lies among the deleted ones until its days are over. When that is before the episode begins, nobody can see it and the compiler says so. |
| `photo` | `made` | When the shutter closed, by the file. Never later than a message that sends it. |
| `photo` | `device` | What took it, by the file. |
| `photo` | `place` | Where it was taken, by the file. |
| `photo` | `edited` | `true` or `false`, by the file. |
| `album` | `id` | Its name in this file. |
| `album` | `name` | What the player reads. |
| `album` | `phone` | As for a picture. |
| `photos` | `keepDays` | Once, at the top of the file: how many midnights a deleted picture stays. Left out: 30. |

Whatever the file does not say (`made`, `device`, `place`, `edited`) the player reads as "not recorded", and that is a clue too. These four
belong to the file, not to the row: two rows of one asset must agree. A copy that lost its facts on the way is another file with its own asset.
