# Optional depth validation

This compiler draft adapts the earlier H1 validator to check the header before decoding.
Pass the policy's encoded byte limit and minimum unsigned sample range to `DepthCheck`.
The test values of 64 bytes and 8 levels are synthetic. Both limits are inclusive.

Call `check` with the full image dimensions, binding flags, original depth header and
measured file length, and title strength. Missing depth is silent. The map must have
one 8-bit channel and exactly half each dimension. P36.02 caps the image at 2048 pixels
per side, so the reader receives a budget of at most 1,048,576 samples. Read the same
immutable input once. Return tightly packed unscaled samples in row order, or null
for malformed data. The reader must enforce the bound and contain decoder failures.

Stop compilation on errors. Ship the original map only for a returned binding, using
the resolved strength. A flat map produces information and is dropped before checking
question regions. Retained maps on question targets require a freeze flag.
`ASSET_DEPTH_FORMAT` and `BIND_DEPTH_STRENGTH` are provisional codes. Real policy
values, P36.06 output, P06.05 binding integration and pack checks remain open.

## Reproduce

Use Bash in the checkout with JDK 21 and LIB set to the existing compiler and test jars.

```bash
set -eu
src=proposals/book2/H/P36.07/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.DepthCheckTest
```
