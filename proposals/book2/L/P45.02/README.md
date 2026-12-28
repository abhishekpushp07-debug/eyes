# P45.02 · Access as title data · isolated proposal

Run from the directory containing P45.02 with the local Kotlin distribution at `KC`.

```sh
mkdir -p build/l1
"$KC/bin/kotlinc" $(find P45.02 -name '*.kt') -d build/l1/binding.jar &&
java -cp "build/l1/binding.jar:$KC/lib/kotlin-stdlib.jar" studio.script.compiler.AccessBindingTest
```

Feed the binding raw TOML tables and a trusted map of one-based episode numbers to season numbers.
Only a missing file maps to null. A decoder failure must remain a diagnostic. Passes require exactly
one of `season` or `episodes`, with `kind`, `id`, `store_id`, `name_key` and `description_key`.
Coverage maps each episode to store IDs and leaves the set empty for a free episode.

The executable uses decoded synthetic maps. The upstream TOML decoder, text-key lookup, template,
pack projection, app-wide store ID uniqueness and dependency gates remain open.
No title files were read or modified.
