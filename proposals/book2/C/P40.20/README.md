# P40.20 · Returning players

From this folder with Kotlin 2.x and JDK 17+, run

```sh
set -eu
out=$(mktemp -d)
kotlinc ../P40.02/Interaction.kt ../P40.02/Skill.kt ../P40.04/SkillBook.kt \
  ../P40.05/CoachPolicy.kt *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.ui.phone.ReturningPlayerTestKt
```

Keep one ReturningPlayer per profile across title handles and story resets.
Retain the original bookPresentAtImport status and the finished-episode
snapshot with the restore record through host recreation. Opening a prompt
creates a local sidecar, so file existence cannot supply this flag. Clear
the restore record on explicit forget. Use the restored title only. A present
book, including an empty one, takes precedence. Missing-book skills remain
a view over the P40.04 book. This avoids recording unobserved answers or
demonstrations. Keep this view until a full forget or profile replacement.
Pass the primary skill once per question. Run book operations and claims
on the serialized guide owner, off the render thread. P40.05 applies timing
and urgency. An already demonstrated skill remains suppressed.

The P40.12 hub owns the install receipt independently of both reset paths.
Persisting inferred knowledge across process death, restoring the actual
P44 book, P10.14 host wiring, tips integration, install storage, Android
and formal gates remain open.
