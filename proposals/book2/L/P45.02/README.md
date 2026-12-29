# P45.02 · Access as title data · isolated proposal

Run from the archive root with JDK 21 and `JARS` pointing to the existing Kotlin 2.5.0 jars.

```sh
mkdir -p build/l1
cp="$JARS/kotlin-stdlib-2.5.0.jar"
java -Xmx192m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -XX:ActiveProcessorCount=1 -XX:-UsePerfData \
  -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" proposals/book2/L/P45.02/script/compiler/src -d build/l1/binding.jar &&
java -cp "build/l1/binding.jar:$cp" studio.script.compiler.AccessBindingTest
```

Feed the binding raw TOML tables and a trusted map of one-based episode numbers to season numbers.
Only a missing file maps to null. A decoder failure must remain a diagnostic. Passes require exactly
one of `season` or `episodes`, with `kind`, `id`, `store_id`, `name_key` and `description_key`.
Coverage maps each episode to store IDs and leaves the set empty for a free episode. A season
may include free episodes. A pass covering only free episodes opens nothing and gets
`ACCESS_EMPTY_PASS`. Overlapping passes retain declaration order.

Use `bind(data, seasonByEpisode, titleTextKeys)` at title compilation. Supply only the current
title's declared keys. A missing name or description reference gives `ACCESS_UNKNOWN_TEXT_KEY`.
The two-argument overload checks structure only and remains available to the P45.13 fixture.

The executable checks decoded synthetic maps. The upstream TOML decoder, real title key index,
description paragraph validation, template,
pack projection, app-wide store ID uniqueness and dependency gates remain open.
No title files were read or modified.
