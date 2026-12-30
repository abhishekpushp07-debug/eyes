# `[quotes.<id>]`: his own sentence, read out to him

Under a line of the script stands a sentence that he signed himself, word for word as it stood there, with the title of the paper. If he struck it out, it is
shown struck out. If he never wrote it, nothing stands there, and nothing is made up for him. The table stands in `eNN.bind.toml` of the evening on which he is
read to:

```toml
[quotes.page-one]
at = 'message(kit, "Page one.")'
paper = "first"
says = "knew"
```

| Block | Key | What it means |
| --- | --- | --- |
| `quotes` | `at` | the line under which it stands: a message, or a line of the room. Not a question |
| `quotes` | `paper` | the `id` in the `paper` of a `[statements.<id>]`, of this evening or an earlier one |
| `quotes` | `says` | the tag of the sentence, from its `says`. Of several the first that stands is shown |

- The line has to make sense alone as well: `Kit: "Page one."` does, `Kit: "And I quote:"` does not. Else put it under an `% IF` that only the right
  answers set, `clauses(needs(knew))` with a flag.
- One season has one paper of the name you quote.

## What is refused

| You read | You do |
| --- | --- |
| nobody says this | name a message or a line of the room |
| another quotation stands under this line already | two quotations need two lines |
| no statement of this season has this paper | write the `id` as it stands in `paper` |
| several papers of this season have this name | give each its own id |
| it is a speech | quote a statement: only its sentences have tags |
| he signs this paper later | move the quotation behind the signature |
| no sentence of the paper says this | write a tag that stands in `says` of one of its sentences |

Two things are only warnings:

| You read | You do |
| --- | --- |
| his paper does not say this on every road | the message shows the shortest road, and the shortest page he can sign there. Put the line under an `% IF`, or leave it |
| nell reads out the paper and cannot have seen it | whoever was in the room or in the conversation when he signed has seen it, and whoever reads along there. Let her be there. If she was shown it later, say so in `book/ledger.toml`: a `[[fact]]` with the id of the paper, and in its `told` the line in which she gets it |
