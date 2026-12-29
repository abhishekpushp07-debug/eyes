# ADR-3067: A timeline the player lays himself

Date: 29 December 2026. Status: accepted for Phase 67.

## Context

A player holds messages, papers, clues and an operator's list of calls, each with a time. He should find the minutes nobody can account for, and the
two papers that cannot both be true, without being told that there is something to find. The old `clock` tool asks for a time on one paper and stays.

## Decisions

1. **One rule, in the model.** `gaps` and `clashes` in `:script:model` are the only place that knows what a silence is and when two places are too far apart.
   Compiler, engine, tool and hearing call them. A second copy would differ in the one minute that matters.
2. **The line is a projection and is never saved.** It is worked out from what is kept, what is revealed and the table of the episode. Only the kept things are
   in the save, so an update of the title can never leave an old line behind.
3. **The table belongs to one episode.** It holds only what the player can know there. A clue is the one source that travels to later episodes.
4. **The true minute is what the source shows plus the offset of its clock**, and the player turns the clock himself. A clock is known when the sentence that tells
   its error can be read, not before.
5. **A silence is named by both its ends.** We first asked for "at least half of what was marked lies inside", as for a time of day. That was wrong: a clock seven
   minutes fast turns twelve minutes into nineteen, and the player who missed the clock was told he was right.
6. **What he hands in must stand on his own line.** Otherwise it is refused before anything is written down. A true pair where a silence was asked for is a miss, so
   that the thread always answers his thumb.
7. **Time falls**, like a chat and like an operator's list. Ink where something vouches, bare where nothing does, two inks where two papers disagree. The
   screen never says "gap" or "clash", shows no counter and no red. The length appears only after his finger has asked.
8. **A phone is not the hand that held it.** Calls speak for the thread of a phone, never for a person.
9. **A number has a name only where the writer says that it is saved in that phone.** The names the compiler uses for speakers are not an address book.

## Consequences

- A title without the table has no tool, no control and no other bytes in its packs.
- Facts of one minute keep the order of the table, so "row four" of the printed line is the same row for everybody.
- A paper that is bound in one episode and opened by a clue of a later one cannot be kept there today. The compiler says so and names the way out.
- `clashes` names for each fact only the closest earlier one. Whoever asks about one pair gives the function that pair alone.
