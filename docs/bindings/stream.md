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
| `stream` | `counts` | Numbers and symbols that you state yourself, see below. |
| `stream` | `clip` | The film of the broadcast, its file name without folder and ending. It runs against the clock of the stretch, and nobody can stop it. Left out, the captions tell what happens. |
| `stream` | `id` | A name for it. Nothing asks for it yet, so you may leave it out. |
| `stream.effects` | `at` | The line. |
| `stream.effects` | `show` | `lights-down`, `white-out` or `cut`. |
| `stream.counts` | `at` | The line that says how many watch or what the chat throws in. |
| `stream.counts` | `beat` | Which part of that line, counted from 1. A dot ` · ` begins a new part. Left out, the first. |
| `stream.counts` | `viewers` | So many watch from this part on. |
| `stream.counts` | `reactions` | These symbols rise beside the picture while the line is on. |

- What people write in the room are ordinary messages between `open` and `end`. They need no block.
- A scene in another place ends the broadcast. A caption or an effect below it never shows and is refused.
- The number of viewers comes from the script alone: a number in front of the word *watching* in the notice or a caption, as in
  *61,204 watching* or *61,204 people watching*. A title with `locale = "hi-Latn"` may say *dekh rahe hain* as well, one with `locale = "hi"`
  *देख रहे हैं*, with the digits of either script. Symbols become reactions when a caption quotes them after the word *chat* or *चैट*, as in
  `The chat fills with "🔑"`. The compiler counts once, part by part, so the numbers stay when somebody plays the story in another language.
- Your story says it in other words? Give the phone your words in `lexicon.toml`, and they count too:
  `"social.stream.watching.count" = "{count} schauen zu"` and `"social.stream.watching.one" = "1 schaut zu"`.
- Or count yourself. For the line `* Ines hält einen Schlüssel hoch · 70.000 schauen zu` write
  `counts = [{ at = 'event("Ines hält einen Schlüssel")', beat = 2, viewers = 70000 }]`. A line that stands in `counts` is not read for
  numbers, so this also mends a line that was counted wrongly. A part that the line does not have is refused.
- When a part of a line begins with a number and nobody is counted in the whole broadcast, `validate` says so.
- The phone writes a long number like `1,234,567`, in Hindi and Hinglish like `12,34,567`. Yours is `"social.number" = "1.234.567"`: write this
  one number as your language does.
