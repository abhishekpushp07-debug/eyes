# P46.03 • First questions

Isolated JVM presentation logic. From the directory containing P46.02 and P46.03, with KC set
to the existing local Kotlin distribution, run

```sh
mkdir -p build/l2
"$KC/bin/kotlinc" P46.02/services/core/src/main P46.03/ui/hub/src -d build/l2/questions.jar &&
java -cp "build/l2/questions.jar:$KC/lib/kotlin-stdlib.jar" studio.ui.hub.FirstQuestionsTest
```

Retain one FirstQuestions instance per title-page visit, including rotation. Call next only
when ready to present. On a single non-reentrant settings writer, recordOnce must atomically
check the asked flag and mark it before returning Recorded. Days uses the current title key.
Cloud and Improve use the app scope (null). AlreadyAsked advances to the next eligible
question. Unavailable stops the visit's attempt without showing a lower-priority question.
Retry after recovery. An interruption after the write but before display can skip a prompt.
In that case the choices remain available in settings and sharing stays off.

Cloud waits for sign-in. Its app-wide flag limits the automatic prompt to one appearance.
Only a separate affirmative choice in the current profile and title's cloud setting can grant
cloud access. A failed write or interrupted presentation cannot grant any permission.
Improve is skipped for minors. Both Improve switches begin off. Treat leaving as declining unless the explicit minor response applies.
A missing adult statement keeps a usage request open.

The JVM fixture exercises one visit across repeated calls, two titles, app-wide history,
a refused write followed by recovery, and answers sent to an in-memory consent store.
No identity, save, report or upload is involved. P39.10, P44.10 and P46.02 remain prerequisites.
Real SettingsV2 persistence and process recovery, lexicon copy, equal-weight actions, an
example link, accessibility, Android rendering and ImproveCardShots remain open.
