# Places

A room the player walks around in, `[[place]]`, and a floor plan alone, `[[plan]]`. Every position comes out of the model
(`docs/places.md`); here the parts get their names, in the language of the game. `id` is the slug of the files in `assets/place`:
`<id>.json`, `<id>.glb` and the pictures. A place must have its stills; without the model every phone shows them.

Two words that sound alike: a place here is a room that hangs on a pin, and a spot is a thing in it. The location of a scene, with its background
picture and its sounds, is something else and belongs to the title (`places.toml`, Book 2); no row here names one.

```toml
[[place]]
id = "storeroom"
pin = "P05"
label = "The store room"
names = [
    { id = "square", label = "Clean square in the dust" },
    { id = "crate", label = "Crate", note = "Nailed shut" },
    { id = "ledger", label = "Book on a stool", opens = "pin(P06)" },
]
```

| Block | Key | What it means |
|---|---|---|
| `place` | `id` | The slug of the files that `tools/place` made. |
| `place` | `pin` | The pin that lets the player in. He gets it in this episode or before. |
| `place` | `label` | The name of the room, on the card and for the screen reader. |
| `place` | `names` | One row for every part the drawing holds: things, stands, points of the tape, doors, windows, areas. |
| `place.names` | `id` | The part as the model calls it. A slip of the pen is answered with the nearest name. |
| `place.names` | `label` | What the player reads and the screen reader says. |
| `place.names` | `opens` | What a touch on a thing opens: `pin(P06)` or `file(stock-list)`. It stays silent until the player has it. |
| `place.names` | `note` | Or a few words on a slip of paper. |
| `plan` | `id` | The slug of `assets/place/<id>.json`, a drawing without a model. |
| `plan` | `names` | As for a place. Nothing in a plan opens. |
| `plan.names` | `id` | The part as the drawing calls it. |
| `plan.names` | `label` | What the player reads and the screen reader says. |
| `plan.names` | `opens` | Not for a plan. |
| `plan.names` | `note` | Not for a plan. |

**As an answer.** A thing or a stand is `spot(storeroom, crate)`. A length is two points of the tape in any order,
`length(storeroom, hatch-a, hatch-b)`. One question asks for one of the three.

**In later episodes** the room stays open, as its pin does, and it is weighed only once. Write the block again when a question of a
later episode asks about it, or when something in it has changed.
