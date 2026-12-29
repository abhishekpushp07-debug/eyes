# P35.11 · Decisions, as a view

Use the P35.07 checkpoint of the selected save. The selector accepts only a finished key from that snapshot. It returns a detached list of the four public fields. Journal order breaks clock ties. Only listed commit cards, replies and dialogs can appear. Never substitute spoken lines for displayed labels.

The engine must supply one immutable replay for the exact stored object and original displayed pack, vocabulary and route. Return null on failure. Follow P10.16 with the stored seed and prior carry, decode the entire compact record with ReplayCodes, check every input through Replayer and return the final P08.23 attempts. Take each input’s story clock from the preceding accepted state, including the initial state for the first input. Supply one clock slot per input. An absent clock is allowed only for an omitted event. Invalidate the observation on a selection, revision or content change.

Populate listed with zero-based P35.12 interaction indexes. Include a deadlines entry only for a positive deadline. Its nullable value is the configured automatic option index. The original Input.Timeout distinguishes a deadline from a tap even when both resolve the same option. Without an automatic option the closing state is TIMED_OUT. With one it is RESOLVED. Both show the provisional lexicon entry `decision.timeout`. A missing entry or inconsistent trace yields no partial view.

## Reproduce

From the repository root containing this proposal, use JDK 21 and set LIB to the absolute path of the existing Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Baseline sources matched `936da2bca01a27939bce3307b82ce7e832cd9b2a`.

```bash
bash proposals/book2/A/P35.11/check.sh
```

The scratch compilation uses complete kernel inputs, P35.03 and P35.07. It extracts declarations for replay, journal, selected inputs, attempts, key, result and enums, omitting serialization. Temporary stand-ins cover persistent lists, world, stats, carry and the two interaction constructors. No stand-in belongs in the product. The twelve synthetic tests include the selector return-type walk, lexicon timeout cases, journal order and stale or incomplete replay rejection.

The adapter must authenticate the original edition and the correspondence between compact codes, journal, clocks, prompts and labels. Counts, key identity and attempts alone cannot prove these. The actual decoder, replayer and packed bindings, shorthand context, real Episode 4 first-right route, integrated reflection and official JVM check remain open. Keep P25.25, Book 1 GO, approved immutable P26.01, Chapter I review, CAST-01 and 2D fallback.
