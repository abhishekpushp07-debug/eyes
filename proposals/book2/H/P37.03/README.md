# Resolved model binding checks

From the repository root with the existing JVM compiler jars in LIB, run

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/P37.03/src" "$p/P37.02/checks/AssetId.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ModelBindingV2Test
```

Use the kernel AssetId in a module. The substitute is for isolated checks only.
See docs/bindings.md for input resolution. Synthetic metadata only. The TOML reader,
actual inspection, emission and Book 1 byte comparison remain pending.
