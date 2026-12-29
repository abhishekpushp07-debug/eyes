# Two moments in one viewer

Use the existing renderer thread and a P37.17 session after the opening frame.
Give the viewer the base file's original visible nodes. Supply only resolved
P37.03 states. At inspection intersect named variants with the loader profile's
applicableVariants. The compiler never depends on the renderer module.

Keep the base pinned. For each select, replace the caller's request handle.
A null handle needs no callback. While waiting, cover the view and pass the
same handle to wipeFrame. When ready, draw offscreen and report firstFrame
with that handle. Discard work for old handles. Keep a pickable still for each state.
The swap implementation must retain the new pin before releasing the previous one,
reset materials for a null variant, and exchange visibility in one renderer transaction.
It must leave camera and lighting alone, perform no extra dirty notification and
return false on failure. Convert driver errors to failure results at the boundary.
Dispose visible pins with the viewer. This helper closes the preload session only.

Use the existing JDK 21 and LIB and TEXTURE settings from P37.17/README.md.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -classpath "$cp" -d "$out" "$p/P37.04/src" "$p/P37.17/src/main" "$TEXTURE"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.ObjectStatesTest
```

Synthetic swaps only. The actual loader profile, render transaction, pose parity,
device timing and production still route remain open.
