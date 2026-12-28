# Decision replay for an internal mini export

P35.14 is an isolated support-tool draft. The report checks an independently supplied ledger against a synthetic pack, replays the recorded inputs in order and verifies the end of each completed episode before returning output. It distinguishes expired choices, manual answers and explicit zero. SaveRoute accepts an opted-in internal fixture and writes to an interactive console.

The thirteen JVM checks include repeated blocks, conflicting editions, malformed exports, meter overflow and invalid branch graphs. The test exercises the mini format. The real export decoder, production packs, CLI dispatch and verification of class exclusion from the release build remain open. Keep both classes outside the shipped app.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P35.14/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.query.RouteReportTest
```
