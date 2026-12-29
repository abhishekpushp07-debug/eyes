# P40.08 · one structural hint for one primary skill

From this directory with Kotlin 2.x and the JDK, include the sibling model proposal.

```sh
kotlinc ../P40.02/*.kt *.kt -d /tmp/shape.jar
kotlin -classpath /tmp/shape.jar studio.script.model.SkillTestKt
kotlin -classpath /tmp/shape.jar studio.script.compiler.hint.ShapeHintsTestKt
```

The compiler supplies one question's options and the right index. Null means all acceptable.
The same list determines the primary skill regardless of which option is correct.
Only the structural kind, optional count and optional container leave the hint generator.
The UI can reveal kind and place separately. A decision gets neither.

A place requires at least three distinct reachable choices of the relevant kind.
For groups, the pool must also exceed the required count. Three choices for a group of
three would reveal the whole answer. The caller must scope that pool to the same container
and filter it by visibility and form. No answer text or member IDs appear in the result.

Pass parts for expanded pairs, sets, phrases, details and sequences. All offered parts
contribute skills, including deep members of distractors. Only the chosen outer form
sets the hint kind. A set counts its direct members, including repeated projected
kinds. The binder must verify that their underlying targets are distinct. Opaque sets
still require a count. Expanded answers retain a place only if every descendant
certifies the same viable candidate pool. Conflicting or missing evidence drops it.
The pool must exceed the total constituent count. Two pairs use up four candidates
even though the outer hint reports two members. Repeated forms count separately.
Run the P40.03 command for the joint table, branching and right-index checks.

Synthetic projection only. The bound compiler, candidate filtering, lexical rendering,
serialization, writer diagnostics and gates remain unverified. No serializer dependency added.
