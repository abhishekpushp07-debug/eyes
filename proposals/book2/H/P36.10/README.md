# Read-only region inspection

This isolated JVM draft dispatches after title selection. Pass the selected
title's resolved images, all question targets and an output stream to
`ArtRegions.run`. The arguments exclude the executable name.

- `studioc art regions pair` prints the image path on one line followed by
  its original block. Paste the block, including its parent header, into
  the editor. Keep the header when exporting so the compiler can identify
  the image.
- `studioc art regions --check exported.toml` reads the export as UTF-8.
  It lists each affected question, option and missing region for that asset.
  The artist pastes changes into the binding. Neither command writes files.

The compiler adapter must parse a single block, resolve its parent asset and
reject malformed input with IllegalArgumentException. Its validator receives
the resolved image with exact pixel dimensions and scan mode, plus the parsed
regions. Return an empty list on success or all blocking diagnostics, including
geometry errors. Scan lines may use empty IDs and carry their words as labels.
Exit codes are 0 for success, 1 for an input or validation failure and 2 for
usage. The check reports lost targets even when geometry also fails.

The tests use a synthetic four-band comparison, a parser double for its editor
subset and injected validation results. The real P06.18 command registration,
P36.09 compiler checks, binding syntax, scan mapping and mini title remain open.

## Reproduce

Use JDK 21 in the proposal checkout and set LIB to the existing Kotlin 2.5.0
embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" proposals/book2/H/P36.10/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.cli.ArtRegionsTest
```
