# Book 3 · words

Every word a player sees comes from here, in Hinglish, Hindi and English. Each phase owns one file,
`script/model/src/main/kotlin/studio/script/model/words/PnnWords.kt`. It exists and is listed. Edit only yours.
The reasons are in [ADR-3065B](../decisions/ADR-3065B-words-of-book3.md).

## Add a word

Two lines in your file, the name and the three forms in the order Hinglish, Hindi, English:

```kotlin
public const val DOOR: String = "field.raid.door"

DOOR to Line("{door} pe {name}", "{door} पर {name}", "{name} at the {door}"),
```

Show it: `host.lex.text(P65Words.DOOR, "name" to name, "door" to door)` in an app or a tool, `Studio.lexicon.text(...)` in a
composable. Never write the key by hand. A Compose test without a phone host wraps its content in
`CompositionLocalProvider(LocalStudioLexicon provides Words.of("hi-Latn"))`; without it the screen shows `<field.raid.door>`.

Check it: `tools/book3/g.sh :script:model:test --tests '*WordsTest'`. It wants all three forms, the same `{places}` in each, your
prefix, no key twice, Hindi in Devanagari, the other two not. A new word does not change the API dump or a pack.

One key goes without your prefix: `tool.miss.<tool>`, what the phone says after a wrong answer in that tool. The `missLine` of the
question wins over it, and without either the phone says `tool.miss.default`.

## How it should sound

- Hinglish as a young Indian types it to a friend: "Padh ke dekho", not "Kripya padhein". Short. The player is "tum" or nobody.
- Hindi the same voice in Devanagari, not office Hindi. Times, sums and counts keep the digits 0 to 9: they are evidence.
- Move the places where the sentence wants them. One and many are two keys: `.one` and the other with `{count}`.
- `checkGenericity` reads these files: a name or a tool of any title is refused. Take another word. Plain grammar
  ("se", "ke", "hai") passes here and nowhere else, not even in a test: `config/genericity/hinglish.txt` lists the 46 words.
- A word of a story, an answer or a clue does not belong here. It stays in the title.

## Which language

`locale` in `title.toml` decides: `hi-Latn` and `hi-Latn-IN` read Hinglish, `hi` reads Hindi, everything else English, which is
also the value of a title that says nothing. A title changes a single word in its own `lexicon.toml`, under the same key.
The engine (`World`, notices, previews) does not know these words. Give the phone the key and the values, and let it speak.

## Prefixes

| Phase | Crew | Prefix | For |
|---|---|---|---|
| 51 | S01 | `desk.` | The writer's desk: branch map, binding editor, fair-play marks |
| 52 | S02 | `phone.` | Phones in turn: leads, hand-overs, the keypad phone |
| 53 | S03 | `watch.` | Channels and watchers: who reads what |
| 54 | S04 | `video.` | Camera walls, two takes in step, the captured frame |
| 55 | S01 | `intake.` | A story moves in: folder, seal, questions for the writer |
| 56 | S04 | `opening.` | The first episode: opening film, skip, price page |
| 57 | S05 | `panel.` | The private panel: marked testers, "this lost me" |
| 58 | S06 | `photos.` | The gallery, picture facts, a seized phone |
| 59 | S07 | `paper.` | Paper as an object: light, tears, typing habits |
| 60 | S05 | `round.` | A round of testers: the tester build and its remarks |
| 61 | S03 | `knows.` | Ledgers: who knows, who touched, who watched |
| 62 | S08 | `sound.` | Audio instruments: layers, splices, the room |
| 63 | S09 | `social.` | Posts, stories, reels, live, message forms |
| 64 | S10 | `call.` | Calls, live rooms and every countdown |
| 65 | S11 | `field.` | Field kit: a stakeout, a tail, a raid |
| 66 | S06 | `walk.` | The harness that walks an episode through the real screens |
| 67 | S12 | `timeline.` | Call records, sightings, the gap, the chronology |
| 68 | S13 | `place.` | A 3D place the player can turn |
| 69 | S13 | `revisit.` | The second look that binds a beat again |
| 70 | S14 | `hearing.` | Hearing and interrogation: bench, exhibits, proof chains |
| 71 | S14 | `statement.` | Statement composer: confessions, speeches, typed answers |
| 72 | S15 | `case.` | Case file, recap, threads, suspicion |
| 73 | S15 | `ending.` | Endings, epilogues, credits, roads not taken |
| 74 | S12 | `season.` | Ending reach and open threads of a season |
| 75 | S11 | `whole.` | The content-complete gate |
