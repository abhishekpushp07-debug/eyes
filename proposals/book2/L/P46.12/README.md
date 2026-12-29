# P46.12 · A number shown with care

Isolated JVM draft. From the archive root on JDK 21 with JARS set to the folder of
existing Kotlin 2.5.0 jars, run

```sh
set -e
mkdir -p build/l3
stdlib="$JARS/kotlin-stdlib-2.5.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$stdlib" proposals/book2/L/P46.12/ui/hub/src -d build/l3/slot.jar
java -cp "build/l3/slot.jar:$stdlib" studio.ui.hub.ShareSlotTest
```

Only the finished episode's decisions sheet on the title page may use FinishedDecisions.
On each bind the app supplies current consent and title settings and a local read of
P46.11's percentage for the player's own choice on this exact row and pack version.
Use null for missing, stale or unverified data. Never fetch while rendering. Invalidate
on a change of page, profile, pack, save, eligibility or consent. Null adds no view,
space or accessibility node. Use secondary styling for every number and append the
sentence once after the choice in reading order.

The three-row JVM fixture has 40%, no slot and 65%. P35.13, P46.11 and its prerequisites,
owner approval, the distinct-player threshold, actual navigation and same-row binding,
localized wording, Android rendering, screen-reader order and ShareSlotShots remain open.
No service dependency or network access in the hub.
