# `[statements.<id>]`: a page he writes himself

A question with a form is not answered from a list. The player writes: a statement sentence by sentence, or a reply in single words. The
script does not change, and without the form the same question is asked as always. The form stands in `eNN.bind.toml`, one row to a line:

```toml
[statements.first]
at = "Write it down."
kind = "statement"
pen = true
paper = { id = "first", title = "Statement", by = "me", head = ["Taken at the desk"], foot = ["Read over and found right"] }
rules = [{ needs = "day", why = "A statement without a day is a letter. Which day was it?" }]
clauses = [
  { id = "tuesday", slot = "day", text = "On Tuesday I had the key.", says = ["day"] },
  { id = "monday", slot = "day", text = "On Monday I had the key.", says = ["day", "early"] },
  { id = "knew", text = "I knew the box was empty." },
]

[[choice]]
at = "Write it down."
resolve = "retry"
[[choice.option]]
at = "The officer pushes it back"
targets = ["clauses(bars(knew))"]
[[choice.option]]
at = "You sign"
targets = ["clauses()"]
```

| Block | Key | What it means |
| --- | --- | --- |
| `statements` | `at` | the start of the question |
| `statements` | `kind` | `"statement"`, a paper in lines, or `"reply"`, a message in single words |
| `statements` | `clauses` | what he can write, in the order of the paper; a statement has up to 12 places of 6 sentences, a reply up to 12 words |
| `statements` | `rules` | may be left out: what the paper itself wants before it can be signed |
| `statements` | `paper` | the printed form around his lines. A statement needs one, a reply has none |
| `statements` | `words` | may be left out: how many words a reply is asked for. He can send more, and nothing warns him. What the third word costs is an answer of the script: `clauses(least(3))` |
| `statements` | `pen` | may be left out: `true` when a line he takes back stays on the paper, struck out |
| `statements.clauses` | `id` | a name for it, in letters, digits and dashes |
| `statements.clauses` | `text` | the sentence, letter by letter as he reads it. In a reply one word |
| `statements.clauses` | `slot` | may be left out: sentences of one slot are one line of the paper, and only one of them can stand there |
| `statements.clauses` | `says` | may be left out: tags for rules, answers and quotations |
| `statements.clauses` | `retired` | may be left out: `true` when nobody can write it any more. It stays on every paper that has it |
| `statements.rules` | `needs` | a tag: one sentence that says it has to stand on the page |
| `statements.rules` | `bars` | a tag: no sentence that says it may stand there |
| `statements.rules` | `apart` | two tags, `["day", "never"]`: each may stand there, but not both. A rule has one of the three |
| `statements.rules` | `why` | what he reads when the page does not hold to it, in the words of whoever wants the paper |
| `statements.paper` | `id` | the name of the paper, for a quotation of a later episode. One evening has one paper of each name |
| `statements.paper` | `title` | its title in his files |
| `statements.paper` | `by` | who signs, an id of cast.toml |
| `statements.paper` | `head` | may be left out: printed lines above his |
| `statements.paper` | `foot` | may be left out: printed lines below his |

## What an answer asks for

| Write | It takes |
| --- | --- |
| `clauses(needs(knew))` | every page with this line. A name is a sentence, or a tag for all sentences that say it |
| `clauses(needs(tuesday, monday))` | one of the two |
| `clauses(needs(day), needs(knew))` | both |
| `clauses(needs(~knew))` | he wrote it and struck it out |
| `clauses(bars(knew), least(2), most(3))` | without this line, and with two or three that stand |
| `clauses(tuesday, knew)` | these lines and no others, in whatever order he wrote them |
| `clauses()` | everything that is left |

- The first answer that fits is his. One that pushes the page back (`[x]` with `resolve = "retry"`) lets the next one have it when the same fault comes
  again: so the officer can say something else the second time.
- Every page he could sign is tried when the title is compiled. A page nobody answers, an answer nobody gets and a rule nothing keeps are errors, and the
  message shows the shortest page it happens with. More than 4,096 pages are too many to try, and the message says which places cost most.
- What the paper refuses, he reads before he can sign, in `why`. What a person thinks of it is an answer of the script.
- The label of an answer is what he did ("You sign"), and he can read it. Never write there what was wrong with the page.
- Whoever plays without the form chooses such a label, and the paper in his files is the shortest page that fits. Do you want another one there, name its
  lines first: `targets = ["clauses(tuesday, knew)", "clauses(needs(day))"]`.
- A title is written in one language, `locale` in `title.toml`, so `words` is the limit of that language: two words of Hindi are not two of English.
- Somebody may have signed a sentence. Mend it by giving the new words a new `id` and the old row `retired = true`.
