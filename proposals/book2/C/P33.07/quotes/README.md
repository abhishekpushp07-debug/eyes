# P33.07 · Reaction quote boundaries

Use the 17 technical inputs listed in `../technical.sha256` at
`5318a2bce38e7d2a08aaed51390d89613e977155`. The quote rule follows
[Split.outsideQuotes](https://github.com/abhishekpushp07-debug/eyes/blob/5318a2bce38e7d2a08aaed51390d89613e977155/kernel/src/main/kotlin/studio/kernel/Split.kt),
used by [Narration.read](https://github.com/abhishekpushp07-debug/eyes/blob/5318a2bce38e7d2a08aaed51390d89613e977155/script/compiler/src/main/kotlin/studio/script/compiler/sem/Narration.kt).
Each straight double quote toggles the state, even after a backslash.

Bind a synthetic app notice followed by a narration caption containing
`"chat "★" other"`. The star sits between two quoted phrases. The previous
matcher read the closing and opening quotes as a pair and emitted Reaction.
It could also hide the next reaction or reject it as a duplicate. Consume
other quoted phrases whole. A genuine pair after prose still yields its
original symbols and beat. Two real reactions on one item still fail.

From this directory run the parent host preparation, standalone test and
four JUnit tests with Java 21, Python 3, GNU patch and an isolated directory
containing Kotlin 2.5.0 embeddable and its dependencies, Kotlin test,
test-junit, JUnit 4.13.2 and Hamcrest Core 1.3.

```sh
bash check.sh "$TECH" "$LIB"
```

For the failing case, run in a disposable copy with only `../StreamBinding.kt`
restored from C commit `5899589bc49fdbfdabe415fa36eb20572e2b9105`.
Three of the four JUnit cases fail. The standalone test passes both versions.
This checks synthetic resolved ops. Authored anchors, production grammar,
pack integration and the episode acceptance checks remain open.
