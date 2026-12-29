# Phase 62 · the sound bench · report

**DRAFT, 29 December 2026, 10:15 UTC.** The phase is not finished. What has no number yet says "open".

## The exit gate, line by line

| Line | State | Proof |
| --- | --- | --- |
| 1. A background layer names a place, and a cut is found by a mark at most 500 ms from its true position | shown in the pure modules | `BenchAnswerTest`: 500 ms off is right, 520 ms off is a miss. `BenchTitleTest`: the title compiles without a finding |
| 2. Three layers and a stereo voice in step for ten minutes, drift 0 | shown in computation, **not heard** | one file, decoded once, one tape: the layers cannot drift apart (`BenchTapeTest`, `BenchPlayerTest`, 3000 random commands). The phone is open |
| 3. Every one of the six instruments solved with the sound off, and by the screen reader alone | open | `BenchWalkTest` (P62.24), `BenchA11yTest` (P62.22) |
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

Open (P62.24).

## What was changed because somebody else read it

| Found by the second reader | What the player would have met | Now |
| --- | --- | --- |
| The fog over a covered sound got thinner while the voice was being turned down | the answer could be seen before it could be heard | picture, ear and words follow one rule |
| A held finger let the strip run on | the line slid away from the place just found | a finger that rests lets go without a run |
| A leak of the voice in part of a recording passed the tool | words of the voice in the layer behind it | judged word by word |
| Knocks counted as a cut in the hum | a false trail nobody wrote | only the steady tone itself counts |
| A phone that cannot play five channels showed a dead key | nothing at all | the words come by themselves |
| At 200 % letters two times lay over each other | not readable | the beginning alone |
