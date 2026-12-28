# P46.04 · Closed event vocabulary

Isolated proposal for :services:core. Compile from the package root with a Kotlin JVM compiler and JDK.
The fixtures are test inputs only. Bind Skill to the P40.02 production enum and TitleId to a closed,
JSON-safe enum of IDs generated from the build before integration. The real registry is unavailable here.
One-based question ordinals, zero-based option ordinals (legacy negative skips rejected), three comfort settings and integer bounds are provisional pending that review.
The decoder accepts only the encoder's canonical JSON. The deterministic test checks five variants,
10,000 round trips with independent token checks, a forbidden scratch String field and nine malformed forms.

```sh
p=proposals/book2/L/P46.04
mkdir -p build/l3
kotlinc "$p"/fixtures/*.kt "$p"/services/core/src/main/kotlin "$p"/services/core/src/test/kotlin -d build/l3/04.jar
kotlin -cp build/l3/04.jar studio.services.core.EventTest
```

P46.01, P40.02 and upstream holds remain open. This does not verify a production build or authorize collection.
