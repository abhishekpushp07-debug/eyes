# `book/needs.toml`: what nobody has built yet

You may leave this file out. A thing the studio cannot do yet, an answer inside a film for example, plays as plain text: the question with
its answers as a list. It never stops the story, and it never stops you. Only when a release is made does the studio name each of them with
the phase that brings it.

Write a row when you have decided something:

```toml
[[need]]
what = "an answer inside a film"
met = "later"                       # it waits for its phase

[[need]]
what = "an answer inside a film"
at = "e3 FILM · Which second"       # only this one
met = "text"                        # it stays plain text for good
```

| Block | Key | Meaning |
|---|---|---|
| `need` | `what` | The thing, copied from the first column of the page that `studioc needs` writes. Capitals do not matter. |
| `need` | `met` | `later`: it waits for its phase. `text`: it stays plain text for good, and no release asks again. `binding`: a block of the binding file says how it plays. |
| `need` | `at` | One line of the script, as in every file of `book/`. A row with it comes before a row without. Left out, the row speaks of every place. |

What the studio says when a row is wrong. It is never more than a warning, so you can play all the same:

- Two rows say how the same thing is met. The second is named, with the line of the first.
- `later` or `text` stands here while a binding file says already how the thing plays. Take one of the two out.
- `binding` stands here and there is no binding. The line of the script that lacks it is named.
- `later` stands here and the phase has come. Write the binding, or `text` if you like it as it is.
- The story asks for nothing of this name, or not at this line. The nearest name is shown.

A question may be bound before its phase has come. Its answers are then open as a list from the start, because no hand can use the tool yet.
