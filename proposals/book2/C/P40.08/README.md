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

Synthetic projection only. The bound compiler, candidate filtering, lexical rendering,
serialization, writer diagnostics and gates remain unverified. No serializer dependency added.
