# Paper fixtures

Three notes from a parcel office. `note-a` and `note-c` come from the same person, who leans the letters the other way in the second
one. `note-b` comes from somebody else. Beside each picture lies `<name>.paper.toml`, the block `[papers.<name>]` with the places of every
letter that shows a trait. It stands word for word in `e1.bind.toml`; the file itself never enters a pack. Of `slip` the story takes the
wheel and the note and lays them on its day list.

| Trait | a and b | a and c |
| --- | --- | --- |
| Tail of the g and the y | differs | agrees |
| Cross-stroke of the t | differs | agrees |
| Dot of the i | differs | agrees |
| Lean of the tall letters | differs | differs |

`pad` is a sheet from under the pad of the first person. The page above it is gone, but its number and its time are pressed into this one.
`pad-heights` is the height picture for the shader; `pad-left`, `pad-top` and `pad-right` are the same sheet with the lamp lying flat on that side.

| Dent | Left | Above | Right |
| --- | --- | --- | --- |
| No 3864 | shows | shows | shows |
| at 18:30 | shows | stays flat | shows |

`slip` is a receipt. `slip-wheel`, `slip-note` and `slip-line` lie in the paper and come through when a lamp behind it gets stronger.

| Layer | What it is | Can be made out from |
| --- | --- | --- |
| wheel | the watermark of the mill | 25 per cent |
| note | a line in another ink | 58 per cent |
| line | a line that was rubbed out | 80 per cent |

From the repository root:

```sh
python3 tools/assets/paper/hand.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 tools/assets/paper/relief.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 tools/assets/paper/layers.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
```
