# Service sender rules

P29.03 is an isolated Kotlin draft. Service classification comes from declared cast entries and direct peers. A seeded service conversation has a generic glyph and a localized single-line notice. It exposes no composer, call action or contact page. The loader checks seeds and script events for a service speaking into a group. Ordinary senders retain the host's existing behavior.

Bind the current thread through one `SenderHost` per conversation surface. Use its returned actions for compose, call and contact taps. A service binding carries the notice and glyph with all three actions absent. An undeclared thread or a missing or multiline service notice returns no binding, so clear the view. Rebinding or calling `clear()` on disposal revokes earlier actions.

## Cast boundary

This draft projects validated, resolved data from technical reference `5318a2bce38e7d2a08aaed51390d89613e977155`.

- In `script/model`, Cast.kt requires exactly one ME. Pass ME, PERSON and SYSTEM through unchanged. Project UNKNOWN_NUMBER to UNKNOWN. The pin lacks SERVICE. Only an explicit new SERVICE declaration can select that kind. Never infer it from SYSTEM, a name, an avatar or message text.
- From Threads.kt use the declared kind and member IDs. CHAT, SMS and UNKNOWN_NUMBER are direct, matching SpeakerResolver. GROUP remains a group even with only one other member. APP and ARCHIVE are outside this messenger projection. Keep all member IDs, including ME when present.
- Resolve seed authors through SeedBinding and scripted speakers through SpeakerResolver before passing their IDs. Include every messenger message. A service may be a silent group member. Its speech in a group always fails validation. A direct service must be the sole distinct non-player peer. This also prevents a different sender from writing into that service thread. Ordinary threads without member declarations stay ordinary.

The example IDs and duplicate display labels in the tests probe the projection only. Cast.validate() still owns name and alias uniqueness. No model enum, pack format, loader, navigation or Android integration has changed. The real declaration and diagnostics, localized notice, group member actions and Android list screenshot remain open. Preserve CAST-01 and the existing asset fallback.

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
