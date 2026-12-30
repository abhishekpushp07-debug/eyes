# Paper from numbers: a hand, and what it pressed into the next page

`hand.py` writes a page of handwriting and the traits of that hand from one recipe, so the picture and the records cannot disagree.
It needs Python 3.13, numpy, Pillow and skia-python. It uses no font and no network, and two runs give the same bytes.

```sh
python3 tools/assets/paper/hand.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 tools/assets/paper/relief.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 tools/assets/paper/layers.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 -m unittest discover -s tools/assets/paper
```

| Part | What it holds |
| --- | --- |
| `letters.py` | The centre lines of two alphabets: one that joins its letters, one that does not |
| `p59.toml` | The hands as numbers (lean, tail, cross-stroke, dot, weight, pressure, spacing, wobble) and the notes they write |
| `<note>.webp` | The page, 1,200 px wide, at most 90 KB |
| `<note>.paper.toml` | The `[papers.<note>]` block for `e<n>.bind.toml`, to be copied as it stands: every trait with its name, what it looks like, its value and its places |

A new hand is a new `[hand.<name>]`. `like = "<name>"` takes another hand and changes only what stands beside it: that is a person who
writes as somebody else would, and the traits that were not changed stay equal by themselves. A letter that an alphabet lacks is named
in the error; draw it in `letters.py`. A line that runs off the sheet is refused too, with its number, its words and the millimetres that are
too much: break it, or give the hand a smaller `size`.

A picture has the name of the file in `files.toml` that shows it, because the block is written for that name. The tests hold every block against
the bindings of the fixture, which the compiler reads: whoever changes the form changes both.

The places are whole letters and not only the trait, because the player cuts the letter out and must recognise it. `value` holds the
numbers themselves. The compiler compares it and nobody ever reads it.

## A real page written by a person

A real scan takes the same road and needs no tool:

1. Scan at 300 dpi or more, flat light, no sharpening. Crop to the sheet, make it 1,200 px wide, save as WebP of at most 90 KB.
2. Choose three to five traits that a stranger can see at once. Give the same trait the same `id` on every note.
3. For each trait write down at least three places, in fractions of the page from its top left corner, each a whole letter.
4. `value` is any short word. Two notes of one person get the same word, two people different ones. `look` says what is seen, not whose it is.
5. Have somebody who does not know the answer tell the notes apart. If he cannot, the trait is not there.

Only people who have agreed to it write for a title, and never their own signature.

## What the page above left behind

`relief.py` takes a `[[pressed]]` sheet and presses each `[[pressed.dent]]` into it: words, a hand, and the sides from which a low lamp shows
them. It writes the sheet, `<sheet>-heights.webp` (512 px wide, kept bit for bit, at most 60 KB), three stills of at most 110 KB and the
`[papers.<sheet>.relief]` block. The stills are lit by `render/fx/.../relief/relief.agsl`, the very file the phone runs, so both roads agree.

In the height picture lighter stands higher, and only differences count. Red, green and blue are the heights that a lamp on the left, above and
on the right finds. Real grooves would show from every side a little; the channels make a side that is not named stay flat.

Every dent is measured in the finished stills: light and shadow in its place must be 1.6 times as lively as on the same sheet without this
dent from a named side, at most 1.2 times from any other. It is measured once more through the shader where a lamp begins to count as low
(`LampSpot`) and the dent can be touched: it must be seen there already, at more than 1.2 times. What else lies in its place does not count
for it. A dent that fails is refused with its id. If it hides, write larger, press harder (`weight`) or choose figures with curves: a
straight stroke that points at the lamp disappears, on real paper too.

A height picture of a real sheet is grey. It may be used as it is, and `sides` is then what the measurement finds.

## What lies in the paper

`layers.py` takes a `[[held]]` sheet and draws each `[[held.layer]]` as a picture of the same size: words in a hand, or a wheel as a paper mill
bends it out of wire. It writes the sheet, `<sheet>-<layer>.webp` (at most 30 KB) and one `[[papers.<sheet>.layers.layers]]` block for each.

Nothing of a layer is on the sheet itself. The phone lays it on while the lamp behind the page gets stronger, `from` where it is still hidden
to `clear`. A `watermark` and a `rubbed-out` line are thinner paper and let light through: light on black, laid on with screen. A
`second-ink` and the `back` hold light: dark on white, laid on with multiply. A picture of a real sheet takes the same road: photograph it once
from the front and once against a window, and keep only what the second one adds.

A layer may lie under another, but their places must not overlap, or a finger cannot say which one it means.
