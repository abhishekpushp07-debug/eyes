# Clip binding draft

A `[[clip]]` ties one resolved message, file or pin to an asset and poster. The proposed
fields below use synthetic identifiers. Record the capture metadata with the binding.
An explicit `spoken = false` permits no speech rows. Keep rows for sounds that matter.

```toml
[[clip]]
id = "c"
anchor = "message"
at = "m"
asset = "a"
poster = "p"
capture = { made = "t0", sent = "t1", device = "d" }
spoken = true

[[clip.regions]]
id = "x"
shape = "rect"
samples = [
  { frame = 0, coords = [0.1, 0.1, 0.15, 0.2] },
  { frame = 24, coords = [0.3, 0.1, 0.15, 0.2] }
]
```

Each region uses two or more rising, zero-based frames. Use normalized x, y, width,
height for a rectangle. For a polygon supply at least three x, y pairs, with the same
vertices in the same order at each instant. Use `altLabel` for its accessible label.
Corresponding coordinates move linearly between samples. Both endpoints are visible.

Writer files use one row per line with tab separators and whole milliseconds from zero.
Use strictly increasing starts inside the clip, independently in each file.

| File | Columns |
| --- | --- |
| `clips/<id>.words.txt` | start, speaker id, exact speech |
| same file for a sound | start, sound description in square brackets |
| `clips/<id>.seen.txt` | start, visual description |

Each row receives a text key. Missing writing stays on the writer's list. Never generate
replacement text from metadata or from a builder note.
