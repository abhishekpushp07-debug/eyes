# P40.06 · The first time, gently

Run the isolated policy test here with Kotlin 2.x and JDK 17 or later.

```sh
kotlinc FirstUsePolicy.kt FirstUsePolicyTest.kt -include-runtime -d /tmp/first.jar
java -cp /tmp/first.jar studio.surfaces.FirstUsePolicyTestKt
```

The second synthetic check uses adjacent drafts in a single JVM compilation to exercise
the phone book's internal begin and claim operations.

```sh
kotlinc *.kt ../P40.02/Interaction.kt ../P40.02/Skill.kt ../P40.04/SkillBook.kt \
  ../P40.05/CoachPolicy.kt ../P40.08/ShapeHints.kt -include-runtime -d /tmp/first-skills.jar
java -cp /tmp/first-skills.jar studio.surfaces.FirstUseSkillTestKt
```

At prompt open, pass the primary skill's begin result (second field) to the ordinary
title policy once. Retain the resulting snapshot through redraws and replay requests.
A replay resets demonstration eligibility only. The demonstrated flag and claim callback
control the mark separately. Keep the book on its storage thread.

Use the snapshot's miss limit for the miss threshold and gentleMiss to select the gentlest
lexicon line. Doubling saturates at the maximum stored Int count. For permitted, live prompts,
offerByDelay supplements the normal miss route. A missing delay never starts a timer.
The director owns deadline enforcement, including expiry before the delay.

The cross-draft test is a harness only. Actual title tool policy, lexicon, host scheduling,
writer acceptance and UI integration remain unverified.
