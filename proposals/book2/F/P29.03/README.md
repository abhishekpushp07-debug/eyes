# Service sender rules

P29.03 is an isolated Kotlin draft. Service classification comes from declared cast entries and direct peers. A seeded service conversation has a generic glyph and a localized single-line notice. It exposes no composer, call action or contact page. The loader checks seeds and script events for a service speaking into a group. Ordinary senders retain the host's existing behavior.

Bind the current thread through one `SenderHost` per conversation surface. Use its returned actions for compose, call and contact taps. A service binding carries the notice and glyph with all three actions absent. An undeclared thread or a missing or multiline service notice returns no binding, so clear the view. Rebinding or calling `clear()` on disposal revokes earlier actions.

SenderKind is a projection. The real cast loader, the existing player identity, thread and navigation adapters, localized notice and Android list screenshot remain to be integrated and checked.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/F/P29.03/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.chat.ServiceSenderTest
```
