# P50.16 · Local playtest log

The synthetic beta recorder accepts completed time pairs from one monotonic clock in milliseconds and nonnegative numeric codes. Keep one writer per session. Use the trusted build variant when opening the recorder. Retire it on departure or profile switch. A reversed interval, negative input or 4097th event invalidates the session so a partial day cannot be exported as complete.

The log remains in memory until an explicit local export. Give `export` an existing private temporary directory. Each successful action creates one fresh UTF-8 text file. An empty, retired or invalid session creates none. Keep the directory private. Remove successful exports after use and check for remnants after failures. Failed deletion is best effort to preserve interruption. The file contains the log header and numeric rows. It contains no route or survey answers.

The six event kinds cover arrival delay, wait duration and early exit, hint step, expired clock, place and time away, and coached instrument. The provisional codes and row writer come from the adjacent P50.17 proposal. Its optional feedback path can use the detached snapshot without exporting a file. A trusted owner must pair the current snapshot with the current profile and save revision, issue a fresh revision on changes and obtain the separate feedback tick. Raw identifiers, timestamps, text and save bytes do not belong in these fields.

## Reproduce

Use JDK 21 and the existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set `LIB` to their absolute directory. Run from this proposal with the sibling P50.17 proposal available. The two independent Kotlin compilations use public hub declarations only.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" ../P50.17/src/main/kotlin -d build/hub.jar
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "build/hub.jar:$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:build/hub.jar:$CP" org.junit.runner.JUnitCore studio.app.PlaytestLogIITest
```

## Open checks

P25.20 at 5318a2bc uses the internal debug-only recorder in `app/src/debug/kotlin/studio/app/playtest/PlaytestLog.kt`. Its engine observations and string writer stay in debug. At that pin `app/build.gradle.kts` already includes `:ui:hub` only for the non-solo app. This isolated test adds no module dependency or change to production sources. Select a shared lower-level event representation before integration. Preserve the original dependency order with P50.16 before P50.17 and keep the solo variant independent of the hub.

P50.14, P25.20, P35.25 and P40.25 remain prerequisites. Bind real timing and event sources, validate numeric provenance and cap, test durable local recording and cleanup, verify variant packaging and measure the outbound gate. The six-page sheet, owner playtest, date and decision remain open. Keep all Book 1, P26.01, chapter and owner holds, CAST-01, LOG_ROW and 2D fallback. No signed beta, device, human or acceptance evidence.
