# P48.09 · Clip messages

Isolated Kotlin/JVM draft. Use JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars,
a fresh output directory and a second directory containing the technical reference at
5318a2bce38e7d2a08aaed51390d89613e977155. From the checkpoint root run

```sh
bash K/P48.09/run.sh lib build-tags /path/to/reference
```

In a checkout use proposals/book2/K in place of K. Keep these additions separate from
the originals with the same filename. The runner verifies four source hashes and builds
one disposable test module. It stages the new dispatch arms in MediaTags and MediaPreviews,
uses the Book 1 Lexicon, and strips serialization annotations from a copy of Body.
Doubles supply AST, diagnostics, identifiers, list copy, lexicon keys, logging and preview
record. No original file changes. Compiler and engine tests must split before integration.

- Use voice-style decimal digits and two seconds digits. P48.06 limits whole seconds
  to 1–90 here. Invalid forms retain Book 1 literal text and warning. Keep the original
  caption trimming and forward label. Mixed media needs a separate compiler decision.
- The proposed clip kind, glyph and media.video.duration key await review. Four synthetic
  calls exercise one visible preview formatter. Captions stay in chat. Preserve restricted
  pre-reveal notices. Real caller wiring, deletion and forwarding behavior remain open.
- F0 must assign and negotiate the minor shared with P48.13. Test numbers are illustrative.
  No change to PackFormat, EngineApi or serialized fields. The test checks the minor floor,
  without encoding packs. Six story-pack byte comparisons and reference-parser SIM stay open.

Preserve P48.01, P04.17, P05.11, P19.18, CAST-01, LOG_ROW, level 0 and 2D stills.
Keep P25.25, Book 1 GO, approved immutable P26.01, P26.25, independent P35 and P42 reviews,
P42.25 GO and P50 owner GO. No integration or acceptance.
