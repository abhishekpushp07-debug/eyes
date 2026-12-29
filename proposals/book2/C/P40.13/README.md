# P40.13 · Tips in phone settings

From here with Kotlin 2.x, JDK 17+ and the existing kotlin-test, kotlin-test-junit,
JUnit 4 and Hamcrest jars on TEST_CP, run in Bash

```sh
set -eu
out=$(mktemp -d)
kotlinc -cp "$TEST_CP" ../P40.02/{Interaction,Skill}.kt ../P40.04/SkillBook.kt *.kt -d "$out/test.jar"
kotlin -J-Djava.awt.headless=true -cp "$TEST_CP:$out/test.jar" org.junit.runner.JUnitCore \
  studio.ui.phone.TipsPageTest studio.ui.phone.TipsPageShotsTest
```

The P40.22 reader can read public rows and request a replay. Only the phone
module constructs rows. Check visibility without friend paths by setting
STUDIO to the technical checkout at 5318a2bce38e7d2a08aaed51390d89613e977155.

```sh
set -eu
out=$(mktemp -d)
k="$STUDIO/kernel/src/main/kotlin/studio"
s="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
kotlinc -module-name api "$k"/{kernel/{Lexicon,Log},logging/{Log,MissingKeyLog}}.kt \
  "$STUDIO/script/model/src/main/kotlin/studio/script/model/LexKeys.kt" \
  ../P40.{02/Interaction,02/Skill,07/StuckLevel,09/HintWords}.kt -d "$out/api.jar"
kotlinc -module-name phone -cp "$out/api.jar" TipsPage.kt \
  ../P40.{04/SkillBook,20/ReturningPlayer}.kt -d "$out/phone.jar"
cp="$out/api.jar:$out/phone.jar"
kotlinc -module-name surfaces -cp "$cp" "$s"/{card/HintSheet,tool/ToolFallback}.kt \
  ../P40.{05/CoachMark,05/CoachPolicy,06/FirstUsePolicy,10/HintLadder,10/HintSheet,10/HintLadderTest}.kt \
  ../P40.22/*.kt -d "$out/surfaces.jar"
kotlin -cp "$cp:$out/surfaces.jar" studio.surfaces.GuidanceA11yTestKt
```

Serialize open, rows, restore, replay and retire on the storage thread. A lookup that
loses its skill snapshot cannot publish, even when a replacement opens inside
the lexicon. Reading rows or requesting a replay rechecks the book. A changed
or unreadable book retires the snapshot. Reopen to resolve the current words.
Publish a single list to the renderer and keep disk access out of composition.
Use TipsPage { currentBook } with a live read of a stable SkillBook handle.
Replace the handle on every player, title or reset generation, even when the
skills agree. Return null while detached. The no-argument form requires an
explicit retire on host changes. Clear painted rows before each switch.
If the host publishes or retires a page during a read, the older request
returns no rows, transfer or replay. The new opening keeps its own rows even
on the same handle. A tap from an older opening skips the host and disk.
For same-owner reconstruction, restore() rechecks the book and hands the
current words to one replacement with fresh tap identities. Open anew when
the lexicon changes. Equal skills alone cannot identify a new generation.
Pass the original row on an explicit tap and consume the result immediately.
Use a pure read of the active host state on the serialized owner.

```kotlin
page.replay(row) {
    val state = currentState()
    TipsPage.ReplayPolicy(state.book, !state.reduceMotion && state.demosEnabled)
}
```

Read both settings and the selected book together, after row validation
has refreshed the host. Return a null book while detached. A stale tap
cannot request settings. Retiring or reopening during that read discards
the older command. Before returning a caption or demonstration, replay
checks the stored skill set again without another host lookup. A reset
from another title can clear the shared book during the settings read.
If the skills changed or became unreadable, reopen the page to get fresh
rows. Keep the fixed flag overload for immutable settings only.

The P22.19 renderer should replay the neutral gesture once without updating
its first-use marker. Motion off or demonstrations disabled leaves the text.
No P26.09 answer actions, future skills or hidden counts belong on this page.

The synthetic route uses only the primary skill, including LOG_ROW. Replay
tests compare both players' saved books byte for byte after title and player
changes. The JVM raster checks three rows. Live lexicon registration, gesture playback, settings
navigation, the Episode 1 route, Android SHOT and formal gates remain open.
