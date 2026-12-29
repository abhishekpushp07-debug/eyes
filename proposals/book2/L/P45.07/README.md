# P45.07 · Ownership and delivery

Isolated prefetch filter. Apply `withAccess` to each trusted delivery selection before
calling the J28 P43.08 policy or owner. Restrict the catalogue to released units first.
Supply the latest immutable P45.03 snapshot loaded off the UI path. This preserves
free units and units covered by any owned pass. Unknown rows and titles stay closed.
After ownership changes the writer must reissue demand with a higher epoch and
explicitly stop revoked transfers. An Entered event for a revoked current chapter
can return Idle in J28 before checking an active transfer. This test only checks
policy cancellation for a still-accessible current chapter.

From the directory containing P45.03 and P45.07, set J to the read-only
`notes/J28/proposals/book2/J` tree and JARS to the existing compiler jars.

```sh
mkdir -p build/l1
policy="$J/P43.08/services/core/src/main/kotlin/studio/services/core/delivery/PrefetchPolicy.kt"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib \
  -cp "$JARS/kotlin-stdlib-2.5.0.jar" "$policy" P45.03/services/core/src/main \
  P45.07/services/core/src -d build/l1/access.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/access.jar:$JARS/*" studio.services.core.AccessPassTest
```

Synthetic disk proofs only. P43.07's shared sealed answer remains unavailable in J28.
Leave `NeedsPass`, precedence before delivery and live waits, choice of product when
coverage overlaps, offline row presentation, owner re-selection and integration open.
No second access type is introduced. The pocket is unverified and all holds remain.
