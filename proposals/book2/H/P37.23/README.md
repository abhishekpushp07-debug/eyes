# Object controls for screen readers

P37.23 is an isolated Kotlin/JVM proposal. Use one serialized session per question. Supply localized names, an ordered part catalog per asset, optional upper and lower headings and four labels only for held light. Bind each part's primary action to a pick and its optional secondary action to reading the authorized text entry. There is no image input, correct-answer field or renderer requirement.

Call `show` with the confirmed display state in live and stills modes. It announces changes, exposes named choices and a checked link switch, and retires old actions. Ignore a superseded screen. On invalid input, fall back to the existing accessible detail. The next valid display announces the state again. A direct switch from live to stills in the same state retires the old controls without repeating the announcement. Call `close` on exit. The host owns stable view IDs, naming and persistence. A true action result means a request or announcement was dispatched.

For a single stateful object, route `Request.Select` to the current P37.05 switch. Once the host displays a change, call `showState` with that switch, authorized entries by state and the current kept views. The host advances the wipe. Bind only on display changes that affect controls, including the transition to stills. Until the switch settles, speech and selected labels stay on the previous state. A closed switch, a different asset or a mismatch in ordered IDs or labels retires the actions and returns null. Use a fresh session after a pack change.

The synthetic tests include tag, key and pair questions through actions alone. A loss halfway through a wipe preserves the original text until the new still appears. Reduced motion on stills switches both ways by name and submits the same part. A mismatched or closed switch retires old choices, reading and picks.

## Navigating paired stills

Call `showPairStills` after drawing both P37.14 stills. Pass the displayed frames in upper then lower order,
the confirmed link state and authorized rows keyed by asset, state and still ID. Supply a row with empty
entries for an image without text. Missing rows, unavailable frames and mismatches retire the controls.
Return to accessible detail on null. Rebind immediately on any display or authorization change.
Call `close` on leaving the question. The host owns these display and lifetime notifications.

Start with `nextPart()`. Each movement announces the position, title and part name, in that order.
`previousPart()` reverses the traversal. Movement stops at either boundary without wrapping.
`focusedPart()` returns the current part silently. Its optional `readEntry` reads only the bound words.
Its primary action sends the asset and hotspot. Route that request through the corresponding
P37.14 side using the displayed span. Navigation itself makes no pick and requests no new frame.

For the same question the fixed upper and lower catalogs keep the focus position stable across valid
rebinds. A different question or catalog requires a fresh session. Run
`readerCrossesThePairBothWaysAndKeepsTheLowerPartThroughFallbackAndRelighting` to reproduce.
Both sides share part IDs, labels and still IDs. Navigate to the first lower part, unlink, fall back,
then choose low light. The old action stays silent. The focused part now reads the second lower
entry and submits only the lower hotspot. This uses Floor and synthetic metadata throughout.

P37.18 checks two pins sharing a still. P37.13 restores a renamed view after an earlier view is removed, even when a closer still shows the wrong state. P37.14 submits the same lower part and reads its own entry with a JVM buffer viewer, on stills and after viewer loss. The fixture supplies the name list and maps actions to each draft. Use the P37.13 ViewPose stand-in only until the shared API is available.

Each held-light label maps directly to a direction. Leading and trailing whitespace is trimmed before checking for blank or duplicate labels. In the P37.14 fixture the host supplies four synthetic light presets. Both objects share the light even with rotation unlinked. Switching to stills keeps the chosen light on both objects and retires the old actions. Closing retires the new actions too.

For a P37.06 step control, supply light labels only when a handle is available. In the host, route each `Request.SetLight` to `handle.step(request.step(COUNTERCLOCKWISE, CLOCKWISE, RAISE, LOWER))`. Left and right turn by 15°. Above and low change elevation by 5°. Use labels that describe a single step. The handle owns wrapping and clamping. A request at a limit succeeds without another dirty frame. Fixed or invalid rigs keep the part list available without light actions. Use stills for an invalid rig.

After the first `showState`, have the handle's dirty callback call `queueLight(viewer, key.azimuth, key.elevation.toFloat())` and request a draw. Use `prepareFrame(viewer, elapsedMs)` before drawing, then `showState` after a display change. During a wipe P37.05 locks both layers. The latest absolute angles survive `useStills()` on the same switch and apply once at settlement, using the new layer's own camera or the original one on cancellation. Changing switches, calling `show` or closing drops queued angles. Only the synthetic test compiles the internal drafts together. Application code imports no renderer or host types.

When a new choice replaces a wipe on the same switch, cancel the previous ticks and restart elapsed time at zero.
The light follows the final choice. The skipped state and its entry stay silent. Selecting the displayed state
again cancels the wipe and applies the latest light to that state without a second announcement.

On switch replacement, route requests to the new switch and keep each light callback tied to its own switch.
Late frames and light updates from the old switch cannot clear the new queue. If the bound switch closes first,
the next action, light callback or frame retires its controls and drops the pending light.

Between a display change and the next `showState`, every action checks the switch's shown state and still ID.
A change to either retires the old controls while keeping focus and any queued light. A wipe in progress
keeps its shown layer active. If fallback happens inside a state announcement, discard the superseded
screen and call `showState` again with entries authorized for the still. The same state is announced once.
The host must still rebind on every display or authorization change, including a return to a previous view.

To exercise the gap, focus Face, start the wipe, lower the light and switch to stills halfway through.
Before rebinding, try the live read, pick, light, state and navigation controls. They must stay silent.
Rebind and finish the wipe. Focus stays on Face and the new state uses its own raking still and words.
Two more tests change the display during speech and reuse a still ID in a different state.

Real P24.22, cross-module wiring, simultaneous relighting of both moving layers, persisted names, mini-title answers, platform semantics and screen-reader checks remain open. Preserve CAST-01, level zero, 2D fallback, P25.25, owner GO, approved P26.01 and P35.25 GO.

## Reproduce

Run in Bash at the checkout root with JDK 21 and LIB pointing to the Kotlin 2.5.0 embeddable compiler, runtime and test jars.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -Werror -classpath "$cp" -d "$out" "$p/P37.23/src" "$p"/P37.{05,06,13,14,18}/src/main
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.evidence.ObjectA11yIITest
```
