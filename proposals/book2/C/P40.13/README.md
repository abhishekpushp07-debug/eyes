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

Serialize open, rows, replay and retire on the storage thread. A lookup that
loses its skill snapshot cannot publish, even when a replacement opens inside
the lexicon. Reading rows or requesting a replay rechecks the book. A changed
or unreadable book retires the snapshot. Reopen to resolve the current words.
Publish a single list to the renderer and keep disk access out of composition.
Retire and clear painted rows before a reset, profile switch or detach. Equal
skill sets across two unseen edits cannot identify a new profile or generation.
Pass the original row on an explicit tap and consume the result immediately. The
P22.19 renderer should replay the neutral gesture once without updating its
first-use marker. Motion off or demonstrations disabled leaves the text.
No P26.09 answer actions, future skills or hidden counts belong on this page.

The synthetic route uses only the primary skill, including LOG_ROW. The JVM
raster checks three rows. Live lexicon registration, gesture playback, settings
navigation, the Episode 1 route, Android SHOT and formal gates remain open.
