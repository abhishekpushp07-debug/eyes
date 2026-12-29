# Pages written by hand, from numbers

`hand.py` writes a page of handwriting and the traits of that hand from one recipe, so the picture and the records cannot disagree.
It needs Python 3.13, numpy, Pillow and skia-python. It uses no font and no network, and two runs give the same bytes.

```sh
python3 tools/assets/paper/hand.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
python3 -m unittest discover -s tools/assets/paper
```

| Part | What it holds |
| --- | --- |
| `letters.py` | The centre lines of two alphabets: one that joins its letters, one that does not |
| `p59.toml` | The hands as numbers (lean, tail, cross-stroke, dot, weight, pressure, spacing, wobble) and the notes they write |
| `<note>.webp` | The page, 1,200 px wide, at most 90 KB |
| `<note>.paper.toml` | The `[[paper]]` block for the bindings: every trait with its name, what it looks like, its value and its places |

A new hand is a new `[hand.<name>]`. `like = "<name>"` takes another hand and changes only what stands beside it: that is a person who
writes as somebody else would, and the traits that were not changed stay equal by themselves. A letter that an alphabet lacks is named
in the error; draw it in `letters.py`.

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
