# A broadcast

A broadcast runs in an app of `kind = "stream"`. The script tells it in ordinary lines, and one block says which of them the window shows.

```toml
[[stream]]
app = "beam"
open = 'event("23:10 · Beam · Ines is live")'
captions = ['event("Ines holds up a key")']
effects = [{ at = 'event("The lamp goes out")', show = "lights-down" }]
end = 'event("Beam · The broadcast has ended")'
```

| In | Key | What it means |
|---|---|---|
| `stream` | `app` | The id of the app in `title.toml`. |
| `stream` | `open` | The notice of the app, a line that begins with its name: `* 23:10 · Beam · Ines is live · 61,204 watching`. |
| `stream` | `captions` | Lines that tell what the picture shows. They appear as written, beat by beat. |
| `stream` | `effects` | Lines at which something happens to the picture. |
| `stream` | `end` | The last line of it. Left out, it ends with the next scene in another place or with the episode. |
| `stream.effects` | `at` | The line. |
| `stream.effects` | `show` | `lights-down`, `white-out` or `cut`. |

- What people write in the room are ordinary messages between `open` and `end`. They need no block.
- A scene in another place ends the broadcast. A caption or an effect below it never shows and is refused.
- The number of viewers comes from the script alone: a number in front of the word *watching* in the notice or a caption. Symbols become
  reactions when a caption quotes them after the word *chat*, as in `The chat fills with "🔑"`.
