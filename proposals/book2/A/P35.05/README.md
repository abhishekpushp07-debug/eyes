# P35.05 · Episode opening

This isolated JVM proposal models the lock screen of one visit. Supply the formatted story date, the previous finished result for this profile, title and season, the two lexicon labels and the engine's first scheduled notice. Episode numbers are one-based. Keep a committed page key qualified by episode. Only the next episode may display that result. Hiding either recap element leaves the other independent.

Pass story time to `advanceTo` from the existing scheduler. It reports the first due notice once, even while the page is open. A late sample preserves the written timestamp. Bind actions to the displayed screen instance. Route `ReadOnlyPage` to the signed notebook page, then call `back` with that visit. The line leaves on opening the notice. Muted tone is a rendering instruction.

## Reproduce

From this directory with JDK 21 and `LIB` pointing to the local Kotlin 2.5.0 embeddable compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3, run the following.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.ui.phone.EpisodeOpeningTest
```

## Open checks

The synthetic tests exercise state, routing and simulated story time. P35.03, P15.02, P15.24 and P09.13 integration remains open. Confirm the real episode 3 and 4 inputs, read-only page binding, lock rendering and scheduler behavior in the application. Both with-chip and without-chip cases for `EpisodeOpeningShotsTest` are pending. Official JVM and SHOT checks remain unverified. Book 1 GO, P25.25 and P26.01 still apply.
