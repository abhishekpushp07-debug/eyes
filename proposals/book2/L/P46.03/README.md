# P46.03 • First questions

Isolated JVM presentation logic. From the directory containing P46.02 and P46.03, use
JDK 21 and set JARS to the existing Kotlin 2.5.0 jars. Run in Bash.

```sh
mkdir -p build/l2
vm=(java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC)
"${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$JARS/kotlin-stdlib-2.5.0.jar" P46.02/services/core/src/main P46.03/ui/hub/src -d build/l2/questions.jar &&
"${vm[@]}" -cp "build/l2/questions.jar:$JARS/kotlin-stdlib-2.5.0.jar" studio.ui.hub.FirstQuestionsTest
```

Retain FirstQuestions across visits, including rotation. Construction starts the first visit.
Call enter() on each new title-page visit and leave() on departure. Invalidate the old
visit before replacing the host, changing identity, consent settings or the words shown.
Keep the one-question limit when invalidating a prompt during an ongoing visit.
Call next only when ready to present. On the single non-reentrant settings writer, recordOnce
must atomically check the asked flag and mark it before returning Recorded. Days uses the
current title key. Cloud and Improve use the app scope (null). AlreadyAsked advances to
the next eligible question. Return Unavailable for a known non-write that can be retried
after recovery. If recordOnce throws, next retires only the interrupted visit and
propagates the error. Read the durable flags on the next visit. A committed write before
display can skip a prompt. Choices remain in settings.

Before profile replacement or P46.20 deletion, call FirstQuestions.leave() and
CloudConsent.leave(), then AppConsentStore.invalidatePendingWork() on that same writer.
Leave retires pending UI actions. The store hook retires captured grant references while
keeping the answers. The host must wire both and keep prompts paused during deletion.

Cloud waits for sign-in. Resolve the local P44.10 action for the selected profile and title
before recording the app-wide Cloud prompt. Bind the sheet to that action and call
CloudConsent.leave() on departure or replacement. Prompt history grants no cloud access.
J46 retains a separate per-profile, per-title answer. Never automatically reshow the
sheet from that unanswered state once the app-wide prompt has been recorded.

When next returns Improve, capture bindImprove once for both buttons and dismissal.
Call its answer(card, accept) on the writer. On ordinary dismissal pass false before
departure. Both switches start off. An explicit under-18 response takes precedence.
Missing adult confirmation leaves a usage request open. A stale or repeated tap returns
false and cannot write. ImproveCard.answer alone only computes a value.

Apply the answer synchronously on that writer with P46.02. Use answerMinor for a minor
and recordChoices(usage, diagnostics, adult) once for choices. The action is consumed
before writing. A write failure propagates. Recover through settings without replaying
the tap. A withdrawal can persist even when the grant fails. Require fresh input for
a new grant. Never dispatch an old tap through a new action.

The JVM fixture uses synthetic visits and an in-memory consent store. The P46.02 imports
are test-only. P39.10, P44.10 and P46.02 remain prerequisites. SettingsV2 persistence,
process recovery, host binding, lexicon copy, equal-weight actions, example link,
accessibility, Android rendering and ImproveCardShots remain open.
