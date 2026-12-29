# P35.23 · Recap for screen readers

Use one serial presenter per visit. Attach `Opening` to a P35.05 lock and pass all story clock samples through `advanceTo`. Read `announcements()` on entry and after updates. Queue the opening parts in order, then the polite arrival. Use the lexicon chip label to describe opening yesterday’s page. Supply the P15.19 banner and lock action labels for that exact notice. Avoid a second live announcement from the underlying widgets. Bind the current buttons as accessibility actions. Use `EpisodeOpening.screen` for the read-only page and notice transitions. Call `close()` before replacing the visit.

For a P35.15 return, supply the localized open-state labels and resolve only the saved heading. Read each `takeSpeech()` once. Pass its exact token back to `finish` on completion or cancellation. Only completion enables Continue. Route that explicit action through `perform`. Hand off to `playing` after the last step. Use a passive monotonic clock and call `suspendPlay` on exit. Cancel queued speech when retiring a visit.

The hub owns selection. Call `finished` only for a current P35.06 Done row validated by `TitleHistory.open`. Use `decisions` for the P35.13 sheet's visible rows in order, one list item per returned group. The JVM test compiles internal hub and phone types together. Production still needs an approved public text formatter or a local hub implementation. Keep the phone state internal.

## Reproduce

Use the sibling proposals in `proposals/book2/A` at 4541de3fb179e2e86484c1376abeb5a4351cd2db. From P35.23, point `LIB` at the existing Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" \
  ../P35.05/src/main/kotlin/studio/ui/phone/lock/EpisodeOpening.kt \
  ../P35.15/src/main/kotlin/studio/ui/phone/lock/MidEpisodeReturn.kt \
  ../P35.06/src/main/kotlin/studio/ui/hub/TitleHistory.kt \
  src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.ui.phone.MemoryA11yTest
```

## Open checks

Synthetic day two and fake speech callbacks only. The official mini check, P35.05, P35.13 and P15.19 integration, production hub boundary, Compose semantics and actual assistive technology behavior remain open. P25.25, Book 1 GO and approved immutable P26.01 still apply.
