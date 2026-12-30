# ADR-3051 · Room for Book 3 in packs and in the engine API

Accepted by the CTO on 29 December 2026 (`docs/book3/CONTRACT.md`, section 2).

## Context

Twenty-five phases add story data and queries at the same time. The engine had 90 public top-level types and a ceiling of 90.
A pack had one free envelope, `direction`, which a saved episode ignores.

## Decision

1. `EpisodePack.tables` and `TitlePack.tables` map a table name to one JSON object. Each phase owns its table names and publishes
   one typed reader, `StoryTable`, in `studio.script.model.story`. Empty tables leave no trace: old packs keep every byte.
2. A filled table is story. `StructureHash` covers its whole content, so a saved episode restarts when it changes.
   What only changes the picture stays in `direction`. Player-visible wording that may still be corrected belongs in a title table.
3. A pack that holds a table or one of the new targets says `formatMinor = 2`. A reader refuses a number above its own;
   whoever opens the file learns only that this build cannot read it. The major version stays 1. Packs are canonical, so a map
   inside a table comes back sorted by its keys: where order counts, a table uses a list.
   The numbers are given out: 2 is ours and includes the four reading forms of Book 2 (`Moment`, `Stretch`, `Phrase`, `Details`), 3 is reserved
   for text tables (P42.03), 4 for the body of a video message (P48.09). There is one calculation, `requiredMinor`; the second one in
   Book 2's `ReadingFormat.kt` is not joined, because it would refuse a pack that holds only tables (`StoryTableTest`).
   Words that a player marks are compared as they stand, on purpose against the fold of P26.05: it drops vowel signs, and पति would pass for पिता
   (`TargetWorldTest`).
4. The ceiling of public top-level engine types rises from 90 to 120: one public object for each phase, its results nested,
   everything else internal. The test that counts them stays.

## Consequences

An older player cannot open a pack that uses Book 3 data. It could not have played it either. Nobody edits `EpisodePack` or
`TitlePack` for a new phase again.

## Reversal

Remove the two fields and `STORY_MINOR`. Every pack without a table decodes unchanged; `StoryTableTest` and
`ArgumentTargetsTest` compare the bytes of old packs.
