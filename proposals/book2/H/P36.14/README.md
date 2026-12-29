# Still image slots

This JVM draft uses the same decimal byte convention as image intake. Use the
avatar preset for both list and header, wallpaper for the phone, and cover or
banner for the hub. A preset caps the longest side after orientation and the
encoded file length. Smaller images of the required shape pass. Reject any
non-null `Preset.error` before binding. It expects measured values from a
single still. The tests check the intake table against all four presets.

Pass the host's existing initials supplier to `avatar`. A present asset takes
the picture path. Its visible square has a centered circular clip described by
`insideAvatar`. For other slots, measure the clock and icon group or title in
the visible image after cropping. Clip each overlay to the frame and normalize
both axes to 0 through 1. Call `wallpaper` or `hub` on layout changes. The result
is a largest clear rectangle, or null when covered. Round its edges inward
when converting to pixels. Keep any avatar brief in the authoring workflow
with only the writer's approved quotation. No brief belongs in runtime data.

Compiler registration, preset selection in intake and the host drawing paths
are open. A shared build check must avoid a compiler dependency on the chat app.
The drawing inputs here earn no screenshot or device evidence.

## Reproduce

Run in Bash from the checkout root with JDK 21. Set LIB to the existing
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3 directory.

```bash
set -eu
src=proposals/book2/H/P36.14/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.chat.TitleArtSlotsTest \
    studio.apps.chat.TitleArtSlotsShotsTest
```
