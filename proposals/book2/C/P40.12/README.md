# P40.12 · Comfort before first play

From this folder with Bash, Kotlin 2.x, JDK 17+ with fonts and TEST_CP containing
the existing kotlin-test, kotlin-test-junit, JUnit 4 and Hamcrest jars, run

```sh
set -eu
out=$(mktemp -d)
kotlinc -cp "$TEST_CP" ../P41.05/{ScaledType,ScaledTypeShotsTest}.kt *.kt -d "$out/test.jar"
kotlin -J-Djava.awt.headless=true -cp "$TEST_CP:$out/test.jar" org.junit.runner.JUnitCore \
  studio.ui.hub.ComfortSheetTest studio.ui.hub.ComfortSheetShotsTest
```

A serialized owner creates the sheet before first play using a live read of
the install receipt, the title guidance default and P13.08 contentNote.
Supply the same in-memory receipt across titles, initialized before opening
a presenter. Refresh it on commit and retain it across story reset, skill
forget and title changes. A captured Boolean can show a stale sheet.
Give view the current system font scale, captions and animations-off
reading after each change.
Pass a localized sample to lines. The P41.05 helper computes the effective
sample scale once. Null switches follow the phone, explicit choices survive
a phone change. Store the relative size, so 1.3 on a phone with 1.3 scale
saves a multiplier of 1. The size steps match the P41.04 draft. A change
from 1.5 to 1.8 on the phone retires the old actions even when the
player's multiplier makes both previews reach the 2x ceiling.

When a presenter disappears during a successful write, read the owner's
committed ComfortEdits in the next host, including after process recreation.
Call resolve with a fresh phone reading. Use the result's edits.guidance
for the prompt and its sampleScale, captions and lessMotion for the
current session. The preview and the receipt use this same calculation.
Keep the original relative size and nullable switches in storage. For
example, 1.5 on a phone at 1.8 previews at 2, then returns to 1.5 on a
phone at 1. An invalid size step resolves to the normal multiplier of 1.

Pass the current view to edit or begin. The Begin button and system skip
use the same begin action. The install owner must commit the edits and
the receipt together, once across titles. Saved closes and starts play.
AlreadyAccepted dismisses a stale concurrent sheet without starting again.
Retry keeps the sheet available. Pass isCurrent as a pure comparison with
the captured title and player generation, renewed on every switch. Its
default assumes a fixed host. The install receipt still spans all players.
On same-owner reconstruction, restore() transfers the uncommitted choices
in memory once, retires old views and requires a fresh phone reading. It
cannot transfer during a write. Close the sheet when leaving the owner.
If ownership changes inside a write, only the current host may continue
from the receipt. Retry cannot revive a retired presenter.
For hosts that replace controls, pass presentation as a pure read of an
identity token. Issue a fresh token on every reader or policy switch,
including a switch back. Return null while hidden. A fresh view keeps
the edits, even when it compares equal to an obsolete view. Bind actions
to that exact instance. A switch during Saved leaves startup to the new
host reading the receipt. Nested receipt reads cannot start play twice.
The writer must resolve uncertain outcomes before returning. No storage
work belongs on the render thread.

The P13.12 SettingsScreen.kt path was unavailable at 5318a2bc. P40.01 guidance
rules, live settings links, durable install receipt, startup route, localized
labels and Compose remain open. Two synthetic in-memory JVM layouts exercise
the default and 1.3 scale with captions on. Both Android SHOTs and formal gates
remain unverified.
