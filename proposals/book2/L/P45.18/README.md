# P45.18 · Store price provenance

Run in Bash from the archive root with `KC` set to the local Kotlin distribution.

```sh
set -e
mkdir -p build/l2
p=proposals/book2/L
coroutines="$KC/lib/kotlinx-coroutines-core-jvm.jar"
"$KC/bin/kotlinc" -cp "$coroutines" "$p"/P45.0{3,4}/services/core/src/main \
  "$p"/P45.18/services/core/src -d build/l2/price.jar
java -cp "build/l2/price.jar:$coroutines:$KC/lib/kotlin-stdlib.jar" studio.services.core.PriceRuleTest
"$KC/bin/kotlinc" "$p"/P45.18/{build-logic,fixtures} -d build/l2/no-prices.jar
java -cp "build/l2/no-prices.jar:$KC/lib/kotlin-stdlib.jar" NoPricesTest "$p/P45.18"
```

Collect `Store.offerPrice(id)` afresh per offer or refresh. Null hides the price and disables Buy.
Cancel the previous collection and clear the display on dismissal or account change. No price is cached.

The scanner tests this draft's Kotlin and synthetic lexicon entries. It checks same-line currency signs
and JDK currency codes next to digits. It distinguishes the JDK checksum import and its Kotlin
constructor from quoted text. Its exact story-line allow-list starts empty. Gradle registration,
actual title, lexicon and source inputs, escaped text decoding, the positive and negative BUILD runs
and the offer UI remain open. P45.04 is a draft. P42.06 and all gates and holds stand. Unverified.
