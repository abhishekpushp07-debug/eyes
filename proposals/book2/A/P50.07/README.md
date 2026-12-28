# P50.07 spoiler scan proposal

This isolated JVM test uses synthetic decoded text. Supply an independent inventory for the beta bundle, every pack, every language and table, all documents, the collector schema and remaining tracked files. A target identifies a decoded record by surface and unique relative path. Missing, duplicate, extra or blank public records fail. Only tracked files strictly inside the caller's trusted private root are exempt. Shipped paths and text are always checked.

Supply four nonempty lists of literal builder notes, art notes, sidecar keys and builder filenames. Matching removes Unicode format characters before NFKC, uses invariant uppercase and collapses whitespace. Short markers count. The scan prints only the term count and result. An invalid source set reports zero and fails.

## Synthetic plan convention

Each line is one record. Treat every letter, mark or number sequence as a possible name. Compare contiguous word spans within each line against each of six separate episode streams. Count distinct minimal absent spans. For example, a four-word phrase can be private even if both three-word halves overlap and appear separately. Longer absent spans already contain a blocked span. This conservative rule can flag ordinary words. It assumes word boundaries and does not classify proper names.

## Reproduce

From this directory set LIB to the local Kotlin 2.5.0 embeddable compiler and runtime JAR directory with JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.script.cli.SpoilerScanIITest
```

## Still open

P50.07 remains unverified. Confirm the production definition of a name and distinctive phrase, trusted root and inventory. Connect approved extraction for every decoded record and source dictionary, including compiled resources and archive members. Retain P25.11 binary scanning and verify P50.06 and P36.03 separately. No actual beta output, private input, repository scan, signing, device, service or owner acceptance is covered.
