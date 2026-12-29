# P40.11 · Nudge policy

From this folder on JDK 17+, with Kotlin 2.x and TEST_CP pointing to the existing
kotlin-test, kotlin-test-junit, JUnit 4 and Hamcrest jars, run

```sh
set -eu
out=$(mktemp -d)
kotlinc -cp "$TEST_CP" ../P40.07/StuckLevel.kt *.kt -d "$out/test.jar"
kotlin -cp "$TEST_CP:$out/test.jar" org.junit.runner.JUnitCore studio.ui.phone.NudgePolicyTest
```

The UI presenter keeps one policy across questions and one NudgeQuestion per open
occurrence, retained through navigation. Set active to that instance on focus and
null on exit. Send current visible controls and P40.07's level on one serialized
foreground clock in milliseconds. Levels 1–3 permit existing signals. Equal
counts favour the pill, then the strip, then the link. Twenty seconds is inclusive.
A pulse is a single in-place animation of the selected control, with no new label,
overlay, reveal, request or navigation. Cancel motion on a blocked frame.

For a replacement presenter, initialize `NudgeQuestion(prompt, interaction,
occurrence)` with the exact P40.20 prompt used for the ladder. On the same
phone policy call `restore(activeQuestion, prompt, interaction, occurrence)`.
Keep the returned instance on success. The previous presenter retires and
every per-signal count carries over. The shared foreground clock and 20 s
cooldown remain in the policy. A foreign prompt or changed occurrence
cannot take over. The original unbound constructor supports navigation
with the same instance only. Clear active on retirement or player reset.

The fourth JVM test replaces the presenter after every signal. It checks
the six-pulse cap, late frames, foreign prompts and a fresh player's budget.

At 5318a2bce38e7d2a08aaed51390d89613e977155, use P15.05 Leading's visible
pill after focus and banner filtering. Only a Pill result may supply a fresh
nudgeId. Feed P20.13's projected strip flag from the chat owner and the existing
hint link visibility from the host. Keep the internal chat type outside ui.phone.
Map guidance off, reduced motion and competing coaching to motionAllowed=false,
and holds, deadlines or real-time spans to urgent. Keep manual options available.

Actual owner wiring, animation, timing across process death, production guidance
rules and module gates remain open. The JVM tests use only synthetic inputs.
