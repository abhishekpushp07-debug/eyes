# P50.17 · Beta feedback

This proposal models one visit to the beta hub. Derive the beta flag from trusted build configuration. A non-beta build gets no entry. The beta entry supplies a one-line disclosure, ten provisional questions with Yes, No or Skip answers and an independent checkbox. No free text, names, timestamps or serialized saves enter this model.

Use a single UI writer. Open a fresh entry for each visit. Use a new opaque `Revision` for each profile, save revision and log snapshot. Only an explicit tick selects that revision. Untick on any change and call `retire()` on departure, profile switch or replacement of the screen. Retirement is permanent.

Pass a local reader to `preview`. It must supply a consistent, detached snapshot for the current revision, or null on failure. The model never calls it without the tick. A failed read requires a new tick. Local I/O and permission failures return no preview. Cancellation and unexpected exceptions propagate. Display the complete preview. On a separate user action pass that exact object and the current revision to `confirm`. Only a successful confirmation returns the frozen text once. The future platform adapter should write those bytes as UTF-8 in `feedback.txt` and offer that single file through the system share sheet.

The optional log uses numeric rows. Codes 1 to 6 mean arrival delay in ms, wait in ms plus ended-early bit, hint step, expired clock, place plus time away in ms, and coached instrument. The route preserves each number in order, including zero and repeats. Both lists provisionally allow 0 to 4096 rows each. Unknown data must fail at the source. Use trusted nonnegative codes and elapsed times only. A numeric field alone cannot establish provenance or exclude identifiers.

## Reproduce

Use JDK 21 from this folder. Set `LIB` to the absolute directory containing the existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.ui.hub.BetaFeedbackTest
```

## Open checks

These tests use synthetic inputs only. P50.16 and P46.02 remain prerequisites. The checkbox does not read or change app-wide consent. No outbound service is connected. Verify the actual zero-send count with the outbound gate. Integrate the variant switch, approved copy, UI, lifecycle, current revision source, reviewed log and route projection, file handling and system chooser separately. The local result cannot prove what the tester saw or sent. Keep Book 1, P26.01, chapter and owner holds, CAST-01 and 2D fallback. No acceptance or release claim.
