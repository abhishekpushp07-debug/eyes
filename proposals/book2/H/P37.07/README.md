# P37.07 material policy

Synthetic JVM draft. Pass the P24.06 extension sets and resolved sheet
image indices to inspect. Treat every returned issue as a build error.
For the live path supply the P23.12 tier, P24.16 sample count and permission
after capability and budget checks. Keep the still ready for any failure.

The actual inspector bridge, image resolution, renderer, 2D routing and
device checks remain open. Keep the compiler independent of the renderer.
The art pipeline document was unavailable. Preserve CAST-01, level zero,
P25.25, owner GO, immutable P26.01 and the P35.25 chapter hold.

Run from the checkout root with Bash, JDK 21 and LIB pointing to existing
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest core 1.3.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" proposals/book2/H/P37.07/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.render.scene3d.MaterialTiersTest
```
