# P46.03 • First questions

Isolated JVM presentation logic. From the directory containing P46.02 and P46.03, with KC set
to the existing local Kotlin distribution, run

```sh
mkdir -p build/l2
"$KC/bin/kotlinc" P46.02/services/core/src/main P46.03/ui/hub/src -d build/l2/questions.jar &&
java -cp "build/l2/questions.jar:$KC/lib/kotlin-stdlib.jar" studio.ui.hub.FirstQuestionsTest
```

Retain one FirstQuestions instance per title-page visit. The screen host records the question
when presented, using per-title scope for Days and app scope for Cloud and Improve. Ask in
fixed order among eligible questions. While signed out, skip Cloud and allow Improve.
Cloud remains eligible on a future signed-in visit. A minor must never receive Improve again.

Both switches begin off. Treat leaving as declining unless the explicit minor response applies.
A missing adult statement keeps a usage request open. The test dispatches the answer to a
synthetic consent store. No identity, save, report or upload is involved.

P39.10, P44.10 and P46.02 remain prerequisites. Host persistence, lexicon copy, the two
equal-weight actions, a link to a real example, Android rendering and ImproveCardShots
remain open. These models alone do not satisfy the SHOT check.
