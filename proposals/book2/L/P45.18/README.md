# P45.18 · Store price provenance

Run in Bash from the archive root on JDK 21 with JARS pointing to the existing Kotlin 2.5.0
and coroutines 1.11.0 jars.

```sh
set -e
mkdir -p build/l2
p=proposals/book2/L
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" "$p"/P45.0{3,4}/services/core/src/main \
  "$p"/P45.18/{services/core/src,build-logic,fixtures} -d build/l2/price.jar
java -cp "build/l2/price.jar:$cp" NoPricesTest "$p/P45.18"
java -cp "build/l2/price.jar:$cp" studio.services.core.PriceRuleTest
```

Collect `Store.offerPrice(id)` afresh per offer or refresh. Null hides the price and disables Buy.
Cancel the previous collection and clear the display on dismissal or account change. No price is cached.

The scanner checks this draft's Kotlin and synthetic lexicon entries for same-line currency signs
and JDK currency codes beside digits. It checks original lines and a second reading with one pass
over Unicode escapes (`\u` plus four hex digits or `\U` plus eight) and escaped tabs. Doubled
backslashes protect literal escapes. The scanner conservatively includes comments and raw strings.
It preserves source line numbers, distinguishes the JDK checksum import and constructor from
quoted text and starts with an empty story-line allow-list.

Keep language validation separate. This check does not evaluate expressions, joined lines or
other escape formats. Gradle registration, actual title, lexicon and source inputs, positive and
negative BUILD runs and the offer UI remain open. P45.04 is a draft. P42.06 and all gates and
holds stand. Unverified.
