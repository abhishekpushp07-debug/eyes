# P46.12 · A number shown with care

Isolated JVM draft. From the archive root on JDK 21 with JARS set to the folder of
existing Kotlin 2.5.0 jars, run

```sh
set -e
mkdir -p build/l3
stdlib="$JARS/kotlin-stdlib-2.5.0.jar"
java -Djava.io.tmpdir="$PWD/build/l3" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$stdlib" proposals/book2/L/P46.12/ui/hub/src -d build/l3/slot.jar
java -cp "build/l3/slot.jar:$stdlib" studio.ui.hub.ShareSlotTest
```

Only the finished episode's decisions sheet on the title page may use FinishedDecisions.
On the app writer, capture the exact Usage grant, immutable page and player's decision
that supply P46.11's local result. Pass them to ShareSlot.Snapshot with that percentage.
A missing decision has no percentage. Discard unverified results. Never fetch while rendering.

On each bind pass the current surface, title setting and those three current references
to select. Use null for a missing grant. Never use boxed flags, numbers or mutable rows.
Equal copies fail closed. Replace the page before deletion, profile, pack, day, save
or eligibility changes. Retire old grants with P46.02. Never reuse a retired page or relabel a stale percentage
with new references. Rebind or remove the slot immediately on change. Null adds no view,
space or accessibility node. Use secondary styling for every number and append the
sentence once after the choice in reading order.

The three-row JVM fixture has 40%, no slot and 65%. Eight stale cases cover same-day
regrant, page replacement, version and day changes, and substituted decisions.
The old Boolean and callback selector could not detect a stale result. Historical
L06 probes need the new snapshot signature. No service dependency or network access
in the hub.

P35.13, P46.11 and its prerequisites, owner approval, the distinct-player threshold,
actual navigation and same-row binding, localized wording, Android rendering,
screen-reader order and ShareSlotShots remain open.
