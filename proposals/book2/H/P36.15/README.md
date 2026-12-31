# Photos that may need a document binding

Call `TextInImages.check` for each resolved use with the decoded brief and pin
description. A file alias to a photo remains a photo
even when a valid scan uses that image. Require a successful grant and scan for
the same document, alias and pin. A late grant must keep its own binding error.
Attach the finding to that binding in build output. Warn in
development and fail release on a fatal finding. Keep these inputs and reasons
out of packs. A scan or capture still needs its own document checks.

This draft uses 40 or more words in one closed quotation, the smallest required
positive example. It supports straight and curly single and double quotes,
«double» and ‹single› guillemets, 「corner」 and 『double corner』 brackets.
A word starts with a letter or decimal digit and can contain marks,
internal apostrophes and hyphens. A straight apostrophe immediately after a
word can close a quotation but cannot open one, as in `readers' notes`.
A waiver requires both `plainPhoto = true`
and a reason containing a letter or decimal digit other than a Hangul filler.
The binder reviews its meaning. Confirm the cutoff and align tokenization with
transcription and language policy before integration. Compiler registration,
P36.03 provenance and P31.08 scan binding remain open.

## Reproduce

Run from the checkout root with JDK 21 and LIB set to the existing Kotlin 2.5.0
compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3 jar directory.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" proposals/book2/H/P36.15/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.TextInImagesTest
```
