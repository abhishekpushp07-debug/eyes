# Phase 62 · the sound bench · report

**DRAFT, 30 December 2026.** The phase is not finished, see `resume/s08.md`. What has no number yet says "open".

## The exit gate, line by line

| Line | State | Proof |
| --- | --- | --- |
| 1. A background layer names a place, and a cut is found by a mark at most 500 ms from its true position | shown in the pure modules | `BenchAnswerTest`: 500 ms off is right, 520 ms off is a miss. `BenchTitleTest`: the title compiles without a finding |
| 2. Three layers and a stereo voice in step for ten minutes, drift 0 | shown in computation, **not heard** | one file, decoded once, one tape: the layers cannot drift apart (`BenchTapeTest`, `BenchPlayerTest`, 3000 random commands). The phone is open |
| 3. Every one of the six instruments solved with the sound off, and by the screen reader alone | shown on this computer | `BenchWalkTest` plays all six questions in the real app to the end of the episode four times: with sound, with the phone muted, with closed eyes, and with the files of the bench gone (P62.24). A swipe of the reader stops wherever the words change, so nothing between two seconds is missed (`BenchA11yTest`, three languages, P62.22) |
| 4. The robot plays the fixture on every road, 0 stuck | shown | `BenchTitleTest`: 400 runs end, with and without the bindings; `BenchAnswersTest`: all four forms by answer and by the list |
| 5. The strip moves without a dropped frame and without an allocation | half | 0 bytes in 200 draws (`BenchBudgetTest`, P62.23). Dropped frames only on a phone |

The numbers of size and speed stand in `phase-62-numbers.md`.

## What waits for a phone

- The order of the five channels as a phone's decoder gives them. We read it in the standard; nobody has seen it.
- Ten minutes on the weakest phone: whether the sound ever runs dry, and whether finger to ear stays under 120 ms. The buffer alone is 80 to 120 ms.
- Dropped frames while dragging; opening in under 300 ms.
- The moment in which a playing note hands over to its layers, and back.
- Every sound. **No human and no machine with ears has listened to anything of this phase.**

## What waits for real recordings

- The fixtures are synthesised (`tools/assets/soundscape.py`). A real note must be recorded or cut in layers: voice, room and what is behind it as files of their own.
  `soundprint.py` refuses layers in which the voice leaks and says at which second. What it still lets through stands in the ledger row of P62.05.
- A break in the hum is found by the tool only where the room has a steady tone. In a room without one the writer names the cut by hand.

## The player's walk

A player who knew nothing went through the whole app. The questions can all be answered on every road, and the words alone carry all six. What went well: "Something behind
the voice" made him pull the voice down at once, and two rooms that differ explain themselves at the line where they meet. What he stumbled over, and what became of it:

The right column has run on Android on this computer: all 173 bench tests and the walk through the whole app, 0 failed (e2e84baeb). No phone.

| He met | Now |
| --- | --- |
| The open page did not show its question. Our own pictures hid it, because they drew the bar by hand | the page draws the bar itself; the walk asserts it on every bench |
| After a wrong answer: "No matches found." | "Not this one. Try another." The phone looks for a word of the tool before its own; the walk asserts it |
| Whoever goes by the words stops 0.5 s too late, and half a second is the whole tolerance | a stop means the place where the newest words began, for players who get no sound |
| The reader steps by whole seconds, so what lasts 0.6 s is never said | a swipe stops where the words change, and "next sound" goes from one to the next; the walk with closed eyes finds the cut without feeling for it |
| Known hours lay on every question, the brightest thing on the page | below the faders where no hour is asked |
| Nothing said that the head and the three plates can be moved | the voice plate goes a little down and back once, and the ear hears it; a word stands beside the head until he has turned it. With reduced motion or a reader it is a sentence |
| A fader was still down from two questions ago, and the bell was gone with it | a new question begins with the whole recording; place and pin stay. One key puts it back at any time |
| Without the files there was no picture, no key and no word why | "The recording cannot be played here. The words tell what is in it." |


## What was changed because somebody else read it

| Found by the second reader | What the player would have met | Now |
| --- | --- | --- |
| One fog lay over all layers, whatever the ear made of each | the answer could be seen before it could be heard | picture, ear and words follow one rule |
| A held finger let the strip run on | the line slid away from the place just found | a finger that rests lets go without a run |
| A leak of the voice in part of a recording passed the tool | words of the voice in the layer behind it | judged word by word |
| Knocks counted as a cut in the hum | a false trail nobody wrote | only the steady tone itself counts |
| A phone that cannot play five channels showed a dead key | nothing at all | the words come by themselves |
| At 200 % letters two times lay over each other | not readable | the beginning alone |
| A pulled plug left the bench running in silence without a word (AUDIT-3) | "there is nothing behind the voice" | a line says why, and the words come |
| Two rooms opened with one half empty (AUDIT-3) | two hums that do not touch, the idea of the page lost | they meet at a quiet place of their own |
| A pause of a quarter of a second gave its sound to the ear and ten milliseconds to the eye (AUDIT-3) | only a listener gets the gift | the words stay until they are read |
| Pulling the voice down after a sound had passed told its words (AUDIT-3) | an answer nobody had heard | what was hidden as it passed stays hidden |
