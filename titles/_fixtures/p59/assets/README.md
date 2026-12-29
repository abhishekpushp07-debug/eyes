# Paper fixtures

Three notes from a parcel office. `note-a` and `note-c` come from the same person, who leans the letters the other way in the second
one. `note-b` comes from somebody else. Beside each picture lies `<name>.paper.toml`, the block for the bindings, with the places of
every letter that shows a trait. It never enters a pack.

| Trait | a and b | a and c |
| --- | --- | --- |
| Tail of the g and the y | differs | agrees |
| Cross-stroke of the t | differs | agrees |
| Dot of the i | differs | agrees |
| Lean of the tall letters | differs | differs |

From the repository root:

```sh
python3 tools/assets/paper/hand.py tools/assets/paper/p59.toml titles/_fixtures/p59/assets
```
