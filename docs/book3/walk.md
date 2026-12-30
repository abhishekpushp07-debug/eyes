# The walk

`tools/book3/walk.sh` plays a title on the real screens, answer by answer, and compares the story with the engine after each one. It is what a writer or a crew runs before
saying that an evening works.

```
tools/book3/walk.sh mini                      the whole season, every answer right
tools/book3/walk.sh mini 2                    evening 2, on the fewest roads that take everything it has
tools/book3/walk.sh mini 2 --roads wrong      every wrong answer once and then the right one
tools/book3/walk.sh mini --roads seed=7       answers drawn by lot; the same number is always the same evening
tools/book3/walk.sh mini 2 --roads journal=/tmp/run.jsonl    the answers of a run that the robot could not finish, then the right ones
tools/book3/walk.sh mini 2 --film             with a picture of every stop, in app/build/walk
```

Every walk leaves one page, `app/build/walk/page.html`: what was found, each road as a row of pictures (with `--film`), the minutes of three readers, and what nobody has made
yet. It opens without a network. It holds pictures of the story, so it stays on your computer.

What it does, in this order: it compiles the title, lets the robot play it 400 times in the engine, walks each road on the glass, and says what it saw. The last line counts what
is open. Exit 0 means: every road ended where the engine ends, the disc held the same evening at every answer, and no stop had a fault.

What the lines mean
- `ends as the engine does`: every answer was given by touch, and after each the screen stood at the same row with the same world.
- `STOPPED`: the first answer at which that was not so, and why. `lost.png` is the glass where the finger found nothing, `parting.png` where story and engine part. The `.txt` beside
  it lists what a finger could have touched.
- `found`: a stop that a player can pass, and that is still wrong: a button without a name, a target that is too small, words that are cut off, two answers that read the same, a
  word in a language that nobody chose. Named by its place, never with the text of the story.

On the way it also reads: each line that is told in a chat must stand there, once, in its order, on the side of whoever said it, in an ink that can be read. With `--roads wrong` it gives
one more wrong answer that no writer has named, where a hand can (a word, a proof, a code on his own phone), and the phone must say something to it.

What it does not show
- how it feels on a real phone, how it sounds, how long it takes, whether the story is any good.
- a wrong binding. The engine takes what the binding says. Only a time is compared with the words of its answer; a wrong proof, message or place is for the writer to see.
- pictures. None is loaded, each is a placeholder, and the place in a picture is marked by its spoken name, never by a finger on it.
- words that are cut off in large writing: a stop is examined in the usual size only.

An evening that is not the first begins from a save: the evenings before it are played by the engine with every answer right. A cover needs the number of an evening, because every
other evening of a season would otherwise begin somewhere else.

A question that nobody can answer yet is named with its kind: `docs/book3/hands.md` says how to bring a hand for it.
