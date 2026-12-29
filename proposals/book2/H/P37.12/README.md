# Object text on resolved regions

After Book 1 and P37.03 validation, call `ObjectText.bindResolved` once per model.
Use a single title revision's canonical string pin IDs, inspected image table and
separate writer-supplied lines. Each pin supplies its own description, model,
base stills and IDs of stills declared to carry writing. The binder takes the
union of regions on the model's state stills, using base stills only when states
are absent. P37.03 still enforces question coverage and `onlyIn` independently.

A missing pin, unresolved still, foreign region or inexact text rejects the
whole binding. Words must be a nonblank exact substring of the pin description
or a single script line. Report `warnMissingText` for declared writing without
entries. Run P36.15 separately for photo uses. Its waivers never supply text.

Rebuild with `ObjectText.forIndex(boundModels, heldPins)` on every inventory
change. Replace the old index with this snapshot. It keeps entries in binding
order within each held pin and omits pins without entries.

Run from the checkout root with LIB pointing to the existing compiler and test jars.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" "$p/P37.12/src" "$p/P37.03/src" \
    "$p/P37.02/checks/AssetId.kt" "$p/P36.15/src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ObjectTextTest \
    studio.script.compiler.ModelBindingV2Test studio.script.compiler.TextInImagesTest
```

Synthetic inputs only. Use the P37.02 AssetId substitute only for isolated checks.
Binding parsing, production pin lookup, diagnostic registration, search integration,
reader, speech, P31.15 citations and handwriting rendering remain open.
