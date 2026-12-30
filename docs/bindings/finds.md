# How often a word stands in a long paper

A player can search a paper. The phone counts what it shows. If it holds only some pages of a long paper, `book/finds.toml` says how long the whole
paper is and how often a word stands in all of it. A paper that is shown whole needs no block.

```toml
[[paper]]
file = "harbour-report"
pages = 212
counts = { "north gate" = 9, "Ines Holm" = 0 }
```

| In | Key | What it means |
|---|---|---|
| `paper` | `file` | The id of a document in `files.toml`. One block for each. |
| `paper` | `pages` | How long the whole paper is, more pages than the phone shows. |
| `paper` | `counts` | Words and how often they stand in the whole paper. Never fewer than on the pages that are shown. |

- `0` is an answer: the phone then says that the words stand nowhere in the paper. It is refused if they stand on a page that is shown.
- One word has one number. `North Gate` and `north-gate` are the same word.
- Nobody can read the words out of the finished game. They are stored as a code that only fits whoever types the same word.
- For words without a number the phone says that it knows only the pages it holds. State every word a question asks about.
- Capitals, hyphens and the accents of Latin letters do not matter. The last word may go on, so `gate` also finds `gates`.
- In Hindi a vowel sign makes another word: पति does not find पिता. The dot below a letter and the way a nasal is written do not matter.
