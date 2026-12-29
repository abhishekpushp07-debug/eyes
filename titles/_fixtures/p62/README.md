# Fixture title of Phase 62

One episode for the sound bench: a question for each form, one for a cut, one without a bench. Nothing in it was recorded. `sound/*.toml`
are the scores, `tools/assets/soundscape.py` computes the layers from them and `tools/assets/soundprint.py` puts them together and measures them.
After a change of a score, from the root of the repository:

```sh
cd titles/_fixtures/p62 && T=../../../tools/assets B=assets/audio/bench/e1 && mkdir -p build $B
for name in porch stair attic; do python3 $T/soundscape.py sound/$name.toml --out build; done
print() { python3 $T/soundprint.py build/$1.voice.wav build/$1.room.wav build/$1.behind.wav --out $B/$1 "${@:2}"; }
print porch && print attic && print stair --cut 6.4 --same-room $B/porch-layers.ogg && rm -r build
```

`soundscape.py` prints from which second to which each sound lies. Those numbers stand in `seasons/s1/e1.bind.toml`.
