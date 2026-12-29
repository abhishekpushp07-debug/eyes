# P40.02 · one primary skill per interaction

Compile in isolation from this directory with Kotlin 2.x and the JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/skill.jar
java -jar /tmp/skill.jar
! grep -nw else Skill.kt
```

The proposal extends the 17-value Skill.kt in :script:model. The mapping takes all offered
forms, never an answer index. Specific gestures come first and a deadline comes last.
Repeated skills collapse. An unbound written choice uses Choose. Hotspot alone uses Proof.
Loupe staging moves Loupe ahead of Proof. These rankings need confirmation against the bound model.

For compound answers pass the full list of acyclic bound targets to Interaction. Its forms
retain the offered outer kinds for callers that compare option sets. Its memberForms cover
all descendant kinds, including members of incorrect options. Both contribute to the same
fixed ranking. Repetition adds no extra skill. Binding must validate identity and reachability.

Interaction.kt models a text-free projection. The production IR remains unverified. Replace the projection
with exhaustive branches over bound kinds, targets and staging before integration.
ControlTarget groups performed controls under Perform. The actual mini title, dependencies,
production source checks and gates remain unverified.
