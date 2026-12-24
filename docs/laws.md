# PART 3: The twelve laws

Break one only with an ADR and the owner's yes.

1. **Titles are data, the engine is code.** No engine or UI module may contain a title's name, a character's name or a title's vocabulary. Checked by `checkGenericity`.
2. **The story engine is pure and deterministic.** Same pack and same inputs give the same world, on every device, forever. No clock, no file, no randomness except the seeded `Rng` in the world. Checked by `checkPurity` and the determinism tests.
3. **Level 0 always plays.** A script with no bindings must compile and be playable to its end.
4. **One writer.** Story state changes only by one intent at a time through `TitleSession`. The UI renders state and sends intents; it never mutates.
5. **Butter is a budget.** Every screen has frame, memory and recomposition budgets with tests. Animations touch only layer properties. Nothing allocates in a draw block.
6. **Small by default.** No dependency without an ADR. No Material, no bundled font, no bitmap icon. Every asset has a size limit the compiler enforces.
7. **Simplicity first.** Minimum code. Closed sets are sealed types with exhaustive `when`. Ids are value classes. No abstraction before its second use. Functions of at most 40 lines.
8. **Content never crashes the player.** Bad content is a diagnostic at compile time and a contained fault at run time. No exception crosses a public API for bad data.
9. **Spoilers never ship.** Builder notes, art briefs, the season map and clue labels never enter a pack or the APK. Checked by scan.
10. **The story text is the writer's.** Builders never edit scripts or anything under `builders/`. Code and bindings adapt.
11. **Proof before done.** A pocket is done when its checks have run and passed and the ledger row shows the numbers. Device checks are listed as pending, never faked.
12. **Stable seams.** Packs, saves, the engine API and the three plugin contracts are versioned. Changing them needs an ADR.
