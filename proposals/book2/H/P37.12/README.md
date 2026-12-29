# Object text on resolved regions

Pass one resolved pin, its region IDs, its description and separate writer-supplied
lines to `ObjectText.bind`. This draft matches exact, nonblank substrings. A failed
entry rejects the whole binding. Report `warnMissingText` on the model and supply
the current held pin IDs to `forIndex` whenever rebuilding the index.

Run from the checkout root with LIB pointing to the existing compiler and test jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" proposals/book2/H/P37.12/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ObjectTextTest
```

Synthetic inputs only. Binding parsing, diagnostics, search integration, reader,
speech, citations and handwriting rendering remain open.
