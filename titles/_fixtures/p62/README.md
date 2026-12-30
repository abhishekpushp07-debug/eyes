# Fixture title of Phase 62

One episode for the sound bench: a question for each form, one for a cut, and a last one without a bench that asks for a name. Una's ladder
was on her porch at four and gone at half past. Three people sent her a voice note, she says of each whose it is, and one of the three was
not where they say:

| Note | Who speaks | Where they say they are | Where they are |
| --- | --- | --- | --- |
| `porch` | Tilda | on Una's porch | there: the slow train goes past it and nowhere near the mill |
| `stair` | Jory | on the stairs of the old mill | on Una's porch: the same room as `porch`, begun at 16.11, and a piece is cut out |
| `attic` | Hobb and his sister | under the roof | there: another room, and the kettle hisses |

So the last question can be answered by whoever heard or read the first five. `[ok] Jory` sets the flag `JORY`. Whoever names somebody else reads
why it was not that one, and Una's last line is another. That question can be answered once, because it carries a flag. The names stand in no
mark: a mark that holds an answer is refused.

Nothing in it was recorded. `sound/*.toml` are the scores, `tools/assets/soundscape.py` computes the layers from them and
`tools/assets/soundprint.py` puts them together and measures them. After a change of a score, from the root of the repository:

```sh
cd titles/_fixtures/p62 && T=../../../tools/assets B=assets/audio/bench/e1 && mkdir -p build $B
for name in porch stair attic; do python3 $T/soundscape.py sound/$name.toml --out build; done
print() { python3 $T/soundprint.py build/$1.voice.wav build/$1.room.wav build/$1.behind.wav --out $B/$1 "${@:2}"; }
print porch && print attic && print stair --cut 6.4 --same-room $B/porch-layers.ogg && rm -r build
```

`soundscape.py` prints from which second to which each sound lies. Those numbers stand in `seasons/s1/e1.bind.toml`.
